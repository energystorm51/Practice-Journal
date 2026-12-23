package dev.practicejournal.vows

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowProblem
import java.time.LocalDate
import org.junit.Assert.assertEquals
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
}
