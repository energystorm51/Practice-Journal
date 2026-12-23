package dev.practicejournal.core.vows.model

import dev.practicejournal.core.goals.model.PracticeType

/**
 * The vows to keep on one day, in the order set. [enhanced] is true on a lotus day that also
 * kept every one of them.
 */
data class VowDay(val rows: List<VowRow>, val enhanced: Boolean)

/** One vow on one day, as it stood by the end of that day. */
data class VowRow(
    val id: Long,
    val type: PracticeType,
    val name: String?,
    val checkIn: CheckIn,
    val count: Int, // recorded that day
    val amount: Int, // what the period holding that day asks for
    val periodProgress: Int, // recorded in that period through that day
    val met: Boolean,
    val done: Int, // everything recorded through that day
    val total: Int, // the total in force that day
    val expired: Boolean, // the day is after the plan's end
)
