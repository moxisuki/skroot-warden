package dev.skroot.warden.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.getOrNull
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.port.EnvPort
import dev.skroot.warden.contract.port.GuardPort
import dev.skroot.warden.contract.port.LogPort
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
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val env: EnvPort,
    private val guard: GuardPort,
    private val logs: LogPort,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun setBootFailProtect(enabled: Boolean) = mutate { guard.setBootFailProtect(enabled) }

    fun setAdbForcedDisabled(enabled: Boolean) = mutate { guard.setAdbForcedDisabled(enabled) }

    fun setLogEnabled(enabled: Boolean) = mutate { logs.setEnabled(enabled) }

    fun requestUninstall() = _state.update { it.copy(showUninstallConfirm = true) }

    fun dismissUninstall() = _state.update { it.copy(showUninstallConfirm = false) }

    fun confirmUninstall() {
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
        viewModelScope.launch {
            val boot = guard.bootFailProtectEnabled().getOrNull()
            val adb = guard.adbForcedDisabled().getOrNull()
            val log = logs.enabled().getOrNull()
            _state.update {
                it.copy(
                    bootFailProtect = boot ?: it.bootFailProtect,
                    adbForcedDisabled = adb ?: it.adbForcedDisabled,
                    logEnabled = log ?: it.logEnabled,
                    loaded = boot != null || adb != null || log != null,
                )
            }
        }
    }

    private fun mutate(block: suspend () -> WardenResult<CommandReport>) {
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
