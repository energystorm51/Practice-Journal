package dev.practicejournal.core.vows.model

/** Every vow, split as the vow list shows them. */
data class VowList(
    val active: List<VowSummary>, // not started, active and expired, in the order set
    val finished: List<VowSummary>, // completed and closed, the latest finished first
)
