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

/** 许愿 is added from the top of the page, beside the title, not from the bottom of the list. */
@RunWith(RobolectricTestRunner::class)
class VowsContentTest {

    @get:Rule val compose = createComposeRule()

    @Test fun `the add button sits at the top, and the empty page says so`() {
        var adds = 0
        compose.setContent {
            AppTheme {
                VowsContent(
                    VowsUiState(loading = false),
                    onOpen = {}, onAdd = { adds++ }, onReorder = { _, _ -> }, onExtend = {}, onClose = {},
                )
            }
        }
        compose.onNodeWithText("还没有许愿").assertExists()
        compose.onNodeWithText("+ 许愿").assertDoesNotExist()
        compose.onNodeWithContentDescription("许愿").performClick()
        assertEquals(1, adds)
    }
}
