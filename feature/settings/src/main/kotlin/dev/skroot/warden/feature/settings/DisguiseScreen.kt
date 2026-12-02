package dev.skroot.warden.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.skroot.warden.contract.model.DisguiseCert
import dev.skroot.warden.ds.SearchField
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun DisguiseScreen(
    modifier: Modifier = Modifier,
    viewModel: DisguiseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MiuixTheme.colorScheme
    val selected = state.selected

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "选择目标应用", onClick = viewModel::requestPicker),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected != null) {
                    DisguiseAppIcon(
                        icon = selected.icon,
                        label = selected.target.label,
                        size = 46.dp,
                    )
                }
                Spacer(Modifier.size(if (selected == null) 0.dp else 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selected?.target?.label ?: "选择目标应用",
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = selected?.target?.packageName
                            ?: "用于伪装副本的名称、图标和版本身份",
                        style = MiuixTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = MiuixIcons.ChevronForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = scheme.onSurfaceVariantSummary,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SmallTitle("伪装参数")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                TextField(
                    value = state.appName,
                    onValueChange = viewModel::setAppName,
                    label = "APP 名称",
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = state.packageName,
                    onValueChange = viewModel::setPackageName,
                    label = "包名",
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = state.launchActivity,
                    onValueChange = viewModel::setLaunchActivity,
                    label = "启动 Activity",
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = state.versionName,
                        onValueChange = viewModel::setVersionName,
                        label = "版本名称",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextField(
                        value = state.versionCode,
                        onValueChange = viewModel::setVersionCode,
                        label = "版本代码",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            HorizontalDivider()
            SettingsSwitchRow(
                title = "伪装体积",
                summary = "填充到目标 APK 的体积",
                checked = state.fakeSize,
                enabled = !state.busy,
                onCheckedChange = viewModel::setFakeSize,
            )
            HorizontalDivider()
            SettingsSwitchRow(
                title = "去除图标",
                summary = "不写入启动图标",
                checked = state.removeIcon,
                enabled = !state.busy,
                onCheckedChange = viewModel::setRemoveIcon,
            )
            HorizontalDivider()
            SettingsArrowRow(
                title = "签名主体",
                summary = "${state.cert.cn} · ${state.cert.o}",
                onClick = viewModel::requestCertDialog,
                enabled = !state.busy,
            )
        }

        if (selected != null && state.packageName == selected.target.packageName) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "新包名与目标应用相同：安装前会卸载目标应用，其数据会丢失。",
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = scheme.error,
            )
        }

        state.error?.let { error ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = error,
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = scheme.error,
            )
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = viewModel::requestStart,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.busy && selected != null,
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            Text(if (state.busy) "处理中…" else "生成并安装")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "需要 Root 权限。若修改包名，目标应用会保留；否则会替换目标应用。",
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MiuixTheme.textStyles.footnote1,
            color = scheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(112.dp))
    }

    if (state.showPicker) {
        DisguiseTargetPicker(
            state = state,
            onQueryChange = viewModel::onPickerQueryChange,
            onSelect = viewModel::selectTarget,
            onRetry = viewModel::loadTargets,
            onDismiss = viewModel::dismissPicker,
        )
    }

    if (state.showCertDialog) {
        DisguiseCertDialog(
            initial = state.cert,
            onDismiss = viewModel::dismissCertDialog,
            onSave = viewModel::saveCert,
        )
    }

    if (state.showConfirm) {
        DisguiseConfirmDialog(
            state = state,
            onDismiss = viewModel::dismissConfirm,
            onConfirm = viewModel::confirmStart,
        )
    }

    if (state.busy) {
        WindowDialog(
            show = true,
            title = "伪装自身",
            summary = state.busyMessage,
            onDismissRequest = {},
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        }
    }

    state.result?.let { result ->
        WindowDialog(
            show = true,
            title = if (result.success) "完成" else "失败",
            onDismissRequest = viewModel::dismissResult,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
            ) {
                Text(
                    text = result.message,
                    style = MiuixTheme.textStyles.body2,
                    color = if (result.success) scheme.onSurface else scheme.error,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = viewModel::dismissResult,
                    modifier = Modifier.fillMaxWidth(),
                    colors = if (result.success) ButtonDefaults.buttonColorsPrimary() else {
                        ButtonDefaults.buttonColors(
                            color = scheme.error,
                            contentColor = scheme.onError,
                        )
                    },
                ) {
                    Text("确定")
                }
            }
        }
    }
}

@Composable
private fun DisguiseTargetPicker(
    state: DisguiseUiState,
    onQueryChange: (String) -> Unit,
    onSelect: (DisguiseTargetUi) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    WindowBottomSheet(
        show = true,
        title = "选择目标应用",
        startAction = {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = MiuixIcons.Close,
                    contentDescription = "关闭",
                    modifier = Modifier.size(20.dp),
                    tint = scheme.onSurfaceVariantSummary,
                )
            }
        },
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SearchField(
                value = state.pickerQuery,
                onValueChange = onQueryChange,
                placeholder = "搜索应用",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
            when {
                state.loadingTargets -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                state.targetsError != null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = state.targetsError,
                        style = MiuixTheme.textStyles.footnote1,
                        color = scheme.error,
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(text = "重试", onClick = onRetry)
                }

                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items = state.filteredTargets, key = { it.target.packageName }) { target ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSelect(target) },
                            showIndication = true,
                            pressFeedbackType = PressFeedbackType.Sink,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DisguiseAppIcon(
                                    icon = target.icon,
                                    label = target.target.label,
                                    size = 38.dp,
                                )
                                Spacer(Modifier.size(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.target.label,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        text = if (target.target.isSystem) {
                                            "${target.target.packageName} · 系统应用"
                                        } else {
                                            target.target.packageName
                                        },
                                        fontSize = 12.sp,
                                        color = scheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (state.filteredTargets.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (state.pickerQuery.isEmpty()) "没有可用目标应用" else "没有匹配的应用",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DisguiseCertDialog(
    initial: DisguiseCert,
    onDismiss: () -> Unit,
    onSave: (DisguiseCert) -> Unit,
) {
    var cn by remember(initial) { mutableStateOf(initial.cn) }
    var o by remember(initial) { mutableStateOf(initial.o) }
    var ou by remember(initial) { mutableStateOf(initial.ou) }
    var l by remember(initial) { mutableStateOf(initial.l) }
    var st by remember(initial) { mutableStateOf(initial.st) }
    var c by remember(initial) { mutableStateOf(initial.c) }

    WindowDialog(
        show = true,
        title = "签名主体",
        summary = "生成随机密钥时使用的 X.509 主体信息",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            CertField("Common Name (CN)", cn) { cn = it }
            CertField("Organization (O)", o) { o = it }
            CertField("Organizational Unit (OU)", ou) { ou = it }
            CertField("Locality (L)", l) { l = it }
            CertField("State / Province (ST)", st) { st = it }
            CertField("Country (C)", c) { c = it }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        onSave(
                            DisguiseCert(
                                cn = cn.trim(),
                                o = o.trim(),
                                ou = ou.trim(),
                                l = l.trim(),
                                st = st.trim(),
                                c = c.trim(),
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    enabled = cn.trim().isNotEmpty(),
                ) {
                    Text("确定")
                }
            }
        }
    }
}

@Composable
private fun CertField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Spacer(Modifier.height(8.dp))
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        singleLine = true,
    )
}

@Composable
private fun DisguiseConfirmDialog(
    state: DisguiseUiState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val selected = state.selected ?: return
    val targetPackage = selected.target.packageName
    val samePackage = state.packageName.trim() == targetPackage
    val packageProblem = samePackage && selected.target.isSystem

    WindowDialog(
        show = true,
        title = "确认生成",
        summary = "目标：${selected.target.label}",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            Text(
                text = "新包名：${state.packageName.trim()}",
                style = MiuixTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    packageProblem -> "目标包名是系统应用，无法覆盖安装；请修改新包名。"
                    samePackage -> "新包名与目标应用相同，安装前会卸载目标应用并清空其数据。"
                    else -> "新包名与目标应用不同，目标应用会保留；安装会先卸载同名的现有应用。"
                },
                style = MiuixTheme.textStyles.body2,
                color = if (samePackage) scheme.error else scheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "生成过程会重写 APK 并随机签名，需要 Root 权限安装。",
                style = MiuixTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    enabled = !packageProblem,
                    colors = if (samePackage) {
                        ButtonDefaults.buttonColors(
                            color = scheme.error,
                            contentColor = scheme.onError,
                        )
                    } else {
                        ButtonDefaults.buttonColorsPrimary()
                    },
                ) {
                    Text("开始")
                }
            }
        }
    }
}

@Composable
private fun DisguiseAppIcon(
    icon: ImageBitmap?,
    label: String,
    size: Dp,
) {
    val scheme = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(size * 0.24f)
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(shape),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurfaceContainerVariant,
            )
        }
    }
}
