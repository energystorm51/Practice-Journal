package dev.practicejournal.day

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A weekly vow asking 10 this week, with 4 earlier in the week and 3 today. */
class VowPreviewTest {

    private val row = VowRow(
        id = 1, type = PracticeType.BAIHUA, name = null, checkIn = CheckIn.WEEK, count = 3, amount = 10,
        periodProgress = 7, met = false, done = 107, total = 1000, expired = false,
    )

    @Test fun `typing more meets the period once it reaches the amount`() {
        val typed = row.withCount(6)
        assertEquals(10, typed.periodProgress)
        assertEquals(110, typed.done)
        assertTrue(typed.met)
    }

    @Test fun `typing less takes it away again`() = assertFalse(row.copy(count = 6, periodProgress = 10, met = true).withCount(5).met)

    @Test fun `an amount of 0 is met whatever is typed`() = assertTrue(row.copy(amount = 0).withCount(0).met)
}
