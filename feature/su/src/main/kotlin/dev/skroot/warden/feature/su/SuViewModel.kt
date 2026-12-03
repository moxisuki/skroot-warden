package dev.skroot.warden.feature.su

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.port.RootKeyStore
import dev.skroot.warden.contract.port.SuPort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 授权页状态：授权列表、应用搜索、应用选择与移除。
 * 列表只存包名，名称与图标由 [AppCatalog] 从 PackageManager 补全。
 */
@HiltViewModel
class SuViewModel @Inject constructor(
    private val su: SuPort,
    private val catalog: AppCatalog,
    keyStore: RootKeyStore,
) : ViewModel() {

    private var keyRefreshPending = false

    private val keyObserver = keyStore.observe { key ->
        if (!key.isNullOrEmpty()) {
            if (_state.value.loading) keyRefreshPending = true else refresh()
        }
    }

    private val _state = MutableStateFlow(SuUiState())
    val state: StateFlow<SuUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.loading) {
            keyRefreshPending = true
            return
        }
        _state.update { it.copy(loading = true, listError = null) }
        viewModelScope.launch {
            when (val result = su.list()) {
                is WardenResult.Success -> {
                    val entries = catalog.resolve(result.value.map { it.packageName })
                    _state.update { current ->
                        val next = current.copy(entries = entries, loading = false, listError = null)
                        next.copy(filteredEntries = filterEntries(next.entries, next.entryQuery))
                    }
                }

                is WardenResult.Failure -> _state.update {
                    it.copy(
                        entries = emptyList(),
                        filteredEntries = emptyList(),
                        loading = false,
                        listError = result.error.friendly(),
                    )
                }
            }
            if (keyRefreshPending) {
                keyRefreshPending = false
                refresh()
            }
        }
    }

    fun onEntryQueryChange(query: String) {
        _state.update { current ->
            val next = current.copy(entryQuery = query)
            next.copy(filteredEntries = filterEntries(next.entries, query))
        }
    }

    fun openPicker() {
        _state.update { current ->
            val next = current.copy(dialog = SuDialog.PICKER, pickerQuery = "")
            next.copy(filteredApps = filterApps(next))
        }
        if (_state.value.pickerApps.isEmpty() && !_state.value.pickerLoading) {
            loadInstalledApps()
        }
    }

    fun showDetail(app: AuthorizedApp) {
        _state.update { it.copy(dialog = SuDialog.DETAIL, removeTarget = app) }
    }

    fun dismissDialog() {
        _state.update { it.copy(dialog = SuDialog.NONE, removeTarget = null) }
    }

    fun onPickerQueryChange(query: String) {
        _state.update { current ->
            val next = current.copy(pickerQuery = query)
            next.copy(filteredApps = filterApps(next))
        }
    }

    fun setShowSystemApps(show: Boolean) {
        _state.update { current ->
            val next = current.copy(showSystemApps = show)
            next.copy(filteredApps = filterApps(next))
        }
    }

    fun setShowThirdPartyApps(show: Boolean) {
        _state.update { current ->
            val next = current.copy(showThirdPartyApps = show)
            next.copy(filteredApps = filterApps(next))
        }
    }

    fun grant(packageName: String) {
        if (_state.value.busy) return
        _state.update { current ->
            val next = current.copy(
                dialog = SuDialog.NONE,
                removeTarget = null,
                busy = true,
                pickerQuery = "",
            )
            next.copy(filteredApps = filterApps(next))
        }
        launchCommand { su.grant(packageName) }
    }

    /** 上游的「添加 ADB 授权」固定为 com.android.shell。 */
    fun grantAdbShell() = grant(ADB_SHELL_PACKAGE)

    fun confirmRemove() {
        val target = _state.value.removeTarget ?: return
        if (_state.value.busy) return
        _state.update { it.copy(dialog = SuDialog.NONE, removeTarget = null, busy = true) }
        launchCommand { su.revoke(target.packageName) }
    }

    fun requestClear() {
        _state.update { it.copy(dialog = SuDialog.CONFIRM_CLEAR) }
    }

    fun confirmClear() {
        if (_state.value.busy) return
        _state.update { it.copy(dialog = SuDialog.NONE, busy = true) }
        launchCommand { su.clear() }
    }

    fun dismissResult() = _state.update { it.copy(result = null) }

    private fun launchCommand(command: suspend () -> WardenResult<CommandReport>) {
        viewModelScope.launch {
            val result = command()
            val outcome = when (result) {
                is WardenResult.Success -> SuResult(
                    message = result.value.message,
                    success = result.value.succeeded,
                )

                is WardenResult.Failure -> SuResult(
                    message = result.error.friendly(),
                    success = false,
                )
            }
            _state.update { it.copy(busy = false, result = outcome) }
            refresh()
        }
    }

    override fun onCleared() {
        keyObserver.close()
        super.onCleared()
    }

    private fun loadInstalledApps() {
        _state.update { it.copy(pickerLoading = true) }
        viewModelScope.launch {
            val apps = catalog.installedApps()
            _state.update { current ->
                val next = current.copy(pickerApps = apps, pickerLoading = false)
                next.copy(filteredApps = filterApps(next))
            }
        }
    }

    private fun filterEntries(entries: List<AuthorizedApp>, query: String): List<AuthorizedApp> {
        val text = query.trim()
        if (text.isEmpty()) return entries
        return entries.filter {
            it.label.contains(text, ignoreCase = true) ||
                it.packageName.contains(text, ignoreCase = true)
        }
    }

    private fun filterApps(state: SuUiState): List<InstalledApp> {
        val text = state.pickerQuery.trim()
        return state.pickerApps.filter { app ->
            val typeOk = (if (state.showSystemApps) true else !app.isSystem) &&
                (if (state.showThirdPartyApps) true else app.isSystem)
            typeOk && (
                text.isEmpty() ||
                    app.label.contains(text, ignoreCase = true) ||
                    app.packageName.contains(text, ignoreCase = true)
                )
        }
    }

    private companion object {
        const val ADB_SHELL_PACKAGE = "com.android.shell"
    }
}

private fun WardenError.friendly(): String = when (this) {
    WardenError.MissingKey -> "缺少密钥，请先在首页设置密钥"
    is WardenError.Native -> "native 调用失败：$message"
    is WardenError.Parse -> "返回数据无法解析：$message"
}
