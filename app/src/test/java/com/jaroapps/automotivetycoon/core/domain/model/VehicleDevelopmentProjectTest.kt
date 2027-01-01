package com.jaroapps.automotivetycoon.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleDevelopmentProjectTest {

    @Test
    fun developmentPaysExactInstallmentsAndCompletesAfterSelectedDuration() {
        val project = project(totalBudgetMinorUnits = 1_001L)

        assertEquals(Money(501L, CurrencyCode.USD), project.nextInstallment())

        val firstQuarter = project.recordPaidQuarter(riskRoll = 0.99)
        assertEquals(1, firstQuarter.quartersCompleted)
        assertEquals(Money(501L, CurrencyCode.USD), firstQuarter.amountPaid)
        assertEquals(VehicleDevelopmentStatus.IN_PROGRESS, firstQuarter.status)
        assertNull(firstQuarter.resolvedQualityIndex)

        val secondQuarter = firstQuarter.recordPaidQuarter(riskRoll = 0.99)
        assertEquals(2, secondQuarter.quartersCompleted)
        assertEquals(project.totalBudget, secondQuarter.amountPaid)
        assertEquals(VehicleDevelopmentStatus.COMPLETED, secondQuarter.status)
        assertEquals(project.targetQualityIndex, secondQuarter.resolvedQualityIndex)
        assertNull(secondQuarter.launchedProductId)
    }

    @Test
    fun pausingDoesNotLoseProgressAndNextPaidQuarterResumesProject() {
        val project = project(totalBudgetMinorUnits = 1_000L)
        val paused = project.pause()

        assertEquals(VehicleDevelopmentStatus.PAUSED, paused.status)
        assertEquals(0, paused.quartersCompleted)
        assertEquals(Money.zero(CurrencyCode.USD), paused.amountPaid)

        val resumed = paused.recordPaidQuarter(riskRoll = 0.99)
        assertEquals(VehicleDevelopmentStatus.IN_PROGRESS, resumed.status)
        assertEquals(1, resumed.quartersCompleted)
        assertEquals(Money(500L, CurrencyCode.USD), resumed.amountPaid)
    }

    @Test
    fun finalRiskRollAppliesConfiguredQualityShortfallDeterministically() {
        val project = project(
            totalBudgetMinorUnits = 2_000L,
            risk = VehicleDevelopmentRisk.BALANCED
        )
        val almostComplete = project.recordPaidQuarter(riskRoll = 0.99)
        val shortfall = almostComplete.recordPaidQuarter(riskRoll = 0.10)
        val normal = almostComplete.recordPaidQuarter(riskRoll = 0.90)

        assertEquals(
            project.targetQualityIndex - VehicleDevelopmentRisk.BALANCED.qualityShortfall,
            shortfall.resolvedQualityIndex
        )
        assertEquals(project.targetQualityIndex, normal.resolvedQualityIndex)
        assertTrue(shortfall.resolvedQualityIndex!! < normal.resolvedQualityIndex!!)
    }

    @Test
    fun onlyCompletedProjectCanBeMarkedAsLaunched() {
        val project = project(totalBudgetMinorUnits = 2_000L)
        assertTrue(runCatching { project.markLaunched(ProductId("new-model")) }.isFailure)

        val completed = project.recordPaidQuarter(0.99).recordPaidQuarter(0.99)
        val launched = completed.markLaunched(ProductId("new-model"))

        assertEquals(VehicleDevelopmentStatus.LAUNCHED, launched.status)
        assertEquals(ProductId("new-model"), launched.launchedProductId)
    }

    private fun project(
        totalBudgetMinorUnits: Long,
        risk: VehicleDevelopmentRisk = VehicleDevelopmentRisk.BALANCED
    ) = VehicleDevelopmentProject(
        id = VehicleDevelopmentProjectId("project-test"),
        companyId = CompanyId("company-test"),
        brandId = BrandId("brand-test"),
        modelName = "Nova",
        targetSegment = MarketSegment.FAMILY,
        listPrice = Money.fromMajorUnits(31_000L, CurrencyCode.USD),
        unitProductionCost = Money.fromMajorUnits(22_000L, CurrencyCode.USD),
        targetQualityIndex = 0.80,
        duration = VehicleDevelopmentDuration.FAST,
        risk = risk,
        totalBudget = Money(totalBudgetMinorUnits, CurrencyCode.USD)
    )
}
