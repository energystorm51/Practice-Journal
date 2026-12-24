package dev.practicejournal.vows

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.practicejournal.R
import dev.practicejournal.components.CircleIconButton
import dev.practicejournal.components.ReportSheetOpen
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme

/** 许愿: ＋ beside the title, the active vows grouped by type in the order set by dragging, then 已结束. */
@Composable
fun VowsScreen(
    modifier: Modifier = Modifier,
    onOpen: (Long) -> Unit = {},
    onSheetOpen: (Boolean) -> Unit = {},
    viewModel: VowsViewModel = viewModel(factory = VowsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheet = viewModel.sheet
    ReportSheetOpen(state.sheet != null, onSheetOpen)
    VowsContent(
        state,
        onOpen = onOpen,
        onAdd = sheet::openCreate,
        onReorder = viewModel::onReorder,
        onExtend = sheet::openExtend,
        onClose = viewModel::onClose,
        modifier = modifier,
    )
    if (state.confirmClose != null) CloseVowDialog(onConfirm = viewModel::onCloseConfirm, onDismiss = viewModel::onCloseCancel)
    VowSheet(state.sheet, sheet)
}

@Composable
internal fun VowsContent(
    state: VowsUiState,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onReorder: (PracticeType, List<Long>) -> Unit,
    onExtend: (VowSummary) -> Unit,
    onClose: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AppTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = spacing.screenEdge, end = spacing.screenEdge, bottom = spacing.xl),
    ) {
        // The title, with ＋ at the top right where the day screen keeps ✎, so a new vow is never a scroll away.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.vows_title),
                style = AppTheme.type.displayMonth,
                color = AppTheme.colors.textPrimary,
                modifier = Modifier.weight(1f).padding(vertical = spacing.l),
            )
            CircleIconButton(R.drawable.ic_add, stringResource(R.string.vows_add), onClick = onAdd)
        }
        if (state.loading) return@Column
        // Each card brings its own gap below it.
        ActiveVows(state.groups, onOpen = onOpen, onReorder = onReorder, onExtend = onExtend, onClose = onClose)
        if (state.isEmpty) {
            Text(
                stringResource(R.string.vows_empty),
                style = AppTheme.type.body,
                color = AppTheme.colors.textSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = spacing.l),
            )
        }
        if (state.finished.isNotEmpty()) {
            FinishedVows(state.finished, onOpen = onOpen, modifier = Modifier.padding(top = spacing.xl))
        }
    }
}
