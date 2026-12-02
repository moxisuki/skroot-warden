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
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 首页状态机（MVI-lite）：事件进，状态出。
 *
 * 与官方一致的核心规则：
 * - 启动时只读取状态，绝不自动安装；安装是显式动作。
 * - 首次启动没有 key 时自动弹「Root 密钥配置」；已有 key 则直接进入状态读取。
 * - Running 且核心版本落后于 SDK 时提示升级；其他非 Running 状态分别给
 *   设置密钥 / 重试 / 重装，避免把「安装环境」当成万能按钮。
 * - 安装回执原样展示；热加载的成功安装才提供软重启。
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val env: EnvPort,
    private val diagnostics: DiagnosticsPort,
    private val keyStore: RootKeyStore,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState(maskedKey = maskKey(keyStore.currentKey())))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var refreshJob: Job? = null
    private var refreshGeneration = 0

    init {
        if (keyStore.currentKey().isNullOrEmpty()) {
            _state.update { it.copy(phase = HomePhase.KEY_MISSING, dialog = HomeDialog.Key) }
        }
        refresh()
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.Refresh -> refresh()
            HomeEvent.RequestKeyDialog -> _state.update {
                it.copy(dialog = HomeDialog.Key, keyInput = keyStore.currentKey().orEmpty())
            }

            HomeEvent.RequestInstallDialog -> {
                if (keyStore.currentKey().isNullOrEmpty()) {
                    _state.update { it.copy(dialog = HomeDialog.Key, keyInput = "") }
                } else {
                    _state.update { it.copy(dialog = HomeDialog.Install) }
                }
            }

            HomeEvent.DismissDialog -> _state.update {
                it.copy(dialog = HomeDialog.None, keyInput = "", outcome = null)
            }

            HomeEvent.SoftReboot -> softReboot()
            is HomeEvent.SubmitKey -> submitKey(event.key)
            is HomeEvent.ConfirmInstall -> install(event.mode, event.method)
        }
    }

    private fun submitKey(raw: String) {
        val key = raw.trim()
        if (key.isEmpty()) return
        keyStore.setKey(key)
        _state.update {
            it.copy(dialog = HomeDialog.None, keyInput = "", maskedKey = maskKey(key))
        }
        refresh()
    }

    private fun refresh() {
        val generation = ++refreshGeneration
        refreshJob?.cancel()
        val key = keyStore.currentKey()
        _state.update { it.copy(maskedKey = maskKey(key), error = null) }

        if (key.isNullOrEmpty()) {
            _state.update {
                it.copy(
                    phase = HomePhase.KEY_MISSING,
                    coreVersion = null,
                    sdkVersion = null,
                    outdated = false,
                    busy = false,
                )
            }
            refreshJob = viewModelScope.launch {
                val system = diagnostics.systemStatus().getOrNull()
                if (generation != refreshGeneration) return@launch
                _state.update { it.copy(systemStatus = system) }
            }
            return
        }

        _state.update { it.copy(phase = HomePhase.LOADING, busy = true) }
        refreshJob = viewModelScope.launch {
            val systemDeferred = async { diagnostics.systemStatus().getOrNull() }
            val envDeferred = async { env.state() }
            val coreDeferred = async { env.installedVersion().getOrNull() }
            val sdkDeferred = async { diagnostics.sdkVersion().getOrNull() }

            val system = systemDeferred.await()
            val envResult = envDeferred.await()
            val core = coreDeferred.await()
            val sdk = sdkDeferred.await()
            if (generation != refreshGeneration) return@launch

            val failure = envResult as? WardenResult.Failure
            val phase = when (envResult) {
                is WardenResult.Failure -> if (envResult.error == WardenError.MissingKey) {
                    HomePhase.KEY_MISSING
                } else {
                    HomePhase.UNKNOWN
                }

                is WardenResult.Success -> when (envResult.value) {
                    EnvState.NOT_INSTALLED -> HomePhase.NOT_INSTALLED
                    EnvState.FAULT -> HomePhase.FAULT
                    EnvState.RUNNING -> HomePhase.RUNNING
                    EnvState.UNKNOWN -> HomePhase.UNKNOWN
                }
            }
            val outdated = phase == HomePhase.RUNNING &&
                core != null && sdk != null &&
                !core.startsWith("ERR_") && core != sdk

            _state.update {
                it.copy(
                    phase = phase,
                    coreVersion = core,
                    sdkVersion = sdk,
                    systemStatus = system,
                    outdated = outdated,
                    error = failure?.error?.display(),
                    busy = false,
                )
            }
        }
    }

    private fun install(mode: InstallMode, method: HotloadMethod) {
        _state.update { it.copy(dialog = HomeDialog.None, busy = true) }
        viewModelScope.launch {
            val result = env.install(mode, method)
            val outcome = when (result) {
                is WardenResult.Success -> InstallOutcome(
                    succeeded = result.value.succeeded,
                    message = result.value.message,
                    offerSoftReboot = result.value.succeeded &&
                        mode == InstallMode.HOTLOAD &&
                        method in SOFT_REBOOT_METHODS,
                )

                is WardenResult.Failure -> InstallOutcome(
                    succeeded = false,
                    message = result.error.display(),
                )
            }
            _state.update {
                it.copy(busy = false, outcome = outcome, dialog = HomeDialog.Outcome)
            }
            refresh()
        }
    }

    private fun softReboot() {
        _state.update { it.copy(dialog = HomeDialog.None, outcome = null, busy = true) }
        viewModelScope.launch {
            when (val result = env.restartZygote()) {
                is WardenResult.Failure -> _state.update {
                    it.copy(
                        busy = false,
                        outcome = InstallOutcome(
                            succeeded = false,
                            message = "软重启失败：${result.error.display()}",
                        ),
                        dialog = HomeDialog.Outcome,
                    )
                }

                is WardenResult.Success -> {
                    _state.update { it.copy(busy = false) }
                    refresh()
                }
            }
        }
    }

    private fun WardenError.display(): String = when (this) {
        WardenError.MissingKey -> "未设置 Root 密钥"
        is WardenError.Native -> message
        is WardenError.Parse -> message
    }

    private companion object {
        /** 官方只在热加载 CVE 安装成功后提示软重启；MAGICA 不在其中。 */
        val SOFT_REBOOT_METHODS = setOf(
            HotloadMethod.CVE_2026_43499,
            HotloadMethod.CVE_2026_43284,
            HotloadMethod.CVE_2026_98260,
        )
    }
}
