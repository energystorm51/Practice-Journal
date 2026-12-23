package dev.practicejournal.core.vows.model

import java.time.LocalDate

/** What a vow would ask for, to show before it's made. */
data class VowEstimate(
    val endDate: LocalDate,
    val averageHundredths: Long, // average per full period, in hundredths
    val planned: Int, // the first full period's amount if kept to plan; the first period's if none is full
    val periodCount: Int,
)
