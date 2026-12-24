package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Deadline
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.VowProblem
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VowInputRulesTest {

    private val start = LocalDate.parse("2026-12-22")
    private val year = Deadline.Duration(1, DurationUnit.YEAR)

    private fun problems(name: String = "", total: String = "1000", deadline: Deadline = year) =
        vowProblems(PracticeType.NIANJING, name, total, "", start, deadline)

    @Test fun `a total is a whole number from 1 to 999999`() {
        assertEquals(1, parseTotal(" 1 "))
        assertEquals(999_999, parseTotal("999999"))
        listOf("", "0", "1000000", "abc", "-1", "+1", "1.5", "99999999999").forEach { assertNull(it, parseTotal(it)) }
    }

    @Test fun `a vow's count is blank for 0 or a whole number up to the largest total`() {
        assertEquals(0, parseVowCount(" "))
        assertEquals(0, parseVowCount("0"))
        assertEquals(150_000, parseVowCount("150000"))
        assertEquals(999_999, parseVowCount(" 999999 "))
        listOf("1000000", "abc", "-1", "1.5").forEach { assertNull(it, parseVowCount(it)) }
    }

    @Test fun `the name is optional`() {
        assertEquals(emptySet<VowProblem>(), problems(name = ""))
        assertEquals(emptySet<VowProblem>(), problems(name = "  " + "愿".repeat(20) + "  "))
    }

    @Test fun `a long name is refused`() =
        assertEquals(setOf(VowProblem.NAME_TOO_LONG), problems(name = "愿".repeat(21)))

    @Test fun `a bad total is refused`() {
        listOf("0", "1000000", "abc").forEach {
            assertEquals(it, setOf(VowProblem.TOTAL_INVALID), problems(total = it))
        }
    }

    @Test fun `a duration is from 1 to 999`() {
        listOf(0, 1000).forEach {
            val deadline = Deadline.Duration(it, DurationUnit.DAY)
            assertEquals(setOf(VowProblem.DURATION_INVALID), problems(deadline = deadline))
        }
        assertEquals(emptySet<VowProblem>(), problems(deadline = Deadline.Duration(999, DurationUnit.YEAR)))
    }

    @Test fun `the end date can't be before the start`() {
        assertEquals(emptySet<VowProblem>(), problems(deadline = Deadline.EndDate(start)))
        assertEquals(
            setOf(VowProblem.END_BEFORE_START),
            problems(deadline = Deadline.EndDate(start.minusDays(1))),
        )
    }

    @Test fun `what's carried over is optional and must be below the total`() {
        assertEquals(emptySet<VowProblem>(), vowProblems(PracticeType.NIANJING, "", "1000", "", start, year))
        assertEquals(emptySet<VowProblem>(), vowProblems(PracticeType.NIANJING, "", "1000", " 999 ", start, year))
        listOf("1000", "1001", "abc", "-1").forEach {
            assertEquals(it, setOf(VowProblem.CARRIED_INVALID), vowProblems(PracticeType.NIANJING, "", "1000", it, start, year))
        }
        assertEquals(setOf(VowProblem.TOTAL_INVALID), vowProblems(PracticeType.NIANJING, "", "", "5", start, year))
    }

    @Test fun `what's carried over is blank for 0 or a whole number`() {
        assertEquals(0, parseCarried(""))
        assertEquals(12, parseCarried(" 12 "))
        assertNull(parseCarried("x"))
    }

    @Test fun `a 其他 vow needs a name, the others don't`() {
        assertEquals(setOf(VowProblem.NAME_REQUIRED), vowProblems(PracticeType.OTHER, "  ", "1000", "", start, year))
        assertEquals(emptySet<VowProblem>(), vowProblems(PracticeType.OTHER, "抄经", "1000", "", start, year))
        PracticeType.entries.filter { it != PracticeType.OTHER }.forEach {
            assertEquals(it.name, emptySet<VowProblem>(), vowProblems(it, "", "1000", "", start, year))
        }
    }

    private fun openProblems(amount: String, total: String = "50", carried: String = "") =
        vowProblems(PracticeType.NIANJING, "", total, carried, start, null, amount)

    @Test fun `a vow with no end date may ask for an amount per period, up to what's left`() {
        assertEquals("blank is none", emptySet<VowProblem>(), openProblems(" "))
        assertEquals(emptySet<VowProblem>(), openProblems("40", carried = "10"))
        listOf("0", "abc", "1.5", "41").forEach {
            assertEquals(it, setOf(VowProblem.PERIOD_AMOUNT_INVALID), openProblems(it, carried = "10"))
        }
        assertEquals(null, parsePeriodAmount(""))
        assertEquals(20, parsePeriodAmount(" 20 "))
    }

    @Test fun `a vow with an end date ignores the amount per period`() =
        assertEquals(emptySet<VowProblem>(), vowProblems(PracticeType.NIANJING, "", "50", "", start, year, "abc"))
}
