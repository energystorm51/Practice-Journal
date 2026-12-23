package dev.practicejournal.day

/**
 * Edit mode's boxes before 保存: what each box holds, by row, next to the saved counts. The
 * boxes only accept digits, so every draft is a count; blank is 0.
 */
data class CountEdit(private val saved: Map<RowKey, Int>, val drafts: Map<RowKey, String>) {

    /** What each box means, for the ring and the ticks while editing. */
    val counts: Map<RowKey, Int> get() = drafts.mapValues { (_, text) -> text.toIntOrNull() ?: 0 }

    /** The boxes that differ from what's saved: the ones 保存 writes. */
    val changed: Map<RowKey, String> get() = drafts.filter { (id, _) -> counts[id] != saved[id] }

    val hasChanges: Boolean get() = changed.isNotEmpty()

    fun typed(key: RowKey, text: String): CountEdit = copy(drafts = drafts + (key to text))

    companion object {
        fun start(saved: Map<RowKey, Int>) = CountEdit(saved, saved.mapValues { (_, count) -> count.toString() })
    }
}
