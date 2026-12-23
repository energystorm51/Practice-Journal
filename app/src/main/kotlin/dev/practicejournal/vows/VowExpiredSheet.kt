package dev.practicejournal.vows

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.practicejournal.R
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.components.vowName

/** Shown over everything once a vow passes its end date: 延期 or 结束. Each end date asks once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VowExpiredPrompt(
    viewModel: VowExpiredViewModel = viewModel(factory = VowExpiredViewModel.Factory),
    sheet: VowSheetViewModel = viewModel(factory = VowSheetViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    VowSheet(sheet)
    val vow = state.vow ?: return
    if (state.confirmClose) {
        CloseVowDialog(onConfirm = viewModel::onCloseConfirm, onDismiss = viewModel::onCloseCancel)
        return
    }
    ModalBottomSheet(
        onDismissRequest = viewModel::onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppTheme.colors.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = AppTheme.spacing.screenEdge).padding(bottom = AppTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.l),
        ) {
            Text(
                stringResource(R.string.vows_expired_title, vowName(vow), vow.done, vow.total),
                style = AppTheme.type.titleDate,
                color = AppTheme.colors.textPrimary,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s, Alignment.End)) {
                TextButton(onClick = viewModel::onClose) {
                    Text(stringResource(R.string.vows_close_short), color = AppTheme.colors.warning)
                }
                Button(
                    onClick = {
                        viewModel.onDismiss()
                        sheet.openExtend(vow)
                    },
                    shape = AppTheme.shapes.pill,
                ) { Text(stringResource(R.string.vows_extend)) }
            }
        }
    }
}
