package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.rules.deletionDate
import dev.practicejournal.core.vows.model.VowStatus
import java.time.LocalDate

/**
 * The first day by which the counts reach the total in force that day, or null. Worked out
 * afresh each time, so editing a past count or the total moves or undoes it. It can be in the
 * future, when the total is lowered from the next period on.
 */
internal fun completionDay(vow: VowFacts, counts: Map<LocalDate, Int>): LocalDate? {
    // The sum only changes on a counted day, and the total only where new terms take effect.
    val days = (counts.keys + vow.terms.map { it.effectiveFrom }).sorted()
    val dated = counts.entries.sortedBy { it.key }
    var counted = 0
    var done = 0L
    return days.firstOrNull { day ->
        while (counted < dated.size && dated[counted].key <= day) done += dated[counted++].value
        val terms = vow.terms.lastOrNull { it.effectiveFrom <= day }
        terms != null && done >= terms.total
    }
}

/** A vow still shows as active on its completion day, and is completed from the next. */
internal fun status(vow: VowFacts, counts: Map<LocalDate, Int>, today: LocalDate): VowStatus {
    val completion = completionDay(vow, counts)
    return when {
        vow.closedDate != null && today >= vow.closedDate -> VowStatus.CLOSED
        completion != null && today > completion -> VowStatus.COMPLETED
        today < vow.startDate -> VowStatus.NOT_STARTED
        today > plan(vow.checkIn, vow.terms).end -> VowStatus.EXPIRED
        else -> VowStatus.ACTIVE
    }
}

/** Whether the vow is one to keep on [date]; [completion] is its [completionDay]. */
internal fun isActiveOn(vow: VowFacts, completion: LocalDate?, date: LocalDate): Boolean =
    date >= vow.startDate &&
        (vow.closedDate == null || date < vow.closedDate) &&
        (completion == null || date <= completion)

/** The closed date for a vow closed [today]: like a deleted goal, it keeps today if there's work on it. */
internal fun closingDate(today: LocalDate, todaysCount: Int): LocalDate = deletionDate(today, todaysCount)
