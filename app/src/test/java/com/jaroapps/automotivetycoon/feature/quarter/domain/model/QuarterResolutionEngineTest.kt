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
        val updatedProductId = state.companies.getValue(state.playerCompanyId).productIds.single()
        val product = updated.products.getValue(updatedProductId)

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
        val playerBrandId = state.companies.getValue(state.playerCompanyId).brandIds.single()
        assertTrue(updated.brands.getValue(playerBrandId).awareness.isFinite())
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
        val productId = state.companies.getValue(state.playerCompanyId).productIds.single()
        val product = state.products.getValue(productId)
        val inventory = product.copy(
            inventoryUnits = 1_000L,
            inventoryBookValue = Money.fromMajorUnits(19_000_000L, CurrencyCode.USD)
        )
        val updatedState = state.copy(products = state.products + (product.id to inventory))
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
    fun resolvesPlayerAndAICompaniesAgainstSharedMarketDemand() {
        val state = world()
        val plan = approvedPlan(state)
        val resolution = QuarterResolutionEngine.resolve(state, plan)
        val report = resolution.report

        assertEquals(4, report.competitors.size)
        assertEquals(4, resolution.nextState.companies.size - 1)
        assertEquals(
            report.unitsSold + report.competitors.sumOf { it.unitsSold },
            report.totalIndustryUnitsSold
        )
        assertEquals(report.totalIndustryUnitsSold, report.segments.sumOf { it.totalUnitsSold })
        val expectedPlayerShare = if (report.totalIndustryUnitsSold == 0L) {
            0.0
        } else {
            report.unitsSold.toDouble() / report.totalIndustryUnitsSold.toDouble()
        }
        assertEquals(expectedPlayerShare, report.playerMarketShare, 1e-12)
        assertTrue(report.playerMarketShare in 0.0..1.0)
        assertTrue(report.competitors.all { it.marketShare in 0.0..1.0 })
        assertTrue(
            "Expected at least one AI competitor sale; results: " +
                report.competitors.joinToString { "${it.companyName}=${it.unitsSold}" },
            report.competitors.any { it.unitsSold > 0L }
        )
        assertEquals(GamePhase.REPORT, resolution.nextState.phase)

        val reportPhase = state.copy(phase = GamePhase.REPORT)
        assertTrue(runCatching { QuarterResolutionEngine.resolve(reportPhase, plan) }.isFailure)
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

    @Test
    fun competitorAndPlayerInventoryRemainIsolatedDuringSettlement() {
        val state = world()
        val playerCompany = state.companies.getValue(state.playerCompanyId)
        val playerProductId = playerCompany.productIds.single()
        val aiCompany = state.companies.values.first { it.id != state.playerCompanyId }
        val aiProductId = aiCompany.productIds.single()
        val playerInventory = state.products.getValue(playerProductId).copy(
            inventoryUnits = 500L,
            inventoryBookValue = Money.fromMajorUnits(12_000_000L, CurrencyCode.USD)
        )
        val aiInventory = state.products.getValue(aiProductId).copy(
            inventoryUnits = 300L,
            inventoryBookValue = Money.fromMajorUnits(8_000_000L, CurrencyCode.USD)
        )
        val preparedState = state.copy(
            products = state.products + mapOf(
                playerProductId to playerInventory,
                aiProductId to aiInventory
            )
        )
        val result = QuarterResolutionEngine.resolve(preparedState, approvedPlan(preparedState))
        val next = result.nextState
        val aiResult = result.report.competitors.first { it.companyId == aiCompany.id }

        assertEquals(
            result.report.products.single().closingInventoryUnits,
            next.products.getValue(playerProductId).inventoryUnits
        )
        assertEquals(
            aiResult.endingInventoryUnits,
            next.products.getValue(aiProductId).inventoryUnits
        )
    }

    @Test
    fun scheduledLoanPaymentReducesCashAndAggregateDebtAndKeepsFixedRate() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val principal = Money.fromMajorUnits(12_000_000L, state.baseCurrency)
        val contract = LoanContract(
            id = LoanId("quarterly-test-loan"),
            companyId = company.id,
            bank = LoanBank.INDUSTRIAL,
            originalPrincipal = principal,
            outstandingPrincipal = principal,
            annualInterestRateBasisPoints = 800,
            termQuarters = 4,
            paymentsMade = 0,
            originatedAt = GameCalendar(state.calendar.year - 1, 4),
            earlyRepaymentFeeBasisPoints = 200
        )
        val withLoan = state.copy(
            companies = state.companies + (company.id to company.copy(debt = company.debt + principal)),
            loanContracts = mapOf(contract.id to contract)
        )
        val due = requireNotNull(contract.paymentDue(withLoan.calendar))

        val result = QuarterResolutionEngine.resolve(withLoan, approvedPlan(withLoan))
        val nextCompany = result.nextState.companies.getValue(company.id)
        val updatedLoan = result.nextState.loanContracts.getValue(contract.id)

        assertEquals(due.principal, result.report.loanPrincipalRepaid)
        assertEquals(due.interest, result.report.interestExpense)
        assertEquals(company.debt + principal - due.principal, nextCompany.debt)
        assertEquals(principal - due.principal, updatedLoan.outstandingPrincipal)
        assertEquals(1, updatedLoan.paymentsMade)
        assertEquals(
            result.report.revenue - result.report.productionCashSpend -
                result.report.fixedOperatingCosts - result.report.marketingSpend -
                result.report.marketResearchSpend - result.report.researchAndDevelopmentSpend -
                result.report.interestExpense - result.report.loanPrincipalRepaid -
                result.report.storageCosts,
            result.report.netCashFlow
        )
    }

    private fun approvedPlan(
        state: GameState,
        productionTarget: Long = state.companies.getValue(state.playerCompanyId).productionCapacityUnitsPerQuarter * 3L / 4L
    ): ApprovedManagementPlan {
        val company = state.companies.getValue(state.playerCompanyId)
        val productId = state.companies.getValue(state.playerCompanyId).productIds.single()
        val product = state.products.getValue(productId)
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
