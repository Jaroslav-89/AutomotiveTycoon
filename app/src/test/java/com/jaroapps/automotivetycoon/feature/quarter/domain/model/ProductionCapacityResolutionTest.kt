package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionCapacityResolutionTest {

    @Test
    fun contractManufacturingAddsTemporaryCapacityAndReportsItsHigherVariableCost() {
        val base = world()
        val player = base.companies.getValue(base.playerCompanyId)
        val factory = base.factoryFacilities.values.single { it.companyId == player.id }
        val line = base.productionLines.values.single { it.facilityId == factory.id }
        val reducedLine = line.copy(capacityUnitsPerQuarter = 100L)
        val contract = ContractManufacturingAgreement(
            id = ManufacturingContractId("overflow-${base.calendar.year}-${base.calendar.quarter}"),
            companyId = player.id,
            manufacturerName = "Rapid Assembly Partners",
            capacityUnitsPerQuarter = 2_500L,
            unitCostMultiplierBasisPoints = 12_500L,
            quarterlyFee = Money.zero(base.baseCurrency),
            effectiveFrom = base.calendar,
            effectiveUntil = base.calendar.nextQuarter()
        )
        val withContract = base.copy(
            productionLines = base.productionLines + (line.id to reducedLine),
            contractManufacturingAgreements = mapOf(contract.id to contract)
        )
        val withoutContract = withContract.copy(contractManufacturingAgreements = emptyMap())

        val contractedReport = QuarterResolutionEngine.resolve(
            withContract,
            approvedPlan(withContract, 2_000L)
        ).report
        val ownedOnlyReport = QuarterResolutionEngine.resolve(
            withoutContract,
            approvedPlan(withoutContract, 2_000L)
        ).report

        assertEquals(100L, contractedReport.ownedProductionCapacityUnits)
        assertEquals(2_500L, contractedReport.contractedProductionCapacityUnits)
        assertTrue(contractedReport.unitsProduced > 100L)
        assertTrue(contractedReport.unitsProducedByContractors > 0L)
        assertEquals(
            contractedReport.unitsProduced,
            contractedReport.unitsProducedInOwnedFacilities + contractedReport.unitsProducedByContractors
        )
        assertTrue(contractedReport.productionCashSpend > ownedOnlyReport.productionCashSpend)
        assertEquals(2_600L, contractedReport.productionCapacityUnits)
        assertEquals(
            contractedReport.unitsProduced,
            contractedReport.products.sumOf { it.producedUnits }
        )
    }

    @Test
    fun expiredManufacturingContractCannotBeUsedForCurrentQuarterProduction() {
        val state = world()
        val player = state.companies.getValue(state.playerCompanyId)
        val contract = ContractManufacturingAgreement(
            id = ManufacturingContractId("future-contract"),
            companyId = player.id,
            manufacturerName = "Future Assembly",
            capacityUnitsPerQuarter = 4_000L,
            unitCostMultiplierBasisPoints = 13_000L,
            quarterlyFee = Money.fromMajorUnits(100_000L, state.baseCurrency),
            effectiveFrom = state.calendar.nextQuarter(),
            effectiveUntil = state.calendar.nextQuarter().nextQuarter()
        )
        val withFutureContract = state.copy(
            contractManufacturingAgreements = mapOf(contract.id to contract)
        )

        val profile = withFutureContract.productionCapacityFor(player.id)
        val report = QuarterResolutionEngine.resolve(
            withFutureContract,
            approvedPlan(withFutureContract, 1_000L)
        ).report

        assertEquals(0L, profile.contractedCapacityUnits)
        assertEquals(0L, report.contractedProductionCapacityUnits)
        assertEquals(0L, report.unitsProducedByContractors)
        assertEquals(report.ownedProductionCapacityUnits, report.productionCapacityUnits)
    }

    @Test
    fun factoryCompletingConstructionAtQuarterCloseIsAvailableInTheFollowingPlanningPeriod() {
        val state = world()
        val player = state.companies.getValue(state.playerCompanyId)
        val facility = state.factoryFacilities.values.single { it.companyId == player.id }
        val building = facility.copy(
            status = FactoryFacilityStatus.UNDER_CONSTRUCTION,
            constructionQuartersRemaining = 1
        )
        val underConstruction = state.copy(
            factoryFacilities = state.factoryFacilities + (facility.id to building)
        )

        val result = QuarterResolutionEngine.resolve(
            underConstruction,
            approvedPlan(underConstruction, 1_000L)
        )

        assertEquals(0L, result.report.ownedProductionCapacityUnits)
        assertEquals(0L, result.report.productionCapacityUnits)
        assertEquals(0L, result.report.unitsProduced)
        val commissioned = result.nextState.factoryFacilities.getValue(facility.id)
        assertEquals(FactoryFacilityStatus.OPERATIONAL, commissioned.status)
        assertEquals(0, commissioned.constructionQuartersRemaining)
        assertEquals(
            state.productionLines.values.single { it.facilityId == facility.id }.capacityUnitsPerQuarter,
            result.nextState.productionCapacityFor(player.id).ownedCapacityUnits
        )
    }

    private fun approvedPlan(state: GameState, targetUnits: Long): ApprovedManagementPlan {
        val company = state.companies.getValue(state.playerCompanyId)
        val product = state.products.getValue(company.productIds.single())
        return ApprovedManagementPlan(
            period = state.calendar,
            annualPlan = AnnualManagementPlan(
                year = state.calendar.year,
                strategicFocus = product.targetSegment,
                marketResearchLevel = MarketResearchLevel.NONE,
                annualSpendingLimits = ManagementSpending.zero(state.baseCurrency),
                minimumCashReserve = Money.zero(state.baseCurrency)
            ),
            quarterOrders = QuarterOrders(
                productOrders = mapOf(
                    product.id to ProductQuarterOrder(
                        plannedListPrice = product.listPrice,
                        targetProductionUnits = targetUnits
                    )
                ),
                marketingBudgetsByBrand = company.brandIds.associateWith {
                    Money.zero(state.baseCurrency)
                }
            ),
            approval = ManagementPlanApproval.manual()
        )
    }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Production Capacity Motors",
            brandName = "Capacity",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_2L
        )
    )
}
