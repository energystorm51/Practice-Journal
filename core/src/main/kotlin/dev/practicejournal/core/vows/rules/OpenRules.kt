package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * A vow with no end date: its periods run forward from the start, all full, for as long as it
 * lasts. They group what's recorded (今天, 本周, 本月, 本年), and ask for an amount only when the vow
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

/**
 * When a vow with no end date that asks for an amount each period should be complete if, from
 * [today] (or its start, if later), every period records just what it asks: the current period
 * keeps what it already has if that's more. It's the last day of the period in which 累计 reaches
 * the total. Null with an end date or no check-in period, once the total is reached, or while a
 * period asks for nothing.
 */
internal fun estimatedCompletion(vow: VowFacts, counts: Map<LocalDate, Int>, today: LocalDate): LocalDate? {
    if (!vow.openEnded) return null
    val checkIn = vow.checkIn ?: return null
    val from = maxOf(today, vow.startDate)
    // What must be recorded from a period on: like completion, a raise still to come counts too.
    fun inForce(date: LocalDate) = vow.terms.indexOfLast { it.effectiveFrom <= date }.coerceAtLeast(0)
    fun toRecord(index: Int) = vow.terms.drop(index).maxOf { it.toRecord }.toLong()
    val recordedSoFar = counts.values.sumOf { it.toLong() }
    if (recordedSoFar >= toRecord(inForce(from))) return null

    var period = openPeriodOn(checkIn, vow.startDate, from)
    var recorded = counts.entries.sumOf { (day, count) -> if (day < period.start) count.toLong() else 0L }
    while (true) {
        val index = inForce(period.start)
        val terms = vow.terms[index]
        val amount = terms.periodAmount ?: return null
        val target = toRecord(index)
        val asked = minOf(amount.toLong(), maxOf(0L, terms.toRecord - recorded))
        val already = counts.entries.sumOf { (day, count) -> if (day in period.start..period.end) count.toLong() else 0L }
        recorded += maxOf(asked, already)
        if (recorded >= target) return period.end
        if (index == vow.terms.lastIndex) {
            // From here on every period asks the same amount until the last, which asks the rest.
            val periodsLeft = (target - recorded + amount - 1) / amount
            return openPeriodEnd(checkIn, vow.startDate, openPeriodIndex(checkIn, vow.startDate, period) + periodsLeft)
        }
        period = openPeriodOn(checkIn, vow.startDate, period.end.plusDays(1))
    }
}

/** Which period, counting from 0, [period] is of a vow with no end date that starts on [start]. */
private fun openPeriodIndex(checkIn: CheckIn, start: LocalDate, period: Period): Long = when (checkIn) {
    CheckIn.DAY -> ChronoUnit.DAYS.between(start, period.start)
    CheckIn.WEEK -> ChronoUnit.DAYS.between(start, period.start) / 7
    CheckIn.MONTH -> {
        // Months are added to the original day, which can fall short in a short month, so step to it.
        var index = ChronoUnit.MONTHS.between(start, period.start).coerceAtLeast(0)
        while (start.plusMonths(index + 1) <= period.start) index++
        index
    }
    CheckIn.YEAR -> {
        // Years from 29 February fall back to the 28th, so step to it the same way.
        var index = ChronoUnit.YEARS.between(start, period.start).coerceAtLeast(0)
        while (start.plusYears(index + 1) <= period.start) index++
        index
    }
}

/** The last day of period [index], counting from 0, of a vow with no end date that starts on [start]. */
private fun openPeriodEnd(checkIn: CheckIn, start: LocalDate, index: Long): LocalDate = when (checkIn) {
    CheckIn.DAY -> start.plusDays(index)
    CheckIn.WEEK -> start.plusWeeks(index + 1).minusDays(1)
    CheckIn.MONTH -> start.plusMonths(index + 1).minusDays(1)
    CheckIn.YEAR -> start.plusYears(index + 1).minusDays(1)
}
