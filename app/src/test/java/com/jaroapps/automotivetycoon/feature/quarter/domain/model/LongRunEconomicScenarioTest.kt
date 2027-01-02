package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Long-horizon regression coverage for the current player/AI quarter resolver.
 *
 * The ten-year matrix intentionally holds production assets and product portfolios
 * constant. It is a deterministic engine/accounting baseline, not a claim that the
 * current tuning is balanced for the default starting capital.
 */
class LongRunEconomicScenarioTest {

    @Test
    fun tenYearStrategyMatrixIsDeterministicAndPreservesEconomicInvariants() {
        strategyScenarios().forEach { scenario ->
            val first = runScenario(scenario, initialCapitalMajorUnits = DIAGNOSTIC_CAPITAL_MAJOR_UNITS)
            val replay = runScenario(scenario, initialCapitalMajorUnits = DIAGNOSTIC_CAPITAL_MAJOR_UNITS)

            assertEquals("Quarter history must replay exactly for " + scenario, first.reports, replay.reports)
            assertEquals("Final state must replay exactly for " + scenario, first.finalState, replay.finalState)
            assertEquals("Scenario must cover ten complete years: " + scenario, HORIZON_QUARTERS, first.reports.size)
            assertEquals(
                "Diagnostic-capital scenario should remain active: " + scenario,
                CompanyStatus.ACTIVE,
                first.finalState.companies.getValue(first.finalState.playerCompanyId).status
            )
            assertEquals(GameCalendar(2037, 1), first.finalState.calendar)

            val player = first.finalState.companies.getValue(first.finalState.playerCompanyId)
            val totalRevenue = first.reports.fold(Money.zero(first.finalState.baseCurrency)) { total, report ->
                total + report.revenue
            }
            val totalOperatingProfit = first.reports.fold(Money.zero(first.finalState.baseCurrency)) { total, report ->
                total + report.operatingProfit
            }
            println(
                "MULTI_YEAR_BASELINE|" + scenario.profile.name +
                    "|" + scenario.targetSegment.name +
                    "|seed=" + scenario.seed +
                    "|quarters=" + first.reports.size +
                    "|closingCashMinor=" + player.cash.minorUnits +
                    "|revenueMinor=" + totalRevenue.minorUnits +
                    "|operatingProfitMinor=" + totalOperatingProfit.minorUnits +
                    "|closingShare=" + first.reports.last().playerMarketShare
            )
        }
    }

    @Test
    fun defaultCapitalStressScenarioHasDeterministicSolvencyOutcome() {
        val scenario = Scenario(
            profile = StrategicProfile.MASS_MARKET,
            targetSegment = MarketSegment.ECONOMY,
            seed = 8401L
        )
        val first = runScenario(
            scenario = scenario,
            initialCapitalMajorUnits = NewGameConfig.DEFAULT_INITIAL_CAPITAL
        )
        val replay = runScenario(
            scenario = scenario,
            initialCapitalMajorUnits = NewGameConfig.DEFAULT_INITIAL_CAPITAL
        )

        assertEquals(first, replay)
        assertTrue("Stress run must cover at least two years.", first.reports.size >= 8)
        val finalStatus = first.finalState.companies
            .getValue(first.finalState.playerCompanyId)
            .status
        assertTrue(finalStatus == CompanyStatus.ACTIVE || finalStatus == CompanyStatus.BANKRUPT)
        if (finalStatus == CompanyStatus.ACTIVE) {
            assertEquals(HORIZON_QUARTERS, first.reports.size)
        } else {
            assertEquals(GamePhase.REPORT, first.finalState.phase)
            assertEquals(Money.zero(first.finalState.baseCurrency),
                first.finalState.companies.getValue(first.finalState.playerCompanyId).cash)
        }
        println(
            "DEFAULT_CAPITAL_STRESS|status=" + finalStatus.name +
                "|quarters=" + first.reports.size +
                "|closingCashMinor=" + first.finalState.companies
                    .getValue(first.finalState.playerCompanyId).cash.minorUnits
        )
    }

    private fun runScenario(
        scenario: Scenario,
        initialCapitalMajorUnits: Long
    ): ScenarioRun {
        var state = NewGameFactory().create(
            NewGameConfig(
                companyName = "Scenario " + scenario.profile.name,
                brandName = "Scenario " + scenario.profile.name,
                strategicProfile = scenario.profile,
                targetSegment = scenario.targetSegment,
                initialCapitalMajorUnits = initialCapitalMajorUnits,
                directorArchetype = null,
                worldSeed = scenario.seed
            )
        )
        val reports = mutableListOf<QuarterReport>()

        repeat(HORIZON_QUARTERS) {
            val player = state.companies.getValue(state.playerCompanyId)
            if (player.status != CompanyStatus.ACTIVE) {
                return ScenarioRun(state, reports)
            }

            val product = state.products.getValue(player.productIds.single())
            val capacity = state.productionCapacityFor(player.id, state.calendar).totalCapacityUnits
            val productionTarget = (capacity * PRODUCTION_TARGET_BASIS_POINTS) / 10_000L
            val orders = QuarterOrders(
                productOrders = mapOf(
                    product.id to ProductQuarterOrder(
                        plannedListPrice = product.listPrice,
                        targetProductionUnits = productionTarget
                    )
                ),
                marketingBudgetsByBrand = player.brandIds.associateWith {
                    Money.zero(state.baseCurrency)
                },
                marketResearchLevel = MarketResearchLevel.NONE
            )
            val plan = ApprovedManagementPlan(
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

            val resolution = QuarterResolutionEngine.resolve(state, plan)
            assertQuarterInvariants(resolution)
            reports += resolution.report

            val resolvedPlayer = resolution.nextState.companies.getValue(state.playerCompanyId)
            state = if (resolvedPlayer.status == CompanyStatus.ACTIVE) {
                resolution.nextState.copy(
                    calendar = resolution.nextState.calendar.nextQuarter(),
                    phase = GamePhase.PLANNING
                )
            } else {
                resolution.nextState
            }
        }

        GameStateValidator.requireValid(state)
        return ScenarioRun(state, reports)
    }

    private fun assertQuarterInvariants(resolution: QuarterResolution) {
        val report = resolution.report
        val player = resolution.nextState.companies.getValue(resolution.nextState.playerCompanyId)

        assertTrue(report.unitsProduced <= report.productionCapacityUnits)
        assertTrue(report.unitsProduced <= report.requestedProductionUnits)
        assertTrue(report.unitsSold <= report.unitsProduced + report.products.sumOf { it.openingInventoryUnits })
        assertEquals(report.unitsSold + report.competitors.sumOf { it.unitsSold }, report.totalIndustryUnitsSold)
        assertTrue(report.playerMarketShare.isFinite())
        assertTrue(report.playerMarketShare in 0.0..1.0)

        val expectedOperatingProfit = report.revenue - report.costOfGoodsSold -
            report.fixedOperatingCosts - report.marketingSpend - report.marketResearchSpend -
            report.researchAndDevelopmentSpend - report.interestExpense -
            report.storageCosts - report.obsolescenceCosts
        assertEquals(expectedOperatingProfit, report.operatingProfit)

        val expectedNetCashFlow = report.revenue - report.productionCashSpend -
            report.fixedOperatingCosts - report.marketingSpend - report.marketResearchSpend -
            report.researchAndDevelopmentSpend - report.interestExpense -
            report.loanPrincipalRepaid - report.storageCosts
        assertEquals(expectedNetCashFlow, report.netCashFlow)

        if (player.status == CompanyStatus.ACTIVE) {
            assertEquals(report.openingCash + report.netCashFlow, report.closingCash)
        } else {
            assertEquals(CompanyStatus.BANKRUPT, player.status)
            assertEquals(Money.zero(report.openingCash.currency), report.closingCash)
        }

        val shareTotal = report.playerMarketShare + report.competitors.sumOf { it.marketShare }
        if (report.totalIndustryUnitsSold > 0L) {
            assertEquals(1.0, shareTotal, 1e-9)
        }

        val market = resolution.nextState.market
        assertEquals(1.0, market.segments.values.sumOf { it.preferenceIndex }, 1e-9)
        assertTrue(market.macroEconomy.purchasingPowerIndex.isFinite())
        assertTrue(market.macroEconomy.inputCostIndex.isFinite())
        assertTrue(market.macroEconomy.volatilityIndex.isFinite())

        resolution.nextState.products.values.forEach { product ->
            assertTrue(product.inventoryUnits >= 0L)
            assertTrue(product.inventoryBookValue.minorUnits >= 0L)
        }
    }

    private fun strategyScenarios(): List<Scenario> = listOf(
        StrategicProfile.MASS_MARKET to MarketSegment.ECONOMY,
        StrategicProfile.FAMILY to MarketSegment.FAMILY,
        StrategicProfile.SUV to MarketSegment.SUV,
        StrategicProfile.SPORT to MarketSegment.SPORT,
        StrategicProfile.PREMIUM to MarketSegment.PREMIUM,
        StrategicProfile.NICHE to MarketSegment.SPORT
    ).flatMapIndexed { index, (profile, segment) ->
        listOf(
            Scenario(profile, segment, 9_001L + index * 2L),
            Scenario(profile, segment, 9_002L + index * 2L)
        )
    }

    private data class Scenario(
        val profile: StrategicProfile,
        val targetSegment: MarketSegment,
        val seed: Long
    )

    private data class ScenarioRun(
        val finalState: GameState,
        val reports: List<QuarterReport>
    )

    private companion object {
        const val HORIZON_QUARTERS = 40
        const val PRODUCTION_TARGET_BASIS_POINTS = 4_000L
        const val DIAGNOSTIC_CAPITAL_MAJOR_UNITS = 5_000_000_000L
    }
}
