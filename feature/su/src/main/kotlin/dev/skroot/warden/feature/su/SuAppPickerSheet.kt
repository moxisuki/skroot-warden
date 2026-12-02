package dev.skroot.warden.feature.su

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.skroot.warden.ds.SearchField
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@Composable
internal fun AppPickerSheet(
    state: SuUiState,
    viewModel: SuViewModel,
) {
    val scheme = MiuixTheme.colorScheme
    WindowBottomSheet(
        show = true,
        title = "添加应用",
        startAction = {
            IconButton(onClick = viewModel::dismissDialog) {
                Icon(
                    imageVector = MiuixIcons.Close,
                    contentDescription = "关闭",
                    modifier = Modifier.size(20.dp),
                    tint = scheme.onSurfaceVariantSummary,
                )
            }
        },
        onDismissRequest = viewModel::dismissDialog,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SearchField(
                value = state.pickerQuery,
                onValueChange = viewModel::onPickerQueryChange,
                placeholder = "搜索应用",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    label = "系统应用",
                    checked = state.showSystemApps,
                    onCheckedChange = viewModel::setShowSystemApps,
                )
                FilterChip(
                    label = "第三方应用",
                    checked = state.showThirdPartyApps,
                    onCheckedChange = viewModel::setShowThirdPartyApps,
                )
            }

            when {
                state.pickerLoading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.pickerQuery.isEmpty()) {
                        item(key = "adb-shell") {
                            PickerCard(
                                icon = {
                                    Icon(
                                        imageVector = MiuixIcons.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        tint = scheme.onSurfaceVariantSummary,
                                    )
                                },
                                title = "添加 ADB Shell",
                                summary = "com.android.shell",
                                enabled = !state.busy,
                                onClick = viewModel::grantAdbShell,
                            )
                        }
                    }

                    items(
                        items = state.filteredApps,
                        key = { it.packageName },
                    ) { app ->
                        PickerCard(
                            icon = { AppIcon(icon = app.icon, label = app.label, size = 38.dp) },
                            title = app.label,
                            summary = app.packageName,
                            enabled = !state.busy,
                            onClick = { viewModel.grant(app.packageName) },
                        )
                    }

                    if (state.filteredApps.isEmpty() && !state.pickerLoading) {
                        item(key = "picker-empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when {
                                        state.pickerQuery.isNotEmpty() -> "没有匹配的应用"
                                        !state.showSystemApps && !state.showThirdPartyApps -> "请选择应用类型"
                                        else -> "没有可授权的应用"
                                    },
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PickerCard(
    icon: @Composable () -> Unit,
    title: String,
    summary: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (enabled) onClick else null,
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = summary,
                    fontSize = 12.sp,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(8.dp))
            Icon(
                imageVector = MiuixIcons.Add,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = scheme.primary,
            )
        }
    }
}

@Composable
internal fun FilterChip(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (checked) {
                    scheme.primary.copy(alpha = 0.10f)
                } else {
                    scheme.surfaceContainerHighest
                },
            )
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (checked) {
            Icon(
                imageVector = MiuixIcons.Ok,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = scheme.primary,
            )
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
            color = if (checked) scheme.primary else scheme.onSurfaceVariantSummary,
        )
    }
}
