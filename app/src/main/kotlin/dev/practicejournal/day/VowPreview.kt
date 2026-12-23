package dev.practicejournal.day

import dev.practicejournal.core.vows.model.VowRow

/**
 * A vow's row as it would read with [count] typed in place of the day's saved count, so the
 * ticks follow the boxes in edit mode. The period's total moves by the same difference, and it's
 * met once that reaches the amount (an amount of 0 is always met).
 */
internal fun VowRow.withCount(count: Int): VowRow {
    val difference = count - this.count
    val progress = periodProgress + difference
    return copy(count = count, periodProgress = progress, done = done + difference, met = progress >= amount)
}
