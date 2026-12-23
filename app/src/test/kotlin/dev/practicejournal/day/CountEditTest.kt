package dev.practicejournal.day

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Edit mode's unsaved boxes. Goal 1 has 7, vow 2 has 0. */
class CountEditTest {

    private val one = RowKey.Goal(1L)
    private val two = RowKey.Vow(2L)

    private val start = CountEdit.start(mapOf(one to 7, two to 0))

    @Test fun `each box starts with its saved count`() {
        assertEquals(mapOf(one to "7", two to "0"), start.drafts)
        assertFalse(start.hasChanges)
    }

    @Test fun `typing changes only that box`() {
        val edit = start.typed(one, "12")
        assertEquals(mapOf(one to "12", two to "0"), edit.drafts)
        assertEquals(mapOf(one to "12"), edit.changed)
        assertTrue(edit.hasChanges)
    }

    @Test fun `a cleared box counts as 0`() {
        val edit = start.typed(one, "").typed(two, "")
        assertEquals(mapOf(one to 0, two to 0), edit.counts)
        assertEquals(mapOf(one to ""), edit.changed)
    }

    @Test fun `typing the saved count back is no change`() {
        assertFalse(start.typed(one, "9").typed(one, "7").hasChanges)
    }
}
