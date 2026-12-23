package dev.practicejournal.vows

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.practicejournal.R
import dev.practicejournal.components.dragTo
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme
import dev.practicejournal.components.vowName

/** How far the dragged vow lifts off the page. */
private val DraggedElevation = 6.dp

/**
 * The active vows, one card each, with a gap below every card. Dragging a card's handle moves
 * it, and letting go reports the new order through [onReorder]. Screen readers get 上移 and 下移
 * on the handle instead.
 */
@Composable
internal fun ActiveVows(
    vows: List<VowSummary>,
    onOpen: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onExtend: (VowSummary) -> Unit,
    onClose: (Long) -> Unit,
) {
    // The order on screen: the saved one, except while a drag is under way.
    var order by remember { mutableStateOf(vows) }
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    // Each card's height with the gap below it, so a swap moves by a whole slot.
    val heights = remember { mutableStateMapOf<Long, Int>() }
    LaunchedEffect(vows) {
        if (draggedId == null) order = vows
    }
    val haptics = LocalHapticFeedback.current
    // A drag outlives recompositions, so it reads the latest saved order and callback.
    val saved by rememberUpdatedState(vows)
    val latestOnReorder by rememberUpdatedState(onReorder)

    fun report(newOrder: List<VowSummary>) {
        val ids = newOrder.map { it.id }
        if (ids != saved.map { it.id }) latestOnReorder(ids)
    }

    fun dragBy(dy: Float) {
        val id = draggedId ?: return
        val position = dragTo(order.map { it.id }, id, dragOffset + dy, heights)
        if (position.order != order.map { it.id }) {
            val byId = order.associateBy { it.id }
            order = position.order.map { byId.getValue(it) }
        }
        dragOffset = position.offset
    }

    fun endDrag() {
        draggedId = null
        dragOffset = 0f
        report(order)
    }

    Column {
        order.forEachIndexed { i, vow ->
            key(vow.id) {
                val dragged = vow.id == draggedId
                Box(
                    Modifier
                        .onSizeChanged { heights[vow.id] = it.height }
                        .zIndex(if (dragged) 1f else 0f)
                        .graphicsLayer { translationY = if (dragged) dragOffset else 0f }
                        .padding(bottom = AppTheme.spacing.m),
                ) {
                    VowCard(
                        vow = vow,
                        onClick = { onOpen(vow.id) },
                        onExtend = { onExtend(vow) },
                        onClose = { onClose(vow.id) },
                        modifier = if (dragged) Modifier.shadow(DraggedElevation, AppTheme.shapes.card) else Modifier,
                    ) {
                        DragHandle(
                            name = vowName(vow),
                            moveUp = if (i > 0) ({ report(order.moved(i, i - 1)) }) else null,
                            moveDown = if (i < order.lastIndex) ({ report(order.moved(i, i + 1)) }) else null,
                            onDragStart = {
                                draggedId = vow.id
                                dragOffset = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = ::dragBy,
                            onDragEnd = ::endDrag,
                        )
                    }
                }
            }
        }
    }
}

private fun List<VowSummary>.moved(from: Int, to: Int): List<VowSummary> =
    toMutableList().apply { add(to, removeAt(from)) }

/** ≡ at the end of a card's top row. */
@Composable
private fun DragHandle(
    name: String,
    moveUp: (() -> Unit)?,
    moveDown: (() -> Unit)?,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    // The drag gesture outlives recompositions, so it calls whatever the latest callbacks are.
    val latestDragStart by rememberUpdatedState(onDragStart)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestDragEnd by rememberUpdatedState(onDragEnd)
    val handleLabel = stringResource(R.string.vows_drag_handle, name)
    val upLabel = stringResource(R.string.vows_move_up)
    val downLabel = stringResource(R.string.vows_move_down)
    Box(
        Modifier
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { latestDragStart() },
                    onVerticalDrag = { change, dy ->
                        change.consume()
                        latestDrag(dy)
                    },
                    onDragEnd = { latestDragEnd() },
                    onDragCancel = { latestDragEnd() },
                )
            }
            .size(AppTheme.spacing.minTouchTarget)
            .semantics {
                contentDescription = handleLabel
                customActions = listOfNotNull(
                    moveUp?.let { CustomAccessibilityAction(upLabel) { it(); true } },
                    moveDown?.let { CustomAccessibilityAction(downLabel) { it(); true } },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_drag_handle), contentDescription = null, tint = AppTheme.colors.textSecondary)
    }
}
