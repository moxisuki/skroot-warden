package dev.skroot.warden.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeContent(state = state, onEvent = viewModel::onEvent, modifier = modifier)

    when (state.dialog) {
        HomeDialog.Key -> KeyDialog(
            initial = state.keyInput,
            onDismiss = { viewModel.onEvent(HomeEvent.DismissDialog) },
            onSave = { viewModel.onEvent(HomeEvent.SubmitKey(it)) },
        )

        HomeDialog.Install -> InstallDialog(
            hasKey = state.phase != HomePhase.KEY_MISSING,
            onDismiss = { viewModel.onEvent(HomeEvent.DismissDialog) },
            onConfirm = { mode, method ->
                viewModel.onEvent(HomeEvent.ConfirmInstall(mode, method))
            },
        )

        HomeDialog.Outcome -> state.outcome?.let { outcome ->
            OutcomeDialog(
                outcome = outcome,
                onDismiss = { viewModel.onEvent(HomeEvent.DismissDialog) },
                onSoftReboot = { viewModel.onEvent(HomeEvent.SoftReboot) },
            )
        }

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
        StatusCard(state = state, onEvent = onEvent)

        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            KeyRow(rootKey = state.maskedKey, onClick = { onEvent(HomeEvent.RequestKeyDialog) })
        }

        Spacer(Modifier.height(12.dp))
        DeviceSystemCard(status = state.systemStatus)

        Spacer(Modifier.height(112.dp))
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






