package dev.practicejournal.vows

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import dev.practicejournal.R
import dev.practicejournal.components.dateNumeric
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.theme.datePickerColors
import dev.practicejournal.theme.textButtonColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A label with a date at the right, （今天） after it when it's today; tapping it opens a date
 * picker. A [required] one's label is marked as one that must be filled.
 */
@Composable
internal fun DateRow(
    label: String,
    date: LocalDate,
    today: LocalDate,
    enabled: Boolean,
    onPick: (LocalDate) -> Unit,
    required: Boolean = false,
) {
    var picking by remember { mutableStateOf(false) }
    val valueColor = if (enabled) AppTheme.colors.textPrimary else AppTheme.colors.textSecondary
    Row(
        Modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.cell)
            .clickable(enabled = enabled, role = Role.Button) { picking = true }
            .heightIn(min = AppTheme.spacing.minTouchTarget)
            .padding(vertical = AppTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FieldLabel(label, required, Modifier.weight(1f), style = AppTheme.type.body, color = AppTheme.colors.textSecondary)
        val value = dateNumeric(date)
        Text(
            if (date == today) stringResource(R.string.vows_date_today, value) else value,
            style = AppTheme.type.body,
            color = valueColor,
        )
    }
    if (picking) {
        DateDialog(date, onPick = { picking = false; onPick(it) }, onDismiss = { picking = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(date: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = date.toPickerMillis())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onPick(it.toPickedDate()) } ?: onDismiss() },
                colors = textButtonColors(),
            ) { Text(stringResource(R.string.common_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = textButtonColors()) { Text(stringResource(R.string.common_cancel)) }
        },
        colors = datePickerColors(),
    ) {
        DatePicker(state, colors = datePickerColors())
    }
}

/** The picker counts days in UTC milliseconds, whatever the phone's timezone. */
private fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toPickedDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
