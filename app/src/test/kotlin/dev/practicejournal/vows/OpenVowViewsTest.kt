package dev.practicejournal.vows

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import dev.practicejournal.core.vows.model.CurrentPeriod
import dev.practicejournal.core.vows.model.DurationUnit
import dev.practicejournal.core.vows.model.PeriodState
import dev.practicejournal.core.vows.model.VowPeriodView
import dev.practicejournal.core.vows.model.VowStatus
import dev.practicejournal.core.vows.model.VowSummary
import dev.practicejournal.theme.AppTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A vow with no end date shows when it started and what's recorded, and an amount only when it sets one. */
@RunWith(RobolectricTestRunner::class)
class OpenVowViewsTest {

    @get:Rule val compose = createComposeRule()

    private val start = LocalDate.of(2026, 12, 1)

    private val open = VowSummary(
        id = 1, type = PracticeType.BAIHUA, name = "白话", total = 100, done = 30, startDate = start, endDate = null,
        daysLeft = null, checkIn = CheckIn.WEEK, status = VowStatus.ACTIVE,
        current = CurrentPeriod(start.plusDays(21), start.plusDays(27), amount = null, progress = 12, met = false),
        latestTotal = 100, latestCarriedOver = 0, latestEndDate = null, latestPeriodAmount = null, estimatedCompletion = null, anchor = Anchor.START,
    )

    @Test fun `the card shows the start and the period's count`() {
        compose.setContent { AppTheme { VowCard(open, onClick = {}, onExtend = {}, onClose = {}) } }
        compose.onNodeWithText("2026-12-01 起").assertExists()
        compose.onNodeWithText("本周 12 篇").assertExists()
        compose.onNodeWithText("剩", substring = true).assertDoesNotExist()
    }

    @Test fun `a period shows only what was recorded`() {
        val period = VowPeriodView(start, start.plusDays(6), amount = null, progress = 7, state = PeriodState.PAST)
        compose.setContent { AppTheme { VowPeriodRow(period, CheckIn.WEEK, first = true, last = true) } }
        compose.onNodeWithText("7").assertExists()
        compose.onNodeWithText("/", substring = true).assertDoesNotExist()
    }

    @Test fun `the confirm page says there's no deadline and no amounts`() {
        val form = VowForm(
            mode = VowSheetMode.CREATE, vowId = null, today = start, type = PracticeType.BAIHUA, name = "",
            totalText = "100", start = start, deadlineChoice = DeadlineChoice.DURATION, durationText = "",
            durationUnit = DurationUnit.MONTH, endDate = start, checkIn = CheckIn.WEEK, countFrom = start,
            hasDeadline = false, step = VowSheetStep.CONFIRM,
        )
        compose.setContent { AppTheme { androidx.compose.foundation.layout.Column { VowConfirm(form, onBack = {}, onCommit = {}) } } }
        compose.onNodeWithText("不设期限").assertExists()
        compose.onNodeWithText("每周").assertExists()
        compose.onNodeWithText("不设每期数量，记录到总数即完成。").assertExists()
    }

    @Test fun `with an amount per period the card shows the period's progress against it`() {
        val withAmount = open.copy(current = open.current!!.copy(amount = 20), latestPeriodAmount = 20)
        compose.setContent { AppTheme { VowCard(withAmount, onClick = {}, onExtend = {}, onClose = {}) } }
        compose.onNodeWithText("本周 12 / 20 篇").assertExists()
    }

    @Test fun `a yearly vow's card shows the year's count`() {
        compose.setContent { AppTheme { VowCard(open.copy(checkIn = CheckIn.YEAR), onClick = {}, onExtend = {}, onClose = {}) } }
        compose.onNodeWithText("本年 12 篇").assertExists()
    }

    @Test fun `with an amount per period a period shows it, ticked when met`() {
        val period = VowPeriodView(start, start.plusDays(6), amount = 20, progress = 20, state = PeriodState.PAST)
        compose.setContent { AppTheme { VowPeriodRow(period, CheckIn.WEEK, first = true, last = true) } }
        compose.onNodeWithText("20 / 20 ✓").assertExists()
    }

    @Test fun `the confirm page shows a fixed amount per period`() {
        val form = VowForm(
            mode = VowSheetMode.CREATE, vowId = null, today = start, type = PracticeType.BAIHUA, name = "",
            totalText = "100", start = start, deadlineChoice = DeadlineChoice.DURATION, durationText = "",
            durationUnit = DurationUnit.MONTH, endDate = start, checkIn = CheckIn.WEEK, countFrom = start,
            hasDeadline = false, periodAmountText = "20", step = VowSheetStep.CONFIRM,
        )
        compose.setContent { AppTheme { androidx.compose.foundation.layout.Column { VowConfirm(form, onBack = {}, onCommit = {}) } } }
        compose.onNodeWithText("每周 20 篇").assertExists()
        compose.onNodeWithText("每期固定数量，记录到总数即完成。").assertExists()
    }

    @Test fun `with an amount per period the card shows when it should be complete instead of its start`() {
        val withAmount = open.copy(latestPeriodAmount = 20, estimatedCompletion = LocalDate.of(2027, 5, 3))
        compose.setContent { AppTheme { VowCard(withAmount, onClick = {}, onExtend = {}, onClose = {}) } }
        compose.onNodeWithText("预计 2027-05-03 完成").assertExists()
        compose.onNodeWithText("起", substring = true).assertDoesNotExist()
    }

    private val plain = open.copy(checkIn = null, current = null)

    @Test fun `with no check-in period the card shows its start and nothing at the bottom right`() {
        compose.setContent { AppTheme { VowCard(plain, onClick = {}, onExtend = {}, onClose = {}) } }
        compose.onNodeWithText("2026-12-01 起").assertExists()
        compose.onNodeWithText("本周", substring = true).assertDoesNotExist()
    }

    @Test fun `with no check-in period the detail's summary says so`() {
        compose.setContent { AppTheme { SummaryCard(plain) } }
        compose.onNodeWithText("2026-12-01 起 · 不设期限").assertExists()
    }

    @Test fun `with no check-in period the confirm page says 不设`() {
        val form = VowForm(
            mode = VowSheetMode.CREATE, vowId = null, today = start, type = PracticeType.BAIHUA, name = "",
            totalText = "100", start = start, deadlineChoice = DeadlineChoice.DURATION, durationText = "",
            durationUnit = DurationUnit.MONTH, endDate = start, checkIn = null, countFrom = start,
            hasDeadline = false, step = VowSheetStep.CONFIRM,
        )
        compose.setContent { AppTheme { androidx.compose.foundation.layout.Column { VowConfirm(form, onBack = {}, onCommit = {}) } } }
        compose.onNodeWithText("不设").assertExists()
        compose.onNodeWithText("不设期限").assertExists()
    }
}
