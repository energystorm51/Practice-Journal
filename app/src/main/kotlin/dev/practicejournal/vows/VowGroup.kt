package dev.practicejournal.vows

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.VowSummary

/** The active vows of one type, in their own order. */
data class VowGroup(val type: PracticeType, val vows: List<VowSummary>)

/** [active] grouped by type, as on 功课: the types in their fixed order, only those with a vow. */
fun vowGroups(active: List<VowSummary>): List<VowGroup> =
    active.groupBy { it.type }.toSortedMap().map { (type, vows) -> VowGroup(type, vows) }
