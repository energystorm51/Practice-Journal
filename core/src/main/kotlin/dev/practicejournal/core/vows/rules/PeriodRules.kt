package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Period
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The periods covering exactly [from]..[end], oldest first. */
internal fun periods(checkIn: CheckIn, anchor: Anchor, from: LocalDate, end: LocalDate): List<Period> {
    require(from <= end) { "from $from is after end $end" }
    // A single date is never cut short, so either direction gives the same days.
    return when (anchor) {
        Anchor.START -> generateSequence(0L) { it + 1 }
            .map { k -> periodFrom(checkIn, from, k) }
            .takeWhile { it.start <= end }
            .map { it.cutTo(from, end) }
            .toList()
        Anchor.END -> generateSequence(0L) { it + 1 }
            .map { k -> periodBack(checkIn, end, k) }
            .takeWhile { it.end >= from }
            .map { it.cutTo(from, end) }
            .toList()
            .asReversed()
    }
}

/**
 * The period holding [date] once the [end] date has passed. Periods carry on from the
 * day after it, each weighing 1.
 */
internal fun overduePeriod(checkIn: CheckIn, end: LocalDate, date: LocalDate): Period {
    require(date > end) { "date $date is not after end $end" }
    val from = end.plusDays(1)
    return generateSequence(0L) { it + 1 }
        .map { k -> periodFrom(checkIn, from, k) }
        .first { date <= it.end }
}

/** The [k]th full period counting forward from [from]. */
private fun periodFrom(checkIn: CheckIn, from: LocalDate, k: Long): Period =
    Period(step(checkIn, from, k), step(checkIn, from, k + 1).minusDays(1), 1.0)

/** The [k]th full period counting back from [end]. */
private fun periodBack(checkIn: CheckIn, end: LocalDate, k: Long): Period =
    Period(step(checkIn, end, -(k + 1)).plusDays(1), step(checkIn, end, -k), 1.0)

// Always stepped from the original date: chaining month steps would let one short month
// (31 Jan to 28 Feb) pull every later period earlier.
private fun step(checkIn: CheckIn, origin: LocalDate, count: Long): LocalDate = when (checkIn) {
    CheckIn.DAY -> origin.plusDays(count)
    CheckIn.WEEK -> origin.plusWeeks(count)
    CheckIn.MONTH -> origin.plusMonths(count)
}

/** A full period trimmed to [from]..[end], weighing the fraction of its days that are left. */
private fun Period.cutTo(from: LocalDate, end: LocalDate): Period {
    val cutStart = maxOf(start, from)
    val cutEnd = minOf(this.end, end)
    return Period(cutStart, cutEnd, days(cutStart, cutEnd).toDouble() / days(start, this.end))
}

private fun days(first: LocalDate, last: LocalDate): Long = ChronoUnit.DAYS.between(first, last) + 1
