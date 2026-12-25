package dev.practicejournal.vows

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.practicejournal.R
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.theme.textButtonColors

/** 结束许愿？ A closed vow can't be reopened, so it asks first. */
@Composable
internal fun CloseVowDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vows_close_title)) },
        text = { Text(stringResource(R.string.vows_close_text), style = AppTheme.type.body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.vows_close_confirm), color = AppTheme.colors.warning)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = textButtonColors()) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

/** 删除许愿？ Deleting removes the vow and all its records for good, so it asks first. */
@Composable
internal fun DeleteVowDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vows_delete_title)) },
        text = { Text(stringResource(R.string.vows_delete_text), style = AppTheme.type.body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.vows_delete_confirm), color = AppTheme.colors.warning)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = textButtonColors()) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

/** 现在离开？ ⊗ or Back on a vow sheet with edits asks before dropping them. */
@Composable
internal fun LeaveDialog(onLeave: () -> Unit, onKeepEditing: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text(stringResource(R.string.vows_leave_title)) },
        text = { Text(stringResource(R.string.vows_leave_text), style = AppTheme.type.body) },
        confirmButton = {
            TextButton(onClick = onLeave) {
                Text(stringResource(R.string.vows_leave_confirm), color = AppTheme.colors.warning)
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing, colors = textButtonColors()) { Text(stringResource(R.string.vows_leave_cancel)) }
        },
    )
}
