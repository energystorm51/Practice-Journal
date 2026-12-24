package dev.practicejournal.vows

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The active vow cards: a tap opens a vow, but a tap on ≡ doesn't; dragging ≡ reorders. */
@RunWith(RobolectricTestRunner::class)
class ActiveVowsTest {

    @get:Rule val compose = createComposeRule()

    private val start = LocalDate.of(2026, 12, 1)
    // Three 白话佛法 vows and one 念经, which shows first, above them.
    private val vows = listOf("甲", "乙", "丙").mapIndexed { i, name -> vow(i + 1L, name) } + vow(4L, "丁", PracticeType.NIANJING)
    private var saved by mutableStateOf(vows)
    private var opened: Long? = null
    private var reordered: Pair<PracticeType, List<Long>>? = null

    private fun vow(id: Long, name: String, type: PracticeType = PracticeType.BAIHUA) = VowSummary(
        id = id, type = type, name = name, total = 100, done = 0, startDate = start,
        endDate = start.plusDays(99), daysLeft = 77, checkIn = CheckIn.DAY, status = VowStatus.ACTIVE, current = null,
        latestTotal = 100, latestCarriedOver = 0, latestEndDate = start.plusDays(99), latestPeriodAmount = null, estimatedCompletion = null, anchor = Anchor.END,
    )

    private fun show() = compose.setContent {
        AppTheme {
            ActiveVows(
                groups = vowGroups(saved),
                onOpen = { opened = it },
                onReorder = { type, ids ->
                    reordered = type to ids
                    // Like core: the moved type's vows take the places they held between them.
                    val places = saved.withIndex().filter { it.value.type == type }.map { it.index }
                    saved = saved.toMutableList().also { list ->
                        places.zip(ids).forEach { (place, id) -> list[place] = vows.single { it.id == id } }
                    }
                },
                onExtend = {},
                onClose = {},
            )
        }
    }

    private fun handle(name: String) = compose.onNodeWithContentDescription("拖动「$name」调整顺序")

    @Test fun `tapping a card opens its vow`() {
        show()
        compose.onNodeWithText("乙").performClick()
        assertEquals(2L, opened)
    }

    @Test fun `tapping the handle doesn't`() {
        show()
        handle("乙").performClick()
        assertNull(opened)
    }

    @Test fun `dragging a vow down past the next one moves it below`() {
        show()
        handle("甲").performTouchInput { swipeDown(startY = centerY, endY = centerY + height * 3f, durationMillis = 600) }
        assertEquals(PracticeType.BAIHUA to listOf(2L, 1L, 3L), reordered)
    }

    @Test fun `each type has its own header, in type order`() {
        show()
        val headers = listOf("念经", "白话佛法").map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top }
        assertTrue(headers[0] < headers[1])
        assertTrue(compose.onNodeWithText("丁").fetchSemanticsNode().boundsInRoot.top < headers[1])
    }

    @Test fun `a vow can't be dragged out of its type`() {
        show()
        handle("丁").performTouchInput { swipeDown(startY = centerY, endY = centerY + height * 8f, durationMillis = 600) }
        assertTrue("念经 has only 丁", reordered == null || reordered == (PracticeType.NIANJING to listOf(4L)))
        assertEquals(listOf(4L, 1L, 2L, 3L), vowGroups(saved).flatMap { group -> group.vows.map { it.id } })
    }

    @Test fun `screen readers can't move the first or last of a type past its edge`() {
        show()
        val first = handle("甲").fetchSemanticsNode().config.getOrElse(SemanticsActions.CustomActions) { emptyList() }
        assertEquals(listOf("下移"), first.map { it.label })
        val alone = handle("丁").fetchSemanticsNode().config.getOrElse(SemanticsActions.CustomActions) { emptyList() }
        assertEquals("the only 念经 vow", emptyList<String>(), alone.map { it.label })
    }
}
