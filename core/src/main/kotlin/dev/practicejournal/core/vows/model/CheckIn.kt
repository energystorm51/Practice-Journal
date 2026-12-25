package dev.practicejournal.core.vows.model

/**
 * How often a vow is checked in on.
 *
 * [code] is what the database and exports store. Never change an existing code.
 */
enum class CheckIn(val code: String) {
    DAY("day"),
    WEEK("week"),
    MONTH("month"),
    YEAR("year"),
    ;

    companion object {
        fun fromCode(code: String): CheckIn = entries.first { it.code == code }
    }
}
