package dev.practicejournal.vows

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.practicejournal.R
import dev.practicejournal.theme.AppTheme

private val DashedOutline = 1.5.dp
private val Dash = 6.dp

/** 许愿: the active vows, each a card, then + 许愿. */
@Composable
fun VowsScreen(
    modifier: Modifier = Modifier,
    onOpen: (Long) -> Unit = {},
    onAdd: () -> Unit = {},
    viewModel: VowsViewModel = viewModel(factory = VowsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    VowsContent(state, onOpen = onOpen, onAdd = onAdd, modifier = modifier)
}

@Composable
private fun VowsContent(state: VowsUiState, onOpen: (Long) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = AppTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = spacing.screenEdge, end = spacing.screenEdge, bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Text(
            stringResource(R.string.vows_title),
            style = AppTheme.type.displayMonth,
            color = AppTheme.colors.textPrimary,
            modifier = Modifier.padding(top = spacing.l, bottom = spacing.l - spacing.m),
        )
        if (state.loading) return@Column
        state.active.forEach { vow -> VowCard(vow, onClick = { onOpen(vow.id) }) }
        if (state.isEmpty) {
            Text(
                stringResource(R.string.vows_empty),
                style = AppTheme.type.body,
                color = AppTheme.colors.textSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = spacing.l),
            )
        }
        AddVowButton(onAdd)
    }
}

/** + 许愿: a dashed outline, so it reads as a place for a new card. */
@Composable
private fun AddVowButton(onClick: () -> Unit) {
    val shape = AppTheme.shapes.card
    val outline = AppTheme.colors.accent
    Surface(
        onClick = onClick,
        shape = shape,
        color = AppTheme.colors.background,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppTheme.spacing.minTouchTarget)
            .drawWithContent {
                drawContent()
                val dash = Dash.toPx()
                drawOutline(
                    shape.createOutline(size, layoutDirection, this),
                    color = outline,
                    style = Stroke(DashedOutline.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                )
            },
    ) {
        Text(
            stringResource(R.string.vows_add),
            style = AppTheme.type.body,
            color = AppTheme.colors.accentText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(AppTheme.spacing.m),
        )
    }
}
