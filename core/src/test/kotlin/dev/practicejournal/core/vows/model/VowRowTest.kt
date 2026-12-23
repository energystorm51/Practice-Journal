package dev.practicejournal.core.vows.model

import dev.practicejournal.core.goals.model.PracticeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A weekly vow asking 10 this week, with 4 earlier in the week and 3 today. */
class VowRowTest {

    private val row = VowRow(
        id = 1, type = PracticeType.BAIHUA, name = null, checkIn = CheckIn.WEEK, count = 3, amount = 10,
        periodProgress = 7, met = false, done = 107, total = 1000, expired = false,
    )

    @Test fun `typing more meets the period once it reaches the amount`() {
        val typed = row.withCount(6)
        assertEquals(6, typed.count)
        assertEquals(10, typed.periodProgress)
        assertEquals(110, typed.done)
        assertTrue(typed.met)
    }

    @Test fun `typing less takes it away again`() {
        val typed = row.copy(count = 6, periodProgress = 10, done = 110, met = true).withCount(5)
        assertEquals(9, typed.periodProgress)
        assertEquals(109, typed.done)
        assertFalse(typed.met)
    }

    @Test fun `an amount of 0 is met whatever is typed`() = assertTrue(row.copy(amount = 0).withCount(0).met)

    @Test fun `the same count leaves the row as it was`() = assertEquals(row, row.withCount(3))
}
