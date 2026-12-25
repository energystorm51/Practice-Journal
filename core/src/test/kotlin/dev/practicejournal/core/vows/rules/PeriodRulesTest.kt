package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    private fun assertWeights(expected: List<Fraction>, actual: List<Period>) =
        assertEquals(expected, actual.map { it.weight })

    private val full = Fraction.of(1)

    @Test fun `every date is its own period by day`() {
        val result = periods(CheckIn.DAY, Anchor.START, d("2026-12-22"), d("2027-12-21"))
        assertEquals(365, result.size)
        assertTrue(result.all { it.start == it.end })
        assertEquals(d("2026-12-22"), result.first().start)
        assertEquals(d("2027-12-21"), result.last().end)
        assertWeights(List(365) { full }, result)
    }

    @Test fun `the anchor makes no difference by day`() = assertEquals(
        periods(CheckIn.DAY, Anchor.START, d("2026-12-22"), d("2027-01-05")),
        periods(CheckIn.DAY, Anchor.END, d("2026-12-22"), d("2027-01-05")),
    )

    @Test fun `weeks from the start begin on the start's weekday`() {
        val result = periods(CheckIn.WEEK, Anchor.START, d("2026-12-23"), d("2027-01-19"))
        assertEquals(4, result.size)
        assertTrue(result.all { it.start.dayOfWeek == DayOfWeek.WEDNESDAY })
        assertTrue(result.all { it.end.dayOfWeek == DayOfWeek.TUESDAY })
        assertWeights(List(4) { full }, result)
    }

    @Test fun `months from the start that fit exactly are all full`() {
        val result = periods(CheckIn.MONTH, Anchor.START, d("2026-12-21"), d("2027-06-20"))
        assertEquals(
            listOf("2027-01-20", "2027-02-20", "2027-03-20", "2027-04-20", "2027-05-20", "2027-06-20").map(::d),
            result.map { it.end },
        )
        assertEquals(d("2026-12-21"), result.first().start)
        assertWeights(List(6) { full }, result)
    }

    @Test fun `months counted back from the end date`() {
        val result = periods(CheckIn.MONTH, Anchor.END, d("2026-12-21"), d("2027-06-30"))
        assertEquals(
            listOf("2026-12-21", "2026-12-31", "2027-01-31", "2027-03-01", "2027-03-31", "2027-05-01", "2027-05-31")
                .map(::d),
            result.map { it.start },
        )
        assertEquals(
            listOf("2026-12-30", "2027-01-30", "2027-02-28", "2027-03-30", "2027-04-30", "2027-05-30", "2027-06-30")
                .map(::d),
            result.map { it.end },
        )
        assertWeights(listOf(Fraction.of(10, 30)) + List(6) { full }, result)
    }

    @Test fun `a short month doesn't shift the months after it`() {
        val result = periods(CheckIn.MONTH, Anchor.START, d("2027-01-31"), d("2027-04-29"))
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31").map(::d), result.map { it.start })
        assertWeights(List(3) { full }, result)
    }

    @Test fun `the last month from the start is cut at the end date`() {
        val result = periods(CheckIn.MONTH, Anchor.START, d("2026-12-22"), d("2027-03-31"))
        assertEquals(4, result.size)
        assertEquals(d("2027-03-22"), result.last().start)
        assertEquals(d("2027-03-31"), result.last().end)
        assertWeights(listOf(full, full, full, Fraction.of(10, 31)), result)
    }

    @Test fun `a span shorter than a week is one partial period`() {
        Anchor.entries.forEach { anchor ->
            val result = periods(CheckIn.WEEK, anchor, d("2026-12-23"), d("2026-12-25"))
            assertEquals(d("2026-12-23"), result.single().start)
            assertEquals(d("2026-12-25"), result.single().end)
            assertEquals(3, result.single().days)
            assertEquals(7, result.single().fullDays)
            assertTrue(result.single().isPartial)
        }
    }

    @Test fun `weeks counted back from the end date`() {
        val result = periods(CheckIn.WEEK, Anchor.END, d("2026-12-23"), d("2027-01-16"))
        assertEquals(listOf("2026-12-23", "2026-12-27", "2027-01-03", "2027-01-10").map(::d), result.map { it.start })
        assertEquals(listOf("2026-12-26", "2027-01-02", "2027-01-09", "2027-01-16").map(::d), result.map { it.end })
        assertEquals(listOf(4, 7, 7, 7), result.map { it.days })
        assertEquals(List(4) { 7 }, result.map { it.fullDays })
        assertEquals(listOf(true, false, false, false), result.map { it.isPartial })
    }

    @Test fun `a span that ends before it starts has no periods`() {
        CheckIn.entries.forEach { checkIn ->
            Anchor.entries.forEach { anchor ->
                assertTrue(periods(checkIn, anchor, d("2026-12-23"), d("2026-12-22")).isEmpty())
            }
        }
    }

    @Test fun `overdue periods run on from the day after the end date`() = assertEquals(
        listOf(
            Period(d("2027-07-01"), d("2027-07-31"), 31, 31),
            Period(d("2027-08-01"), d("2027-08-31"), 31, 31),
        ),
        overduePeriods(CheckIn.MONTH, d("2027-06-30")).take(2).toList(),
    )

    @Test fun `an overdue month follows on from the end date`() = assertEquals(
        Period(d("2027-07-01"), d("2027-07-31"), 31, 31),
        overduePeriod(CheckIn.MONTH, d("2027-06-30"), d("2027-07-05")),
    )

    @Test fun `an overdue week follows on from the end date`() = assertEquals(
        Period(d("2026-12-30"), d("2027-01-05"), 7, 7),
        overduePeriod(CheckIn.WEEK, d("2026-12-29"), d("2026-12-31")),
    )

    @Test fun `a later overdue week`() = assertEquals(
        Period(d("2027-01-06"), d("2027-01-12"), 7, 7),
        overduePeriod(CheckIn.WEEK, d("2026-12-29"), d("2027-01-07")),
    )

    @Test fun `an overdue day is that day`() = assertEquals(
        Period(d("2027-01-03"), d("2027-01-03"), 1, 1),
        overduePeriod(CheckIn.DAY, d("2026-12-29"), d("2027-01-03")),
    )

    @Test fun `nothing is overdue on the end date`() {
        assertThrows(IllegalArgumentException::class.java) {
            overduePeriod(CheckIn.WEEK, d("2026-12-29"), d("2026-12-29"))
        }
    }

    @Test fun `codes read back`() {
        CheckIn.entries.forEach { assertEquals(it, CheckIn.fromCode(it.code)) }
        Anchor.entries.forEach { assertEquals(it, Anchor.fromCode(it.code)) }
    }

    @Test fun `years from the start that fit exactly are all full`() {
        val result = periods(CheckIn.YEAR, Anchor.START, d("2026-12-21"), d("2029-12-20"))
        assertEquals(listOf("2026-12-21", "2027-12-21", "2028-12-21").map(::d), result.map { it.start })
        assertEquals(listOf("2027-12-20", "2028-12-20", "2029-12-20").map(::d), result.map { it.end })
        assertEquals(listOf(365, 366, 365), result.map { it.fullDays })
        assertWeights(List(3) { full }, result)
    }

    @Test fun `years counted back from the end date, the first cut short and weighed by its year's days`() {
        val result = periods(CheckIn.YEAR, Anchor.END, d("2027-03-01"), d("2028-12-31"))
        assertEquals(listOf("2027-03-01", "2028-01-01").map(::d), result.map { it.start })
        assertEquals(listOf("2027-12-31", "2028-12-31").map(::d), result.map { it.end })
        assertWeights(listOf(Fraction.of(306, 365), full), result)
    }

    @Test fun `a year from 29 February falls back to the 28th, and leap years come back to the 29th`() {
        val result = periods(CheckIn.YEAR, Anchor.START, d("2028-02-29"), d("2032-02-28"))
        assertEquals(listOf("2028-02-29", "2029-02-28", "2030-02-28", "2031-02-28").map(::d), result.map { it.start })
        assertEquals(d("2032-02-28"), result.last().end)
        assertWeights(List(4) { full }, result)
        assertEquals(d("2032-02-29"), overduePeriod(CheckIn.YEAR, d("2032-02-28"), d("2032-03-01")).start)
    }

    @Test fun `the last year from the start is cut at the end date`() {
        val result = periods(CheckIn.YEAR, Anchor.START, d("2027-01-01"), d("2028-03-31"))
        assertEquals(listOf(full, Fraction.of(91, 366)), result.map { it.weight })
    }
}
