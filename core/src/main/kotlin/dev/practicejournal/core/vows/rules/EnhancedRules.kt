package dev.practicejournal.core.vows.rules

/**
 * A lotus day is enhanced when it also keeps every vow. [vowsMet] has one entry for each vow
 * active that day, true if it was met by the end of it. With no active vow there's nothing
 * more to keep, so the day isn't enhanced.
 */
internal fun isEnhanced(lotus: Boolean, vowsMet: List<Boolean>): Boolean =
    lotus && vowsMet.isNotEmpty() && vowsMet.all { it }
