package dev.practicejournal.core.vows.model

import dev.practicejournal.core.goals.model.PracticeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Whether a day's rows, saved or still being typed, make it enhanced. */
class VowDayTest {

    private fun row(met: Boolean) = VowRow(
        id = 1, type = PracticeType.BAIHUA, name = null, checkIn = CheckIn.DAY, count = 0, amount = 1,
        periodProgress = if (met) 1 else 0, met = met, done = 0, total = 10, expired = false,
    )

    @Test fun `a lotus with every vow met is enhanced`() = assertTrue(isEnhancedDay(lotus = true, listOf(row(true), row(true))))

    @Test fun `one vow short isn't`() = assertFalse(isEnhancedDay(lotus = true, listOf(row(true), row(false))))

    @Test fun `every vow met without the lotus isn't`() = assertFalse(isEnhancedDay(lotus = false, listOf(row(true))))

    @Test fun `a lotus with no vows isn't`() = assertFalse(isEnhancedDay(lotus = true, emptyList()))

    @Test fun `a typed count that meets the last vow makes it enhanced`() =
        assertTrue(isEnhancedDay(lotus = true, listOf(row(true), row(false).withCount(1))))

    @Test fun `a vow with no end date never counts towards the rays`() {
        val open = row(false).copy(amount = null)
        assertTrue(isEnhancedDay(lotus = true, listOf(row(true), open)))
        assertFalse("only open vows", isEnhancedDay(lotus = true, listOf(open)))
    }

    @Test fun `typing into a vow with no end date moves its counts but never meets anything`() {
        val typed = row(false).copy(amount = null).withCount(5)
        assertEquals(5, typed.periodProgress)
        assertFalse(typed.met)
    }

    @Test fun `only a row with no amount just records`() {
        assertTrue(row(false).copy(amount = null).recordsOnly)
        assertFalse(row(false).recordsOnly)
    }
}
