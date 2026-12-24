package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.rules.deletionDate
import dev.practicejournal.core.vows.model.VowStatus
import java.time.LocalDate

/**
 * The first day by which the counts reach what the terms in force that day leave to record
 * (the total less what was carried over), and what every later terms leave too, or null: a
 * raise, or more carried over, still waiting, or a mistake since corrected, mustn't complete the
 * vow. Worked out afresh each time, so editing a past count or the total moves or undoes it. It
 * can be in the future, when the total is lowered from the next period on.
 */
internal fun completionDay(vow: VowFacts, counts: Map<LocalDate, Int>): LocalDate? {
    // The sum only changes on a counted day, and the total only where new terms take effect.
    val days = (counts.keys + vow.terms.map { it.effectiveFrom }).sorted()
    val dated = counts.entries.sortedBy { it.key }
    var counted = 0
    var done = 0L
    return days.firstOrNull { day ->
        while (counted < dated.size && dated[counted].key <= day) done += dated[counted++].value
        val inForce = vow.terms.indexOfLast { it.effectiveFrom <= day }
        inForce >= 0 && done >= vow.terms.drop(inForce).maxOf { it.toRecord }
    }
}

/** A vow still shows as active on its completion day, and is completed from the next. */
internal fun status(vow: VowFacts, counts: Map<LocalDate, Int>, today: LocalDate): VowStatus =
    status(vow, completionDay(vow, counts), planEnd(vow), today)

/** The last planned day; a vow with no end date never runs past it, so it never expires. */
internal fun planEnd(vow: VowFacts): LocalDate =
    if (vow.openEnded) LocalDate.MAX else plan(vow.requiredCheckIn, vow.terms).end

/** [status] from a [completion] day and plan end already worked out. */
internal fun status(vow: VowFacts, completion: LocalDate?, planEnd: LocalDate, today: LocalDate): VowStatus = when {
    vow.closedDate != null && today >= vow.closedDate -> VowStatus.CLOSED
    completion != null && today > completion -> VowStatus.COMPLETED
    today < vow.startDate -> VowStatus.NOT_STARTED
    today > planEnd -> VowStatus.EXPIRED
    else -> VowStatus.ACTIVE
}

/** Whether the vow is one to keep on [date]; [completion] is its [completionDay]. */
internal fun isActiveOn(vow: VowFacts, completion: LocalDate?, date: LocalDate): Boolean =
    date >= vow.startDate &&
        (vow.closedDate == null || date < vow.closedDate) &&
        (completion == null || date <= completion)

/** Whether [isActiveOn] holds on any day from [from] to [through], both included. */
internal fun isActiveDuring(vow: VowFacts, completion: LocalDate?, from: LocalDate, through: LocalDate): Boolean =
    vow.startDate <= through &&
        (vow.closedDate == null || vow.closedDate > from) &&
        (completion == null || completion >= from)

/** The closed date for a vow closed [today]: like a deleted goal, it keeps today if there's work on it. */
internal fun closingDate(today: LocalDate, todaysCount: Int): LocalDate = deletionDate(today, todaysCount)
