package dev.practicejournal.vows

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import dev.practicejournal.R
import dev.practicejournal.components.dateMonthDay
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.PeriodState
import dev.practicejournal.core.vows.model.VowPeriodView
import dev.practicejournal.theme.AppTheme

/**
 * One period in a vow's 每期 card. The rows are separate list items that together look like one
 * card: the first has the card's top corners, the last its bottom ones.
 */
@Composable
internal fun VowPeriodRow(period: VowPeriodView, checkIn: CheckIn, first: Boolean, last: Boolean) {
    val spacing = AppTheme.spacing
    Column(Modifier.fillMaxWidth().clip(cardPart(first, last)).background(AppTheme.colors.surface)) {
        if (!first) HorizontalDivider(color = AppTheme.colors.border)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = spacing.l, vertical = spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val current = period.state == PeriodState.CURRENT
            val range = if (period.start == period.end) {
                dateMonthDay(period.start)
            } else {
                stringResource(R.string.vows_period_range, dateMonthDay(period.start), dateMonthDay(period.end))
            }
            Text(
                if (current) stringResource(R.string.vows_period_current, range, stringResource(checkIn.periodRes)) else range,
                style = AppTheme.type.body,
                color = if (current) AppTheme.colors.textPrimary else AppTheme.colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            PeriodValue(period)
        }
    }
}

/**
 * What a period asked for and what was done: ✓ when met, in warning colours when it fell short.
 * A vow with no end date asks for nothing, so its periods show only what was done.
 */
@Composable
private fun PeriodValue(period: VowPeriodView) {
    val colors = AppTheme.colors
    val amount = period.amount
    if (amount == null) {
        val color = if (period.state == PeriodState.CURRENT) colors.textPrimary else colors.textSecondary
        Text(period.progress.toString(), style = AppTheme.type.body, color = color)
        return
    }
    val (text, color) = when {
        period.state == PeriodState.PLANNED -> stringResource(R.string.vows_period_planned, amount) to colors.textSecondary
        amount == 0 -> stringResource(R.string.vows_period_nothing) to colors.textSecondary
        period.state == PeriodState.CURRENT ->
            stringResource(R.string.vows_period_done, period.progress, amount) to colors.textPrimary
        period.progress >= amount ->
            stringResource(R.string.vows_period_met, period.progress, amount) to colors.accentText
        else -> stringResource(R.string.vows_period_done, period.progress, amount) to colors.warning
    }
    Text(text, style = AppTheme.type.body, color = color)
}

/** The part of the 每期 card a row is: top corners for the [first], bottom ones for the [last]. */
@Composable
internal fun cardPart(first: Boolean, last: Boolean): Shape {
    val card = AppTheme.shapes.card
    if (card !is CornerBasedShape) return card
    return when {
        first && last -> card
        first -> card.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
        last -> card.copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)
        else -> RectangleShape
    }
}

/** 今天 / 本周 / 本月 / 本年. */
internal val CheckIn.periodRes: Int
    get() = when (this) {
        CheckIn.DAY -> R.string.vows_period_today
        CheckIn.WEEK -> R.string.vows_period_week
        CheckIn.MONTH -> R.string.vows_period_month
        CheckIn.YEAR -> R.string.vows_period_year
    }
