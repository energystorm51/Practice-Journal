package dev.practicejournal.day

import dev.practicejournal.core.days.model.GoalDay
import dev.practicejournal.core.days.model.GoalGroup
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.goals.model.PracticeType.BAIHUA
import dev.practicejournal.core.goals.model.PracticeType.CHANHUI
import dev.practicejournal.core.goals.model.PracticeType.NIANJING
import dev.practicejournal.core.goals.model.PracticeType.OTHER
import dev.practicejournal.core.goals.model.PracticeType.XIAOFANGZI
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowRow
import org.junit.Assert.assertEquals
import org.junit.Test

/** The day screen's type groups: each type's goals, then its vows, in type order. */
class DayGroupsTest {

    private fun goal(id: Long, type: PracticeType) = GoalDay(id, type, "功课$id", 1, 0, false)

    private fun vow(id: Long, type: PracticeType) = VowRow(
        id = id, type = type, name = "愿$id", checkIn = CheckIn.DAY, count = 0, amount = 1,
        periodProgress = 0, met = false, done = 0, total = 10, expired = false,
    )

    private fun List<DayGroup>.shape() = map { group -> group.type to group.rows.map { it.key } }

    @Test fun `goals come first in a type, then its vows, each in their own order`() {
        val groups = dayGroups(
            listOf(GoalGroup(NIANJING, listOf(goal(2, NIANJING), goal(1, NIANJING)))),
            listOf(vow(9, NIANJING), vow(8, NIANJING)),
        )
        assertEquals(
            listOf(NIANJING to listOf(RowKey.Goal(2), RowKey.Goal(1), RowKey.Vow(9), RowKey.Vow(8))),
            groups.shape(),
        )
    }

    @Test fun `types follow the type order, and a type with only vows gets its own group`() {
        val groups = dayGroups(
            listOf(GoalGroup(BAIHUA, listOf(goal(3, BAIHUA))), GoalGroup(NIANJING, listOf(goal(1, NIANJING)))),
            listOf(vow(7, OTHER), vow(6, CHANHUI), vow(5, BAIHUA)),
        )
        assertEquals(
            listOf(
                NIANJING to listOf(RowKey.Goal(1)),
                BAIHUA to listOf(RowKey.Goal(3), RowKey.Vow(5)),
                CHANHUI to listOf(RowKey.Vow(6)),
                OTHER to listOf(RowKey.Vow(7)),
            ),
            groups.shape(),
        )
        assertEquals("a type with nothing that day has no group", false, groups.any { it.type == XIAOFANGZI })
    }
}
