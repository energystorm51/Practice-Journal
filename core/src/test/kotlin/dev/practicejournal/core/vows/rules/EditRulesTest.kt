package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    // Four full weeks, 2027-01-04 to 2027-01-31, 25 each.
    private val vow = VowFacts(
        id = 1,
        type = PracticeType.NIANJING,
        name = null,
        startDate = d("2027-01-04"),
        checkIn = CheckIn.WEEK,
        sortOrder = 0,
        closedDate = null,
        expiryPromptedFor = null,
        terms = listOf(VowTerms(d("2027-01-04"), d("2027-01-04"), 100, d("2027-01-31"), Anchor.START)),
    )

    private fun terms(effectiveFrom: String, periodsFrom: String, total: Int, endDate: String = "2027-01-31") =
        VowTerms(d(effectiveFrom), d(periodsFrom), total, d(endDate), Anchor.START)

    private fun change(
        today: String,
        total: Int,
        counts: Map<LocalDate, Int> = emptyMap(),
        endDate: String = "2027-01-31",
        vow: VowFacts = this.vow,
    ) = newTerms(vow, counts, d(today), total, d(endDate), Anchor.START, carriedOver = 0)

    private fun VowFacts.with(new: VowTerms) = copy(terms = withTerms(terms, new))

    private fun amountsOf(vow: VowFacts, counts: Map<LocalDate, Int> = emptyMap()) =
        amounts(vow, counts, d("2027-01-04")).map { it.amount }

    @Test fun `a change to what's carried over has the same timing as a total change`() {
        assertEquals(
            VowTerms(d("2027-01-11"), d("2027-01-18"), 100, d("2027-01-31"), Anchor.START, carriedOver = 30),
            newTerms(vow, emptyMap(), d("2027-01-13"), 100, d("2027-01-31"), Anchor.START, carriedOver = 30),
        )
        val met = mapOf(d("2027-01-04") to 25, d("2027-01-12") to 25)
        assertEquals(
            VowTerms(d("2027-01-18"), d("2027-01-18"), 100, d("2027-01-31"), Anchor.START, carriedOver = 30),
            newTerms(vow, met, d("2027-01-13"), 100, d("2027-01-31"), Anchor.START, carriedOver = 30),
        )
    }

    @Test fun `a change applies to an unmet period at once`() =
        assertEquals(terms("2027-01-11", "2027-01-18", 200), change("2027-01-13", 200))

    @Test fun `a change waits for the next period once this one is met`() {
        // 25 the first week leaves 75, so the second asks for 25.
        val counts = mapOf(d("2027-01-04") to 25, d("2027-01-12") to 25)
        assertEquals(terms("2027-01-18", "2027-01-18", 200), change("2027-01-13", 200, counts))
    }

    @Test fun `extending an overdue vow begins after the current overdue period`() = assertEquals(
        terms("2027-02-08", "2027-02-15", 100, "2027-02-28"),
        change("2027-02-10", 100, endDate = "2027-02-28"),
    )

    @Test fun `a change before the start replaces the first terms`() {
        val new = change("2027-01-01", 200)
        assertEquals(terms("2027-01-04", "2027-01-04", 200), new)
        assertEquals(listOf(new), withTerms(vow.terms, new))
    }

    @Test fun `past amounts stay after a change`() {
        val counts = mapOf(d("2027-01-04") to 25)
        val changed = vow.with(change("2027-01-13", 200, counts))
        assertEquals(listOf(25, 58, 88, 175), amountsOf(changed, counts))
    }

    @Test fun `a second change in a period replaces the first`() {
        val once = vow.with(change("2027-01-05", 200))
        val new = change("2027-01-06", 300, vow = once)
        assertEquals(listOf(vow.terms.single(), new), withTerms(once.terms, new))
    }

    @Test fun `a second change is judged as if the first never happened`() {
        // Lowering the total to 20 makes the first week's 10 enough; the correction doesn't wait.
        val counts = mapOf(d("2027-01-05") to 10)
        val mistake = vow.with(change("2027-01-05", 20, counts))
        val new = change("2027-01-06", 100, counts, vow = mistake)
        assertEquals(terms("2027-01-04", "2027-01-11", 100), new)
        assertEquals(listOf(vow.terms.single(), new), withTerms(mistake.terms, new))
        assertNull(completionDay(mistake.copy(terms = withTerms(mistake.terms, new)), counts))
    }

    @Test fun `a change that no longer waits replaces the one that did`() {
        val met = mapOf(d("2027-01-11") to 100)
        val waiting = vow.with(change("2027-01-13", 200, met))
        // The count is taken back, so the next change applies to the current week.
        val new = change("2027-01-14", 300, vow = waiting)
        assertEquals(listOf(vow.terms.single(), new), withTerms(waiting.terms, new))
    }

    @Test fun `a change keeps the terms that laid out the current period`() {
        val first = change("2027-01-05", 100, mapOf(d("2027-01-04") to 25), endDate = "2027-02-07")
        val extended = vow.with(first)
        val new = change("2027-01-12", 200, endDate = "2027-02-07", vow = extended)
        assertEquals(listOf(vow.terms.single(), first, new), withTerms(extended.terms, new))
    }

    @Test fun `a change to a vow with no end date applies to the current period at once`() {
        val open = vow.copy(terms = listOf(VowTerms(d("2027-01-04"), d("2027-01-04"), 100, null, Anchor.START)))
        val met = mapOf(d("2027-01-12") to 90)
        assertEquals(
            VowTerms(d("2027-01-11"), d("2027-01-18"), 200, null, Anchor.START, carriedOver = 5),
            newTerms(open, met, d("2027-01-13"), 200, null, Anchor.START, carriedOver = 5),
        )
    }

    @Test fun `a change to a vow with no end date waits for the next period once its amount is met`() {
        val open = vow.copy(terms = listOf(VowTerms(d("2027-01-04"), d("2027-01-04"), 100, null, Anchor.START, periodAmount = 20)))
        val met = mapOf(d("2027-01-12") to 20)
        assertEquals(
            VowTerms(d("2027-01-18"), d("2027-01-18"), 100, null, Anchor.START, periodAmount = 30),
            newTerms(open, met, d("2027-01-13"), 100, null, Anchor.START, carriedOver = 0, periodAmount = 30),
        )
        val short = mapOf(d("2027-01-12") to 19)
        assertEquals(
            VowTerms(d("2027-01-11"), d("2027-01-18"), 100, null, Anchor.START, periodAmount = null),
            newTerms(open, short, d("2027-01-13"), 100, null, Anchor.START, carriedOver = 0, periodAmount = null),
        )
    }

    @Test fun `an amount added to a vow with no end date applies to the current period`() {
        val open = vow.copy(terms = listOf(VowTerms(d("2027-01-04"), d("2027-01-04"), 100, null, Anchor.START)))
        assertEquals(
            VowTerms(d("2027-01-11"), d("2027-01-18"), 100, null, Anchor.START, periodAmount = 10),
            newTerms(open, mapOf(d("2027-01-12") to 90), d("2027-01-13"), 100, null, Anchor.START, carriedOver = 0, periodAmount = 10),
        )
    }

    @Test fun `a change to a vow with no check-in period applies from today`() {
        val plain = vow.copy(checkIn = null, terms = listOf(VowTerms(d("2027-01-04"), d("2027-01-04"), 100, null, Anchor.START)))
        assertEquals(
            VowTerms(d("2027-01-13"), d("2027-01-13"), 120, null, Anchor.START, carriedOver = 5),
            newTerms(plain, emptyMap(), d("2027-01-13"), 120, null, Anchor.START, carriedOver = 5),
        )
    }
}
