package dev.practicejournal.core.vows.model

import java.time.LocalDate

/** What a vow would ask for, to show before it's made. */
data class VowEstimate(
    val endDate: LocalDate,
    /** The average per full period, in hundredths. */
    val averageHundredths: Long,
    /** The first full period's amount if kept to plan; the first period's if none is full. */
    val planned: Int,
    val periodCount: Int,
)
