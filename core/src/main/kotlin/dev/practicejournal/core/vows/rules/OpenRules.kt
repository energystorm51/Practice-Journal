package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate

/*
 * A vow with no end date: its periods run forward from the start, all full, for as long as it
 * lasts. They only group what's recorded (今天, 本周, 本月); none asks for an amount.
 */

/** The periods of a vow with no end date that starts on [start], from the first through the one holding [date]. */
internal fun openPeriodsThrough(checkIn: CheckIn, start: LocalDate, date: LocalDate): List<Period> =
    overduePeriods(checkIn, start.minusDays(1)).takeWhile { it.start <= date }.toList()

/** The period holding [date], on or after [start], of a vow with no end date. */
internal fun openPeriodOn(checkIn: CheckIn, start: LocalDate, date: LocalDate): Period {
    require(date >= start) { "date $date is before the vow starts on $start" }
    return overduePeriod(checkIn, start.minusDays(1), date)
}
