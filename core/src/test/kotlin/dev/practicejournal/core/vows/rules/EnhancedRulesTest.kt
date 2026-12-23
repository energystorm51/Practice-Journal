package dev.practicejournal.core.vows.rules

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnhancedRulesTest {

    @Test fun `no vows, no enhanced day`() = assertFalse(isEnhanced(true, emptyList()))

    @Test fun `it takes a lotus day`() = assertFalse(isEnhanced(false, listOf(true)))

    @Test fun `a lotus day with every vow met is enhanced`() = assertTrue(isEnhanced(true, listOf(true, true)))

    @Test fun `one unmet vow is enough to miss it`() = assertFalse(isEnhanced(true, listOf(true, false)))
}
