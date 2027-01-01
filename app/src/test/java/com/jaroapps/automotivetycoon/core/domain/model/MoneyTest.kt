package com.jaroapps.automotivetycoon.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {

    @Test
    fun additionAndSubtractionAreExact() {
        val wholeDollars = Money.fromMajorUnits(125L, CurrencyCode.USD)
        val seventyFiveCents = Money(minorUnits = 75L, currency = CurrencyCode.USD)

        assertEquals(Money(minorUnits = 12_575L, currency = CurrencyCode.USD), wholeDollars + seventyFiveCents)
        assertEquals(Money(minorUnits = 12_425L, currency = CurrencyCode.USD), wholeDollars - seventyFiveCents)
    }

    @Test
    fun zeroUsesTheRequestedCurrency() {
        assertEquals(Money(minorUnits = 0L, currency = CurrencyCode.EUR), Money.zero(CurrencyCode.EUR))
    }

    @Test(expected = ArithmeticException::class)
    fun arithmeticOverflowIsRejected() {
        Money(Long.MAX_VALUE, CurrencyCode.USD) + Money(1L, CurrencyCode.USD)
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
