package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowEstimate
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class EstimateRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    private val oneYear = Deadline.Duration(1, DurationUnit.YEAR)

    @Test fun `a duration ends the day before it comes round again`() {
        assertEquals(d("2027-12-21"), endDateOf(d("2026-12-22"), oneYear))
        assertEquals(d("2027-02-27"), endDateOf(d("2027-01-31"), Deadline.Duration(1, DurationUnit.MONTH)))
        assertEquals(d("2027-01-04"), endDateOf(d("2026-12-22"), Deadline.Duration(2, DurationUnit.WEEK)))
        assertEquals(d("2026-12-22"), endDateOf(d("2026-12-22"), Deadline.Duration(1, DurationUnit.DAY)))
        assertEquals(d("2027-06-30"), endDateOf(d("2026-12-22"), Deadline.EndDate(d("2027-06-30"))))
    }

    @Test fun `the anchor follows how the deadline was set`() {
        assertEquals(Anchor.START, anchorOf(oneYear))
        assertEquals(Anchor.END, anchorOf(Deadline.EndDate(d("2027-06-30"))))
    }

    @Test fun `a thousand in a year by day`() = assertEquals(
        VowEstimate(d("2027-12-21"), averageHundredths = 274, planned = 3, periodCount = 365),
        estimate(CheckIn.DAY, d("2026-12-22"), oneYear, 1000),
    )

    @Test fun `a thousand in a year by week`() =
        assertEquals(1918, estimate(CheckIn.WEEK, d("2026-12-22"), oneYear, 1000).averageHundredths)

    @Test fun `five by an end date, checked in by month`() = assertEquals(
        VowEstimate(d("2027-06-30"), averageHundredths = 79, planned = 1, periodCount = 7),
        estimate(CheckIn.MONTH, d("2026-12-21"), Deadline.EndDate(d("2027-06-30")), 5),
    )

    @Test fun `the planned amount is the first full period's, the part one before it kept`() {
        // 5 days of a week, then three full weeks: 19 first, then 81 over three.
        val estimate = estimate(CheckIn.WEEK, d("2027-01-06"), Deadline.EndDate(d("2027-01-31")), 100)
        assertEquals(27, estimate.planned)
    }

    @Test fun `with no full period the first one's amount is planned`() =
        assertEquals(10, estimate(CheckIn.WEEK, d("2027-01-06"), Deadline.EndDate(d("2027-01-08")), 10).planned)

    @Test fun `the planned amount is what keeping to plan asks`() {
        listOf(
            CheckIn.MONTH to Deadline.EndDate(d("2027-06-30")),
            CheckIn.MONTH to Deadline.Duration(100, DurationUnit.DAY),
            CheckIn.WEEK to Deadline.EndDate(d("2027-01-31")),
        ).forEach { (checkIn, deadline) ->
            val start = d("2026-12-21")
            val terms = VowTerms(start, start, 100, endDateOf(start, deadline), anchorOf(deadline))
            val kept = plannedAmounts(vow.copy(startDate = start, checkIn = checkIn, terms = listOf(terms)), emptyMap(), start)
            val expected = kept.first { !it.period.isPartial }.amount
            assertEquals(expected, estimate(checkIn, start, deadline, 100).planned)
        }
    }

    private val vow = VowFacts(
        id = 1,
        type = PracticeType.NIANJING,
        name = null,
        startDate = d("2027-01-04"),
        checkIn = CheckIn.WEEK,
        sortOrder = 0,
        closedDate = null,
        expiryPromptedFor = null,
        terms = listOf(VowTerms(d("2027-01-04"), d("2027-01-04"), 100, d("2027-01-31"), Anchor.START)),
    )

    private fun planned(counts: Map<LocalDate, Int>, today: String) =
        plannedAmounts(vow, counts, d(today)).map { it.amount }

    @Test fun `later periods expect the current one to be finished`() {
        assertEquals(listOf(25, 25, 25, 25), planned(emptyMap(), "2027-01-04"))
        assertEquals(listOf(25, 25, 25, 25), planned(mapOf(d("2027-01-04") to 10), "2027-01-05"))
    }

    @Test fun `later periods allow for a surplus in the current one`() =
        assertEquals(listOf(25, 10, 10, 10), planned(mapOf(d("2027-01-04") to 70), "2027-01-05"))

    @Test fun `periods already over count only what was recorded`() =
        assertEquals(listOf(25, 33, 34, 33), planned(emptyMap(), "2027-01-11"))

    @Test fun `an estimate shares only what's left after what's carried over`() = assertEquals(
        estimate(CheckIn.DAY, d("2026-12-22"), oneYear, 900),
        estimate(CheckIn.DAY, d("2026-12-22"), oneYear, 1000, carriedOver = 100),
    )
}
