package dev.practicejournal.core.goals.rules

import dev.practicejournal.core.goals.model.GoalLimits.MAX_COUNT
import dev.practicejournal.core.goals.model.GoalLimits.MAX_NAME_LENGTH
import dev.practicejournal.core.goals.model.GoalProblem

/** A daily target is a whole number from 1 to [MAX_COUNT], or null. */
internal fun parseTarget(text: String): Int? = parseWholeNumber(text, 1..MAX_COUNT)

/** [text] as a whole number in [range], written in digits only, or null. */
internal fun parseWholeNumber(text: String, range: IntRange): Int? {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || !trimmed.all { it in '0'..'9' }) return null
    return trimmed.toIntOrNull()?.takeIf { it in range }
}

/** What stops a goal from being saved. The name is trimmed first; two goals may share a name. */
internal fun goalProblems(name: String, targetText: String): Set<GoalProblem> = buildSet {
    val trimmed = name.trim()
    when {
        trimmed.isEmpty() -> add(GoalProblem.NAME_MISSING)
        trimmed.codePointCount(0, trimmed.length) > MAX_NAME_LENGTH -> add(GoalProblem.NAME_TOO_LONG)
    }
    if (parseTarget(targetText) == null) add(GoalProblem.TARGET_INVALID)
}
