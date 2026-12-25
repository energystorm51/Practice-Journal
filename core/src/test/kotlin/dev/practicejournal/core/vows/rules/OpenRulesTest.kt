package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    @Test fun `weeks run on from the start, whole, through the one holding the date`() = assertEquals(
        listOf(Period(d("2027-01-06"), d("2027-01-12"), 7, 7), Period(d("2027-01-13"), d("2027-01-19"), 7, 7)),
        openPeriodsThrough(CheckIn.WEEK, d("2027-01-06"), d("2027-01-13")),
    )

    @Test fun `nothing before the start`() =
        assertEquals(emptyList<Period>(), openPeriodsThrough(CheckIn.DAY, d("2027-01-06"), d("2027-01-05")))

    @Test fun `months step from the original day`() =
        assertEquals(Period(d("2027-02-28"), d("2027-03-30"), 31, 31), openPeriodOn(CheckIn.MONTH, d("2027-01-31"), d("2027-03-01")))

    // Weekly from Wednesday 2027-01-06, 50 in all with 10 carried over, 15 a week.
    private fun vow(periodAmount: Int?, vararg later: VowTerms) = VowFacts(
        id = 1, type = PracticeType.NIANJING, name = null, startDate = d("2027-01-06"), checkIn = CheckIn.WEEK,
        sortOrder = 0, closedDate = null, expiryPromptedFor = null,
        terms = listOf(VowTerms(d("2027-01-06"), d("2027-01-06"), 50, null, Anchor.START, 10, periodAmount)) + later,
    )

    private val week2 = Period(d("2027-01-13"), d("2027-01-19"), 7, 7)
    private val week3 = Period(d("2027-01-20"), d("2027-01-26"), 7, 7)

    @Test fun `no amount per period asks for none`() =
        assertNull(openAmount(vow(null), emptyMap(), week2))

    @Test fun `each period asks for the fixed amount, however much was done`() {
        assertEquals(15, openAmount(vow(15), mapOf(d("2027-01-07") to 2), week2))
        assertEquals(15, openAmount(vow(15), mapOf(d("2027-01-07") to 20), week2))
        assertEquals("what's done in the period doesn't change it", 15, openAmount(vow(15), mapOf(d("2027-01-14") to 9), week2))
    }

    @Test fun `the last stretch asks only for what's left`() {
        // 50 − 10 carried − 32 recorded before the third week = 8.
        val counts = mapOf(d("2027-01-07") to 16, d("2027-01-14") to 16)
        assertEquals(8, openAmount(vow(15), counts, week3))
    }

    @Test fun `the amount in force for the period is the one used`() {
        val later = VowTerms(d("2027-01-20"), d("2027-01-20"), 50, null, Anchor.START, 10, null)
        assertEquals(15, openAmount(vow(15, later), emptyMap(), week2))
        assertNull("cleared from the third week", openAmount(vow(15, later), emptyMap(), week3))
        val added = VowTerms(d("2027-01-13"), d("2027-01-20"), 50, null, Anchor.START, 10, 5)
        assertEquals("added in the second week", 5, openAmount(vow(null, added), emptyMap(), week2))
    }

    // Estimates for the same vow: 40 still to record, 15 a week, weeks Wednesday to Tuesday.
    private fun estimate(today: String, counts: Map<String, Int> = emptyMap(), vow: VowFacts = vow(15)) =
        estimatedCompletion(vow, counts.mapKeys { d(it.key) }, d(today))

    @Test fun `kept to plan, the vow is complete at the end of the week that reaches its total`() =
        assertEquals("15, 15, then the 10 left", d("2027-01-26"), estimate("2027-01-07"))

    @Test fun `behind, the rest is spread over the weeks to come`() =
        assertEquals("5 so far, 15 this week, then 15 and 5", d("2027-02-02"), estimate("2027-01-14", mapOf("2027-01-07" to 5)))

    @Test fun `ahead this week, what's recorded counts in full`() {
        assertEquals(d("2027-01-19"), estimate("2027-01-07", mapOf("2027-01-07" to 30)))
        assertEquals(d("2027-01-19"), estimate("2027-01-07", mapOf("2027-01-07" to 25)))
    }

    @Test fun `an amount changed from next week is used from then`() {
        val later = VowTerms(d("2027-01-13"), d("2027-01-13"), 50, null, Anchor.START, 10, 5)
        assertEquals("15 this week, then 5 a week for 25", d("2027-02-16"), estimate("2027-01-07", vow = vow(15, later)))
    }

    @Test fun `before the start, the estimate counts from the start`() =
        assertEquals(d("2027-01-26"), estimate("2027-01-01"))

    @Test fun `months are counted from the original day`() {
        val monthly = vow(10).copy(
            startDate = d("2027-01-31"), checkIn = CheckIn.MONTH,
            terms = listOf(VowTerms(d("2027-01-31"), d("2027-01-31"), 30, null, Anchor.START, 0, 10)),
        )
        assertEquals(d("2027-04-29"), estimate("2027-01-31", vow = monthly))
    }

    @Test fun `no estimate once complete, with no amount, or with an end date`() {
        assertNull(estimate("2027-01-07", mapOf("2027-01-07" to 40)))
        assertNull(estimate("2027-01-07", vow = vow(null)))
        val dated = vow(15).copy(terms = listOf(VowTerms(d("2027-01-06"), d("2027-01-06"), 50, d("2027-03-01"), Anchor.START)))
        assertNull(estimate("2027-01-07", vow = dated))
    }

    @Test fun `no estimate without a check-in period`() =
        assertNull(estimate("2027-01-07", vow = vow(15).copy(checkIn = null)))

    @Test fun `years run on from the start, stepped from the original day`() = assertEquals(
        listOf(
            Period(d("2028-02-29"), d("2029-02-27"), 365, 365),
            Period(d("2029-02-28"), d("2030-02-27"), 365, 365),
        ),
        openPeriodsThrough(CheckIn.YEAR, d("2028-02-29"), d("2029-03-01")),
    )

    @Test fun `years are counted from the original day in the estimate`() {
        val yearly = vow(10).copy(
            startDate = d("2027-01-31"), checkIn = CheckIn.YEAR,
            terms = listOf(VowTerms(d("2027-01-31"), d("2027-01-31"), 30, null, Anchor.START, 0, 10)),
        )
        assertEquals(d("2030-01-30"), estimate("2027-01-31", vow = yearly))
        assertEquals("from inside the second year", d("2030-01-30"), estimate("2028-06-01", mapOf("2027-02-01" to 10), vow = yearly))
    }
}
