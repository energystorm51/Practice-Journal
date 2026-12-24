package dev.practicejournal.vows

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.practicejournal.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A vow's page is changed from the ✎ at its top right, as on the day screen; a finished vow has none. */
@RunWith(RobolectricTestRunner::class)
class VowDetailTopBarTest {

    @get:Rule val compose = createComposeRule()

    @Test fun `the ✎ button opens 修改`() {
        var edits = 0
        compose.setContent { AppTheme { TopBar(onBack = {}, onEdit = { edits++ }) } }
        compose.onNodeWithText("修改").assertDoesNotExist()
        compose.onNodeWithContentDescription("修改").performClick()
        assertEquals(1, edits)
    }

    @Test fun `a finished vow has no ✎`() {
        compose.setContent { AppTheme { TopBar(onBack = {}, onEdit = null) } }
        compose.onNodeWithContentDescription("修改").assertDoesNotExist()
    }
}
