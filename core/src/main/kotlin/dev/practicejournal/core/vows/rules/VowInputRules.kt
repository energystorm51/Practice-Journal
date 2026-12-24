package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.goals.rules.parseWholeNumber
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.VowLimits.MAX_DURATION
import dev.practicejournal.core.vows.model.VowLimits.MAX_NAME_LENGTH
import dev.practicejournal.core.vows.model.VowLimits.MAX_TOTAL
import dev.practicejournal.core.vows.model.VowProblem
import java.time.LocalDate

/** A vow's total is a whole number from 1 to [MAX_TOTAL], or null. */
internal fun parseTotal(text: String): Int? = parseWholeNumber(text, 1..MAX_TOTAL)

/**
 * What a vow's number box means: blank is 0, and a whole number up to [MAX_TOTAL] is itself.
 * Its limit is the total's, not a goal's, because ticking can record a whole period's amount
 * on one day. Anything else is null, so the box keeps its last good value.
 */
internal fun parseVowCount(text: String): Int? = if (text.isBlank()) 0 else parseWholeNumber(text, 0..MAX_TOTAL)

/** 已完成, what was done before the vow was recorded here: blank is 0. Below the total is checked apart. */
internal fun parseCarried(text: String): Int? = if (text.isBlank()) 0 else parseWholeNumber(text, 0..MAX_TOTAL)

/** A fixed amount per period, for a vow with no end date: a whole number from 1, or null when blank or not a number. */
internal fun parsePeriodAmount(text: String): Int? = parseWholeNumber(text, 1..MAX_TOTAL)

/**
 * What stops a vow from being saved. The name is trimmed first, and is optional except for a
 * 其他 vow, which needs one to say what it is. 已完成 is optional and must be below the total.
 * A null [deadline] is a vow with no end date, which may set a fixed amount per period:
 * [periodAmountText], blank for none, and no more than the total less 已完成. With an end date
 * it's ignored.
 */
internal fun vowProblems(
    type: PracticeType,
    name: String,
    totalText: String,
    carriedText: String,
    start: LocalDate,
    deadline: Deadline?,
    periodAmountText: String = "",
): Set<VowProblem> =
    buildSet {
        val trimmed = name.trim()
        if (trimmed.codePointCount(0, trimmed.length) > MAX_NAME_LENGTH) add(VowProblem.NAME_TOO_LONG)
        if (type == PracticeType.OTHER && trimmed.isEmpty()) add(VowProblem.NAME_REQUIRED)
        val total = parseTotal(totalText)
        if (total == null) add(VowProblem.TOTAL_INVALID)
        val carried = parseCarried(carriedText)
        if (carried == null || (total != null && carried >= total)) add(VowProblem.CARRIED_INVALID)
        when (deadline) {
            is Deadline.Duration ->
                if (deadline.amount !in 1..MAX_DURATION) add(VowProblem.DURATION_INVALID)
            is Deadline.EndDate ->
                if (deadline.date < start) add(VowProblem.END_BEFORE_START)
            null -> if (periodAmountText.isNotBlank()) {
                val amount = parsePeriodAmount(periodAmountText)
                val left = if (total != null && carried != null) total - carried else MAX_TOTAL
                if (amount == null || amount > left) add(VowProblem.PERIOD_AMOUNT_INVALID)
            }
        }
    }
