package dev.practicejournal.vows

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowProblem
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotEquals
import org.junit.Test

class VowFormTest {

    @Test fun `whole averages have no decimals`() = assertEquals("3", formatHundredths(300))

    @Test fun `trailing zeros are trimmed`() = assertEquals("2.5", formatHundredths(250))

    @Test fun `two decimals stay`() = assertEquals("2.74", formatHundredths(274))

    @Test fun `a small fraction keeps its leading zero`() = assertEquals("0.05", formatHundredths(5))

    private val today = LocalDate.parse("2026-12-23")
    private val form = VowForm(
        mode = VowSheetMode.CREATE, vowId = null, today = today, type = PracticeType.BAIHUA, name = "",
        totalText = "", start = today, deadlineChoice = DeadlineChoice.DURATION, durationText = "",
        durationUnit = DurationUnit.MONTH, endDate = today, checkIn = CheckIn.DAY, countFrom = today,
        problems = setOf(VowProblem.TOTAL_INVALID, VowProblem.DURATION_INVALID),
    )

    @Test fun `empty boxes aren't marked wrong`() = assertEquals(emptySet<VowProblem>(), form.shownProblems)

    @Test fun `typed boxes are`() = assertEquals(
        setOf(VowProblem.TOTAL_INVALID, VowProblem.DURATION_INVALID),
        form.copy(totalText = "0", durationText = "x").shownProblems,
    )

    @Test fun `已完成 typed at or above the total is marked wrong`() = assertEquals(
        setOf(VowProblem.CARRIED_INVALID),
        form.copy(carriedText = "100", problems = setOf(VowProblem.CARRIED_INVALID)).shownProblems,
    )

    @Test fun `a new estimate is needed when 已完成 changes`() {
        val before = form.copy(totalText = "100").estimateInput
        assertEquals(before, form.copy(totalText = "100").estimateInput)
        assertNotEquals(before, form.copy(totalText = "100", carriedText = "10").estimateInput)
    }

    @Test fun `已完成 reads as a number, blank as 0`() {
        assertEquals(0, form.carried)
        assertEquals(12, form.copy(carriedText = " 12 ").carried)
    }

    @Test fun `with no deadline there's nothing to estimate, so it can go on`() {
        val open = form.copy(totalText = "100", hasDeadline = false, problems = emptySet())
        assertEquals(null, open.deadline)
        assertEquals(null, open.estimateInput)
        assertEquals(true, open.canGoNext)
    }

    @Test fun `an amount per period typed wrong is marked, blank isn't`() {
        val open = form.copy(totalText = "100", hasDeadline = false)
        assertEquals(
            setOf(VowProblem.PERIOD_AMOUNT_INVALID),
            open.copy(periodAmountText = "0", problems = setOf(VowProblem.PERIOD_AMOUNT_INVALID)).shownProblems,
        )
        assertEquals(20, open.copy(periodAmountText = " 20 ").periodAmount)
        assertEquals(null, open.periodAmount)
    }

    @Test fun `a form has edits once anything typed differs from what it opened with`() {
        val opened = form.opened()
        assertFalse(opened.hasEdits)
        assertTrue(opened.copy(totalText = "100").hasEdits)
        assertTrue(opened.copy(start = today.minusDays(1)).hasEdits)
        assertTrue(opened.copy(checkIn = CheckIn.WEEK).hasEdits)
        assertTrue(opened.copy(hasDeadline = false).hasEdits)
        assertTrue(opened.copy(deadlineChoice = DeadlineChoice.END_DATE).hasEdits)
        assertTrue(opened.copy(durationUnit = DurationUnit.WEEK).hasEdits)
        assertFalse("typed and then put back", opened.copy(totalText = "1").copy(totalText = "").hasEdits)
        // What's worked out from the typing isn't an edit.
        assertFalse(opened.copy(problems = emptySet(), completion = today, saving = true).hasEdits)
    }
}
