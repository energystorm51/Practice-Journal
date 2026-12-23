package dev.practicejournal.vows

import dev.practicejournal.core.vows.model.PeriodState
import dev.practicejournal.core.vows.model.VowPeriodView
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodPagesTest {

    private val start = LocalDate.parse("2026-12-01")

    /** [count] daily periods, the one at [current] holding today, or none. */
    private fun periods(count: Int, current: Int? = null) = List(count) { i ->
        val state = when {
            current == null -> PeriodState.PAST
            i < current -> PeriodState.PAST
            i == current -> PeriodState.CURRENT
            else -> PeriodState.PLANNED
        }
        VowPeriodView(start.plusDays(i.toLong()), start.plusDays(i.toLong()), 1, 0, state)
    }

    @Test fun `eight to a page`() {
        assertEquals(1, PeriodPages.of(periods(8), chosen = null).count)
        assertEquals(2, PeriodPages.of(periods(9), chosen = null).count)
        assertEquals(1, PeriodPages.of(emptyList(), chosen = null).count)
    }

    @Test fun `opens on the page holding the current period`() {
        val pages = PeriodPages.of(periods(20, current = 10), chosen = null)
        assertEquals(1, pages.page)
        assertEquals(start.plusDays(8), pages.shown.first().start)
        assertEquals(8, pages.shown.size)
    }

    @Test fun `a finished vow opens on its last page, which may be short`() {
        val pages = PeriodPages.of(periods(20), chosen = null)
        assertEquals(2, pages.page)
        assertEquals(4, pages.shown.size)
    }

    @Test fun `a vow not yet started opens on its first page`() {
        val planned = periods(20, current = 0).map { it.copy(state = PeriodState.PLANNED) }
        assertEquals(0, PeriodPages.of(planned, chosen = null).page)
    }

    @Test fun `a chosen page is kept, within the pages there are`() {
        assertEquals(0, PeriodPages.of(periods(20, current = 10), chosen = 0).page)
        assertEquals(2, PeriodPages.of(periods(20, current = 10), chosen = 7).page)
    }

    @Test fun `there's a page before and after only away from the ends`() {
        val first = PeriodPages.of(periods(20), chosen = 0)
        assertEquals(false to true, first.hasPrevious to first.hasNext)
        val last = PeriodPages.of(periods(20), chosen = 2)
        assertEquals(true to false, last.hasPrevious to last.hasNext)
    }
}
