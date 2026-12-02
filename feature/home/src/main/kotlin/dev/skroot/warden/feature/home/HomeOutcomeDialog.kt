package dev.skroot.warden.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
internal fun OutcomeDialog(
    outcome: InstallOutcome,
    onDismiss: () -> Unit,
    onSoftReboot: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    WindowDialog(
        show = true,
        title = if (outcome.succeeded) "安装完成" else "安装失败",
        summary = if (outcome.succeeded) "环境写入回执" else "未写入，查看回执",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            Text(
                text = outcome.message,
                modifier = Modifier
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState()),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = if (outcome.succeeded) scheme.onSurface else scheme.error,
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = "关闭",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                if (outcome.offerSoftReboot) {
                    Button(
                        onClick = onSoftReboot,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("软重启")
                    }
                }
            }
        }
    }
}
