package com.jaroapps.automotivetycoon.feature.products.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleDevelopmentProjectFactoryTest {

    @Test
    fun durationAndRiskChangeTotalProgrammeBudget() {
        val fastBalanced = budget(
            VehicleDevelopmentDuration.FAST,
            VehicleDevelopmentRisk.BALANCED
        )
        val standardBalanced = budget(
            VehicleDevelopmentDuration.STANDARD,
            VehicleDevelopmentRisk.BALANCED
        )
        val standardConservative = budget(
            VehicleDevelopmentDuration.STANDARD,
            VehicleDevelopmentRisk.CONSERVATIVE
        )
        val standardAggressive = budget(
            VehicleDevelopmentDuration.STANDARD,
            VehicleDevelopmentRisk.AGGRESSIVE
        )

        assertTrue(fastBalanced > standardBalanced)
        assertTrue(standardConservative > standardBalanced)
        assertTrue(standardAggressive < standardBalanced)
    }

    @Test
    fun projectFactoryUsesSelectedSegmentAndPricePosition() {
        val project = VehicleDevelopmentProjectFactory.create(
            id = VehicleDevelopmentProjectId("factory-test"),
            companyId = CompanyId("company-test"),
            brandId = BrandId("brand-test"),
            modelName = "  Nova  ",
            targetSegment = MarketSegment.SUV,
            duration = VehicleDevelopmentDuration.STANDARD,
            risk = VehicleDevelopmentRisk.BALANCED,
            pricePositionBasisPoints = 11_000L,
            targetQualityIndex = 0.82,
            currency = CurrencyCode.EUR
        )

        assertEquals("Nova", project.modelName)
        assertEquals(MarketSegment.SUV, project.targetSegment)
        assertEquals(41_800L, project.listPrice.minorUnits / CurrencyCode.EUR.minorUnitsPerMajorUnit)
        assertEquals(CurrencyCode.EUR, project.totalBudget.currency)
        assertEquals(0, project.quartersCompleted)
    }

    private fun budget(
        duration: VehicleDevelopmentDuration,
        risk: VehicleDevelopmentRisk
    ) = VehicleDevelopmentProjectFactory.estimatedBudget(
        segment = MarketSegment.FAMILY,
        duration = duration,
        risk = risk,
        currency = CurrencyCode.USD
    ).minorUnits
}
