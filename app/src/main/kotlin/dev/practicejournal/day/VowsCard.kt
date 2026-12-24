package dev.practicejournal.day

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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

/** 许愿: the day's vows under its goals, each a row like a goal's, in one card. */
@Composable
internal fun VowsCard(
    rows: List<VowRow>,
    drafts: Map<RowKey, String>?,
    quick: QuickEdit?,
    canQuickEdit: Boolean,
    onDraftTyped: (RowKey, String) -> Unit,
    onTick: (RowKey) -> Unit,
    onUntick: (RowKey) -> Unit,
    onDone: () -> Unit,
    onQuickEdit: (RowKey) -> Unit,
    onQuickTyped: (String) -> Unit,
    onQuickSave: () -> Unit,
    onQuickUndo: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.day_vows),
            style = AppTheme.type.label,
            color = AppTheme.colors.textSecondary,
            modifier = Modifier.padding(bottom = AppTheme.spacing.s),
        )
        Surface(
            shape = AppTheme.shapes.card,
            color = AppTheme.colors.surface,
            border = BorderStroke(DividerDefaults.Thickness, AppTheme.colors.border),
        ) {
            Column {
                rows.forEachIndexed { i, row ->
                    if (i > 0) HorizontalDivider(color = AppTheme.colors.border)
                    val key = RowKey.Vow(row.id)
                    val open = quick?.takeIf { it.key == key }
                    VowCountRow(
                        row = row,
                        draft = open?.draft ?: drafts?.get(key),
                        onDraftTyped = { if (open != null) onQuickTyped(it) else onDraftTyped(key, it) },
                        onTick = { onTick(key) },
                        onUntick = { onUntick(key) },
                        onDone = if (open != null) onQuickSave else onDone,
                        undoTo = open?.saved,
                        onUndo = onQuickUndo,
                        onDoubleTap = if (canQuickEdit) ({ onQuickEdit(key) }) else null,
                        locked = quick != null,
                        modifier = Modifier
                            .then(if (open != null) Modifier.background(AppTheme.colors.background) else Modifier)
                            .padding(horizontal = AppTheme.spacing.l, vertical = AppTheme.spacing.s),
                    )
                }
            }
        }
    }
}

/**
 * One vow on the day. A daily vow reads like a goal: the day's count against its amount. A weekly
 * or monthly one shows the day's count, and its checkbox follows the whole period: it stays ticked
 * after a 0 here if earlier days already met the period. An amount of 0 is met from the start.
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
        target = row.amount,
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
        suffix = if (row.checkIn == CheckIn.DAY) stringResource(R.string.day_of_target, row.amount, unit) else unit,
        caption = if (row.checkIn == CheckIn.DAY && !row.expired) null else ({ VowCaption(row) }),
        maxDigits = VowCountDigits,
    )
}

/**
 * 本周 7 / 10 · 已到期, in small grey type with 已到期 in warning red. A daily row's period is the
 * day itself, so it shows only 已到期, and has no caption at all until then.
 */
@Composable
private fun VowCaption(row: VowRow) {
    val separator = stringResource(R.string.vows_row_separator)
    val period = when (row.checkIn) {
        CheckIn.DAY -> null
        CheckIn.WEEK -> R.string.vows_period_week
        CheckIn.MONTH -> R.string.vows_period_month
    }?.let { stringResource(R.string.vows_row_period, stringResource(it), row.periodProgress, row.amount) }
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
