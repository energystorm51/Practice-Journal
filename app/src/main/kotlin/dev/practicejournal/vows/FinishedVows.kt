package dev.practicejournal.vows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import dev.practicejournal.R
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.components.vowName

/** 已结束: the completed and closed vows, one row each in a single card, the latest first. */
@Composable
internal fun FinishedVows(vows: List<VowSummary>, onOpen: (Long) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            stringResource(R.string.vows_finished),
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
                vows.forEachIndexed { i, vow ->
                    if (i > 0) HorizontalDivider(color = AppTheme.colors.border)
                    FinishedRow(vow, onClick = { onOpen(vow.id) })
                }
            }
        }
    }
}

@Composable
private fun FinishedRow(vow: VowSummary, onClick: () -> Unit) {
    val spacing = AppTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.l, vertical = spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            vowName(vow),
            style = AppTheme.type.body,
            color = AppTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = spacing.s),
        )
        if (vow.status == VowStatus.COMPLETED) {
            Chip(
                stringResource(R.string.vows_finished_completed, vow.done, vow.total),
                text = AppTheme.colors.accentText,
                fill = AppTheme.colors.accentContainer,
            )
        } else {
            Chip(
                stringResource(R.string.vows_finished_closed, vow.done, vow.total),
                text = AppTheme.colors.textSecondary,
                fill = AppTheme.colors.background,
            )
        }
    }
}
