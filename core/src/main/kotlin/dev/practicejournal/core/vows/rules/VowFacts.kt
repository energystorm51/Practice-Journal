package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import java.time.LocalDate

/**
 * One version of a vow's total, what was already done ([carriedOver]) and deadline. Across a vow's rows:
 * - [effectiveFrom] is never after [periodsFrom], and neither goes backwards from row to row.
 * - [periodsFrom] is the day after a period of the plan so far, or the start date in the first row.
 * - The first row has both dates on the vow's start date, and ends on or after it.
 */
internal data class VowTerms(
    val effectiveFrom: LocalDate, // start of the first period whose amount uses these terms
    val periodsFrom: LocalDate, // first day of the periods built from these terms
    val total: Int,
    val endDate: LocalDate,
    val anchor: Anchor,
    val carriedOver: Int = 0, // done before the vow was recorded here, such as on paper; below total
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
    val checkIn: CheckIn,
    val sortOrder: Int,
    val closedDate: LocalDate?,
    val expiryPromptedFor: LocalDate?,
    val terms: List<VowTerms>, // oldest first; the first takes effect on startDate
)
