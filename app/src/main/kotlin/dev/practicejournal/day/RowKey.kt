package dev.practicejournal.day

/** A row on the day screen: a daily goal's or a vow's. Their ids are counted separately. */
sealed interface RowKey {
    data class Goal(val id: Long) : RowKey
    data class Vow(val id: Long) : RowKey
}
