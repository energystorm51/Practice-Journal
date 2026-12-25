package dev.practicejournal.day

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import dev.practicejournal.R
import dev.practicejournal.components.unitRes
import dev.practicejournal.components.vowName
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowLimits
import dev.practicejournal.core.vows.model.VowRow
import dev.practicejournal.theme.AppTheme

/** The most digits a vow's count can have: a whole period's amount can go on one day. */
private val VowCountDigits = VowLimits.MAX_TOTAL.toString().length

/**
 * One vow on the day. A daily vow reads like a goal: the day's count against its amount. A weekly
 * or monthly one shows the day's count, and its checkbox follows the whole period: it stays ticked
 * after a 0 here if earlier days already met the period. An amount of 0 is met from the start.
 * A vow with no end date asks for no amount, so its row is just the count and unit, with no
 * checkbox, and a weekly or monthly one notes what the period has so far. The 许愿 lamp after its
 * name tells it from a goal in the same type group.
 */
@Composable
internal fun VowCountRow(
    row: VowRow,
    draft: String?,
    onDraftTyped: (String) -> Unit,
    onTick: () -> Unit,
    onUntick: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    undoTo: Int? = null,
    onUndo: () -> Unit = {},
    onDoubleTap: (() -> Unit)? = null,
    locked: Boolean = false,
) {
    val unit = stringResource(row.type.unitRes)
    CountRow(
        name = vowName(row),
        type = row.type,
        count = row.count,
        target = row.amount ?: 0,
        done = row.met,
        draft = draft,
        onDraftTyped = onDraftTyped,
        onTick = onTick,
        onUntick = onUntick,
        onDone = onDone,
        modifier = modifier,
        undoTo = undoTo,
        onUndo = onUndo,
        onDoubleTap = onDoubleTap,
        locked = locked,
        suffix = row.amount?.takeIf { row.checkIn == CheckIn.DAY }?.let { stringResource(R.string.day_of_target, it, unit) } ?: unit,
        // A daily row's period is the day itself, and a vow with no check-in period has none.
        caption = if ((row.checkIn == null || row.checkIn == CheckIn.DAY) && !row.expired) null else ({ VowCaption(row) }),
        maxDigits = VowCountDigits,
        checkbox = !row.recordsOnly,
        nameMarker = { VowMarker() },
    )
}

/**
 * 本周 7 / 10 · 已到期, in small grey type with 已到期 in warning red; just 本周 7 when it asks for no amount. A daily row's period is the
 * day itself, so it shows only 已到期, and has no caption at all until then.
 */
@Composable
private fun VowCaption(row: VowRow) {
    val separator = stringResource(R.string.vows_row_separator)
    val period = when (row.checkIn) {
        null, CheckIn.DAY -> null
        CheckIn.WEEK -> R.string.vows_period_week
        CheckIn.MONTH -> R.string.vows_period_month
        CheckIn.YEAR -> R.string.vows_period_year
    }?.let { period ->
        val amount = row.amount
        if (amount == null) {
            stringResource(R.string.vows_row_period_open, stringResource(period), row.periodProgress)
        } else {
            stringResource(R.string.vows_row_period, stringResource(period), row.periodProgress, amount)
        }
    }
    val expired = stringResource(R.string.vows_expired)
    val warning = AppTheme.colors.warning
    val text = buildAnnotatedString {
        period?.let { append(it) }
        if (row.expired) {
            if (period != null) append(separator)
            withStyle(SpanStyle(color = warning)) { append(expired) }
        }
    }
    Text(text, style = AppTheme.type.label, color = AppTheme.colors.textSecondary)
}

/** The small 许愿 lamp after a vow's name; TalkBack reads it as 许愿. */
@Composable
private fun VowMarker() {
    Icon(
        painterResource(R.drawable.ic_tab_vows),
        contentDescription = stringResource(R.string.day_vow_marker),
        tint = AppTheme.colors.accentText,
        modifier = Modifier.size(VowMarkerSize),
    )
}

private val VowMarkerSize = 14.dp
