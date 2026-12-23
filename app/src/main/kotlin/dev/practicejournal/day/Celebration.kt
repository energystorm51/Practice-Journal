package dev.practicejournal.day

import dev.practicejournal.core.days.model.DayStatus

/**
 * The gold sparkle plays only when you finish today yourself (spec §4.2): the saved day goes
 * from in progress to a lotus while the screen is open. Opening a day that's already a lotus,
 * or completing a past day, doesn't play it.
 */
internal fun justFinishedToday(before: DayStatus?, after: DayStatus): Boolean =
    before == DayStatus.IN_PROGRESS && after == DayStatus.LOTUS

/** Counts the finishes, so each one starts the sparkle once: the ring replays on a new number. */
internal fun nextCelebration(count: Int, before: DayStatus?, after: DayStatus): Int =
    if (justFinishedToday(before, after)) count + 1 else count

/**
 * The rays play, like the sparkle, only when a change made on today makes it enhanced: a lotus
 * that now keeps every vow too. Opening a day that's already enhanced, or enhancing a past day,
 * doesn't play them.
 */
internal fun nextRays(count: Int, before: Boolean?, after: Boolean, isToday: Boolean): Int =
    if (isToday && before == false && after) count + 1 else count
