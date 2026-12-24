package dev.practicejournal.vows

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.goals.model.PracticeType.BAIHUA
import dev.practicejournal.core.goals.model.PracticeType.CHANHUI
import dev.practicejournal.core.goals.model.PracticeType.NIANJING
import dev.practicejournal.core.goals.model.PracticeType.OTHER
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class VowGroupTest {

    private val start = LocalDate.of(2026, 12, 1)

    private fun vow(id: Long, type: PracticeType) = VowSummary(
        id = id, type = type, name = null, total = 100, done = 0, startDate = start, endDate = start.plusDays(99),
        daysLeft = 77, checkIn = CheckIn.DAY, status = VowStatus.ACTIVE, current = null, latestTotal = 100,
        latestCarriedOver = 0, latestEndDate = start.plusDays(99), latestPeriodAmount = null, estimatedCompletion = null, anchor = Anchor.END,
    )

    @Test fun `groups follow the type order and keep the vows' own order inside`() {
        val active = listOf(vow(1, OTHER), vow(2, BAIHUA), vow(3, NIANJING), vow(4, BAIHUA), vow(5, CHANHUI))
        assertEquals(
            listOf(NIANJING to listOf(3L), BAIHUA to listOf(2L, 4L), CHANHUI to listOf(5L), OTHER to listOf(1L)),
            vowGroups(active).map { group -> group.type to group.vows.map { it.id } },
        )
    }

    @Test fun `no vows, no groups`() = assertEquals(emptyList<VowGroup>(), vowGroups(emptyList()))
}
