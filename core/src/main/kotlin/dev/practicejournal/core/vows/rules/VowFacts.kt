package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import java.time.LocalDate

/**
 * One version of a vow's total, what was already done ([carriedOver]) and deadline. Across a vow's rows:
 * - [effectiveFrom] is never after [periodsFrom], and neither goes backwards from row to row.
 * - [periodsFrom] is the day after a period of the plan so far, or the start date in the first row.
 *   A vow with no check-in period has no periods, so a later row's is the day the change was made.
 * - The first row has both dates on the vow's start date, and ends on or after it.
 */
internal data class VowTerms(
    val effectiveFrom: LocalDate, // start of the first period whose amount uses these terms
    val periodsFrom: LocalDate, // first day of the periods built from these terms
    val total: Int,
    val endDate: LocalDate?, // null: no end date, so no periods planned ahead and no amounts
    val anchor: Anchor, // START when there's no end date
    val carriedOver: Int = 0, // done before the vow was recorded here, such as on paper; below total
    val periodAmount: Int? = null, // no end date only: a fixed amount per period, or null to just record
) {
    /** What's still to be recorded for these terms. */
    val toRecord: Int get() = total - carriedOver
}

/** What is stored about a vow, apart from its counts. */
internal data class VowFacts(
    val id: Long,
    val type: PracticeType,
    val name: String?,
    val startDate: LocalDate, // authoritative; the first row's periodsFrom equals it
    val checkIn: CheckIn?, // null only for a vow with no end date and no check-in period, which has no periods
    val sortOrder: Int,
    val closedDate: LocalDate?,
    val expiryPromptedFor: LocalDate?,
    val terms: List<VowTerms>, // oldest first; the first takes effect on startDate
) {
    /** Made with no end date. That's chosen when the vow is made, so every version of its terms agrees. */
    val openEnded: Boolean get() = terms.first().endDate == null

    /** The check-in period of a vow that must have one: every vow with an end date does. */
    val requiredCheckIn: CheckIn get() = requireNotNull(checkIn) { "vow $id has no check-in period" }
}
