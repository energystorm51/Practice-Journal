package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class AmountRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    private fun terms(from: String, total: Int, endDate: String, anchor: Anchor, periodsFrom: String = from) =
        VowTerms(d(from), d(periodsFrom), total, d(endDate), anchor)

    private fun vow(checkIn: CheckIn, vararg terms: VowTerms) = VowFacts(
        id = 1,
        type = PracticeType.NIANJING,
        name = null,
        startDate = terms.first().periodsFrom,
        checkIn = checkIn,
        sortOrder = 0,
        closedDate = null,
        expiryPromptedFor = null,
        terms = terms.toList(),
    )

    // Four full weeks, 2027-01-04 to 2027-01-31.
    private val fourWeeks = vow(CheckIn.WEEK, terms("2027-01-04", 100, "2027-01-31", Anchor.START))

    private fun amountsOf(vow: VowFacts, counts: Map<LocalDate, Int> = emptyMap(), through: String = "2027-01-04") =
        amounts(vow, counts, d(through)).map { it.amount }

    @Test fun `rounds to the nearest whole number, halves up`() {
        assertEquals(0L, roundHalfUp(26, 100))
        assertEquals(1L, roundHalfUp(1, 2))
        assertEquals(3L, roundHalfUp(274, 100))
        assertEquals(3L, roundHalfUp(5, 2))
    }

    @Test fun `a year of days shares the total`() {
        val vow = vow(CheckIn.DAY, terms("2026-12-22", 1000, "2027-12-21", Anchor.START))
        assertEquals(3, amountsOf(vow, through = "2026-12-22").first())
    }

    @Test fun `keeping to each amount finishes a small total`() {
        val vow = vow(CheckIn.MONTH, terms("2026-12-21", 5, "2027-06-30", Anchor.END))
        val counts = mutableMapOf<LocalDate, Int>()
        // Records exactly each period's amount on its first day.
        for (index in 0 until 7) {
            val next = amounts(vow, counts, d("2026-12-21"))[index]
            counts[next.period.start] = next.amount
        }
        assertEquals(listOf(0, 1, 1, 1, 1, 1, 0), amounts(vow, counts, d("2027-06-30")).map { it.amount })
    }

    @Test fun `an exact half from a part week rounds up`() {
        val vow = vow(CheckIn.WEEK, terms("2027-01-03", 116, "2027-01-10", Anchor.END))
        assertEquals(15, amountsOf(vow, through = "2027-01-03").first())
    }

    @Test fun `a missed week raises the later amounts`() {
        assertEquals(listOf(25, 33, 50, 100), amountsOf(fourWeeks))
    }

    @Test fun `a surplus lowers the later amounts`() {
        val counts = mapOf(d("2027-01-04") to 70)
        assertEquals(listOf(25, 10, 15, 30), amountsOf(fourWeeks, counts))
    }

    @Test fun `amounts never go below zero`() {
        val counts = mapOf(d("2027-01-04") to 150)
        assertEquals(listOf(25, 0, 0, 0), amountsOf(fourWeeks, counts))
    }

    @Test fun `the last and every overdue period ask for all that's left`() {
        val counts = mapOf(d("2027-01-04") to 40, d("2027-02-02") to 10)
        val result = amounts(fourWeeks, counts, d("2027-02-08"))
        assertEquals(listOf(25, 20, 30, 60, 60, 50), result.map { it.amount })
        assertEquals(d("2027-02-08"), result.last().period.start)
    }

    @Test fun `a change leaves past amounts and applies to the current period`() {
        val vow = vow(
            CheckIn.WEEK,
            terms("2027-01-04", 100, "2027-01-31", Anchor.START),
            terms("2027-01-11", 200, "2027-01-31", Anchor.START, periodsFrom = "2027-01-18"),
        )
        val counts = mapOf(d("2027-01-04") to 25)
        assertEquals(listOf(25, 58, 88, 175), amountsOf(vow, counts))
    }

    @Test fun `extending an overdue vow splits what's left from the current period`() {
        // Changed in the first overdue week, 02-01 to 02-07, giving two more weeks after it.
        val vow = vow(
            CheckIn.WEEK,
            terms("2027-01-04", 100, "2027-01-31", Anchor.START),
            terms("2027-02-01", 100, "2027-02-21", Anchor.START, periodsFrom = "2027-02-08"),
        )
        val counts = mapOf(d("2027-01-04") to 40)
        assertEquals(listOf(25, 20, 30, 60, 20, 30, 60), amountsOf(vow, counts))
    }

    @Test fun `of two changes in one period the later wins`() {
        val vow = vow(
            CheckIn.WEEK,
            terms("2027-01-04", 100, "2027-01-31", Anchor.START),
            terms("2027-01-11", 200, "2027-01-31", Anchor.START, periodsFrom = "2027-01-18"),
            terms("2027-01-11", 300, "2027-01-31", Anchor.START, periodsFrom = "2027-01-18"),
        )
        val counts = mapOf(d("2027-01-04") to 25)
        assertEquals(listOf(25, 92, 138, 275), amountsOf(vow, counts))
    }

    @Test fun `a vow counted back from its end date carries on in weeks after it`() {
        // The first period is 5 days of a week.
        val vow = vow(CheckIn.WEEK, terms("2027-01-06", 100, "2027-01-31", Anchor.END))
        assertEquals(listOf(19, 33, 50, 100, 100), amountsOf(vow, through = "2027-02-01"))
    }

    @Test fun `a change can leave two part periods to split between`() {
        val vow = vow(
            CheckIn.WEEK,
            terms("2027-01-06", 100, "2027-01-31", Anchor.END),
            terms("2027-01-06", 100, "2027-02-03", Anchor.END, periodsFrom = "2027-01-11"),
        )
        assertEquals(listOf(17, 13, 33, 50, 100), amountsOf(vow, through = "2027-01-06"))
    }

    @Test fun `what's carried over is taken off before the total is shared`() {
        val carried = vow(CheckIn.WEEK, VowTerms(d("2027-01-04"), d("2027-01-04"), 100, d("2027-01-31"), Anchor.START, carriedOver = 20))
        // 80 left, with nothing recorded: a quarter, a third, a half, then all of it.
        assertEquals(listOf(20, 27, 40, 80), amountsOf(carried, through = "2027-01-31"))
    }

    @Test fun `carrying more over from the next period on lowers the amounts from then`() {
        val raised = vow(
            CheckIn.WEEK,
            terms("2027-01-04", 100, "2027-01-31", Anchor.START),
            VowTerms(d("2027-01-11"), d("2027-01-11"), 100, d("2027-01-31"), Anchor.START, carriedOver = 40),
        )
        // 25 the first week leaves 100 − 40 − 25 = 35 from the second: a third, a half, then all of it.
        val counts = mapOf(d("2027-01-04") to 25)
        assertEquals(listOf(25, 12, 18, 35), amountsOf(raised, counts, through = "2027-01-31"))
    }
}
