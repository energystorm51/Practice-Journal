package dev.practicejournal.calendar

import dev.practicejournal.core.days.model.DayStatus
import dev.practicejournal.core.days.model.DayView
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** What each calendar cell shows, with the days that kept every vow too. */
class DayCellTest {

    private val today = LocalDate.parse("2026-12-23")
    private val day = LocalDate.parse("2026-12-20")

    private fun mark(status: DayStatus, enhanced: Set<LocalDate> = emptySet()) =
        DayView(day, status, emptyList()).toCell(today, enhanced).mark

    @Test fun `a lotus day is a plain lotus`() = assertEquals(CellMark.Lotus(enhanced = false), mark(DayStatus.LOTUS))

    @Test fun `a lotus day that kept every vow has rays`() =
        assertEquals(CellMark.Lotus(enhanced = true), mark(DayStatus.LOTUS, setOf(day)))

    @Test fun `another day's enhancement doesn't count`() =
        assertEquals(CellMark.Lotus(enhanced = false), mark(DayStatus.LOTUS, setOf(today)))

    @Test fun `a missed day stays a dot whatever the vows`() =
        assertEquals(CellMark.MissedDot, mark(DayStatus.MISSED, setOf(day)))
}
