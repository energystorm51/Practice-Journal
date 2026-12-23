package dev.practicejournal.core.vows.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightTest {

    @Test fun `a seventh and a whole make eight sevenths`() =
        assertEquals(Fraction.of(8, 7), Fraction.of(1, 7) + Fraction.of(1))

    @Test fun `fractions are kept in lowest terms`() {
        val third = Fraction.of(10, 30)
        assertEquals(1L, third.num)
        assertEquals(3L, third.den)
        assertEquals(Fraction.of(0), Fraction.of(0, 31))
    }

    @Test fun `times a whole number`() = assertEquals(Fraction.of(116, 1), Fraction.of(8, 7) * 101 + Fraction.of(4, 7))

    @Test fun `ordered by value`() {
        assertTrue(Fraction.of(1, 7) < Fraction.of(1, 6))
        assertTrue(Fraction.of(8, 7) > Fraction.of(1))
        assertEquals(0, Fraction.of(2, 4).compareTo(Fraction.of(1, 2)))
    }

    @Test fun `the denominator must be positive`() {
        assertThrows(IllegalArgumentException::class.java) { Fraction.of(1, 0) }
    }
}
