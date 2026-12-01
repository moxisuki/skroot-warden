package dev.skroot.warden.feature.home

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

/** 首页：环境状态与快捷入口的静态骨架，暂不接入数据。 */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("SKRoot 环境")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "状态数据待接入",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        SmallTitle("快捷操作")
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("安装 / 卸载环境")
            Spacer(Modifier.height(12.dp))
            Text("重启 Zygote")
            Spacer(Modifier.height(12.dp))
            Text("运行 Root 命令")
        }
        Spacer(Modifier.height(96.dp))
    }
}
