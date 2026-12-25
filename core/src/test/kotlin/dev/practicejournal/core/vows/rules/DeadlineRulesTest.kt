package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DeadlineRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    @Test fun `a vow's duration reads back in the largest unit that fits exactly`() {
        assertEquals(Deadline.Duration(1, DurationUnit.YEAR), durationOf(d("2026-12-01"), d("2027-11-30")))
        assertEquals(Deadline.Duration(14, DurationUnit.MONTH), durationOf(d("2026-12-01"), d("2028-01-31")))
        assertEquals(Deadline.Duration(4, DurationUnit.WEEK), durationOf(d("2026-11-30"), d("2026-12-27")))
        assertEquals(Deadline.Duration(10, DurationUnit.DAY), durationOf(d("2026-12-01"), d("2026-12-10")))
    }

    @Test fun `every duration it reads back comes to the same end date`() {
        val start = d("2027-01-31")
        listOf("2027-02-27", "2027-02-28", "2027-03-30", "2028-01-30", "2027-01-31").map(::d).forEach { end ->
            assertEquals(end, endDateOf(start, durationOf(start, end)))
        }
    }
}
