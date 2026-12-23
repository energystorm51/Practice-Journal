package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ScheduleRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    private fun terms(periodsFrom: String, endDate: String, anchor: Anchor) =
        VowTerms(d(periodsFrom), d(periodsFrom), 100, d(endDate), anchor)

    private val first = terms("2026-12-21", "2027-03-20", Anchor.START)

    private fun starts(periods: List<Period>) = periods.map { it.start }

    private fun dates(vararg text: String) = text.map(::d)

    @Test fun `one version of the terms is just its periods`() {
        val result = plan(CheckIn.MONTH, listOf(first))
        assertEquals(periods(CheckIn.MONTH, Anchor.START, d("2026-12-21"), d("2027-03-20")), result.periods)
        assertEquals(d("2027-03-20"), result.end)
    }

    @Test fun `a new end date keeps earlier periods and re-anchors the later ones`() {
        val result = plan(CheckIn.MONTH, listOf(first, terms("2027-01-21", "2027-03-31", Anchor.END)))
        assertEquals(dates("2026-12-21", "2027-01-21", "2027-02-01", "2027-03-01"), starts(result.periods))
        assertEquals(Period(d("2027-01-21"), d("2027-01-31"), 11, 31), result.periods[1])
        assertEquals(d("2027-03-31"), result.end)
    }

    @Test fun `a longer duration carries on forward from the change`() {
        val result = plan(CheckIn.MONTH, listOf(first, terms("2027-01-21", "2027-05-20", Anchor.START)))
        assertEquals(
            dates("2026-12-21", "2027-01-21", "2027-02-21", "2027-03-21", "2027-04-21"),
            starts(result.periods),
        )
        assertEquals(d("2027-05-20"), result.end)
    }

    @Test fun `an end date before the change leaves the current period whole`() {
        val result = plan(CheckIn.MONTH, listOf(first, terms("2027-01-21", "2027-01-05", Anchor.END)))
        assertEquals(listOf(Period(d("2026-12-21"), d("2027-01-20"), 31, 31)), result.periods)
        assertEquals(d("2027-01-20"), result.end)
    }

    @Test fun `extending an overdue vow keeps the overdue periods already started`() {
        // Changed during the second overdue month, so the new terms' periods begin after it.
        val result = plan(CheckIn.MONTH, listOf(first, terms("2027-05-21", "2027-07-20", Anchor.START)))
        assertEquals(
            dates(
                "2026-12-21", "2027-01-21", "2027-02-21", "2027-03-21", "2027-04-21", "2027-05-21", "2027-06-21",
            ),
            starts(result.periods),
        )
        assertEquals(d("2027-07-20"), result.end)
    }

    @Test fun `the period on a date inside the plan`() {
        val plan = plan(CheckIn.MONTH, listOf(first))
        assertEquals(plan.periods[0], periodOn(CheckIn.MONTH, plan, d("2026-12-21")))
        assertEquals(plan.periods[0], periodOn(CheckIn.MONTH, plan, d("2027-01-20")))
        assertEquals(plan.periods[2], periodOn(CheckIn.MONTH, plan, d("2027-03-20")))
    }

    @Test fun `the period on a date after the plan is an overdue one`() = assertEquals(
        Period(d("2027-04-21"), d("2027-05-20"), 30, 30),
        periodOn(CheckIn.MONTH, plan(CheckIn.MONTH, listOf(first)), d("2027-05-01")),
    )

    @Test fun `no period before the vow starts`() {
        assertThrows(IllegalArgumentException::class.java) {
            periodOn(CheckIn.MONTH, plan(CheckIn.MONTH, listOf(first)), d("2026-12-20"))
        }
    }

    @Test fun `every planned period is listed however early the date`() {
        val plan = plan(CheckIn.MONTH, listOf(first))
        assertEquals(plan.periods, periodsThrough(CheckIn.MONTH, plan, d("2026-12-01")))
        assertEquals(plan.periods, periodsThrough(CheckIn.MONTH, plan, d("2027-03-20")))
    }

    @Test fun `past the end the overdue periods are listed too`() {
        val plan = plan(CheckIn.MONTH, listOf(first))
        assertEquals(
            plan.periods + listOf(
                Period(d("2027-03-21"), d("2027-04-20"), 31, 31),
                Period(d("2027-04-21"), d("2027-05-20"), 30, 30),
            ),
            periodsThrough(CheckIn.MONTH, plan, d("2027-04-21")),
        )
    }

    @Test fun `a vow needs terms`() {
        assertThrows(IllegalArgumentException::class.java) { plan(CheckIn.MONTH, emptyList()) }
    }

    @Test fun `the first terms must cover at least a day`() {
        assertThrows(IllegalArgumentException::class.java) {
            plan(CheckIn.MONTH, listOf(terms("2026-12-21", "2026-12-20", Anchor.END)))
        }
    }

    @Test fun `later terms must begin the day after a period`() {
        listOf("2027-01-15", "2027-05-10", "2026-12-01").forEach { periodsFrom ->
            assertThrows(periodsFrom, IllegalArgumentException::class.java) {
                plan(CheckIn.MONTH, listOf(first, terms(periodsFrom, "2027-07-31", Anchor.START)))
            }
        }
    }

    @Test fun `terms can't take effect after their periods begin`() {
        val late = first.copy(effectiveFrom = d("2027-01-22"), periodsFrom = d("2027-01-21"))
        assertThrows(IllegalArgumentException::class.java) { plan(CheckIn.MONTH, listOf(first, late)) }
    }

    @Test fun `terms can't take effect before the ones they follow`() {
        val second = first.copy(effectiveFrom = d("2027-01-21"), periodsFrom = d("2027-01-21"))
        val third = first.copy(effectiveFrom = d("2027-01-20"), periodsFrom = d("2027-01-21"))
        assertThrows(IllegalArgumentException::class.java) { plan(CheckIn.MONTH, listOf(first, second, third)) }
    }

    @Test fun `the first terms take effect where their periods begin`() {
        val early = first.copy(effectiveFrom = d("2026-12-20"))
        assertThrows(IllegalArgumentException::class.java) { plan(CheckIn.MONTH, listOf(early)) }
    }
}
