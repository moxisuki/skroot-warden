package dev.skroot.warden.feature.module

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.skroot.warden.ds.SearchField
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 下划线式顶部 tab，不再使用胶囊。 */
@Composable
internal fun ModuleTabs(
    selected: ModuleTab,
    onSelect: (ModuleTab) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            ModuleTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(tab) }
                        .padding(top = 10.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = when (tab) {
                            ModuleTab.INSTALLED -> "已安装"
                            ModuleTab.MARKET -> "模块市场"
                        },
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) scheme.onSurface else scheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (isSelected) scheme.primary else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider()
    }
}

@Composable
internal fun InstalledTab(
    state: ModuleUiState,
    viewModel: ModuleViewModel,
    onPickFile: () -> Unit,
    showFab: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SearchField(
                value = state.installedQuery,
                onValueChange = viewModel::onInstalledQueryChange,
                placeholder = "搜索模块",
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    state.installedLoading -> item { LoadingState() }
                    state.installedError != null -> item {
                        ErrorState(
                            message = state.installedError.orEmpty(),
                            onRetry = viewModel::refreshInstalled,
                        )
                    }

                    state.visibleInstalled.isEmpty() -> item {
                        EmptyState(
                            icon = true,
                            title = if (state.installedQuery.isNotEmpty()) "没有匹配的模块" else "暂无模块",
                            subtitle = if (state.installedQuery.isNotEmpty()) {
                                null
                            } else {
                                "点击右下角 + 安装本地模块"
                            },
                        )
                    }

                    else -> items(
                        items = state.visibleInstalled,
                        key = { it.descriptor.id },
                    ) { module ->
                        InstalledCard(
                            module = module,
                            busy = state.busy,
                            onWebUi = { viewModel.openWebUi(module) },
                            onUpdate = { viewModel.updateInstalled(module) },
                            onUninstall = { viewModel.requestUninstall(module) },
                        )
                    }
                }
            }
        }

        if (showFab) {
            FloatingActionButton(
                onClick = { if (!state.busy) onPickFile() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 20.dp),
                containerColor = scheme.primary,
            ) {
                Icon(
                    imageVector = MiuixIcons.Add,
                    contentDescription = "安装本地模块",
                    modifier = Modifier.size(26.dp),
                    tint = scheme.onPrimary,
                )
            }
        }
    }
}

@Composable
internal fun MarketTab(
    state: ModuleUiState,
    viewModel: ModuleViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxSize()) {
        SearchField(
            value = state.marketQuery,
            onValueChange = viewModel::onMarketQueryChange,
            placeholder = "搜索模块市场",
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                state.marketLoading -> item { LoadingState() }
                state.marketError != null -> item {
                    ErrorState(message = state.marketError, onRetry = viewModel::loadMarket)
                }

                state.visibleMarket.isEmpty() -> item {
                    EmptyState(
                        icon = false,
                        title = if (state.marketQuery.isNotEmpty()) "没有匹配的模块" else "市场暂无模块",
                        subtitle = null,
                    )
                }

                else -> items(
                    items = state.visibleMarket,
                    key = { it.id },
                ) { module ->
                    MarketCard(
                        module = module,
                        installed = state.installed.firstOrNull { it.descriptor.id == module.id },
                        busy = state.busy,
                        onInstall = { viewModel.requestInstallMarket(module) },
                        onSource = { openUrl(context, module.sourceUrl) },
                    )
                }
            }
        }
    }
}
