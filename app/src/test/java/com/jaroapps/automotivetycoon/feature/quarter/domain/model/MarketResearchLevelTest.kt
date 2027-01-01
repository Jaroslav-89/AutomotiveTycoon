package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*

import org.junit.Assert.assertEquals
import org.junit.Test

class MarketResearchLevelTest {

    @Test
    fun researchLevelsMatchReferenceForecastAccuracy() {
        assertEquals(0.20, MarketResearchLevel.NONE.forecastAccuracy, 0.0001)
        assertEquals(0.45, MarketResearchLevel.BASIC.forecastAccuracy, 0.0001)
        assertEquals(0.72, MarketResearchLevel.ADVANCED.forecastAccuracy, 0.0001)
        assertEquals(0.90, MarketResearchLevel.PREMIUM.forecastAccuracy, 0.0001)
    }

    @Test
    fun researchCostsAreExpressedInTheGameCurrency() {
        assertEquals(
            Money.fromMajorUnits(750_000L, CurrencyCode.EUR),
            MarketResearchLevel.ADVANCED.quarterlyCost(CurrencyCode.EUR)
        )
    }
}
