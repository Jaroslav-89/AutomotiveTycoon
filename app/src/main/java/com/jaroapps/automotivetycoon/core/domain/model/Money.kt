package com.jaroapps.automotivetycoon.core.domain.model

/**
 * Currency used by a game world.
 *
 * Amounts are represented in the smallest supported currency unit. This keeps
 * financial calculations exact and avoids floating-point rounding drift.
 */
enum class CurrencyCode(
    val minorUnitsPerMajorUnit: Long
) {
    USD(100L),
    EUR(100L),
    GBP(100L),
    JPY(1L)
}

/**
 * Exact monetary amount expressed in the minor units of [currency].
 *
 * A Money instance is always tied to one currency. Arithmetic between different
 * currencies is rejected; conversion must be performed by an explicit FX rule.
 */
data class Money(
    val minorUnits: Long,
    val currency: CurrencyCode
) : Comparable<Money> {

    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return copy(minorUnits = Math.addExact(minorUnits, other.minorUnits))
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return copy(minorUnits = Math.subtractExact(minorUnits, other.minorUnits))
    }

    operator fun unaryMinus(): Money =
        copy(minorUnits = Math.negateExact(minorUnits))

    operator fun times(multiplier: Long): Money =
        copy(minorUnits = Math.multiplyExact(minorUnits, multiplier))

    override fun compareTo(other: Money): Int {
        requireSameCurrency(other)
        return minorUnits.compareTo(other.minorUnits)
    }

    fun isZero(): Boolean = minorUnits == 0L

    fun isNegative(): Boolean = minorUnits < 0L

    private fun requireSameCurrency(other: Money) {
        require(currency == other.currency) {
            "Cannot combine ${currency.name} and ${other.currency.name} amounts without an explicit currency conversion."
        }
    }

    companion object {
        fun zero(currency: CurrencyCode): Money =
            Money(minorUnits = 0L, currency = currency)

        fun fromMajorUnits(
            amount: Long,
            currency: CurrencyCode
        ): Money = Money(
            minorUnits = Math.multiplyExact(amount, currency.minorUnitsPerMajorUnit),
            currency = currency
        )
    }
}
