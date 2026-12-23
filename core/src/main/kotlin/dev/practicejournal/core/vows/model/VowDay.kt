package dev.practicejournal.core.vows.model

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.rules.isEnhanced
import dev.practicejournal.core.vows.rules.isMet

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
    val done: Int, // 已完成 carried over, plus everything recorded through that day
    val total: Int, // the total in force that day
    val expired: Boolean, // the day is after the plan's end
)

/**
 * This row as it would read with [count] recorded that day in place of the saved count, so a
 * count can be shown before it's saved. The period's progress and the vow's total done move by
 * the same difference, and whether the period is met is worked out again from the new progress.
 */
fun VowRow.withCount(count: Int): VowRow {
    val difference = count - this.count
    val progress = periodProgress + difference
    return copy(count = count, periodProgress = progress, done = done + difference, met = isMet(amount, progress))
}

/**
 * Whether a day is enhanced: a [lotus] day on which every vow in [rows], the vows active that
 * day, is met. Works the same on rows previewed with [withCount] before they're saved.
 */
fun isEnhancedDay(lotus: Boolean, rows: List<VowRow>): Boolean = isEnhanced(lotus, rows.map { it.met })
