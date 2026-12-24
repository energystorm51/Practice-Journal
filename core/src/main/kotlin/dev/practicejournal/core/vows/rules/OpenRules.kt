package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate

/*
 * A vow with no end date: its periods run forward from the start, all full, for as long as it
 * lasts. They group what's recorded (今天, 本周, 本月), and ask for an amount only when the vow
 * sets a fixed one per period.
 */

/** The periods of a vow with no end date that starts on [start], from the first through the one holding [date]. */
internal fun openPeriodsThrough(checkIn: CheckIn, start: LocalDate, date: LocalDate): List<Period> =
    overduePeriods(checkIn, start.minusDays(1)).takeWhile { it.start <= date }.toList()

/** The period holding [date], on or after [start], of a vow with no end date. */
internal fun openPeriodOn(checkIn: CheckIn, start: LocalDate, date: LocalDate): Period {
    require(date >= start) { "date $date is before the vow starts on $start" }
    return overduePeriod(checkIn, start.minusDays(1), date)
}

/**
 * What [period] of a vow with no end date asks for: the fixed amount per period in force when it
 * starts, but never more than was left to record then, so the last stretch asks only for the
 * rest. It doesn't move with what's recorded during the period. Null when no amount is set.
 */
internal fun openAmount(vow: VowFacts, counts: Map<LocalDate, Int>, period: Period): Int? {
    val terms = vow.terms.lastOrNull { it.effectiveFrom <= period.start } ?: vow.terms.first()
    val amount = terms.periodAmount ?: return null
    val before = counts.entries.sumOf { (day, count) -> if (day < period.start) count else 0 }
    return minOf(amount, maxOf(0, terms.toRecord - before))
}
