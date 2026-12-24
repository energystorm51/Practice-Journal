package dev.practicejournal.core.vows.model

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.rules.isEnhanced
import dev.practicejournal.core.vows.rules.isMet

/**
 * The vows to keep on one day, in the order set. [enhanced] is true on a lotus day that also
 * kept every one of them that asks for an amount.
 */
data class VowDay(val rows: List<VowRow>, val enhanced: Boolean)

/** One vow on one day, as it stood by the end of that day. */
data class VowRow(
    val id: Long,
    val type: PracticeType,
    val name: String?,
    val checkIn: CheckIn?, // null for a vow with no check-in period
    val count: Int, // recorded that day
    val amount: Int?, // what the period holding that day asks for; null for a vow with no end date and no amount set
    val periodProgress: Int, // recorded in that period through that day
    val met: Boolean, // false when there's no amount to meet
    val done: Int, // 已完成 carried over, plus everything recorded through that day
    val total: Int, // the total in force that day
    val expired: Boolean, // the day is after the plan's end
) {
    /** Nothing asked of the period, as with a vow with no end date and no amount set: just a count. */
    val recordsOnly: Boolean get() = amount == null
}

/**
 * This row as it would read with [count] recorded that day in place of the saved count, so a
 * count can be shown before it's saved. The period's progress and the vow's total done move by
 * the same difference, and whether the period is met is worked out again from the new progress.
 */
fun VowRow.withCount(count: Int): VowRow {
    val difference = count - this.count
    val progress = periodProgress + difference
    val met = amount?.let { isMet(it, progress) } ?: false
    return copy(count = count, periodProgress = progress, done = done + difference, met = met)
}

/**
 * Whether a day is enhanced: a [lotus] day on which every vow in [rows], the vows active that
 * day, is met. Vows that ask for no amount never count, either way. Works the
 * same on rows previewed with [withCount] before they're saved.
 */
fun isEnhancedDay(lotus: Boolean, rows: List<VowRow>): Boolean =
    isEnhanced(lotus, rows.filterNot { it.recordsOnly }.map { it.met })
