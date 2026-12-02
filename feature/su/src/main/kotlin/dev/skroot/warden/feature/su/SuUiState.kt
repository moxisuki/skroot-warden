package dev.skroot.warden.feature.su

import androidx.compose.ui.graphics.ImageBitmap

/** 已授权条目；图标与名称由 PackageManager 补全，未安装的应用退回包名。 */
data class AuthorizedApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
)

/** 应用选择器条目。isSystem 与上游一致，用 ApplicationInfo.FLAG_SYSTEM 判定。 */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val isSystem: Boolean,
)

enum class SuDialog {
    NONE,
    PICKER,
    DETAIL,
    CONFIRM_CLEAR,
}

data class SuResult(
    val message: String,
    val success: Boolean,
)

data class SuUiState(
    val entries: List<AuthorizedApp> = emptyList(),
    val filteredEntries: List<AuthorizedApp> = emptyList(),
    val entryQuery: String = "",
    val loading: Boolean = false,
    val busy: Boolean = false,
    val listError: String? = null,
    val dialog: SuDialog = SuDialog.NONE,
    val removeTarget: AuthorizedApp? = null,
    val pickerLoading: Boolean = false,
    val pickerApps: List<InstalledApp> = emptyList(),
    val filteredApps: List<InstalledApp> = emptyList(),
    val pickerQuery: String = "",
    val showSystemApps: Boolean = false,
    val showThirdPartyApps: Boolean = true,
    val result: SuResult? = null,
)
