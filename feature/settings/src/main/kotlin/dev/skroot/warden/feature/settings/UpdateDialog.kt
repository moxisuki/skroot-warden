package dev.skroot.warden.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val percent = if (state.total > 0L) {
        (state.downloaded * 100L / state.total).toInt().coerceIn(0, 100)
    } else {
        0
    }
    WindowDialog(
        show = true,
        title = "检查更新",
        summary = "当前版本 v${state.currentVersion}",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            when {
                state.checking -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }

                state.info != null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = "新版本 v${state.info.versionName}",
                        style = MiuixTheme.textStyles.body1,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            if (state.info.apkSize > 0) {
                                append(formatBytes(state.info.apkSize))
                            }
                            if (state.info.publishedAt.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append(state.info.publishedAt.take(10))
                            }
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                    )
                    if (state.info.notes.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = state.info.notes,
                            style = MiuixTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                }

                else -> Text(
                    text = state.message ?: "当前没有可用更新",
                    style = MiuixTheme.textStyles.body2,
                    color = scheme.onSurface,
                )
            }

            if (state.downloading) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = if (state.total > 0L) {
                        (state.downloaded.toFloat() / state.total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                    modifier = Modifier.fillMaxWidth(),
                    height = 4.dp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (state.total > 0L) {
                        "下载中 $percent% · ${formatBytes(state.downloaded)} / ${formatBytes(state.total)}"
                    } else {
                        "下载中 ${formatBytes(state.downloaded)}"
                    },
                    style = MiuixTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }

            state.message?.takeIf { state.info != null && state.apkPath != null }?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    style = MiuixTheme.textStyles.footnote1,
                    color = scheme.primary,
                )
            }
            state.error?.let { error ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error,
                    style = MiuixTheme.textStyles.footnote1,
                    color = scheme.error,
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = "关闭",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                when {
                    state.checking -> Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("检查中…")
                    }

                    state.info == null -> Button(
                        onClick = onCheck,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("重新检查")
                    }

                    state.apkPath == null -> Button(
                        onClick = onDownload,
                        enabled = !state.downloading,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(if (state.downloading) "下载中…" else "下载更新")
                    }

                    else -> Button(
                        onClick = onInstall,
                        enabled = !state.installing,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(if (state.installing) "安装中…" else "安装更新")
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return if (index == 0) {
        "${bytes} ${units[index]}"
    } else {
        String.format("%.1f %s", value, units[index])
    }
}
