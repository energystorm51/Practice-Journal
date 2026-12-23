package dev.practicejournal.vows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.practicejournal.R
import dev.practicejournal.components.dateNumeric
import dev.practicejournal.components.unitRes
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme

/**
 * An active vow in 许愿: its name and end date, a bar of everything done against the total, and
 * the current period's progress. [trailing] sits at the end of the top row.
 */
@Composable
internal fun VowCard(
    vow: VowSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val spacing = AppTheme.spacing
    Surface(
        onClick = onClick,
        shape = AppTheme.shapes.card,
        color = AppTheme.colors.surface,
        border = BorderStroke(DividerDefaults.Thickness, AppTheme.colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(spacing.l), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    vowName(vow),
                    style = AppTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                    color = AppTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = spacing.s),
                )
                VowDates(vow)
                trailing()
            }
            ProgressBar(fraction = if (vow.total > 0) vow.done.toFloat() / vow.total else 0f)
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                val unit = stringResource(vow.type.unitRes)
                Text(
                    stringResource(R.string.vows_total_progress, vow.done, vow.total, unit),
                    style = AppTheme.type.label,
                    color = AppTheme.colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                vow.current?.let { current ->
                    val period = stringResource(vow.checkIn.periodRes)
                    Text(
                        if (current.amount == 0) {
                            stringResource(R.string.vows_period_none, period)
                        } else {
                            stringResource(R.string.vows_period_progress, period, current.progress, current.amount, unit)
                        },
                        style = AppTheme.type.label,
                        color = AppTheme.colors.textSecondary,
                    )
                }
            }
        }
    }
}

/** The end date and days left; the start date before it starts; 已到期 once past the end. */
@Composable
private fun VowDates(vow: VowSummary) {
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
            pluralStringResource(R.plurals.vows_end_days_left, vow.daysLeft, dateNumeric(vow.endDate), vow.daysLeft),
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
private fun ProgressBar(fraction: Float) {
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

private val CheckIn.periodRes: Int
    get() = when (this) {
        CheckIn.DAY -> R.string.vows_period_today
        CheckIn.WEEK -> R.string.vows_period_week
        CheckIn.MONTH -> R.string.vows_period_month
    }
