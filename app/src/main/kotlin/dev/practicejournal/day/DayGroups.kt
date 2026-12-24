package dev.practicejournal.day

import dev.practicejournal.core.days.model.GoalDay
import dev.practicejournal.core.days.model.GoalGroup
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.VowRow

/** One row of a type group on the day screen: a goal or a vow. */
sealed interface DayRow {
    val key: RowKey

    data class Goal(val goal: GoalDay) : DayRow {
        override val key: RowKey get() = RowKey.Goal(goal.goalId)
    }

    data class Vow(val row: VowRow) : DayRow {
        override val key: RowKey get() = RowKey.Vow(row.id)
    }
}

/** One type's rows on a day: its goals in their 功课 order, then its vows in their 许愿 order. */
data class DayGroup(val type: PracticeType, val rows: List<DayRow>)

/**
 * The day's goals and vows grouped by type, in type order. A type gets a group only when it has
 * a row that day, so 忏悔 and 其他 can hold vows alone.
 */
internal fun dayGroups(goals: List<GoalGroup>, vows: List<VowRow>): List<DayGroup> {
    val goalsByType = goals.associate { it.type to it.goals }
    val vowsByType = vows.groupBy { it.type }
    return PracticeType.entries.mapNotNull { type ->
        val rows = goalsByType[type].orEmpty().map { DayRow.Goal(it) } + vowsByType[type].orEmpty().map { DayRow.Vow(it) }
        rows.takeIf { it.isNotEmpty() }?.let { DayGroup(type, it) }
    }
}
