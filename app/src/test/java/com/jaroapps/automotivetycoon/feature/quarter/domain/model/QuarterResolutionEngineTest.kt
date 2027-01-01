package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuarterResolutionEngineTest {

    @Test
    fun identicalStateAndApprovedOrdersProduceIdenticalQuarterResolution() {
        val state = world()
        val plan = approvedPlan(state)

        val first = QuarterResolutionEngine.resolve(state, plan)
        val second = QuarterResolutionEngine.resolve(state, plan)

        assertEquals(first, second)
        assertNotEquals(state.randomState, first.nextState.randomState)
        assertEquals(GamePhase.REPORT, first.nextState.phase)
    }

    @Test
    fun resolvesProductionSalesInventoryCashAndReportConsistently() {
        val state = world()
        val plan = approvedPlan(state, productionTarget = state.companies.getValue(state.playerCompanyId).productionCapacityUnitsPerQuarter)

        val result = QuarterResolutionEngine.resolve(state, plan)
        val report = result.report
        val updated = result.nextState
        val company = updated.companies.getValue(updated.playerCompanyId)
        val product = updated.products.values.single()

        assertEquals(state.calendar, report.period)
        assertEquals(state.saveId, report.saveId)
        assertEquals(state.companies.getValue(state.playerCompanyId).cash, report.openingCash)
        assertEquals(report.closingCash, company.cash)
        assertTrue(report.unitsProduced <= report.productionCapacityUnits)
        assertTrue(report.unitsSold <= report.unitsProduced + report.products.sumOf { it.openingInventoryUnits })
        assertEquals(product.inventoryUnits, report.endingInventoryUnits)
        assertEquals(product.inventoryBookValue, report.products.single().closingInventoryBookValue)
        assertEquals(
            report.products.single().openingInventoryBookValue +
                report.products.single().productionCashCost -
                report.products.single().costOfGoodsSold -
                report.products.single().inventoryWriteDown,
            report.products.single().closingInventoryBookValue
        )
        assertEquals(report.revenue - report.costOfGoodsSold - report.fixedOperatingCosts -
            report.marketingSpend - report.marketResearchSpend - report.interestExpense -
            report.storageCosts - report.obsolescenceCosts, report.operatingProfit)
        assertEquals(report.revenue - report.productionCashSpend - report.fixedOperatingCosts -
            report.marketingSpend - report.marketResearchSpend - report.interestExpense -
            report.storageCosts, report.netCashFlow)
        if (company.status != CompanyStatus.BANKRUPT) {
            assertEquals(report.openingCash + report.netCashFlow, report.closingCash)
        }
        assertTrue(updated.brands.values.single().awareness.isFinite())
        assertTrue(report.warnings.isNotEmpty())
    }

    @Test
    fun productionCannotExceedRequestedUnitsCapacityOrAffordableCash() {
        val state = world()
        val capacity = state.companies.getValue(state.playerCompanyId).productionCapacityUnitsPerQuarter
        val plan = approvedPlan(state, productionTarget = Long.MAX_VALUE)

        val report = QuarterResolutionEngine.resolve(state, plan).report

        assertTrue(report.requestedProductionUnits > capacity)
        assertTrue(report.unitsProduced <= capacity)
        assertTrue(report.unitsProduced <= report.requestedProductionUnits)
        assertTrue(report.productionCashSpend <= report.openingCash)
    }

    @Test
    fun existingInventoryCanBeSoldWithoutNewProductionAndRetainsHistoricalBookValue() {
        val state = world()
        val product = state.products.values.single()
        val inventory = product.copy(
            inventoryUnits = 1_000L,
            inventoryBookValue = Money.fromMajorUnits(19_000_000L, CurrencyCode.USD)
        )
        val updatedState = state.copy(products = mapOf(product.id to inventory))
        val plan = approvedPlan(updatedState, productionTarget = 0L)

        val result = QuarterResolutionEngine.resolve(updatedState, plan)
        val productResult = result.report.products.single()

        assertEquals(0L, productResult.producedUnits)
        assertEquals(19_000_000L * 100L, productResult.openingInventoryBookValue.minorUnits)
        assertEquals(
            productResult.openingInventoryBookValue - productResult.costOfGoodsSold -
                productResult.inventoryWriteDown,
            productResult.closingInventoryBookValue
        )
        assertEquals(productResult.closingInventoryUnits,
            result.nextState.products.getValue(product.id).inventoryUnits)
    }

    @Test
    fun priceSensitivityChangesAffordabilityForTheSameRelativePrice() {
        val highlySensitive = affordabilityMultiplier(
            priceSensitivity = 0.9,
            averageOfferPriceMajorUnits = 30_000.0,
            averageBuyerBudgetMajorUnits = 20_000.0
        )
        val lessSensitive = affordabilityMultiplier(
            priceSensitivity = 0.2,
            averageOfferPriceMajorUnits = 30_000.0,
            averageBuyerBudgetMajorUnits = 20_000.0
        )

        assertTrue(lessSensitive > highlySensitive)
    }

    @Test
    fun inventoryWriteDownAffectsProfitAndBookValueButNotCashFlow() {
        val state = world()
        val marketWithoutBuyers = state.market.copy(
            segments = state.market.segments.mapValues { (_, segment) ->
                segment.copy(potentialBuyers = 0L)
            }
        )
        val noDemandState = state.copy(market = marketWithoutBuyers)
        val requestedProduction = state.companies.getValue(state.playerCompanyId)
            .productionCapacityUnitsPerQuarter / 2L

        val report = QuarterResolutionEngine.resolve(
            noDemandState,
            approvedPlan(noDemandState, productionTarget = requestedProduction)
        ).report
        val product = report.products.single()

        assertEquals(0L, report.unitsSold)
        assertTrue(report.unitsProduced > 0L)
        assertTrue(report.obsolescenceCosts > Money.zero(CurrencyCode.USD))
        assertTrue(product.inventoryWriteDown > Money.zero(CurrencyCode.USD))
        assertTrue(product.closingInventoryBookValue < (
            product.openingInventoryBookValue + product.productionCashCost
        ))
        assertEquals(
            report.openingCash + report.netCashFlow,
            report.closingCash
        )
        assertEquals(
            report.revenue - report.productionCashSpend - report.fixedOperatingCosts -
                report.marketingSpend - report.marketResearchSpend -
                report.interestExpense - report.storageCosts,
            report.netCashFlow
        )
        assertEquals(
            report.revenue - report.costOfGoodsSold - report.fixedOperatingCosts -
                report.marketingSpend - report.marketResearchSpend -
                report.interestExpense - report.storageCosts - report.obsolescenceCosts,
            report.operatingProfit
        )
    }

    @Test
    fun rejectsPlansOutsidePlanningPhaseAndWorldsWithUnmanagedCompetitors() {
        val state = world()
        val plan = approvedPlan(state)
        val reportPhase = state.copy(phase = GamePhase.REPORT)
        val competitorId = CompanyId("competitor")
        val competitor = Company(
            id = competitorId,
            name = "Competitor Motors",
            foundingYear = 2027,
            strategicProfile = StrategicProfile.FAMILY,
            cash = Money.fromMajorUnits(100_000_000L, CurrencyCode.USD),
            debt = Money.zero(CurrencyCode.USD),
            brandIds = emptySet()
        )
        val multiCompanyState = state.copy(
            companies = state.companies + (competitorId to competitor)
        )

        assertTrue(runCatching { QuarterResolutionEngine.resolve(reportPhase, plan) }.isFailure)
        assertTrue(runCatching { QuarterResolutionEngine.resolve(multiCompanyState, plan) }.isFailure)
    }

    @Test
    fun reportSeparatesProductionCashCostFromCostOfGoodsSold() {
        val state = world()
        val report = QuarterResolutionEngine.resolve(
            state,
            approvedPlan(state, productionTarget = state.companies.getValue(state.playerCompanyId).productionCapacityUnitsPerQuarter)
        ).report

        assertTrue(report.productionCashSpend >= report.costOfGoodsSold)
        assertTrue(report.products.all { it.productionCashCost >= Money.zero(CurrencyCode.USD) })
        assertTrue(report.products.all {
            it.openingInventoryBookValue + it.productionCashCost >= it.costOfGoodsSold
        })
    }

    private fun approvedPlan(
        state: GameState,
        productionTarget: Long = state.companies.getValue(state.playerCompanyId).productionCapacityUnitsPerQuarter * 3L / 4L
    ): ApprovedManagementPlan {
        val company = state.companies.getValue(state.playerCompanyId)
        val product = state.products.values.single()
        val orders = QuarterOrders(
            productOrders = mapOf(
                product.id to ProductQuarterOrder(
                    plannedListPrice = product.listPrice,
                    targetProductionUnits = productionTarget
                )
            ),
            marketingBudgetsByBrand = company.brandIds.associateWith {
                Money.zero(state.baseCurrency)
            },
            marketResearchLevel = MarketResearchLevel.NONE
        )
        return ApprovedManagementPlan(
            period = state.calendar,
            annualPlan = AnnualManagementPlan(
                year = state.calendar.year,
                strategicFocus = product.targetSegment,
                marketResearchLevel = MarketResearchLevel.NONE,
                annualSpendingLimits = ManagementSpending.zero(state.baseCurrency),
                minimumCashReserve = Money.zero(state.baseCurrency)
            ),
            quarterOrders = orders,
            approval = ManagementPlanApproval.manual()
        )
    }

    private fun world(): GameState = NewGameFactory().create(
        NewGameConfig(
            companyName = "Northstar Automotive",
            brandName = "Northstar",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 8401L
        )
    )
}
