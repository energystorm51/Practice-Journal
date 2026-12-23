package dev.practicejournal.vows

import dev.practicejournal.core.vows.model.PeriodState
import dev.practicejournal.core.vows.model.VowPeriodView

/** How many periods the 每期 card shows at once, so a vow's page fits on one screen. */
internal const val PERIODS_PER_PAGE = 8

/**
 * One page of a vow's periods. [page] counts from 0; [count] is at least 1, even with no
 * periods, so there's always a page to show.
 */
data class PeriodPages(val page: Int, val count: Int, val shown: List<VowPeriodView>) {

    val hasPrevious: Boolean get() = page > 0
    val hasNext: Boolean get() = page < count - 1

    companion object {
        /**
         * The page [chosen] by the user, kept within the pages there are; until one is chosen,
         * the page holding the current period, or the last page once there's none left to come
         * (a finished vow), or else the first (a vow not yet started).
         */
        fun of(periods: List<VowPeriodView>, chosen: Int?): PeriodPages {
            val count = maxOf(1, (periods.size + PERIODS_PER_PAGE - 1) / PERIODS_PER_PAGE)
            val page = (chosen ?: openingPage(periods, count)).coerceIn(0, count - 1)
            val from = page * PERIODS_PER_PAGE
            return PeriodPages(page, count, periods.subList(from, minOf(periods.size, from + PERIODS_PER_PAGE)))
        }

        private fun openingPage(periods: List<VowPeriodView>, count: Int): Int {
            val current = periods.indexOfFirst { it.state == PeriodState.CURRENT }
            return when {
                current >= 0 -> current / PERIODS_PER_PAGE
                periods.none { it.state == PeriodState.PLANNED } -> count - 1
                else -> 0
            }
        }
    }
}
