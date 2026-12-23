package dev.practicejournal.core.vows.rules

import dev.practicejournal.core.vows.model.Period
import kotlin.math.abs

/**
 * An exact fraction in lowest terms. Shares are summed and divided with this because
 * floating point lands just under exact halves, which then round the wrong way.
 */
@ConsistentCopyVisibility
internal data class Fraction private constructor(val num: Long, val den: Long) : Comparable<Fraction> {

    operator fun plus(other: Fraction): Fraction = of(num * other.den + other.num * den, den * other.den)

    operator fun times(factor: Long): Fraction = of(num * factor, den)

    override fun compareTo(other: Fraction): Int = (num * other.den).compareTo(other.num * den)

    companion object {
        fun of(num: Long, den: Long = 1): Fraction {
            require(den > 0) { "denominator $den is not positive" }
            val divisor = gcd(abs(num), den)
            return Fraction(num / divisor, den / divisor)
        }

        private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
    }
}

/** A period's share when a total is split: 1 if full, else the part of its full length it covers. */
internal val Period.weight: Fraction get() = Fraction.of(days.toLong(), fullDays.toLong())
