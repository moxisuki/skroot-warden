package dev.skroot.warden.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.getOrNull
import dev.skroot.warden.contract.model.EnvState
import dev.skroot.warden.contract.model.HotloadMethod
import dev.skroot.warden.contract.model.InstallMode
import dev.skroot.warden.contract.port.DiagnosticsPort
import dev.skroot.warden.contract.port.EnvPort
import dev.skroot.warden.contract.port.RootKeyStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 首页状态机（MVI-lite）：事件进，状态出。
 * 无密钥时不做任何 native 调用；有密钥才读取环境并映射为稳定状态。
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val env: EnvPort,
    private val diagnostics: DiagnosticsPort,
    private val keyStore: RootKeyStore,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState(maskedKey = maskKey(keyStore.currentKey())))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.Refresh -> refresh()
            HomeEvent.RequestKeyDialog -> _state.update { it.copy(dialog = HomeDialog.Key) }
            HomeEvent.RequestInstallDialog -> _state.update { it.copy(dialog = HomeDialog.Install) }
            HomeEvent.DismissDialog -> _state.update { it.copy(dialog = HomeDialog.None) }
            is HomeEvent.SubmitKey -> submitKey(event.key)
            is HomeEvent.ConfirmInstall -> install(event.mode)
        }
    }

    private fun submitKey(raw: String) {
        keyStore.setKey(raw)
        _state.update { it.copy(dialog = HomeDialog.None, maskedKey = maskKey(raw)) }
        refresh()
    }

    private fun refresh() {
        val key = keyStore.currentKey()
        if (key.isNullOrEmpty()) {
            _state.update {
                it.copy(
                    phase = HomePhase.KEY_MISSING,
                    maskedKey = "未设置",
                    coreVersion = null,
                    sdkVersion = null,
                    busy = false,
                )
            }
            return
        }

        _state.update {
            it.copy(phase = HomePhase.LOADING, maskedKey = maskKey(key), busy = true)
        }
        viewModelScope.launch {
            val envResult = env.state()
            val core = env.installedVersion().getOrNull()
            val sdk = diagnostics.sdkVersion().getOrNull()
            _state.update { current ->
                when (envResult) {
                    is WardenResult.Failure -> current.copy(
                        phase = when (envResult.error) {
                            WardenError.MissingKey -> HomePhase.KEY_MISSING
                            else -> HomePhase.UNKNOWN
                        },
                        coreVersion = core,
                        sdkVersion = sdk,
                        busy = false,
                    )

                    is WardenResult.Success -> current.copy(
                        phase = when (envResult.value) {
                            EnvState.NOT_INSTALLED -> HomePhase.NOT_INSTALLED
                            EnvState.FAULT -> HomePhase.FAULT
                            EnvState.RUNNING -> HomePhase.RUNNING
                            EnvState.UNKNOWN -> HomePhase.UNKNOWN
                        },
                        coreVersion = core,
                        sdkVersion = sdk,
                        busy = false,
                    )
                }
            }
        }
    }

    private fun install(mode: InstallMode) {
        _state.update { it.copy(dialog = HomeDialog.None, busy = true) }
        viewModelScope.launch {
            env.install(mode, HotloadMethod.NONE)
            refresh()
        }
    }
}
