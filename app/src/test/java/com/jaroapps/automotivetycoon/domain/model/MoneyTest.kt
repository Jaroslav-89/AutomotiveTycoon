package com.jaroapps.automotivetycoon.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test
    fun additionAndSubtractionAreExact() {
        val first = Money.fromMajorUnits(125L, CurrencyCode.USD)
        val second = Money(minorUnits = 75L, currency = CurrencyCode.USD)

        assertEquals(Money.fromMajorUnits(125L, CurrencyCode.USD) + second, first + second)
        assertEquals(Money.fromMajorUnits(124L, CurrencyCode.USD), first - second)
    }

    @Test
    fun zeroUsesTheRequestedCurrency() {
        assertEquals(Money(minorUnits = 0L, currency = CurrencyCode.EUR), Money.zero(CurrencyCode.EUR))
    }

    @Test
    fun arithmeticOverflowIsRejected() {
        val almostMax = Money(Long.MAX_VALUE, CurrencyCode.USD)

        try {
            almostMax + Money(1L, CurrencyCode.USD)
        } catch (_: ArithmeticException) {
            assertTrue(true)
            return
        }

        throw AssertionError("Expected exact money arithmetic to reject overflow.")
    }

    @Test(expected = IllegalArgumentException::class)
    fun differentCurrenciesCannotBeAdded() {
        Money(100L, CurrencyCode.USD) + Money(100L, CurrencyCode.EUR)
    }

    @Test(expected = IllegalArgumentException::class)
    fun differentCurrenciesCannotBeCompared() {
        Money(100L, CurrencyCode.USD).compareTo(Money(100L, CurrencyCode.EUR))
    }
}
