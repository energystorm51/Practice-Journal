package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.VowLimits.MAX_DURATION
import dev.practicejournal.core.vows.model.VowLimits.MAX_NAME_LENGTH
import dev.practicejournal.core.vows.model.VowLimits.MAX_TOTAL
import dev.practicejournal.core.vows.model.VowProblem
import java.time.LocalDate

/** A vow's total is a whole number from 1 to [MAX_TOTAL], or null. */
internal fun parseTotal(text: String): Int? {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || !trimmed.all { it in '0'..'9' }) return null
    return trimmed.toIntOrNull()?.takeIf { it in 1..MAX_TOTAL }
}

/** What stops a vow from being saved. The name is optional, and trimmed first. */
internal fun vowProblems(name: String, totalText: String, start: LocalDate, deadline: Deadline): Set<VowProblem> =
    buildSet {
        val trimmed = name.trim()
        if (trimmed.codePointCount(0, trimmed.length) > MAX_NAME_LENGTH) add(VowProblem.NAME_TOO_LONG)
        if (parseTotal(totalText) == null) add(VowProblem.TOTAL_INVALID)
        when (deadline) {
            is Deadline.Duration ->
                if (deadline.amount !in 1..MAX_DURATION) add(VowProblem.DURATION_INVALID)
            is Deadline.EndDate ->
                if (deadline.date < start) add(VowProblem.END_BEFORE_START)
        }
    }
