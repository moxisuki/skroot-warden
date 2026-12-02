package dev.skroot.warden.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.skroot.warden.ds.LocalWardenStatusColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun StatusCard(
    state: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val statusColors = LocalWardenStatusColors.current
    val phase = state.phase
    val outdated = state.outdated
    val running = phase == HomePhase.RUNNING && !outdated
    val fault = phase == HomePhase.NOT_INSTALLED || phase == HomePhase.FAULT

    val icon = when {
        running -> Icons.Rounded.CheckCircleOutline
        phase == HomePhase.RUNNING && outdated -> Icons.Rounded.Info
        fault -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.Info
    }
    val iconTint = when {
        running -> statusColors.success
        fault -> scheme.error
        else -> scheme.onSurfaceVariantSummary
    }
    val hint = when {
        phase == HomePhase.RUNNING && outdated -> "核心版本低于 SDK，请重新安装"
        phase == HomePhase.RUNNING -> "环境已连接"
        phase == HomePhase.KEY_MISSING -> "设置密钥后读取环境"
        phase == HomePhase.LOADING -> "正在读取内核状态"
        phase == HomePhase.NOT_INSTALLED -> "未检测到 SKRoot 环境"
        phase == HomePhase.FAULT -> "核心运行异常"
        else -> "无法读取环境状态"
    }
    val title = when {
        phase == HomePhase.RUNNING && outdated -> "需升级"
        phase == HomePhase.RUNNING -> "运行中"
        phase == HomePhase.KEY_MISSING -> "未设置密钥"
        phase == HomePhase.LOADING -> "读取中"
        phase == HomePhase.NOT_INSTALLED -> "未安装"
        phase == HomePhase.FAULT -> "环境故障"
        else -> "状态未知"
    }
    val actionLabel = when (phase) {
        HomePhase.KEY_MISSING -> "设置密钥"
        HomePhase.NOT_INSTALLED -> "安装环境"
        HomePhase.FAULT -> "重装环境"
        HomePhase.RUNNING -> if (outdated) "升级环境" else "刷新"
        HomePhase.UNKNOWN -> "重试"
        HomePhase.LOADING -> null
    }
    val action: (() -> Unit)? = when (phase) {
        HomePhase.KEY_MISSING -> {
            { onEvent(HomeEvent.RequestKeyDialog) }
        }

        HomePhase.NOT_INSTALLED, HomePhase.FAULT -> {
            { onEvent(HomeEvent.RequestInstallDialog) }
        }

        HomePhase.RUNNING -> if (outdated) {
            { onEvent(HomeEvent.RequestInstallDialog) }
        } else {
            { onEvent(HomeEvent.Refresh) }
        }

        HomePhase.UNKNOWN -> {
            { onEvent(HomeEvent.Refresh) }
        }

        HomePhase.LOADING -> null
    }
    val versionLine = when (phase) {
        HomePhase.KEY_MISSING, HomePhase.LOADING -> null
        HomePhase.NOT_INSTALLED -> "SDK ${state.sdkVersion ?: "—"}"
        else -> "核心 ${state.coreVersion ?: "—"} · SDK ${state.sdkVersion ?: "—"}"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (running) {
            CardDefaults.defaultColors(color = statusColors.successContainer)
        } else {
            CardDefaults.defaultColors()
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = iconTint,
                )
                Text(
                    text = hint,
                    fontSize = 14.sp,
                    color = when {
                        running -> statusColors.onSuccessContainer
                        fault -> scheme.error
                        else -> scheme.onSurfaceVariantSummary
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (running) statusColors.onSuccessContainer else scheme.onSurface,
                    )
                    if (versionLine != null) {
                        Text(
                            text = versionLine,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (running) {
                                statusColors.onSuccessContainer
                            } else {
                                scheme.onSurfaceVariantSummary
                            },
                        )
                    }
                    if (phase == HomePhase.UNKNOWN && !state.error.isNullOrBlank()) {
                        Text(
                            text = state.error,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = scheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (action != null && actionLabel != null) {
                    Spacer(Modifier.width(12.dp))
                    TextButton(
                        text = if (state.busy) "处理中…" else actionLabel,
                        onClick = action,
                        enabled = !state.busy,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }
}
