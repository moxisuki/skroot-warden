package dev.skroot.warden.feature.home

import dev.skroot.warden.contract.model.InstallMode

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
}

data class HomeUiState(
    val phase: HomePhase = HomePhase.KEY_MISSING,
    val coreVersion: String? = null,
    val sdkVersion: String? = null,
    val maskedKey: String = "未设置",
    val busy: Boolean = false,
    val dialog: HomeDialog = HomeDialog.None,
)

sealed interface HomeEvent {
    data object Refresh : HomeEvent
    data object RequestKeyDialog : HomeEvent
    data object RequestInstallDialog : HomeEvent
    data object DismissDialog : HomeEvent
    data class SubmitKey(val key: String) : HomeEvent
    data class ConfirmInstall(val mode: InstallMode) : HomeEvent
}

internal fun maskKey(key: String?): String = when {
    key.isNullOrEmpty() -> "未设置"
    key.length <= 8 -> key
    else -> key.take(4) + "······" + key.takeLast(4)
}
