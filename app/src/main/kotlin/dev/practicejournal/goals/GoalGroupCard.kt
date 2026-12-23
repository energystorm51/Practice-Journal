package dev.practicejournal.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.practicejournal.R
import dev.practicejournal.components.DragHandle
import dev.practicejournal.components.dragItem
import dev.practicejournal.components.nameRes
import dev.practicejournal.components.rememberDragOrder
import dev.practicejournal.components.unitRes
import dev.practicejournal.core.goals.model.Goal
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.theme.AppTheme

internal fun dragHandleTag(goalId: Long) = "goal_drag_handle_$goalId"

/** How far the dragged goal lifts off the card. */
private val DraggedElevation = 6.dp

/**
 * One type's goals in 功课 (spec §4.4). Tapping a goal opens it; dragging its handle moves it
 * within the card, and letting go reports the new order through [onReorder]. Screen readers get
 * 上移 and 下移 on the handle instead.
 */
@Composable
internal fun GoalGroupCard(
    group: GoalsGroup,
    onEdit: (Goal) -> Unit,
    onReorder: (PracticeType, List<Long>) -> Unit,
) {
    val drag = rememberDragOrder(group.goals, idOf = { it.id }, onReorder = { ids -> onReorder(group.type, ids) })
    Column {
        Text(
            stringResource(group.type.nameRes),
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
                val order = drag.order
                order.forEachIndexed { i, goal ->
                    key(goal.id) {
                        if (i > 0) HorizontalDivider(color = AppTheme.colors.border)
                        val dragged = goal.id == drag.draggedId
                        GoalRow(
                            goal = goal,
                            onClick = { onEdit(goal) },
                            moveUp = if (i > 0) ({ drag.move(i, i - 1) }) else null,
                            moveDown = if (i < order.lastIndex) ({ drag.move(i, i + 1) }) else null,
                            onDragStart = { drag.start(goal.id) },
                            onDrag = drag::dragBy,
                            onDragEnd = drag::end,
                            modifier = Modifier
                                .dragItem(drag, goal.id)
                                .then(if (dragged) Modifier.shadow(DraggedElevation, AppTheme.shapes.cell) else Modifier),
                        )
                    }
                }
            }
        }
    }
}

/** A goal: tap its name to open it; dragging the handle on the right reports the drag. */
@Composable
private fun GoalRow(
    goal: Goal,
    onClick: () -> Unit,
    moveUp: (() -> Unit)?,
    moveDown: (() -> Unit)?,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = AppTheme.colors.surface, modifier = modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = AppTheme.spacing.minTouchTarget)
                    .clickable(onClick = onClick)
                    .padding(start = AppTheme.spacing.l, top = AppTheme.spacing.m, bottom = AppTheme.spacing.m),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(goal.name, style = AppTheme.type.body, color = AppTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.goals_daily_target, goal.target, stringResource(goal.type.unitRes)),
                    style = AppTheme.type.label,
                    color = AppTheme.colors.textSecondary,
                )
            }
            DragHandle(
                label = stringResource(R.string.goals_drag_handle, goal.name),
                upLabel = stringResource(R.string.goals_move_up),
                downLabel = stringResource(R.string.goals_move_down),
                moveUp = moveUp,
                moveDown = moveDown,
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
                modifier = Modifier.testTag(dragHandleTag(goal.id)),
            )
        }
    }
}
