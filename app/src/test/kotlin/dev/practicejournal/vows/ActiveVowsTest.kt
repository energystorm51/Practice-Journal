package dev.practicejournal.vows

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The active vow cards: a tap opens a vow, but a tap on ≡ doesn't; dragging ≡ reorders. */
@RunWith(RobolectricTestRunner::class)
class ActiveVowsTest {

    @get:Rule val compose = createComposeRule()

    private val start = LocalDate.of(2026, 12, 1)
    private val vows = listOf("甲", "乙", "丙").mapIndexed { i, name -> vow(i + 1L, name) }
    private var saved by mutableStateOf(vows)
    private var opened: Long? = null
    private var reordered: List<Long>? = null

    private fun vow(id: Long, name: String) = VowSummary(
        id = id, type = PracticeType.BAIHUA, name = name, total = 100, done = 0, startDate = start,
        endDate = start.plusDays(99), daysLeft = 77, checkIn = CheckIn.DAY, status = VowStatus.ACTIVE, current = null,
        latestTotal = 100, latestCarriedOver = 0, latestEndDate = start.plusDays(99), anchor = Anchor.END,
    )

    private fun show() = compose.setContent {
        AppTheme {
            ActiveVows(
                vows = saved,
                onOpen = { opened = it },
                onReorder = { ids ->
                    reordered = ids
                    saved = ids.map { id -> vows.single { it.id == id } }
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
        assertEquals(listOf(2L, 1L, 3L), reordered)
    }
}
