package dev.practicejournal.goals

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Adding a goal offers every daily type: 其他 is one, 度人 (for vows only) isn't. */
@RunWith(RobolectricTestRunner::class)
class GoalEditSheetTest {

    @get:Rule val compose = createComposeRule()

    @Test fun `the type picker offers 其他 but not 度人`() {
        compose.setContent {
            AppTheme {
                GoalEditSheet(
                    editor = GoalEditor(null, PracticeType.OTHER, "", "", emptySet()),
                    onTypeChange = {}, onNameChange = {}, onTargetChange = {}, onSave = {}, onDelete = {}, onDismiss = {},
                )
            }
        }
        compose.onNodeWithText("其他").assertExists()
        compose.onNodeWithText("度人").assertDoesNotExist()
    }
}
