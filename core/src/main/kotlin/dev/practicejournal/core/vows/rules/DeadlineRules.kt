package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The last day of a vow that starts on [start]. */
internal fun endDateOf(start: LocalDate, deadline: Deadline): LocalDate = when (deadline) {
    is Deadline.EndDate -> deadline.date
    is Deadline.Duration -> {
        val amount = deadline.amount.toLong()
        val after = when (deadline.unit) {
            DurationUnit.DAY -> start.plusDays(amount)
            DurationUnit.WEEK -> start.plusWeeks(amount)
            DurationUnit.MONTH -> start.plusMonths(amount)
            DurationUnit.YEAR -> start.plusYears(amount)
        }
        after.minusDays(1)
    }
}

/** A duration counts its periods on from the start; an end date counts them back from it. */
internal fun anchorOf(deadline: Deadline): Anchor = when (deadline) {
    is Deadline.Duration -> Anchor.START
    is Deadline.EndDate -> Anchor.END
}

/**
 * The duration from [start] that comes to [end], in the largest unit that fits exactly, so the
 * edit sheet can show a vow made with a duration as one. Days always fit.
 */
internal fun durationOf(start: LocalDate, end: LocalDate): Deadline.Duration {
    require(end >= start) { "end $end is before start $start" }
    val after = end.plusDays(1)
    for ((unit, chrono) in listOf(DurationUnit.YEAR to ChronoUnit.YEARS, DurationUnit.MONTH to ChronoUnit.MONTHS, DurationUnit.WEEK to ChronoUnit.WEEKS)) {
        // Months and years falling back to a short month's last day can count one short.
        val whole = chrono.between(start, after)
        for (amount in listOf(whole, whole + 1)) {
            val duration = Deadline.Duration(amount.toInt(), unit)
            if (amount > 0 && endDateOf(start, duration) == end) return duration
        }
    }
    return Deadline.Duration(ChronoUnit.DAYS.between(start, after).toInt(), DurationUnit.DAY)
}
