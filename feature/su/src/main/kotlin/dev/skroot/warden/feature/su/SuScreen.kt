package dev.skroot.warden.feature.su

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

/** 授权页：su 授权列表的静态骨架。 */
@Composable
fun SuScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        SmallTitle("已授权")
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("暂无授权应用")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "授权列表待接入",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        SmallTitle("说明")
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("应用请求 root 权限时会出现在这里。")
        }
        Spacer(Modifier.height(96.dp))
    }
}
