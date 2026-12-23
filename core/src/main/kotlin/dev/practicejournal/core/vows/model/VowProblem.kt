package dev.practicejournal.core.vows.model

/** What stops a vow from being saved. */
enum class VowProblem { NAME_TOO_LONG, TOTAL_INVALID, DURATION_INVALID, END_BEFORE_START }
