package dev.skroot.warden.feature.home

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.skroot.warden.contract.model.InstallMode
import dev.skroot.warden.ds.LocalWardenStatusColors
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeContent(state = state, onEvent = viewModel::onEvent, modifier = modifier)

    when (state.dialog) {
        HomeDialog.Key -> KeyDialog(
            onDismiss = { viewModel.onEvent(HomeEvent.DismissDialog) },
            onSave = { viewModel.onEvent(HomeEvent.SubmitKey(it)) },
        )

        HomeDialog.Install -> InstallDialog(
            hasKey = state.phase != HomePhase.KEY_MISSING,
            onDismiss = { viewModel.onEvent(HomeEvent.DismissDialog) },
            onConfirm = { viewModel.onEvent(HomeEvent.ConfirmInstall(it)) },
        )

        HomeDialog.None -> Unit
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        StatusCard(
            state = state,
            onAction = {
                when (state.phase) {
                    HomePhase.RUNNING -> onEvent(HomeEvent.Refresh)
                    else -> onEvent(HomeEvent.RequestInstallDialog)
                }
            },
        )

        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            KeyRow(rootKey = state.maskedKey, onClick = { onEvent(HomeEvent.RequestKeyDialog) })
        }

        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                SpecRow("机型", Build.MODEL.orEmpty().ifEmpty { "—" })
                HorizontalDivider()
                SpecRow("系统", "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}")
                HorizontalDivider()
                SpecRow("内核", System.getProperty("os.version") ?: "—")
                HorizontalDivider()
                SpecRow("ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "—")
            }
        }

        Text(
            text = "界面骨架 · 尚未接入内核 SDK",
            modifier = Modifier.padding(top = 12.dp, start = 4.dp),
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(112.dp))
    }
}

@Composable
private fun StatusCard(
    state: HomeUiState,
    onAction: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val statusColors = LocalWardenStatusColors.current
    val phase = state.phase
    val isError = phase == HomePhase.NOT_INSTALLED || phase == HomePhase.FAULT
    val isRunning = phase == HomePhase.RUNNING
    val icon = when (phase) {
        HomePhase.RUNNING -> Icons.Rounded.CheckCircleOutline
        HomePhase.NOT_INSTALLED, HomePhase.FAULT -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.Info
    }
    val iconTint = when {
        isRunning -> statusColors.success
        isError -> scheme.error
        else -> scheme.onSurfaceVariantSummary
    }
    val hint = when (phase) {
        HomePhase.KEY_MISSING -> "设置密钥后读取环境"
        HomePhase.LOADING -> "正在读取内核状态"
        HomePhase.NOT_INSTALLED -> "未检测到 SKRoot 环境"
        HomePhase.FAULT -> "核心运行异常"
        HomePhase.RUNNING -> "环境已连接"
        HomePhase.UNKNOWN -> "无法读取环境状态"
    }
    val title = when (phase) {
        HomePhase.KEY_MISSING -> "未设置密钥"
        HomePhase.LOADING -> "读取中"
        HomePhase.NOT_INSTALLED -> "未安装"
        HomePhase.FAULT -> "环境故障"
        HomePhase.RUNNING -> "运行中"
        HomePhase.UNKNOWN -> "状态未知"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (isRunning) {
            CardDefaults.defaultColors(color = statusColors.successContainer)
        } else {
            CardDefaults.defaultColors()
        },
        onClick = if (state.busy) null else onAction,
        showIndication = !state.busy,
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 188.dp)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = iconTint,
                )
                Text(
                    text = hint,
                    fontSize = 14.sp,
                    color = when {
                        isRunning -> statusColors.onSuccessContainer
                        isError -> scheme.error
                        else -> scheme.onSurfaceVariantSummary
                    },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isRunning) statusColors.onSuccessContainer else scheme.onSurface,
                )
                Text(
                    text = "核心 ${state.coreVersion ?: "—"} · SDK ${state.sdkVersion ?: "—"}",
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (isRunning) {
                        statusColors.onSuccessContainer
                    } else {
                        scheme.onSurfaceVariantSummary
                    },
                )
            }
            if (!isRunning) {
                TextButton(
                    text = "安装环境",
                    onClick = onAction,
                    enabled = !state.busy,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            color = scheme.onSurfaceVariantSummary,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun KeyRow(rootKey: String, onClick: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = "设置密钥", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "密钥",
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
        )
        Text(
            text = rootKey,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            color = scheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
        )
        Icon(
            imageVector = MiuixIcons.ChevronForward,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = scheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun KeyDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val scheme = MiuixTheme.colorScheme
    val valid = draft.length == KEY_LENGTH

    WindowDialog(
        show = true,
        title = "设置密钥",
        summary = "48 位字母或数字",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            TextField(
                value = draft,
                onValueChange = { input ->
                    draft = input.filter { it.isLetterOrDigit() }.take(KEY_LENGTH)
                },
                label = "密钥",
                singleLine = true,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Text(
                    text = "仅字母与数字",
                    style = MiuixTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${draft.length}/$KEY_LENGTH",
                    style = MiuixTheme.textStyles.footnote2,
                    fontFamily = FontFamily.Monospace,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { onSave(draft) },
                    modifier = Modifier.weight(1f),
                    enabled = valid,
                ) {
                    Text("保存")
                }
            }
        }
    }
}

@Composable
private fun InstallDialog(
    hasKey: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (InstallMode) -> Unit,
) {
    var useHotload by remember { mutableStateOf(false) }
    val scheme = MiuixTheme.colorScheme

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
                    label = "Boot 自启",
                    selected = !useHotload,
                    onClick = { useHotload = false },
                    modifier = Modifier.weight(1f),
                )
                ModeButton(
                    label = "热加载",
                    selected = useHotload,
                    onClick = { useHotload = true },
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = if (hasKey) "尚未接入内核 SDK" else "请先设置密钥",
                modifier = Modifier.padding(top = 10.dp),
                style = MiuixTheme.textStyles.footnote2,
                color = scheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(20.dp))
            DialogActions(
                cancelText = "取消",
                confirmText = "开始安装",
                confirmEnabled = hasKey,
                destructive = false,
                onCancel = onDismiss,
                onConfirm = { onConfirm(if (useHotload) InstallMode.HOTLOAD else InstallMode.BOOT) },
            )
        }
    }
}

@Composable
private fun DialogActions(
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
private fun ModeButton(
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

private const val KEY_LENGTH = 48
