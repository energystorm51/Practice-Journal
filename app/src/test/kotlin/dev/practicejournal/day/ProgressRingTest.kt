package dev.practicejournal.day

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import dev.practicejournal.components.RAYS_TAG
import dev.practicejournal.components.RaysProgress
import dev.practicejournal.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProgressRingTest {

    @get:Rule val compose = createComposeRule()

    private fun show(met: Int, total: Int) = compose.setContent {
        AppTheme { ProgressRing(met = met, total = total) }
    }

    @Test fun `in progress shows met over total`() {
        show(1, 2)
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("圆满").assertDoesNotExist()
    }

    @Test fun `complete turns into the lotus`() {
        show(2, 2)
        compose.onNodeWithContentDescription("圆满").assertIsDisplayed()
        compose.onNodeWithText("2 / 2").assertDoesNotExist()
    }

    @Test fun `nothing due shows no ring`() {
        show(0, 0)
        compose.onNodeWithText("这天没有功课").assertIsDisplayed()
        compose.onNodeWithText("0 / 0").assertDoesNotExist()
    }

    @Test fun `a finish sparkles, then settles on the lotus`() {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme { ProgressRing(met = 2, total = 2, celebration = 1) } }

        compose.mainClock.advanceTimeBy(100)
        assertTrue(sparkling())
        compose.mainClock.advanceTimeBy(2_000)
        assertFalse(sparkling())
        compose.onNodeWithContentDescription("圆满").assertIsDisplayed()
        compose.onNodeWithText("2 / 2").assertDoesNotExist()
    }

    @Test fun `opening a finished day doesn't sparkle`() {
        compose.mainClock.autoAdvance = false
        show(2, 2)
        compose.mainClock.advanceTimeBy(100)
        assertFalse(sparkling())
    }

    @Test fun `an enhanced lotus has rays`() {
        compose.setContent { AppTheme { ProgressRing(met = 2, total = 2, enhanced = true) } }
        assertTrue(hasRays())
    }

    @Test fun `a plain lotus has none`() {
        show(2, 2)
        assertFalse(hasRays())
    }

    @Test fun `the rays wait for the sparkle, then grow in`() {
        compose.mainClock.autoAdvance = false
        var raysShown = 0
        var sparkleShown = 0
        compose.setContent {
            AppTheme {
                ProgressRing(
                    met = 2, total = 2, celebration = 1, enhanced = true, rays = 1,
                    onCelebrationShown = { sparkleShown = it }, onRaysShown = { raysShown = it },
                )
            }
        }
        compose.mainClock.advanceTimeBy(100)
        assertTrue(sparkling())
        assertEquals("not started while the sparkle plays", 0f, rayProgress())
        compose.mainClock.advanceTimeBy(1_000)
        assertFalse(sparkling())
        assertEquals(1, sparkleShown)
        assertEquals(0, raysShown)
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(1f, rayProgress())
        assertEquals(1, raysShown)
    }

    @Test fun `once played, the sparkle and rays reported shown stay settled`() {
        compose.mainClock.autoAdvance = false
        var celebration by mutableIntStateOf(1)
        var rays by mutableIntStateOf(1)
        compose.setContent {
            AppTheme {
                ProgressRing(
                    met = 2, total = 2, celebration = celebration, enhanced = true, rays = rays,
                    onCelebrationShown = { celebration = 0 }, onRaysShown = { rays = 0 },
                )
            }
        }
        compose.mainClock.advanceTimeBy(3_000)
        assertEquals(0, celebration)
        assertEquals(0, rays)
        assertFalse(sparkling())
        assertEquals(1f, rayProgress())
    }

    @Test fun `rays already shown appear settled when the lotus is drawn again`() {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme { ProgressRing(met = 2, total = 2, enhanced = true, rays = 0) } }
        compose.mainClock.advanceTimeBy(16)
        assertFalse(sparkling())
        assertEquals(1f, rayProgress())
    }

    private fun rayProgress(): Float =
        compose.onNodeWithTag(RAYS_TAG).fetchSemanticsNode().config[RaysProgress]

    private fun hasRays() = compose.onAllNodesWithTag(RAYS_TAG).fetchSemanticsNodes().isNotEmpty()

    private fun sparkling() =
        compose.onAllNodesWithTag(SPARKLE_TAG).fetchSemanticsNodes().isNotEmpty()
}
