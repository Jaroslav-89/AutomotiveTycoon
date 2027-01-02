package com.jaroapps.automotivetycoon.feature.products.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleProductLifecyclePolicyTest {

    @Test
    fun ageThresholdsMoveThroughIntroductionEstablishedAgingAndReplacementWindow() {
        assertEquals(VehicleLifecycleBand.INTRODUCTION, assessment(age = 7).band)
        assertEquals(VehicleLifecycleBand.ESTABLISHED, assessment(age = 8).band)
        assertEquals(VehicleLifecycleBand.ESTABLISHED, assessment(age = 15).band)
        assertEquals(VehicleLifecycleBand.AGING, assessment(age = 16).band)
        assertEquals(VehicleLifecycleBand.AGING, assessment(age = 27).band)
        assertEquals(VehicleLifecycleBand.REPLACEMENT_WINDOW, assessment(age = 28).band)
    }

    @Test
    fun discontinuedStatusOverridesAgeAndNeverRecommendsAnotherReplacement() {
        val retired = VehicleProductLifecyclePolicy.assess(
            product(age = 40, status = ProductStatus.DISCONTINUED)
        )

        assertEquals(VehicleLifecycleBand.DISCONTINUED, retired.band)
        assertFalse(retired.replacementPlanningRecommended)
    }

    @Test
    fun assessmentExposesExistingGenerationAndFaceliftCountersWithoutMutatingProduct() {
        val model = product(age = 28, generation = 3, refreshes = 2)

        val assessment = VehicleProductLifecyclePolicy.assess(model)

        assertEquals(28, assessment.ageQuarters)
        assertEquals(3, assessment.generationNumber)
        assertEquals(2, assessment.refreshCount)
        assertTrue(assessment.replacementPlanningRecommended)
        assertEquals(28, model.modelAgeQuarters)
        assertEquals(3, model.generationNumber)
        assertEquals(2, model.refreshCount)
    }

    private fun assessment(age: Int) = VehicleProductLifecyclePolicy.assess(product(age = age))

    private fun product(
        age: Int,
        generation: Int = 1,
        refreshes: Int = 0,
        status: ProductStatus = ProductStatus.ACTIVE
    ) = VehicleModel(
        id = ProductId("lifecycle-product"),
        brandId = BrandId("lifecycle-brand"),
        name = "Nova",
        targetSegment = MarketSegment.FAMILY,
        listPrice = Money.fromMajorUnits(31_000L, CurrencyCode.USD),
        unitProductionCost = Money.fromMajorUnits(22_000L, CurrencyCode.USD),
        qualityIndex = 0.78,
        status = status,
        modelAgeQuarters = age,
        generationNumber = generation,
        refreshCount = refreshes
    )
}
