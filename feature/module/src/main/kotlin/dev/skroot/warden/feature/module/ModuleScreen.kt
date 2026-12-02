package dev.skroot.warden.feature.module

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val ZIP_MIME_TYPES = arrayOf(
    "application/zip",
    "application/x-zip-compressed",
    "application/octet-stream",
)

@Composable
fun ModuleScreen(
    modifier: Modifier = Modifier,
    viewModel: ModuleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::installLocal)
    }

    Column(modifier = modifier.fillMaxSize()) {
        ModuleTabs(selected = state.tab, onSelect = viewModel::switchTab)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (state.tab) {
                ModuleTab.INSTALLED -> InstalledTab(
                    state = state,
                    viewModel = viewModel,
                    onPickFile = { installZip.launch(ZIP_MIME_TYPES) },
                    showFab = state.download == null,
                    modifier = Modifier.fillMaxSize(),
                )

                ModuleTab.MARKET -> MarketTab(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            state.download?.let { download ->
                DownloadBanner(
                    download = download,
                    onCancel = viewModel::cancelDownload,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                )
            }
        }
    }

    when (state.dialog) {
        ModuleDialog.CONFIRM_UNINSTALL -> state.selectedInstalled?.let { module ->
            ConfirmUninstallDialog(
                name = module.descriptor.name,
                onDismiss = viewModel::cancelUninstall,
                onConfirm = viewModel::confirmUninstall,
            )
        }

        ModuleDialog.CONFIRM_INSTALL -> state.selectedMarket?.let { module ->
            ConfirmInstallDialog(
                module = module,
                onDismiss = viewModel::cancelInstall,
                onConfirm = viewModel::confirmInstall,
            )
        }

        ModuleDialog.NONE -> Unit
    }

    state.result?.let { result ->
        ModuleResultDialog(result = result, onDismiss = viewModel::dismissResult)
    }
}


















