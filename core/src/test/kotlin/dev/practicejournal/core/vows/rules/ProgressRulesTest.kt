package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    private val week = Period(d("2027-01-04"), d("2027-01-10"), 7, 7)
    private val counts = mapOf(
        d("2027-01-03") to 100,
        d("2027-01-04") to 2,
        d("2027-01-06") to 3,
        d("2027-01-10") to 4,
        d("2027-01-11") to 100,
    )

    @Test fun `progress is what the period has up to a date`() {
        assertEquals(2, periodProgress(week, counts, d("2027-01-05")))
        assertEquals(5, periodProgress(week, counts, d("2027-01-06")))
        assertEquals(9, periodProgress(week, counts, d("2027-01-10")))
    }

    @Test fun `progress stops at the period's end`() =
        assertEquals(9, periodProgress(week, counts, d("2027-01-20")))

    @Test fun `met at exactly the amount`() {
        assertTrue(isMet(5, 5))
        assertFalse(isMet(5, 4))
    }

    @Test fun `an amount of nothing is met`() = assertTrue(isMet(0, 0))
}
