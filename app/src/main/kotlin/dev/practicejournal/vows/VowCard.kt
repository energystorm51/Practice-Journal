package dev.practicejournal.vows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.practicejournal.R
import dev.practicejournal.components.dateNumeric
import dev.practicejournal.components.unitRes
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.theme.textButtonColors
import dev.practicejournal.components.vowName
import java.time.LocalDate

/**
 * An active vow in 许愿: its name and end date, a bar of everything done against the total, and
 * the current period's progress. Once past its end date the period gives way to 延期 and 结束.
 * [handle] sits at the card's top right, outside the area a tap opens the vow from.
 */
@Composable
internal fun VowCard(
    vow: VowSummary,
    onClick: () -> Unit,
    onExtend: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    handle: (@Composable () -> Unit)? = null,
) {
    val spacing = AppTheme.spacing
    Surface(
        shape = AppTheme.shapes.card,
        color = AppTheme.colors.surface,
        border = BorderStroke(DividerDefaults.Thickness, AppTheme.colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row {
            Column(
                Modifier
                    .weight(1f)
                    .clickable(onClick = onClick)
                    .padding(start = spacing.l, top = spacing.l, bottom = spacing.l, end = if (handle == null) spacing.l else 0.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        vowName(vow),
                        style = AppTheme.type.body,
                        color = AppTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = spacing.s),
                    )
                    VowDates(vow)
                }
                ProgressBar(fraction = if (vow.total > 0) vow.done.toFloat() / vow.total else 0f)
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalAlignment = Alignment.CenterVertically) {
                    val unit = stringResource(vow.type.unitRes)
                    Text(
                        stringResource(R.string.vows_total_progress, vow.done, vow.total, unit),
                        style = AppTheme.type.label,
                        color = AppTheme.colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    if (vow.status == VowStatus.EXPIRED) {
                        ExpiredActions(onExtend, onClose)
                    } else vow.current?.let { current ->
                        // A vow with no check-in period has no current period, so nothing shows here.
                        val checkIn = vow.checkIn ?: return@let
                        val period = stringResource(checkIn.periodRes)
                        val amount = current.amount
                        Text(
                            when (amount) {
                                // No end date: what the period has so far, with nothing asked of it.
                                null -> stringResource(R.string.vows_period_recorded, period, current.progress, unit)
                                0 -> stringResource(R.string.vows_period_none, period)
                                else -> stringResource(R.string.vows_period_progress, period, current.progress, amount, unit)
                            },
                            style = AppTheme.type.label,
                            color = AppTheme.colors.textSecondary,
                        )
                    }
                }
            }
            handle?.invoke()
        }
    }
}

/** 延期 and 结束, small, in place of the period's progress. */
@Composable
private fun ExpiredActions(onExtend: () -> Unit, onClose: () -> Unit) {
    val padding = PaddingValues(horizontal = AppTheme.spacing.s)
    Row {
        TextButton(onClick = onExtend, colors = textButtonColors(), contentPadding = padding) {
            Text(stringResource(R.string.vows_extend), style = AppTheme.type.label)
        }
        TextButton(onClick = onClose, contentPadding = padding) {
            Text(stringResource(R.string.vows_close_short), style = AppTheme.type.label, color = AppTheme.colors.warning)
        }
    }
}

/**
 * The end date and days left; the start date before it starts; 已到期 once past the end. A vow
 * with no end date shows when it should be complete if it has an amount per period, else the day it started from.
 */
@Composable
private fun VowDates(vow: VowSummary) {
    val end = vow.endDate
    val daysLeft = vow.daysLeft
    val completion = vow.estimatedCompletion
    when {
        // No end date: when it should be complete if it has an amount per period, else when it started.
        end == null || daysLeft == null -> Text(
            if (completion != null) {
                stringResource(R.string.vows_estimated_completion, dateNumeric(completion))
            } else {
                stringResource(R.string.vows_open_since, dateNumeric(vow.startDate))
            },
            style = AppTheme.type.label,
            color = AppTheme.colors.textSecondary,
        )
        else -> DatedVowDates(vow, end, daysLeft)
    }
}

@Composable
private fun DatedVowDates(vow: VowSummary, end: LocalDate, daysLeft: Int) {
    when (vow.status) {
        VowStatus.EXPIRED -> Chip(
            stringResource(R.string.vows_expired),
            text = AppTheme.colors.warning,
            fill = AppTheme.colors.warningContainer,
        )
        VowStatus.NOT_STARTED -> Text(
            stringResource(R.string.vows_starts_on, dateNumeric(vow.startDate)),
            style = AppTheme.type.label,
            color = AppTheme.colors.textSecondary,
        )
        else -> Text(
            pluralStringResource(R.plurals.vows_end_days_left, daysLeft, dateNumeric(end), daysLeft),
            style = AppTheme.type.label,
            color = AppTheme.colors.textSecondary,
        )
    }
}

/** A small pill of text. */
@Composable
internal fun Chip(label: String, text: Color, fill: Color) {
    Text(
        label,
        style = AppTheme.type.label,
        color = text,
        maxLines = 1,
        modifier = Modifier
            .clip(AppTheme.shapes.pill)
            .background(fill)
            .padding(horizontal = AppTheme.spacing.s, vertical = AppTheme.spacing.xs / 2),
    )
}

/** Done against the total: a gold fill on a pale track. */
@Composable
internal fun ProgressBar(fraction: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(AppTheme.spacing.s)
            .clip(AppTheme.shapes.pill)
            .background(AppTheme.colors.accentContainer),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(AppTheme.shapes.pill)
                .background(AppTheme.colors.accent),
        )
    }
}
