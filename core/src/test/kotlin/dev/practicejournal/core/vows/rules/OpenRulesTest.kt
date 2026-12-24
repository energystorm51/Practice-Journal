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
}
