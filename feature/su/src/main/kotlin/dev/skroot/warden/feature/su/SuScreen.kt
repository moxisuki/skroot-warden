package dev.skroot.warden.feature.su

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.skroot.warden.ds.SearchField
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun SuScreen(
    modifier: Modifier = Modifier,
    viewModel: SuViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MiuixTheme.colorScheme

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SearchField(
                value = state.entryQuery,
                onValueChange = viewModel::onEntryQueryChange,
                placeholder = "搜索应用",
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    state.loading -> item { LoadingState() }
                    state.listError != null -> item {
                        ErrorState(message = state.listError.orEmpty(), onRetry = viewModel::refresh)
                    }

                    state.filteredEntries.isEmpty() -> item {
                        EmptyState(
                            searching = state.entryQuery.isNotEmpty(),
                            onAdd = viewModel::openPicker,
                        )
                    }

                    else -> items(
                        items = state.filteredEntries,
                        key = { it.packageName },
                    ) { entry ->
                        AppCard(
                            app = entry,
                            enabled = !state.busy,
                            onClick = { viewModel.showDetail(entry) },
                        )
                    }
                }

                if (state.entries.isNotEmpty() && state.entryQuery.isEmpty()) {
                    item {
                        Text(
                            text = "清空授权列表",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.requestClear() }
                                .padding(vertical = 12.dp),
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.Medium,
                            color = scheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = viewModel::openPicker,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp),
            containerColor = scheme.primary,
        ) {
            Icon(
                imageVector = MiuixIcons.Add,
                contentDescription = "添加应用",
                modifier = Modifier.size(26.dp),
                tint = scheme.onPrimary,
            )
        }
    }

    when (state.dialog) {
        SuDialog.PICKER -> AppPickerSheet(state = state, viewModel = viewModel)

        SuDialog.DETAIL -> state.removeTarget?.let { app ->
            AppDetailSheet(
                app = app,
                busy = state.busy,
                onDismiss = viewModel::dismissDialog,
                onRemove = viewModel::confirmRemove,
            )
        }

        SuDialog.CONFIRM_CLEAR -> ConfirmClearDialog(
            onDismiss = viewModel::dismissDialog,
            onConfirm = viewModel::confirmClear,
        )

        SuDialog.NONE -> Unit
    }

    state.result?.let { result ->
        ResultDialog(result = result, onDismiss = viewModel::dismissResult)
    }
}

/** 与 KernelSU 超级用户页一致的信息卡：图标、名称、包名、状态徽标、箭头。 */
@Composable
private fun AppCard(
    app: AuthorizedApp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (enabled) onClick else null,
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(icon = app.icon, label = app.label, size = 44.dp)
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = app.packageName,
                    fontSize = 13.sp,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(8.dp))
            RootBadge()
            Spacer(Modifier.size(4.dp))
            Icon(
                imageVector = MiuixIcons.ChevronForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = scheme.onSurfaceVariantSummary,
            )
        }
    }
}











