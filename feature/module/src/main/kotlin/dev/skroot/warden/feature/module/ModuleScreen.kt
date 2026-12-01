package dev.skroot.warden.feature.module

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

/** 模块页：已安装与市场的静态骨架。 */
@Composable
fun ModuleScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        SmallTitle("已安装")
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("暂无模块")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "模块列表待接入",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        SmallTitle("模块市场")
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("市场入口待接入")
        }
        Spacer(Modifier.height(96.dp))
    }
}
