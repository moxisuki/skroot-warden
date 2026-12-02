package dev.skroot.warden.feature.home

import dev.skroot.warden.contract.model.HotloadMethod
import dev.skroot.warden.contract.model.InstallMode
import dev.skroot.warden.contract.model.SystemStatus

/** 首页状态机的稳定状态；所有 UI 分支都由它派生。 */
enum class HomePhase {
    /** 没有 root key，未向内核发起任何调用。 */
    KEY_MISSING,
    /** 已发起读取。 */
    LOADING,
    /** 环境未安装。 */
    NOT_INSTALLED,
    /** 环境存在但故障。 */
    FAULT,
    /** 环境运行中。 */
    RUNNING,
    /** 读取失败或状态无法识别。 */
    UNKNOWN,
}

sealed interface HomeDialog {
    data object None : HomeDialog
    data object Key : HomeDialog
    data object Install : HomeDialog
    data object Outcome : HomeDialog
}

/** 安装/软重启等原生命令的最终回执，直接展示，不做二次解释。 */
data class InstallOutcome(
    val succeeded: Boolean,
    val message: String,
    val offerSoftReboot: Boolean = false,
)

data class HomeUiState(
    val phase: HomePhase = HomePhase.KEY_MISSING,
    val coreVersion: String? = null,
    val sdkVersion: String? = null,
    val systemStatus: SystemStatus? = null,
    val maskedKey: String = "未设置",
    /** 密钥弹窗的输入初值；只在弹窗打开时保存。 */
    val keyInput: String = "",
    val busy: Boolean = false,
    /** 运行中但核心版本与 SDK 不一致，需要重新安装。 */
    val outdated: Boolean = false,
    /** 读取环境失败时的原始错误，仅在未知态展示。 */
    val error: String? = null,
    val outcome: InstallOutcome? = null,
    val dialog: HomeDialog = HomeDialog.None,
)

sealed interface HomeEvent {
    data object Refresh : HomeEvent
    data object RequestKeyDialog : HomeEvent
    data object RequestInstallDialog : HomeEvent
    data object DismissDialog : HomeEvent
    data object SoftReboot : HomeEvent
    data class SubmitKey(val key: String) : HomeEvent
    data class ConfirmInstall(
        val mode: InstallMode,
        val method: HotloadMethod = HotloadMethod.NONE,
    ) : HomeEvent
}

internal fun maskKey(key: String?): String = when {
    key.isNullOrEmpty() -> "未设置"
    key.length <= 8 -> key.take(2) + "······" + key.takeLast(2)
    else -> key.take(4) + "······" + key.takeLast(4)
}
