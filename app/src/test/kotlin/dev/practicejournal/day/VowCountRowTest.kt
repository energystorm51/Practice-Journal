package dev.practicejournal.day

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.VowRow
import dev.practicejournal.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A weekly vow's checkbox follows its whole week, not the day's count. The host stands in for
 * the repository: a tick fills the week, an untick puts the day back to 0.
 */
@RunWith(RobolectricTestRunner::class)
class VowCountRowTest {

    @get:Rule val compose = createComposeRule()

    /** The week asks 10; 4 came earlier in the week. */
    private val earlier = 4
    private var row by mutableStateOf(weekly(today = 0))
    private var ticks = 0

    private fun weekly(today: Int, earlierInWeek: Int = earlier): VowRow {
        val progress = earlierInWeek + today
        return VowRow(
            id = 1, type = PracticeType.BAIHUA, name = null, checkIn = CheckIn.WEEK, count = today, amount = 10,
            periodProgress = progress, met = progress >= 10, done = progress, total = 100, expired = false,
        )
    }

    private fun show() {
        compose.setContent {
            AppTheme {
                VowCountRow(
                    row = row,
                    draft = null,
                    onDraftTyped = {},
                    onTick = {
                        ticks++
                        row = weekly(today = row.count + (row.amount!! - row.periodProgress))
                    },
                    onUntick = { row = weekly(today = 0, earlierInWeek = row.periodProgress - row.count) },
                    onDone = {},
                )
            }
        }
    }

    @Test fun `a week short of its amount is unticked though today has a count`() {
        row = weekly(today = 3)
        show()
        compose.onNodeWithTag(COUNT_TEXT_TAG).assertTextEquals("3")
        compose.onNodeWithTag(CHECKBOX_TAG).assertIsOff()
    }

    @Test fun `a week met on earlier days is ticked with nothing today`() {
        row = weekly(today = 0, earlierInWeek = 10)
        show()
        compose.onNodeWithTag(COUNT_TEXT_TAG).assertTextEquals("0")
        compose.onNodeWithTag(CHECKBOX_TAG).assertIsOn()
    }

    @Test fun `ticking adds what the week still needs to today`() {
        row = weekly(today = 3)
        show()
        compose.onNodeWithTag(CHECKBOX_TAG).performClick()
        compose.onNodeWithTag(COUNT_TEXT_TAG).assertTextEquals("6")
        compose.onNodeWithTag(CHECKBOX_TAG).assertIsOn()
        assertEquals(1, ticks)
    }

    @Test fun `unticking clears today but stays ticked when earlier days met the week`() {
        row = weekly(today = 2, earlierInWeek = 10)
        show()
        compose.onNodeWithTag(CHECKBOX_TAG).performClick()
        compose.onNodeWithTag(COUNT_TEXT_TAG).assertTextEquals("0")
        compose.onNodeWithTag(CHECKBOX_TAG).assertIsOn()
    }

    @Test fun `a weekly row's caption shows the week, not the running total`() {
        row = weekly(today = 3)
        show()
        compose.onNodeWithText("本周 7 / 10").assertExists()
        compose.onNodeWithText("累计", substring = true).assertDoesNotExist()
    }

    @Test fun `a yearly row's caption shows the year`() {
        row = weekly(today = 3).copy(checkIn = CheckIn.YEAR)
        show()
        compose.onNodeWithText("本年 7 / 10").assertExists()
    }

    @Test fun `an expired weekly row adds 已到期`() {
        row = weekly(today = 3).copy(expired = true)
        show()
        compose.onNodeWithText("本周 7 / 10 · 已到期").assertExists()
    }

    @Test fun `a daily row has no caption until it's expired`() {
        row = weekly(today = 3).copy(checkIn = CheckIn.DAY)
        show()
        compose.onNodeWithText("累计", substring = true).assertDoesNotExist()
        compose.onNodeWithText("已到期").assertDoesNotExist()

        row = row.copy(expired = true)
        compose.onNodeWithText("已到期").assertExists()
    }

    @Test fun `a vow with no end date is just a count, with no checkbox, and its week so far`() {
        row = weekly(today = 3).copy(amount = null, met = false)
        show()
        compose.onNodeWithTag(CHECKBOX_TAG).assertDoesNotExist()
        compose.onNodeWithText("本周 7").assertExists()
        compose.onNodeWithText("篇").assertExists()
    }

    @Test fun `a vow row carries the 许愿 marker after its name`() {
        show()
        compose.onNodeWithContentDescription("许愿").assertExists()
    }

    @Test fun `a vow with no check-in period is just a count, with no checkbox or caption`() {
        row = weekly(today = 3).copy(checkIn = null, amount = null, met = false, periodProgress = 0)
        show()
        compose.onNodeWithTag(CHECKBOX_TAG).assertDoesNotExist()
        compose.onNodeWithText("本周", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("许愿").assertExists()
    }
}
