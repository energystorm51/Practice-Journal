package dev.practicejournal.core.vows.model

import java.time.LocalDate

/**
 * One check-in period, both dates included. [days] is the days it covers and [fullDays]
 * the days of the full period it was cut from. Its share when a total is split is
 * [days] / [fullDays], kept as two counts so that the sums stay exact.
 */
data class Period(val start: LocalDate, val end: LocalDate, val days: Int, val fullDays: Int) {
    val isPartial: Boolean get() = days < fullDays
}
