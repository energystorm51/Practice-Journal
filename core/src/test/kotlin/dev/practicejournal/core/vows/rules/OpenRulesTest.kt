package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate
import org.junit.Assert.assertEquals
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
}
