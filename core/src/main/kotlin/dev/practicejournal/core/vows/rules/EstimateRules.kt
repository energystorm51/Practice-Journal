package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.VowEstimate
import java.time.LocalDate

/** The estimate for a new vow. The input must have no [vowProblems]. */
internal fun estimate(checkIn: CheckIn, start: LocalDate, deadline: Deadline, total: Int): VowEstimate {
    val end = endDateOf(start, deadline)
    // Only the check-in and the terms matter to the amounts; the rest is filler.
    val vow = VowFacts(
        id = 0,
        type = PracticeType.NIANJING,
        name = null,
        startDate = start,
        checkIn = checkIn,
        sortOrder = 0,
        closedDate = null,
        expiryPromptedFor = null,
        terms = listOf(VowTerms(start, start, total, end, anchorOf(deadline))),
    )
    val planned = plannedAmounts(vow, emptyMap(), start)
    val weights = planned.fold(Fraction.of(0)) { sum, it -> sum + it.period.weight }
    return VowEstimate(
        endDate = end,
        averageHundredths = roundHalfUp(total * 100L * weights.den, weights.num),
        planned = (planned.firstOrNull { !it.period.isPartial } ?: planned.first()).amount,
        periodCount = planned.size,
    )
}
