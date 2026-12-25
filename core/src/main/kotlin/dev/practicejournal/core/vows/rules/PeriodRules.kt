package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The periods covering exactly [from]..[end], oldest first; none if [from] is after [end]. */
internal fun periods(checkIn: CheckIn, anchor: Anchor, from: LocalDate, end: LocalDate): List<Period> = when {
    from > end -> emptyList()
    // Daily periods are never cut short, so both anchors give the same result for them.
    checkIn == CheckIn.DAY || anchor == Anchor.START -> periodsForward(checkIn, from)
        .takeWhile { it.start <= end }
        .map { it.cutTo(from, end) }
        .toList()
    else -> counting()
        .map { k -> periodBack(checkIn, end, k) }
        .takeWhile { it.end >= from }
        .map { it.cutTo(from, end) }
        .toList()
        .asReversed()
}

/** The periods that carry on from the day after [end] once it has passed, all full. Never ends. */
internal fun overduePeriods(checkIn: CheckIn, end: LocalDate): Sequence<Period> =
    periodsForward(checkIn, end.plusDays(1))

/** The overdue period holding [date]. */
internal fun overduePeriod(checkIn: CheckIn, end: LocalDate, date: LocalDate): Period {
    require(date > end) { "date $date is not after end $end" }
    return overduePeriods(checkIn, end).first { date <= it.end }
}

private fun counting(): Sequence<Long> = generateSequence(0L) { it + 1 }

private fun periodsForward(checkIn: CheckIn, from: LocalDate): Sequence<Period> =
    counting().map { k -> periodFrom(checkIn, from, k) }

/** The [k]th full period counting forward from [from]. */
private fun periodFrom(checkIn: CheckIn, from: LocalDate, k: Long): Period =
    fullPeriod(step(checkIn, from, k), step(checkIn, from, k + 1).minusDays(1))

/** The [k]th full period counting back from [end]. */
private fun periodBack(checkIn: CheckIn, end: LocalDate, k: Long): Period =
    fullPeriod(step(checkIn, end, -(k + 1)).plusDays(1), step(checkIn, end, -k))

private fun fullPeriod(start: LocalDate, end: LocalDate): Period {
    val days = daysIn(start, end)
    return Period(start, end, days, days)
}

// Always stepped from the original date: chaining month (or year) steps would let one short month
// (31 Jan to 28 Feb) pull every later period earlier.
private fun step(checkIn: CheckIn, origin: LocalDate, count: Long): LocalDate = when (checkIn) {
    CheckIn.DAY -> origin.plusDays(count)
    CheckIn.WEEK -> origin.plusWeeks(count)
    CheckIn.MONTH -> origin.plusMonths(count)
    CheckIn.YEAR -> origin.plusYears(count) // 29 February falls back to the 28th
}

/** A full period trimmed to [from]..[end], still remembering its full length. */
private fun Period.cutTo(from: LocalDate, end: LocalDate): Period {
    val cutStart = maxOf(start, from)
    val cutEnd = minOf(this.end, end)
    return copy(start = cutStart, end = cutEnd, days = daysIn(cutStart, cutEnd))
}

private fun daysIn(first: LocalDate, last: LocalDate): Int = ChronoUnit.DAYS.between(first, last).toInt() + 1
