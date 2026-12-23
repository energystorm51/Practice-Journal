package dev.practicejournal.vows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.practicejournal.R
import dev.practicejournal.components.ReportSheetOpen
import dev.practicejournal.components.dateNumeric
import dev.practicejournal.components.unitRes
import dev.practicejournal.core.vows.model.PeriodState
import dev.practicejournal.core.vows.model.VowDetail
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.theme.textButtonColors
import kotlinx.coroutines.flow.first
import dev.practicejournal.components.vowName

private const val BAR_KEY = "bar"
private const val TITLE_KEY = "title"
private const val SUMMARY_KEY = "summary"
private const val PERIODS_KEY = "periods"

/** The list items above the periods, in order; each period's key is its start date. */
private val HeaderKeys = listOf(BAR_KEY, TITLE_KEY, SUMMARY_KEY, PERIODS_KEY)

/** A vow's page: what's been done, every period, and 修改 / 结束许愿 while it's still going. */
@Composable
fun VowDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSheetOpen: (Boolean) -> Unit = {},
    viewModel: VowDetailViewModel = viewModel(factory = VowDetailViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheet = viewModel.sheet
    ReportSheetOpen(state.sheet != null, onSheetOpen)
    LaunchedEffect(state.closed) { if (state.closed) onBack() }
    val detail = state.detail
    if (detail == null) {
        if (!state.loading) LaunchedEffect(Unit) { onBack() }
        return
    }
    val vow = detail.summary
    val list = rememberLazyListState()
    // A long vow opens at the period holding today, once.
    var scrolled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(detail) {
        if (scrolled) return@LaunchedEffect
        scrolled = true
        val current = detail.periods.firstOrNull { it.state == PeriodState.CURRENT }?.start ?: return@LaunchedEffect
        // Every item's key, in the order the list draws them, to find the current period's place.
        val keys = HeaderKeys + detail.periods.map { it.start }
        // Wait for the first layout, so what's on screen is known.
        snapshotFlow { list.layoutInfo.totalItemsCount }.first { it > 0 }
        if (list.layoutInfo.visibleItemsInfo.none { it.key == current }) {
            // One row of the period before it stays in view above, for context.
            list.scrollToItem((keys.indexOf(current) - 1).coerceAtLeast(0))
        }
    }

    LazyColumn(
        modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(start = AppTheme.spacing.screenEdge, end = AppTheme.spacing.screenEdge, bottom = AppTheme.spacing.xl),
    ) {
        item(key = BAR_KEY) { TopBar(onBack = onBack, onEdit = if (state.finished) null else ({ sheet.openEdit(vow) })) }
        item(key = TITLE_KEY) {
            Text(
                vowName(vow),
                style = AppTheme.type.titleDate,
                color = AppTheme.colors.textPrimary,
                modifier = Modifier.padding(vertical = AppTheme.spacing.m),
            )
        }
        item(key = SUMMARY_KEY) { SummaryCard(vow) }
        item(key = PERIODS_KEY) {
            Text(
                stringResource(R.string.vows_periods),
                style = AppTheme.type.label,
                color = AppTheme.colors.textSecondary,
                modifier = Modifier.padding(top = AppTheme.spacing.xl, bottom = AppTheme.spacing.s),
            )
        }
        itemsIndexed(detail.periods, key = { _, period -> period.start }) { i, period ->
            VowPeriodRow(period, vow.checkIn, first = i == 0, last = i == detail.periods.lastIndex)
        }
        if (!state.finished) {
            item {
                OutlinedButton(
                    onClick = viewModel::onClose,
                    shape = AppTheme.shapes.pill,
                    border = BorderStroke(DividerDefaults.Thickness, AppTheme.colors.warning),
                    modifier = Modifier.fillMaxWidth().padding(top = AppTheme.spacing.xl),
                ) {
                    Text(stringResource(R.string.vows_close), color = AppTheme.colors.warning)
                }
            }
        }
    }

    if (state.confirmClose) CloseVowDialog(onConfirm = viewModel::onCloseConfirm, onDismiss = viewModel::onCloseCancel)
    VowSheet(state.sheet, sheet)
}

/** "‹ 许愿" back to the list on the left; 修改 on the right while the vow can still change. */
@Composable
private fun TopBar(onBack: () -> Unit, onEdit: (() -> Unit)?) {
    val tint = AppTheme.colors.accentText
    Row(
        Modifier.fillMaxWidth().padding(top = AppTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier
                .clip(AppTheme.shapes.pill)
                .clickable(role = Role.Button, onClick = onBack)
                .heightIn(min = AppTheme.spacing.minTouchTarget)
                .padding(end = AppTheme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = null, tint = tint)
            Text(stringResource(R.string.vows_title), style = AppTheme.type.label, color = tint)
        }
        if (onEdit != null) {
            TextButton(onClick = onEdit, colors = textButtonColors()) { Text(stringResource(R.string.vows_edit)) }
        }
    }
}

/** Done so far against the total, then the dates, or how it finished. */
@Composable
private fun SummaryCard(vow: VowSummary) {
    val spacing = AppTheme.spacing
    Surface(
        shape = AppTheme.shapes.card,
        color = AppTheme.colors.surface,
        border = BorderStroke(DividerDefaults.Thickness, AppTheme.colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(spacing.l), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(vow.done.toString(), style = AppTheme.type.displayMonth, color = AppTheme.colors.textPrimary)
                Text(
                    stringResource(R.string.vows_detail_of_total, vow.total, stringResource(vow.type.unitRes)),
                    style = AppTheme.type.label,
                    color = AppTheme.colors.textSecondary,
                    modifier = Modifier.padding(start = spacing.xs, bottom = spacing.xs),
                )
            }
            ProgressBar(fraction = if (vow.total > 0) vow.done.toFloat() / vow.total else 0f)
            when (vow.status) {
                VowStatus.COMPLETED -> Chip(
                    stringResource(R.string.vows_status_completed),
                    text = AppTheme.colors.accentText,
                    fill = AppTheme.colors.accentContainer,
                )
                VowStatus.CLOSED -> Chip(
                    stringResource(R.string.vows_status_closed),
                    text = AppTheme.colors.textSecondary,
                    fill = AppTheme.colors.background,
                )
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pluralStringResource(
                            R.plurals.vows_detail_span,
                            vow.daysLeft,
                            dateNumeric(vow.startDate),
                            dateNumeric(vow.endDate),
                            vow.daysLeft,
                            stringResource(vow.checkIn.everyRes),
                        ),
                        style = AppTheme.type.label,
                        color = AppTheme.colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    if (vow.status == VowStatus.EXPIRED) {
                        Chip(stringResource(R.string.vows_expired), text = AppTheme.colors.warning, fill = AppTheme.colors.warningContainer)
                    }
                }
            }
        }
    }
}
