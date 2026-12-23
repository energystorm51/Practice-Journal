package dev.practicejournal.components

import dev.practicejournal.core.goals.model.PracticeType
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class VowNameTest {

    private val resources = RuntimeEnvironment.getApplication().resources

    @Test fun `a vow's own name is kept`() =
        assertEquals("春节前", resources.vowName(PracticeType.BAIHUA, "春节前", 1000))

    @Test fun `a vow without a name is called by its type, total and unit`() =
        assertEquals("白话佛法 1000 篇", resources.vowName(PracticeType.BAIHUA, null, 1000))
}
