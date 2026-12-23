package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate

/** The planned periods, oldest first, and the last planned day. */
internal data class Plan(val periods: List<Period>, val end: LocalDate)

/**
 * Joins the periods of every version of the terms. Each version replaces what was planned from
 * its periodsFrom on, which is always the day after a period, so the pieces meet with no gap
 * or overlap and periods that have started keep their dates.
 */
internal fun plan(checkIn: CheckIn, terms: List<VowTerms>): Plan {
    val planned = mutableListOf<Period>()
    for (version in terms) {
        planned.removeAll { it.start >= version.periodsFrom }
        // Terms changed while overdue: the overdue periods that had started stay.
        planned.lastOrNull()?.let { last ->
            planned += overduePeriods(checkIn, last.end).takeWhile { it.start < version.periodsFrom }
        }
        planned += periods(checkIn, version.anchor, version.periodsFrom, version.endDate)
    }
    // A deadline moved to before the current period's end still leaves that period whole.
    return Plan(planned, maxOf(terms.last().endDate, planned.last().end))
}

/** The period holding [date]: a planned one, or an overdue one once the plan has ended. */
internal fun periodOn(checkIn: CheckIn, plan: Plan, date: LocalDate): Period {
    require(date >= plan.periods.first().start) { "date $date is before the first period" }
    return if (date > plan.end) overduePeriod(checkIn, plan.end, date) else plan.periods.first { date <= it.end }
}

/** Every planned period, then any overdue ones up to the one holding [date]. */
internal fun periodsThrough(checkIn: CheckIn, plan: Plan, date: LocalDate): List<Period> =
    plan.periods + overduePeriods(checkIn, plan.end).takeWhile { it.start <= date }
