package dev.skroot.warden.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 设置页：开关与关于信息的静态骨架。 */
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("开机失败保护")
            Spacer(Modifier.height(12.dp))
            Text("ADB 强制关闭")
            Spacer(Modifier.height(12.dp))
            Text("内核日志")
        }
        SmallTitle("日志")
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("日志输出")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "暂无日志",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        SmallTitle("关于")
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("SKRoot Warden")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "0.1.0 · 未连接环境",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(96.dp))
    }
}
