package dev.practicejournal.vows

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.practicejournal.R
import dev.practicejournal.components.DragHandle
import dev.practicejournal.components.TypeGroupHeader
import dev.practicejournal.components.dragItem
import dev.practicejournal.components.rememberDragOrder
import dev.practicejournal.components.vowName
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme

/** How far the dragged vow lifts off the page. */
private val DraggedElevation = 6.dp

/**
 * The active vows grouped by type, as on 功课: a header per type, then one card per vow with a
 * gap below every card, and a wider gap before the next type. Dragging a card's handle moves it
 * within its type, and letting go reports that type's new order through [onReorder]. Screen
 * readers get 上移 and 下移 on the handle instead.
 */
@Composable
internal fun ActiveVows(
    groups: List<VowGroup>,
    onOpen: (Long) -> Unit,
    onReorder: (PracticeType, List<Long>) -> Unit,
    onExtend: (VowSummary) -> Unit,
    onClose: (Long) -> Unit,
) {
    Column {
        groups.forEachIndexed { i, group ->
            key(group.type) {
                // The last card's own gap and this make the wider gap between types.
                val gap = if (i > 0) Modifier.padding(top = AppTheme.spacing.l - AppTheme.spacing.m) else Modifier
                Column(gap) {
                    TypeGroupHeader(group.type)
                    VowGroupCards(group, onOpen, onReorder, onExtend, onClose)
                }
            }
        }
    }
}

@Composable
private fun VowGroupCards(
    group: VowGroup,
    onOpen: (Long) -> Unit,
    onReorder: (PracticeType, List<Long>) -> Unit,
    onExtend: (VowSummary) -> Unit,
    onClose: (Long) -> Unit,
) {
    val drag = rememberDragOrder(group.vows, idOf = { it.id }, onReorder = { ids -> onReorder(group.type, ids) })
    Column {
        val order = drag.order
        order.forEachIndexed { i, vow ->
            key(vow.id) {
                val dragged = vow.id == drag.draggedId
                // The gap goes inside the measured box, so a swap moves the dragged card a whole slot.
                Box(Modifier.dragItem(drag, vow.id).padding(bottom = AppTheme.spacing.m)) {
                    VowCard(
                        vow = vow,
                        onClick = { onOpen(vow.id) },
                        onExtend = { onExtend(vow) },
                        onClose = { onClose(vow.id) },
                        modifier = if (dragged) Modifier.shadow(DraggedElevation, AppTheme.shapes.card) else Modifier,
                        handle = {
                            DragHandle(
                                label = stringResource(R.string.vows_drag_handle, vowName(vow)),
                                upLabel = stringResource(R.string.vows_move_up),
                                downLabel = stringResource(R.string.vows_move_down),
                                moveUp = if (i > 0) ({ drag.move(i, i - 1) }) else null,
                                moveDown = if (i < order.lastIndex) ({ drag.move(i, i + 1) }) else null,
                                onDragStart = { drag.start(vow.id) },
                                onDrag = drag::dragBy,
                                onDragEnd = drag::end,
                            )
                        },
                    )
                }
            }
        }
    }
}
