package dev.practicejournal.core.vows.model

/** What stops a vow from being saved. */
enum class VowProblem {
    NAME_TOO_LONG,

    /** A 其他 vow has no name: without one it wouldn't say what it is. */
    NAME_REQUIRED,
    TOTAL_INVALID,

    /** 已完成 isn't a whole number below the total. */
    CARRIED_INVALID,
    DURATION_INVALID,
    END_BEFORE_START,

    /** A vow with no end date's amount per period isn't a whole number from 1 to the total less 已完成. */
    PERIOD_AMOUNT_INVALID,
}
