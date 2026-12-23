package dev.practicejournal.core.vows.model

import java.time.LocalDate

/** One check-in period, both dates included. [weight] is its share when a total is split. */
data class Period(val start: LocalDate, val end: LocalDate, val weight: Double)
