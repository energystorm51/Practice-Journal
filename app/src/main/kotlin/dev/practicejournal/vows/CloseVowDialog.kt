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
