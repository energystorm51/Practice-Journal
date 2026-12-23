package dev.practicejournal.components

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import dev.practicejournal.R
import dev.practicejournal.theme.AppTheme
import kotlin.math.abs

/** The order of a list during a drag, and how far the dragged item sits from its slot. */
internal data class DragPosition(val order: List<Long>, val offset: Float)

/**
 * Where [dragged] lands when it's [offset] px from its slot in [order]. It swaps
 * with a neighbour once it's more than halfway over it, by [heights] in px, and keeps the rest
 * of the offset. Exactly halfway doesn't swap: otherwise it would swap back and forth forever.
 */
internal fun dragTo(order: List<Long>, dragged: Long, offset: Float, heights: Map<Long, Int>): DragPosition {
    var list = order
    var rest = offset
    while (true) {
        val i = list.indexOf(dragged)
        val neighbour = when {
            i < 0 -> break
            rest > 0 && i < list.lastIndex -> i + 1
            rest < 0 && i > 0 -> i - 1
            else -> break
        }
        val step = heights[list[neighbour]]?.toFloat() ?: break
        // Each swap moves the offset towards 0 by more than half its size, so this ends.
        if (step <= 0f || abs(rest) <= step / 2) break
        list = list.toMutableList().apply { add(neighbour, removeAt(i)) }
        rest += if (neighbour > i) -step else step
    }
    return DragPosition(list, rest)
}

/**
 * A list put in order by dragging. [order] is what to draw: the saved items, except during a
 * drag and just after one, until the saved order catches up. Each item's view goes through
 * [Modifier.dragItem]; its handle is a [DragHandle].
 */
@Stable
class DragOrderState<T> internal constructor() {
    internal var saved: List<T> = emptyList()
    internal var idOf: (T) -> Long = { 0L }
    internal var onReorder: (List<Long>) -> Unit = {}

    /** The ids in the order being dragged into, or as dropped; null when the saved order stands. */
    private var shownIds by mutableStateOf<List<Long>?>(null)

    /** The saved ids when [shownIds] was set: once the saved order changes, it wins. */
    private var shownOver: List<Long>? = null

    var draggedId by mutableStateOf<Long?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set
    private val heights = mutableStateMapOf<Long, Int>()

    private val savedIds: List<Long> get() = saved.map(idOf)

    val order: List<T>
        get() {
            val ids = shownIds ?: return saved
            if (draggedId == null && savedIds != shownOver) return saved
            val byId = saved.associateBy(idOf)
            val shown = ids.mapNotNull { byId[it] }
            return if (shown.size == saved.size) shown else saved
        }

    internal fun measured(id: Long, height: Int) {
        heights[id] = height
    }

    fun start(id: Long) {
        shownOver = savedIds
        shownIds = order.map(idOf)
        draggedId = id
        offset = 0f
    }

    fun dragBy(dy: Float) {
        val id = draggedId ?: return
        val ids = shownIds ?: return
        val position = dragTo(ids, id, offset + dy, heights)
        if (position.order != ids) shownIds = position.order
        offset = position.offset
    }

    fun end() {
        draggedId = null
        offset = 0f
        shownIds?.let(::report)
    }

    /** 上移 / 下移 for screen readers: one place at a time, saved at once. */
    fun move(from: Int, to: Int) {
        val ids = order.map(idOf).toMutableList().apply { add(to, removeAt(from)) }
        shownOver = savedIds
        shownIds = ids
        report(ids)
    }

    private fun report(ids: List<Long>) {
        if (ids != savedIds) onReorder(ids)
    }
}

/** A [DragOrderState] for [items], reporting each new order of ids through [onReorder]. */
@Composable
fun <T> rememberDragOrder(items: List<T>, idOf: (T) -> Long, onReorder: (List<Long>) -> Unit): DragOrderState<T> {
    val state = remember { DragOrderState<T>() }
    // Plain fields, set on every composition, so the drag always reads the latest list and callback.
    state.saved = items
    state.idOf = idOf
    state.onReorder = onReorder
    return state
}

/** Measures an item for the drag, and lifts and moves it while it's the one being dragged. */
fun Modifier.dragItem(state: DragOrderState<*>, id: Long): Modifier {
    val dragged = state.draggedId == id
    return onSizeChanged { state.measured(id, it.height) }
        .zIndex(if (dragged) 1f else 0f)
        .graphicsLayer { translationY = if (state.draggedId == id) state.offset else 0f }
}

/**
 * ≡: dragging it moves its item, with a buzz as the drag starts. Screen readers get [upLabel]
 * and [downLabel] actions instead, where [moveUp] and [moveDown] are given.
 */
@Composable
fun DragHandle(
    label: String,
    upLabel: String,
    downLabel: String,
    moveUp: (() -> Unit)?,
    moveDown: (() -> Unit)?,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    // The drag gesture outlives recompositions, so it calls whatever the latest callbacks are.
    val latestDragStart by rememberUpdatedState(onDragStart)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestDragEnd by rememberUpdatedState(onDragEnd)
    Box(
        modifier
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        latestDragStart()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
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
                contentDescription = label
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
