package dev.skroot.warden.feature.module

import dev.skroot.warden.contract.model.ModuleDescriptor
import dev.skroot.warden.contract.model.ModuleState

enum class ModuleTab {
    INSTALLED,
    MARKET,
}

enum class ModuleDialog {
    NONE,
    CONFIRM_UNINSTALL,
    CONFIRM_INSTALL,
}

/** 市场条目，字段对应 module_market.json；id 为 SKRoot 的 id32。 */
data class MarketModule(
    val displayName: String,
    val englishName: String,
    val description: String,
    val version: String,
    val id: String,
    val author: String,
    val updateDate: String,
    val sourceUrl: String,
    val downloadUrl: String,
    val changelogUrl: String,
    val installAlert: String,
)

data class InstalledModuleUi(
    val descriptor: ModuleDescriptor,
    val state: ModuleState,
    val update: MarketModule? = null,
)

data class ModuleResult(
    val message: String,
    val success: Boolean,
)

/** 模块下载进度；totalBytes <= 0 时以不确定进度显示。 */
data class DownloadProgress(
    val title: String,
    val progress: Float?,
    val bytesRead: Long,
    val totalBytes: Long,
)

data class ModuleUiState(
    val tab: ModuleTab = ModuleTab.INSTALLED,
    val installed: List<InstalledModuleUi> = emptyList(),
    val visibleInstalled: List<InstalledModuleUi> = emptyList(),
    val installedQuery: String = "",
    val installedLoading: Boolean = false,
    val installedError: String? = null,
    val market: List<MarketModule> = emptyList(),
    val visibleMarket: List<MarketModule> = emptyList(),
    val marketQuery: String = "",
    val marketLoading: Boolean = false,
    val marketError: String? = null,
    val marketLoaded: Boolean = false,
    val busy: Boolean = false,
    val download: DownloadProgress? = null,
    val dialog: ModuleDialog = ModuleDialog.NONE,
    val selectedInstalled: InstalledModuleUi? = null,
    val selectedMarket: MarketModule? = null,
    val result: ModuleResult? = null,
)
