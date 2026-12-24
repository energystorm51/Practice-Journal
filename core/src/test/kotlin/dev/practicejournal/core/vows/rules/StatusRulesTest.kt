package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusRulesTest {

    private fun d(text: String) = LocalDate.parse(text)

    private fun terms(from: String, total: Int, periodsFrom: String = from) =
        VowTerms(d(from), d(periodsFrom), total, d("2027-01-31"), Anchor.START)

    private fun vow(vararg terms: VowTerms, closedDate: String? = null) = VowFacts(
        id = 1,
        type = PracticeType.NIANJING,
        name = null,
        startDate = d("2027-01-04"),
        checkIn = CheckIn.WEEK,
        sortOrder = 0,
        closedDate = closedDate?.let(::d),
        expiryPromptedFor = null,
        terms = terms.toList(),
    )

    private val vow = vow(terms("2027-01-04", 100))

    private val done = mapOf(d("2027-01-05") to 60, d("2027-01-12") to 40)

    private fun statusOn(date: String, counts: Map<LocalDate, Int> = emptyMap(), vow: VowFacts = this.vow) =
        status(vow, counts, d(date))

    @Test fun `not started before the start date`() {
        assertEquals(VowStatus.NOT_STARTED, statusOn("2027-01-03"))
        assertEquals(VowStatus.ACTIVE, statusOn("2027-01-04"))
    }

    @Test fun `completed on the day the total is reached`() {
        assertEquals(d("2027-01-12"), completionDay(vow, done))
        assertEquals(VowStatus.ACTIVE, statusOn("2027-01-12", done))
        assertEquals(VowStatus.COMPLETED, statusOn("2027-01-13", done))
    }

    @Test fun `removing a past count undoes completion`() {
        val less = done - d("2027-01-05")
        assertNull(completionDay(vow, less))
        assertEquals(VowStatus.ACTIVE, statusOn("2027-01-13", less))
    }

    @Test fun `a total lowered to what's done completes at the change`() {
        val lowered = vow(terms("2027-01-04", 100), terms("2027-01-18", 60))
        val counts = mapOf(d("2027-01-05") to 60)
        assertEquals(d("2027-01-18"), completionDay(lowered, counts))
    }

    @Test fun `a total raised before it was reached puts completion off`() {
        val raised = vow(terms("2027-01-04", 100), terms("2027-01-11", 150, periodsFrom = "2027-01-18"))
        assertNull(completionDay(raised, done))
    }

    @Test fun `a raise waiting for the next period isn't lost when the old total is reached first`() {
        val raised = vow(terms("2027-01-04", 100), terms("2027-01-18", 200))
        val counts = mapOf(d("2027-01-12") to 100)
        assertNull(completionDay(raised, counts))
        assertEquals(VowStatus.ACTIVE, statusOn("2027-01-20", counts, raised))
    }

    @Test fun `a total lowered by mistake and put back doesn't complete the vow`() {
        val restored = vow(
            terms("2027-01-04", 100),
            terms("2027-01-11", 10, periodsFrom = "2027-01-18"),
            terms("2027-01-18", 100),
        )
        assertNull(completionDay(restored, mapOf(d("2027-01-11") to 10)))
    }

    @Test fun `expired after the end date`() {
        assertEquals(VowStatus.ACTIVE, statusOn("2027-01-31"))
        assertEquals(VowStatus.EXPIRED, statusOn("2027-02-01"))
    }

    @Test fun `closed from the closed date, ahead of every other status`() {
        val closed = vow(terms("2027-01-04", 100), closedDate = "2027-01-13")
        assertEquals(VowStatus.ACTIVE, statusOn("2027-01-12", vow = closed))
        assertEquals(VowStatus.CLOSED, statusOn("2027-01-13", done, closed))
    }

    @Test fun `status from a completion day and plan end already worked out`() {
        val end = plan(vow.requiredCheckIn, vow.terms).end
        listOf("2027-01-03", "2027-01-12", "2027-01-13", "2027-02-01").forEach { date ->
            assertEquals(date, statusOn(date, done), status(vow, completionDay(vow, done), end, d(date)))
        }
    }

    @Test fun `closing keeps today if it has a count`() {
        assertEquals(d("2027-01-13"), closingDate(d("2027-01-12"), 1))
        assertEquals(d("2027-01-12"), closingDate(d("2027-01-12"), 0))
    }

    @Test fun `active from the start to the completion day`() {
        val completion = d("2027-01-12")
        assertFalse(isActiveOn(vow, completion, d("2027-01-03")))
        assertTrue(isActiveOn(vow, completion, d("2027-01-04")))
        assertTrue(isActiveOn(vow, completion, completion))
        assertFalse(isActiveOn(vow, completion, d("2027-01-13")))
    }

    @Test fun `still active past the end date until closed`() {
        assertTrue(isActiveOn(vow, null, d("2027-03-01")))
        val closed = vow(terms("2027-01-04", 100), closedDate = "2027-01-13")
        assertTrue(isActiveOn(closed, null, d("2027-01-12")))
        assertFalse(isActiveOn(closed, null, d("2027-01-13")))
    }

    @Test fun `a vow is active somewhere in a span when its own days reach into it`() {
        val closed = vow(terms("2027-01-04", 100), closedDate = "2027-01-20")
        assertFalse("ends before", isActiveDuring(closed, null, d("2027-01-20"), d("2027-01-31")))
        assertTrue("closes inside", isActiveDuring(closed, null, d("2027-01-19"), d("2027-01-31")))
        assertFalse("starts after", isActiveDuring(vow, null, d("2026-12-01"), d("2027-01-03")))
        assertTrue("starts on the last day", isActiveDuring(vow, null, d("2026-12-01"), d("2027-01-04")))
        assertFalse("completed before", isActiveDuring(vow, d("2027-01-12"), d("2027-01-13"), d("2027-01-31")))
        assertTrue("completed inside", isActiveDuring(vow, d("2027-01-12"), d("2027-01-12"), d("2027-01-31")))
    }

    @Test fun `what's carried over counts towards completion`() {
        val carried = vow(VowTerms(d("2027-01-04"), d("2027-01-04"), 100, d("2027-01-31"), Anchor.START, carriedOver = 40))
        assertEquals(d("2027-01-05"), completionDay(carried, mapOf(d("2027-01-05") to 60)))
        assertNull(completionDay(carried, mapOf(d("2027-01-05") to 59)))
    }

    @Test fun `more carried over waiting for the next period doesn't complete the vow early`() {
        val raised = vow(
            terms("2027-01-04", 100),
            VowTerms(d("2027-01-18"), d("2027-01-18"), 100, d("2027-01-31"), Anchor.START, carriedOver = 50),
        )
        val counts = mapOf(d("2027-01-12") to 60)
        assertEquals("not while the old terms still need 100", d("2027-01-18"), completionDay(raised, counts))
    }

    @Test fun `less carried over from the next period on puts completion off`() {
        val lowered = vow(
            VowTerms(d("2027-01-04"), d("2027-01-04"), 100, d("2027-01-31"), Anchor.START, carriedOver = 50),
            VowTerms(d("2027-01-11"), d("2027-01-18"), 100, d("2027-01-31"), Anchor.START, carriedOver = 0),
        )
        assertNull(completionDay(lowered, mapOf(d("2027-01-05") to 50)))
    }

    @Test fun `a vow with no end date never expires, and completes at its total`() {
        val open = vow(VowTerms(d("2027-01-04"), d("2027-01-04"), 100, null, Anchor.START, carriedOver = 40))
        assertEquals(VowStatus.ACTIVE, statusOn("2030-01-01", vow = open))
        val counts = mapOf(d("2027-03-01") to 60)
        assertEquals(d("2027-03-01"), completionDay(open, counts))
        assertEquals(VowStatus.COMPLETED, statusOn("2027-03-02", counts, open))
    }
}
