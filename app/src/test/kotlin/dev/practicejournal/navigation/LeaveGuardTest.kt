package dev.practicejournal.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The guard says while a screen is holding tab switches, so other prompts can wait too. */
@RunWith(RobolectricTestRunner::class)
class LeaveGuardTest {

    @get:Rule val compose = createComposeRule()

    @Test fun `it is active only while a screen holds it`() {
        val guard = LeaveGuard()
        var holding by mutableStateOf(false)
        var asked = 0
        var left = 0
        compose.setContent { guard.Guard(active = holding) { asked++ } }

        compose.runOnIdle { assertFalse(guard.active) }
        holding = true
        compose.runOnIdle {
            assertTrue(guard.active)
            guard.leave { left++ }
        }
        holding = false
        compose.runOnIdle {
            assertFalse(guard.active)
            guard.leave { left++ }
            assertEquals(1, asked)
            assertEquals(1, left)
        }
    }
}
