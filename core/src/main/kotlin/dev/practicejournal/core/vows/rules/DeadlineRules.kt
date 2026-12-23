package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import java.time.LocalDate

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
