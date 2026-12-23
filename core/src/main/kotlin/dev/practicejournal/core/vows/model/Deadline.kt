package dev.practicejournal.core.vows.model

import java.time.LocalDate

/** The unit a vow's duration is typed in. */
enum class DurationUnit { DAY, WEEK, MONTH, YEAR }

/** How a vow's deadline is set. */
sealed interface Deadline {
    data class Duration(val amount: Int, val unit: DurationUnit) : Deadline
    data class EndDate(val date: LocalDate) : Deadline
}
