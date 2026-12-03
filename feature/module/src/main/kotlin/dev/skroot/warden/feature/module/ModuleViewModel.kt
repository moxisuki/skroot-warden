package dev.skroot.warden.feature.module

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.model.ModuleDescriptor
import dev.skroot.warden.contract.port.BrowserPort
import dev.skroot.warden.contract.port.ModulePort
import dev.skroot.warden.contract.port.RootKeyStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * 模块页：已安装列表（状态/更新/WebUI/卸载）与市场（搜索/详情/下载安装）。
 * 市场目录在进入页面时静默预取，已安装模块据此计算「可更新」。
 */
@HiltViewModel
class ModuleViewModel @Inject constructor(
    private val modules: ModulePort,
    private val browser: BrowserPort,
    private val repository: ModuleRepository,
    keyStore: RootKeyStore,
) : ViewModel() {

    private val keyObserver = keyStore.observe { key ->
        if (!key.isNullOrEmpty()) refreshInstalled()
    }

    private val _state = MutableStateFlow(ModuleUiState())
    val state: StateFlow<ModuleUiState> = _state.asStateFlow()

    private var downloadJob: Job? = null

    @Volatile
    private var cancelRequested = false

    private var installedJob: Job? = null
    private var installedReloadRequested = false

    init {
        refreshInstalled()
        loadMarket()
    }

    override fun onCleared() {
        keyObserver.close()
        super.onCleared()
    }

    fun switchTab(tab: ModuleTab) {
        _state.update { it.copy(tab = tab) }
        if (tab == ModuleTab.MARKET && !_state.value.marketLoaded) {
            loadMarket()
        }
    }

    fun refreshInstalled() {
        if (installedJob?.isActive == true) {
            installedReloadRequested = true
            return
        }
        _state.update { it.copy(installedLoading = true, installedError = null) }
        installedJob = viewModelScope.launch {
            try {
                when (val result = modules.list()) {
                    is WardenResult.Success -> _state.update { current ->
                        val list = result.value.map { module ->
                            InstalledModuleUi(
                                descriptor = module.descriptor,
                                state = module.state,
                                update = findUpdate(module.descriptor, current.market),
                            )
                        }
                        val next = current.copy(
                            installed = list,
                            installedLoading = false,
                            installedError = null,
                        )
                        next.copy(visibleInstalled = filterInstalled(next))
                    }

                    is WardenResult.Failure -> _state.update {
                        it.copy(
                            installed = emptyList(),
                            visibleInstalled = emptyList(),
                            installedLoading = false,
                            installedError = result.error.friendly(),
                        )
                    }
                }
            } finally {
                installedJob = null
                if (installedReloadRequested) {
                    installedReloadRequested = false
                    refreshInstalled()
                }
            }
        }
    }

    fun loadMarket() {
        if (_state.value.marketLoading) return
        _state.update { it.copy(marketLoading = true, marketError = null) }
        viewModelScope.launch {
            try {
                val market = repository.fetchMarket()
                _state.update { current ->
                    val installed = current.installed.map { module ->
                        module.copy(
                            update = findUpdate(module.descriptor, market),
                        )
                    }
                    val next = current.copy(
                        market = market,
                        marketLoaded = true,
                        marketLoading = false,
                        marketError = null,
                        installed = installed,
                    )
                    next.copy(
                        visibleMarket = filterMarket(next),
                        visibleInstalled = filterInstalled(next),
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (throwable: Throwable) {
                _state.update {
                    it.copy(
                        marketLoading = false,
                        marketError = throwable.message ?: "市场数据拉取失败",
                    )
                }
            }
        }
    }

    fun onInstalledQueryChange(query: String) {
        _state.update { current ->
            val next = current.copy(installedQuery = query)
            next.copy(visibleInstalled = filterInstalled(next))
        }
    }

    fun onMarketQueryChange(query: String) {
        _state.update { current ->
            val next = current.copy(marketQuery = query)
            next.copy(visibleMarket = filterMarket(next))
        }
    }

    fun requestUninstall(module: InstalledModuleUi) {
        _state.update {
            it.copy(dialog = ModuleDialog.CONFIRM_UNINSTALL, selectedInstalled = module)
        }
    }

    fun cancelUninstall() {
        _state.update { it.copy(dialog = ModuleDialog.NONE, selectedInstalled = null) }
    }

    fun confirmUninstall() {
        val target = _state.value.selectedInstalled ?: return
        if (_state.value.busy) return
        _state.update {
            it.copy(dialog = ModuleDialog.NONE, selectedInstalled = null, busy = true)
        }
        viewModelScope.launch {
            val result = modules.uninstall(target.descriptor.id)
            applyResult(result)
            refreshInstalled()
        }
    }

    /** 市场安装：有下载提示时先确认，否则直接开始下载。 */
    fun requestInstallMarket(module: MarketModule) {
        if (_state.value.busy) return
        if (module.installAlert.isBlank()) {
            installMarket(module)
        } else {
            _state.update {
                it.copy(dialog = ModuleDialog.CONFIRM_INSTALL, selectedMarket = module)
            }
        }
    }

    fun cancelInstall() {
        _state.update { it.copy(dialog = ModuleDialog.NONE, selectedMarket = null) }
    }

    fun confirmInstall() {
        val target = _state.value.selectedMarket ?: return
        _state.update { it.copy(dialog = ModuleDialog.NONE, selectedMarket = null) }
        installMarket(target)
    }

    fun openWebUi(module: InstalledModuleUi) {
        if (_state.value.busy) return
        _state.update {
            it.copy(dialog = ModuleDialog.NONE, selectedInstalled = null, busy = true)
        }
        viewModelScope.launch {
            val result = modules.openWebUi(module.descriptor.id)
            val port = if (result is WardenResult.Success) {
                result.value
                    .takeIf { it.succeeded }
                    ?.message
                    ?.let { WEBUI_PORT_REGEX.find(it)?.groupValues?.get(1)?.toIntOrNull() }
            } else {
                null
            }
            if (port != null && port in 1..65535) {
                delay(250)
                when (val opened = browser.open("http://127.0.0.1:$port/")) {
                    is WardenResult.Success -> _state.update {
                        it.copy(busy = false, download = null, result = null)
                    }

                    is WardenResult.Failure -> {
                        val message = (opened.error as? WardenError.Native)?.message
                            ?: "无法启动浏览器"
                        _state.update {
                            it.copy(
                                busy = false,
                                download = null,
                                result = ModuleResult(message, false),
                            )
                        }
                    }
                }
            } else {
                applyResult(result)
            }
        }
    }

    fun cancelDownload() {
        if (_state.value.download == null) return
        val job = downloadJob
        if (job == null) {
            _state.update { it.copy(busy = false, download = null) }
            return
        }
        cancelRequested = true
        repository.cancelActiveDownload()
        job.cancel()
        downloadJob = null
        _state.update { it.copy(download = null) }
    }

    fun installMarket(module: MarketModule) {
        if (_state.value.busy) return
        cancelRequested = false
        _state.update {
            it.copy(
                dialog = ModuleDialog.NONE,
                selectedInstalled = null,
                selectedMarket = null,
                busy = true,
                download = DownloadProgress(
                    title = module.displayName,
                    progress = 0f,
                    bytesRead = 0L,
                    totalBytes = 0L,
                ),
            )
        }
        downloadJob = viewModelScope.launch {
            var file: File? = null
            try {
                file = repository.download(module) { read, total ->
                    if (cancelRequested) return@download
                    _state.update { current ->
                        current.copy(
                            download = DownloadProgress(
                                title = module.displayName,
                                progress = if (total > 0) {
                                    (read.toFloat() / total).coerceIn(0f, 1f)
                                } else {
                                    null
                                },
                                bytesRead = read,
                                totalBytes = total,
                            ),
                        )
                    }
                }
                // 下载完成后隐藏取消按钮，进入安装阶段。
                _state.update { it.copy(download = null) }
                applyResult(modules.install(file.absolutePath, devRunOnce = false))
            } catch (cancel: CancellationException) {
                return@launch
            } catch (throwable: Throwable) {
                if (cancelRequested) return@launch
                _state.update {
                    it.copy(
                        busy = false,
                        download = null,
                        result = ModuleResult(
                            message = "下载失败：${throwable.message ?: "未知错误"}",
                            success = false,
                        ),
                    )
                }
            } finally {
                file?.let(repository::delete)
                downloadJob = null
                cancelRequested = false
                _state.update { it.copy(busy = false, download = null) }
            }
            _state.update {
                if (it.result?.success == true) it.copy(tab = ModuleTab.INSTALLED) else it
            }
            refreshInstalled()
        }
    }

    fun updateInstalled(module: InstalledModuleUi) {
        module.update?.let(::requestInstallMarket)
    }

    fun installLocal(uri: Uri) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            var file: File? = null
            try {
                file = repository.copyToCache(uri)
                applyResult(modules.install(file.absolutePath, devRunOnce = false))
            } catch (cancel: CancellationException) {
                return@launch
            } catch (throwable: Throwable) {
                _state.update {
                    it.copy(
                        busy = false,
                        result = ModuleResult(
                            message = "读取文件失败：${throwable.message ?: "未知错误"}",
                            success = false,
                        ),
                    )
                }
            } finally {
                file?.let(repository::delete)
            }
            _state.update {
                if (it.result?.success == true) it.copy(tab = ModuleTab.INSTALLED) else it
            }
            refreshInstalled()
        }
    }

    fun dismissResult() = _state.update { it.copy(result = null) }

    private fun applyResult(result: WardenResult<CommandReport>) {
        val outcome = when (result) {
            is WardenResult.Success -> ModuleResult(
                message = result.value.message,
                success = result.value.succeeded,
            )

            is WardenResult.Failure -> ModuleResult(
                message = result.error.friendly(),
                success = false,
            )
        }
        _state.update { it.copy(busy = false, download = null, result = outcome) }
    }

    private fun findUpdate(descriptor: ModuleDescriptor, market: List<MarketModule>): MarketModule? =
        market.firstOrNull { it.id == descriptor.id && it.version != descriptor.version }

    private fun filterInstalled(state: ModuleUiState): List<InstalledModuleUi> {
        val query = state.installedQuery.trim()
        if (query.isEmpty()) return state.installed
        return state.installed.filter { item ->
            val d = item.descriptor
            d.name.contains(query, true) ||
                d.id.contains(query, true) ||
                d.author.contains(query, true) ||
                d.description.contains(query, true) ||
                d.version.contains(query, true)
        }
    }

    private fun filterMarket(state: ModuleUiState): List<MarketModule> {
        val query = state.marketQuery.trim()
        if (query.isEmpty()) return state.market
        return state.market.filter { item ->
            item.displayName.contains(query, true) ||
                item.englishName.contains(query, true) ||
                item.description.contains(query, true) ||
                item.id.contains(query, true) ||
                item.author.contains(query, true) ||
                item.version.contains(query, true)
        }
    }
}

private val WEBUI_PORT_REGEX = Regex("""port\s*[:：]\s*(\d+)""")

private fun WardenError.friendly(): String = when (this) {
    WardenError.MissingKey -> "缺少密钥，请先在首页设置密钥"
    is WardenError.Native -> "native 调用失败：$message"
    is WardenError.Parse -> "返回数据无法解析：$message"
}
