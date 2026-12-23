package dev.practicejournal.core.vows.model

/** What stops a vow from being saved. */
enum class VowProblem {
    NAME_TOO_LONG,
    TOTAL_INVALID,

    /** 已完成 isn't a whole number below the total. */
    CARRIED_INVALID,
    DURATION_INVALID,
    END_BEFORE_START,
}
