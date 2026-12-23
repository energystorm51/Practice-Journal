package dev.practicejournal.vows

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.activity.ComponentDialog
import dev.practicejournal.core.database.PracticeDatabase
import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.vows.VowsRepository
import dev.practicejournal.theme.AppTheme
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

/** On the confirm page, Back goes back to the form with what was typed, not out of the sheet. */
@RunWith(RobolectricTestRunner::class)
class VowSheetBackTest {

    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After fun tearDown() = scope.cancel()

    @Test fun `back on the confirm page returns to the form`() {
        val database = PracticeDatabase.open(ApplicationProvider.getApplicationContext<Context>())
        val days = DaysRepository(database, flowOf(today))
        val sheet = VowSheetState(VowsRepository(database, flowOf(today), days), flowOf(today), scope)
        compose.setContent {
            AppTheme {
                val form by sheet.form.collectAsStateWithLifecycle()
                VowSheet(form, sheet)
            }
        }
        sheet.openCreate()
        compose.waitUntil(5_000) { sheet.form.value != null }
        sheet.onTotalChange("100")
        sheet.onDurationChange("10")
        compose.waitUntil(5_000) { sheet.form.value?.canGoNext == true }
        sheet.onNext()
        compose.waitForIdle()
        compose.onNodeWithText("确认许愿").assertExists()

        // The sheet is its own dialog window: Back goes to that window's dispatcher.
        compose.runOnUiThread { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        val form = sheet.form.value!!
        assertEquals(VowSheetStep.FORM, form.step)
        assertEquals("100", form.totalText)
        compose.onNodeWithText("确认许愿").assertDoesNotExist()
    }
}
