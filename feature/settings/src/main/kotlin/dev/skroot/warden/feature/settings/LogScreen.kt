package dev.skroot.warden.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LogScreen(
    modifier: Modifier = Modifier,
    viewModel: LogViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MiuixTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                text = "刷新",
                onClick = viewModel::refresh,
                enabled = !state.loading,
            )
            TextButton(
                text = "清空",
                onClick = viewModel::clear,
                enabled = !state.busy && !state.text.isNullOrEmpty(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            val text = state.text
            if (text.isNullOrEmpty()) {
                Text(
                    text = if (state.loading) "读取中" else "暂无日志",
                    modifier = Modifier.padding(16.dp),
                    color = scheme.onSurfaceVariantSummary,
                )
            } else {
                Text(
                    text = text,
                    modifier = Modifier.padding(16.dp),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = scheme.onSurfaceSecondary,
                )
            }
        }
        state.message?.let { message ->
            Text(
                text = message,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(112.dp))
    }
}
