package com.jaroapps.automotivetycoon.core.domain.model

import org.junit.Test

class VehicleModelTest {

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveListPrice() {
        activeProduct().copy(listPrice = Money.zero(CurrencyCode.USD))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeUnitProductionCost() {
        activeProduct().copy(
            unitProductionCost = Money(-1L, CurrencyCode.USD)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsQualityOutsideNormalizedRange() {
        activeProduct().copy(qualityIndex = 1.1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeInventory() {
        activeProduct().copy(inventoryUnits = -1L)
    }

    private fun activeProduct(): VehicleModel = VehicleModel(
        id = ProductId("test-model"),
        brandId = BrandId("test-brand"),
        name = "Test Model",
        targetSegment = MarketSegment.FAMILY,
        listPrice = Money.fromMajorUnits(30_000L, CurrencyCode.USD),
        unitProductionCost = Money.fromMajorUnits(22_000L, CurrencyCode.USD),
        qualityIndex = 0.75
    )
}
