package dev.skroot.warden.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.skroot.warden.contract.model.HotloadMethod
import dev.skroot.warden.contract.model.InstallMode
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
internal fun InstallDialog(
    hasKey: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (InstallMode, HotloadMethod) -> Unit,
) {
    var mode by remember { mutableStateOf(InstallMode.BOOT) }
    var method by remember { mutableStateOf<HotloadMethod?>(null) }
    val scheme = MiuixTheme.colorScheme
    val isHotload = mode == InstallMode.HOTLOAD
    val canConfirm = hasKey && (!isHotload || method != null)

    WindowDialog(
        show = true,
        title = "安装环境",
        summary = "选择启动方式",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeButton(
                    label = "刷 Boot",
                    selected = mode == InstallMode.BOOT,
                    onClick = { mode = InstallMode.BOOT },
                    modifier = Modifier.weight(1f),
                )
                ModeButton(
                    label = "热加载",
                    selected = isHotload,
                    onClick = { mode = InstallMode.HOTLOAD },
                    modifier = Modifier.weight(1f),
                )
            }
            if (isHotload) {
                Text(
                    text = "选择内核漏洞",
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    style = MiuixTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
                HotloadMethodOption(
                    label = "MAGICA（CVE-2026-24088）",
                    selected = method == HotloadMethod.MAGICA,
                    onClick = { method = HotloadMethod.MAGICA },
                )
                HotloadMethodOption(
                    label = "CVE-2026-43499",
                    selected = method == HotloadMethod.CVE_2026_43499,
                    onClick = { method = HotloadMethod.CVE_2026_43499 },
                )
                HotloadMethodOption(
                    label = "CVE-2026-43284",
                    selected = method == HotloadMethod.CVE_2026_43284,
                    onClick = { method = HotloadMethod.CVE_2026_43284 },
                )
                HotloadMethodOption(
                    label = "CVE-2026-98260",
                    selected = method == HotloadMethod.CVE_2026_98260,
                    onClick = { method = HotloadMethod.CVE_2026_98260 },
                )
            } else {
                Text(
                    text = "写入 boot 分区，重启后自动加载。",
                    modifier = Modifier.padding(top = 10.dp),
                    style = MiuixTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            if (!hasKey) {
                Text(
                    text = "请先设置密钥",
                    modifier = Modifier.padding(top = 10.dp),
                    style = MiuixTheme.textStyles.footnote2,
                    color = scheme.error,
                )
            }
            Spacer(Modifier.height(20.dp))
            DialogActions(
                cancelText = "取消",
                confirmText = "开始安装",
                confirmEnabled = canConfirm,
                destructive = false,
                onCancel = onDismiss,
                onConfirm = { onConfirm(mode, method ?: HotloadMethod.NONE) },
            )
        }
    }
}

@Composable
internal fun HotloadMethodOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .border(
                    width = 1.5.dp,
                    color = if (selected) scheme.primary else scheme.onSurfaceVariantSummary,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(color = scheme.primary, shape = CircleShape),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            color = if (selected) scheme.primary else scheme.onSurface,
        )
    }
}

@Composable
internal fun DialogActions(
    cancelText: String,
    confirmText: String,
    confirmEnabled: Boolean,
    destructive: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(
            text = cancelText,
            onClick = onCancel,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onConfirm,
            modifier = Modifier.weight(1f),
            enabled = confirmEnabled,
            colors = if (destructive) {
                ButtonDefaults.buttonColors(
                    color = scheme.error,
                    contentColor = scheme.onError,
                )
            } else {
                ButtonDefaults.buttonColors(
                    color = scheme.primary,
                    contentColor = scheme.onPrimary,
                )
            },
        ) {
            Text(confirmText)
        }
    }
}

@Composable
internal fun ModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = if (selected) {
            ButtonDefaults.buttonColors(
                color = scheme.primary,
                contentColor = scheme.onPrimary,
            )
        } else {
            ButtonDefaults.buttonColors()
        },
    ) {
        Text(label)
    }
}
