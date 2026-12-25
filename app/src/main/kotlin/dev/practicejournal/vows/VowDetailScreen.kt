package dev.practicejournal.vows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import dev.practicejournal.components.CircleIconButton
import dev.practicejournal.components.ReportSheetOpen
import dev.practicejournal.components.dateNumeric
import dev.practicejournal.components.unitRes
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowDetail
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.components.vowName

/** A vow's page: what's been done, every period, 修改 / 结束许愿 while it's still going, and 删除许愿. */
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
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = AppTheme.spacing.screenEdge, end = AppTheme.spacing.screenEdge, bottom = AppTheme.spacing.xl),
    ) {
        item { TopBar(onBack = onBack, onEdit = if (state.finished) null else ({ sheet.openEdit(vow) })) }
        item {
            Text(
                vowName(vow),
                style = AppTheme.type.titleDate,
                color = AppTheme.colors.textPrimary,
                modifier = Modifier.padding(vertical = AppTheme.spacing.m),
            )
        }
        item { SummaryCard(vow) }
        // A vow with no check-in period has no periods, so no 每期 card.
        vow.checkIn?.let { checkIn ->
            periodItems(state.periods, checkIn, onPrevious = viewModel::onPreviousPage, onNext = viewModel::onNextPage)
        }
        // Every vow, whatever its deadline or check-in, can be closed while running and deleted at any time.
        item { VowActions(finished = state.finished, onClose = viewModel::onClose, onDelete = viewModel::onDelete) }
    }

    if (state.confirmClose) CloseVowDialog(onConfirm = viewModel::onCloseConfirm, onDismiss = viewModel::onCloseCancel)
    if (state.confirmDelete) DeleteVowDialog(onConfirm = viewModel::onDeleteConfirm, onDismiss = viewModel::onDeleteCancel)
    VowSheet(state.sheet, sheet)
}

/** The 每期 heading and card, a page of periods at a time. */
private fun LazyListScope.periodItems(pages: PeriodPages, checkIn: CheckIn, onPrevious: () -> Unit, onNext: () -> Unit) {
    item {
        Text(
            stringResource(R.string.vows_periods),
            style = AppTheme.type.label,
            color = AppTheme.colors.textSecondary,
            modifier = Modifier.padding(top = AppTheme.spacing.xl, bottom = AppTheme.spacing.s),
        )
    }
    val footer = pages.count > 1
    itemsIndexed(pages.shown, key = { _, period -> period.start }) { i, period ->
        VowPeriodRow(period, checkIn, first = i == 0, last = !footer && i == pages.shown.lastIndex)
    }
    if (footer) item { PageFooter(pages, onPrevious = onPrevious, onNext = onNext) }
}

/** 结束许愿 while the vow runs, then 删除许愿, which on a finished vow's page is the only action. */
@Composable
private fun VowActions(finished: Boolean, onClose: () -> Unit, onDelete: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = AppTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
    ) {
        if (!finished) {
            OutlinedButton(
                onClick = onClose,
                shape = AppTheme.shapes.pill,
                border = BorderStroke(DividerDefaults.Thickness, AppTheme.colors.warning),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.vows_close), color = AppTheme.colors.warning)
            }
        }
        TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.vows_delete), color = AppTheme.colors.warning)
        }
    }
}

/** The 每期 card's last row while it has more than one page: ‹ page / pages ›. */
@Composable
private fun PageFooter(pages: PeriodPages, onPrevious: () -> Unit, onNext: () -> Unit) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxWidth().clip(cardPart(first = false, last = true)).background(colors.surface)) {
        HorizontalDivider(color = colors.border)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = AppTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            PageArrow(R.drawable.ic_chevron_left, stringResource(R.string.vows_periods_prev), pages.hasPrevious, onPrevious)
            Text(
                stringResource(R.string.vows_periods_page, pages.page + 1, pages.count),
                style = AppTheme.type.label,
                color = colors.textSecondary,
            )
            PageArrow(R.drawable.ic_chevron_right, stringResource(R.string.vows_periods_next), pages.hasNext, onNext)
        }
    }
}

@Composable
private fun PageArrow(icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(AppTheme.spacing.minTouchTarget)) {
        Icon(
            painterResource(icon),
            contentDescription = description,
            tint = if (enabled) AppTheme.colors.textPrimary else AppTheme.colors.textSecondary,
        )
    }
}

/** "‹ 许愿" back to the list on the left; ✎ (修改) on the right while the vow can still change. */
@Composable
internal fun TopBar(onBack: () -> Unit, onEdit: (() -> Unit)?) {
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
            // The same ✎ the day screen has at its top right.
            CircleIconButton(R.drawable.ic_edit, stringResource(R.string.vows_edit), onClick = onEdit)
        }
    }
}

/** Done so far against the total, then the dates, or how it finished. */
@Composable
internal fun SummaryCard(vow: VowSummary) {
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
                    val end = vow.endDate
                    val daysLeft = vow.daysLeft
                    val checkIn = vow.checkIn
                    Text(
                        if (checkIn == null) {
                            stringResource(R.string.vows_detail_span_open_plain, dateNumeric(vow.startDate))
                        } else if (end == null || daysLeft == null) {
                            stringResource(R.string.vows_detail_span_open, dateNumeric(vow.startDate), stringResource(checkIn.everyRes))
                        } else {
                            pluralStringResource(
                                R.plurals.vows_detail_span,
                                daysLeft,
                                dateNumeric(vow.startDate),
                                dateNumeric(end),
                                daysLeft,
                                stringResource(checkIn.everyRes),
                            )
                        },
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
