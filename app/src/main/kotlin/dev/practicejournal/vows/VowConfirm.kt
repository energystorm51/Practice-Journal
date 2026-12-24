package dev.practicejournal.vows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.practicejournal.R
import dev.practicejournal.components.dateNumeric
import dev.practicejournal.components.unitRes
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.theme.textButtonColors
import dev.practicejournal.components.vowName

/** The second page of a new vow: what it will ask for, then 许愿 to make it. */
@Composable
internal fun VowConfirm(form: VowForm, onBack: () -> Unit, onCommit: () -> Unit) {
    // A vow with an end date shows its plan, so it waits for the estimate; one without has none.
    val estimate = form.estimate.takeIf { form.hasDeadline }
    if (form.hasDeadline && estimate == null) return
    val spacing = AppTheme.spacing
    val unit = stringResource(form.type.unitRes)
    // A vow with no end date may have no check-in period: 不设.
    val every = form.checkIn?.let { stringResource(it.everyRes) } ?: stringResource(R.string.vows_confirm_no_check_in)
    val total = form.totalText.trim().toIntOrNull() ?: 0

    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack, colors = textButtonColors()) { Text(stringResource(R.string.vows_back)) }
        Text(
            stringResource(R.string.vows_confirm_title),
            style = AppTheme.type.titleDate,
            color = AppTheme.colors.textPrimary,
            modifier = Modifier.padding(start = spacing.s),
        )
    }

    ConfirmCard {
        Column(Modifier.padding(spacing.l), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            Text(
                form.name.trim().ifEmpty { LocalResources.current.vowName(form.type, null, total) },
                style = AppTheme.type.body,
                color = AppTheme.colors.textPrimary,
            )
            // A vow with no end date shows its fixed amount per period in the same place, if it sets one.
            val openAmount = form.periodAmount.takeIf { estimate == null && form.checkIn != null }
            if (openAmount != null) {
                Text(
                    stringResource(R.string.vows_confirm_planned, every, openAmount, unit),
                    style = AppTheme.type.displayMonth,
                    color = AppTheme.colors.textPrimary,
                )
                form.shownCompletion?.let { Caption(stringResource(R.string.vows_estimated_completion, dateNumeric(it))) }
            }
            if (estimate != null) {
                Text(
                    stringResource(R.string.vows_confirm_planned, every, estimate.planned, unit),
                    style = AppTheme.type.displayMonth,
                    color = AppTheme.colors.textPrimary,
                )
                val count = if (form.checkIn == CheckIn.DAY) {
                    pluralStringResource(R.plurals.vows_count_days, estimate.periodCount, estimate.periodCount)
                } else {
                    pluralStringResource(R.plurals.vows_count_periods, estimate.periodCount, estimate.periodCount)
                }
                Caption(
                    stringResource(R.string.vows_confirm_average, every, formatHundredths(estimate.averageHundredths), unit, count),
                )
            }
        }
    }

    ConfirmCard {
        Column {
            ConfirmRow(stringResource(R.string.vows_field_total), stringResource(R.string.vows_amount_with_unit, total, unit))
            HorizontalDivider(color = AppTheme.colors.border)
            if (form.carried > 0) {
                ConfirmRow(
                    stringResource(R.string.vows_field_carried),
                    stringResource(R.string.vows_amount_with_unit, form.carried, unit),
                )
                HorizontalDivider(color = AppTheme.colors.border)
            }
            ConfirmRow(stringResource(R.string.vows_field_start), dateNumeric(form.start))
            HorizontalDivider(color = AppTheme.colors.border)
            if (estimate != null) {
                ConfirmRow(stringResource(R.string.vows_confirm_end), dateNumeric(estimate.endDate))
            } else {
                ConfirmRow(stringResource(R.string.vows_field_deadline), stringResource(R.string.vows_confirm_no_deadline))
                HorizontalDivider(color = AppTheme.colors.border)
                ConfirmRow(stringResource(R.string.vows_field_check_in), every)
            }
        }
    }

    val note = when {
        estimate != null -> R.string.vows_confirm_note
        openAmountNote(form) -> R.string.vows_confirm_note_open_amount
        else -> R.string.vows_confirm_note_open
    }
    Caption(stringResource(note))

    Button(onClick = onCommit, enabled = form.canSave, shape = AppTheme.shapes.pill, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.vows_commit))
    }
}

/** Whether a vow with no end date asks for a fixed amount each period. */
private fun openAmountNote(form: VowForm): Boolean = form.periodAmount != null && form.checkIn != null

@Composable
private fun ConfirmCard(content: @Composable () -> Unit) {
    Surface(
        shape = AppTheme.shapes.card,
        color = AppTheme.colors.surface,
        border = BorderStroke(DividerDefaults.Thickness, AppTheme.colors.border),
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun ConfirmRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = AppTheme.spacing.l, vertical = AppTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AppTheme.type.body, color = AppTheme.colors.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = AppTheme.type.body, color = AppTheme.colors.textPrimary)
    }
}
