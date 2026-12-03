package dev.skroot.warden.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.skroot.warden.ds.ThemeMode
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onOpenTheme: () -> Unit,
    onOpenLog: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDisguise: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val scheme = MiuixTheme.colorScheme
    val enabled = state.loaded && !state.busy

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        if (!state.loaded) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.primary,
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "尚未读取环境设置",
                            style = MiuixTheme.textStyles.body2,
                            color = scheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "请先在首页设置 Root 密钥，环境开关暂不可用。",
                            style = MiuixTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        SmallTitle("通用")
        Card(modifier = Modifier.fillMaxWidth()) {
            SettingsArrowRow(
                title = "主题",
                summary = themeModeLabel(themeMode),
                onClick = onOpenTheme,
            )
            HorizontalDivider()
            SettingsArrowRow(
                title = "WebUI 浏览器",
                summary = webUiBrowserSummary(state),
                onClick = viewModel::requestWebUiBrowser,
                enabled = !state.busy,
            )
        }

        SmallTitle("安全")
        Card(modifier = Modifier.fillMaxWidth()) {
            SettingsSwitchRow(
                title = "开机失败保护",
                summary = "开机失败时自动回退，避免卡开机",
                checked = state.bootFailProtect == true,
                enabled = enabled,
                onCheckedChange = viewModel::setBootFailProtect,
            )
            HorizontalDivider()
            SettingsSwitchRow(
                title = "ADB 强制关闭",
                summary = "系统启动后关闭 USB 调试通道",
                checked = state.adbForcedDisabled == true,
                enabled = enabled,
                onCheckedChange = viewModel::setAdbForcedDisabled,
            )
        }

        SmallTitle("诊断")
        Card(modifier = Modifier.fillMaxWidth()) {
            SettingsSwitchRow(
                title = "内核日志",
                summary = "记录 SKRoot 内核日志输出",
                checked = state.logEnabled == true,
                enabled = enabled,
                onCheckedChange = viewModel::setLogEnabled,
            )
            HorizontalDivider()
            SettingsArrowRow(
                title = "查看日志",
                summary = "打开内核日志输出",
                onClick = onOpenLog,
            )
        }

        SmallTitle("工具")
        Card(modifier = Modifier.fillMaxWidth()) {
            SettingsArrowRow(
                title = "伪装自身",
                summary = "按目标应用生成并安装伪装副本",
                onClick = onOpenDisguise,
                enabled = !state.busy,
            )
        }

        SmallTitle("关于")
        Card(modifier = Modifier.fillMaxWidth()) {
            SettingsArrowRow(
                title = "关于 SKRoot Warden",
                summary = "版本、上游项目与开源许可",
                onClick = onOpenAbout,
            )
            HorizontalDivider()
            SettingsArrowRow(
                title = "检查更新",
                summary = updateRowSummary(updateState),
                onClick = updateViewModel::open,
            )
        }

        SmallTitle("危险操作")
        Card(modifier = Modifier.fillMaxWidth()) {
            SettingsArrowRow(
                title = "卸载环境",
                summary = "需要重新安装",
                onClick = viewModel::requestUninstall,
                enabled = !state.busy,
                titleColor = scheme.error,
            )
        }

        state.message?.let { message ->
            Text(
                text = message,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(112.dp))
    }

    if (state.showUninstallConfirm) {
        UninstallDialog(
            onDismiss = viewModel::dismissUninstall,
            onConfirm = viewModel::confirmUninstall,
        )
    }

    if (state.showWebUiBrowserPicker) {
        WebUiBrowserDialog(
            browsers = state.webUiBrowsers,
            selected = state.webUiBrowser,
            onSelect = viewModel::setWebUiBrowser,
            onDismiss = viewModel::dismissWebUiBrowser,
        )
    }

    if (updateState.dialogVisible) {
        UpdateDialog(
            state = updateState,
            onDismiss = updateViewModel::dismiss,
            onCheck = updateViewModel::check,
            onDownload = updateViewModel::download,
            onInstall = updateViewModel::install,
        )
    }
}

private fun updateRowSummary(state: UpdateUiState): String = when {
    state.checking -> "正在检查…"
    state.info != null -> "发现新版本 v${state.info.versionName}"
    state.checked -> "当前已是最新版本"
    else -> "当前 v${state.currentVersion}"
}

private fun webUiBrowserSummary(state: SettingsUiState): String {
    val packageName = state.webUiBrowser ?: return "每次询问"
    return state.webUiBrowsers.firstOrNull { it.packageName == packageName }?.label
        ?: "当前选择不可用"
}

@Composable
private fun UninstallDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    WindowDialog(
        show = true,
        title = "卸载环境",
        summary = "卸载后需要重新安装，确定继续",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        color = scheme.error,
                        contentColor = scheme.onError,
                    ),
                ) {
                    Text("卸载")
                }
            }
        }
    }
}
