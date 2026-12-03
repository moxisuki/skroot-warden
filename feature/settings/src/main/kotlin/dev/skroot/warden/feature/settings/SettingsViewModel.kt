package dev.skroot.warden.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.getOrNull
import dev.skroot.warden.contract.model.BrowserApp
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.port.BrowserPort
import dev.skroot.warden.contract.port.EnvPort
import dev.skroot.warden.contract.port.GuardPort
import dev.skroot.warden.contract.port.LogPort
import dev.skroot.warden.contract.port.RootKeyStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private fun WardenError.friendly(): String = when (this) {
    WardenError.MissingKey -> "缺少密钥"
    is WardenError.Native -> "操作失败"
    is WardenError.Parse -> "返回数据无法解析"
}

data class SettingsUiState(
    val bootFailProtect: Boolean? = null,
    val adbForcedDisabled: Boolean? = null,
    val logEnabled: Boolean? = null,
    val loaded: Boolean = false,
    val busy: Boolean = false,
    val showUninstallConfirm: Boolean = false,
    val message: String? = null,
    val webUiBrowsers: List<BrowserApp> = emptyList(),
    val webUiBrowser: String? = null,
    val showWebUiBrowserPicker: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val env: EnvPort,
    private val guard: GuardPort,
    private val logs: LogPort,
    private val browser: BrowserPort,
    keyStore: RootKeyStore,
) : ViewModel() {

    private val keyObserver = keyStore.observe { key ->
        if (!key.isNullOrEmpty()) load()
    }

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0

    init {
        load()
    }

    fun setBootFailProtect(enabled: Boolean) = mutate { guard.setBootFailProtect(enabled) }

    fun setAdbForcedDisabled(enabled: Boolean) = mutate { guard.setAdbForcedDisabled(enabled) }

    fun setLogEnabled(enabled: Boolean) = mutate { logs.setEnabled(enabled) }

    fun requestWebUiBrowser() = _state.update { it.copy(showWebUiBrowserPicker = true) }

    fun dismissWebUiBrowser() = _state.update { it.copy(showWebUiBrowserPicker = false) }

    fun setWebUiBrowser(packageName: String?) {
        browser.setPreferredBrowser(packageName)
        _state.update {
            it.copy(webUiBrowser = packageName, showWebUiBrowserPicker = false)
        }
    }

    fun requestUninstall() = _state.update { it.copy(showUninstallConfirm = true) }

    fun dismissUninstall() = _state.update { it.copy(showUninstallConfirm = false) }

    fun confirmUninstall() {
        if (_state.value.busy) return
        _state.update { it.copy(showUninstallConfirm = false, busy = true, message = null) }
        viewModelScope.launch {
            val result = env.uninstall()
            _state.update {
                it.copy(
                    busy = false,
                    message = when (result) {
                        is WardenResult.Success -> result.value.message
                        is WardenResult.Failure -> result.error.friendly()
                    },
                )
            }
        }
    }

    private fun load() {
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val bootDeferred = async { guard.bootFailProtectEnabled().getOrNull() }
            val adbDeferred = async { guard.adbForcedDisabled().getOrNull() }
            val logDeferred = async { logs.enabled().getOrNull() }
            val browserDeferred = async { browser.browsers().getOrNull().orEmpty() }
            val preferredBrowser = browser.preferredBrowser()

            val boot = bootDeferred.await()
            val adb = adbDeferred.await()
            val log = logDeferred.await()
            val browserList = browserDeferred.await()
            if (generation != loadGeneration) return@launch

            _state.update {
                it.copy(
                    bootFailProtect = boot ?: it.bootFailProtect,
                    adbForcedDisabled = adb ?: it.adbForcedDisabled,
                    logEnabled = log ?: it.logEnabled,
                    loaded = boot != null || adb != null || log != null,
                    webUiBrowsers = browserList,
                    webUiBrowser = preferredBrowser,
                )
            }
        }
    }

    override fun onCleared() {
        keyObserver.close()
        super.onCleared()
    }

    private fun mutate(block: suspend () -> WardenResult<CommandReport>) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            val result = block()
            _state.update {
                it.copy(
                    busy = false,
                    message = (result as? WardenResult.Failure)?.error?.friendly(),
                )
            }
            load()
        }
    }
}
