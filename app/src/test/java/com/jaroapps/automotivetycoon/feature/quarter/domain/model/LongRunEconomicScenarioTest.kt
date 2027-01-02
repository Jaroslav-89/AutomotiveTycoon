package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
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
    fun capacityUtilizationSweepReportsBreakEvenEconomics() {
        val utilizationLevels = listOf(4_000L, 6_000L, 8_000L, 10_000L)
        val scenarios = capacitySweepScenarios()

        scenarios.forEach { scenario ->
            utilizationLevels.forEach { utilizationBasisPoints ->
                val run = runScenario(
                    scenario = scenario,
                    initialCapitalMajorUnits = DIAGNOSTIC_CAPITAL_MAJOR_UNITS,
                    productionTargetBasisPoints = utilizationBasisPoints
                )
                assertEquals(
                    "Capacity scenario must cover ten complete years: " + scenario +
                        " at " + utilizationBasisPoints + " bps",
                    HORIZON_QUARTERS,
                    run.reports.size
                )
                assertEquals(
                    "Diagnostic-capital capacity scenario should remain active: " + scenario +
                        " at " + utilizationBasisPoints + " bps",
                    CompanyStatus.ACTIVE,
                    run.finalState.companies.getValue(run.finalState.playerCompanyId).status
                )
                assertEquals(GameCalendar(2037, 1), run.finalState.calendar)

                val currency = run.finalState.baseCurrency
                fun total(selector: (QuarterReport) -> Money): Money =
                    run.reports.fold(Money.zero(currency)) { accumulated, report ->
                        accumulated + selector(report)
                    }

                val revenue = total { it.revenue }
                val productionCashSpend = total { it.productionCashSpend }
                val cogs = total { it.costOfGoodsSold }
                val fixedCosts = total { it.fixedOperatingCosts }
                val marketing = total { it.marketingSpend }
                val research = total { it.marketResearchSpend }
                val researchAndDevelopment = total { it.researchAndDevelopmentSpend }
                val interest = total { it.interestExpense }
                val storage = total { it.storageCosts }
                val obsolescence = total { it.obsolescenceCosts }
                val operatingProfit = total { it.operatingProfit }
                val operatingCosts = cogs + fixedCosts + marketing + research +
                    researchAndDevelopment + interest + storage + obsolescence
                assertEquals("Cumulative operating result must reconcile.", revenue - operatingCosts, operatingProfit)

                val producedUnits = run.reports.sumOf { it.unitsProduced }
                val soldUnits = run.reports.sumOf { it.unitsSold }
                val availableCapacity = run.reports.sumOf { it.productionCapacityUnits }
                val actualUtilizationBasisPoints = if (availableCapacity == 0L) {
                    0L
                } else {
                    producedUnits * 10_000L / availableCapacity
                }
                val finalPlayer = run.finalState.companies.getValue(run.finalState.playerCompanyId)
                val finalProduct = run.finalState.products.getValue(finalPlayer.productIds.single())
                val averageRealizedPriceMinor = if (soldUnits == 0L) {
                    0L
                } else {
                    revenue.minorUnits / soldUnits
                }
                // Static-volume break-even: total recognized operating costs divided by
                // the realized sales volume. A different price would change demand and
                // therefore volume; this is a diagnostic threshold, not a demand forecast.
                val breakEvenUnitPriceMinor = if (soldUnits == 0L) {
                    -1L
                } else {
                    ceilingDivide(operatingCosts.minorUnits, soldUnits)
                }

                println(
                    "CAPACITY_BREAK_EVEN|" + scenario.profile.name +
                        "|" + scenario.targetSegment.name +
                        "|seed=" + scenario.seed +
                        "|targetUtilizationBps=" + utilizationBasisPoints +
                        "|actualUtilizationBps=" + actualUtilizationBasisPoints +
                        "|quarters=" + run.reports.size +
                        "|producedUnits=" + producedUnits +
                        "|soldUnits=" + soldUnits +
                        "|closingInventoryUnits=" + finalProduct.inventoryUnits +
                        "|closingInventoryValueMinor=" + finalProduct.inventoryBookValue.minorUnits +
                        "|revenueMinor=" + revenue.minorUnits +
                        "|productionCashSpendMinor=" + productionCashSpend.minorUnits +
                        "|cogsMinor=" + cogs.minorUnits +
                        "|fixedCostsMinor=" + fixedCosts.minorUnits +
                        "|storageMinor=" + storage.minorUnits +
                        "|obsolescenceMinor=" + obsolescence.minorUnits +
                        "|operatingCostsMinor=" + operatingCosts.minorUnits +
                        "|operatingProfitMinor=" + operatingProfit.minorUnits +
                        "|averageRealizedPriceMinor=" + averageRealizedPriceMinor +
                        "|breakEvenUnitPriceMinor=" + breakEvenUnitPriceMinor +
                        "|closingCashMinor=" + finalPlayer.cash.minorUnits
                )
            }
        }
    }


    @Test
    fun priceSensitivitySweepTracksDemandInventoryAndProfit() {
        // This historical price-only regression freezes the AI R&D lifecycle so it
        // isolates the price/demand/inventory response. AI R&D has dedicated tests.
        data class PriceObservation(
            val allocatedDemandUnits: Long,
            val producedUnits: Long,
            val soldUnits: Long
        )

        val priceLevels = listOf(10_000L, 12_000L, 14_000L, 16_000L, 20_000L)
        val scenarios = capacitySweepScenarios()

        scenarios.forEach { scenario ->
            val observations = mutableMapOf<Long, PriceObservation>()
            priceLevels.forEach { priceAdjustmentBasisPoints ->
                val run = runScenario(
                    scenario = scenario,
                    initialCapitalMajorUnits = DIAGNOSTIC_CAPITAL_MAJOR_UNITS,
                    productionTargetBasisPoints = PRICE_SWEEP_PRODUCTION_TARGET_BASIS_POINTS,
                    priceAdjustmentBasisPoints = priceAdjustmentBasisPoints,
                    aiProductDevelopmentEnabled = false
                )
                assertEquals(
                    "Price scenario must cover ten complete years: " + scenario +
                        " at " + priceAdjustmentBasisPoints + " bps",
                    HORIZON_QUARTERS,
                    run.reports.size
                )
                assertEquals(
                    "Diagnostic-capital price scenario should remain active: " + scenario +
                        " at " + priceAdjustmentBasisPoints + " bps",
                    CompanyStatus.ACTIVE,
                    run.finalState.companies.getValue(run.finalState.playerCompanyId).status
                )
                assertEquals(GameCalendar(2037, 1), run.finalState.calendar)

                val currency = run.finalState.baseCurrency
                fun total(selector: (QuarterReport) -> Money): Money =
                    run.reports.fold(Money.zero(currency)) { accumulated, report ->
                        accumulated + selector(report)
                    }

                val revenue = total { it.revenue }
                val productionCashSpend = total { it.productionCashSpend }
                val cogs = total { it.costOfGoodsSold }
                val fixedCosts = total { it.fixedOperatingCosts }
                val marketing = total { it.marketingSpend }
                val research = total { it.marketResearchSpend }
                val researchAndDevelopment = total { it.researchAndDevelopmentSpend }
                val interest = total { it.interestExpense }
                val storage = total { it.storageCosts }
                val obsolescence = total { it.obsolescenceCosts }
                val operatingProfit = total { it.operatingProfit }
                val operatingCosts = cogs + fixedCosts + marketing + research +
                    researchAndDevelopment + interest + storage + obsolescence
                assertEquals("Price sweep cumulative operating result must reconcile.",
                    revenue - operatingCosts, operatingProfit)

                val producedUnits = run.reports.sumOf { it.unitsProduced }
                val soldUnits = run.reports.sumOf { it.unitsSold }
                val demandUnits = run.reports.sumOf { report ->
                    report.products.sumOf { it.demandUnits }
                }
                val unservedAllocatedDemandUnits = (demandUnits - soldUnits).coerceAtLeast(0L)
                val salesFillRate = if (demandUnits == 0L) 0.0 else soldUnits.toDouble() / demandUnits
                val peakInventoryUnits = run.reports.flatMap { it.products }
                    .maxOfOrNull { it.closingInventoryUnits } ?: 0L
                val inventoryUnitQuarters = run.reports.sumOf { report ->
                    report.products.sumOf { it.closingInventoryUnits }
                }
                val availableCapacity = run.reports.sumOf { it.productionCapacityUnits }
                val actualUtilizationBasisPoints = if (availableCapacity == 0L) {
                    0L
                } else {
                    producedUnits * 10_000L / availableCapacity
                }
                val finalPlayer = run.finalState.companies.getValue(run.finalState.playerCompanyId)
                val finalProduct = run.finalState.products.getValue(finalPlayer.productIds.single())
                val averageRealizedPriceMinor = if (soldUnits == 0L) {
                    0L
                } else {
                    revenue.minorUnits / soldUnits
                }
                val breakEvenUnitPriceMinor = if (soldUnits == 0L) {
                    -1L
                } else {
                    ceilingDivide(operatingCosts.minorUnits, soldUnits)
                }

                assertTrue(
                    "Player sales cannot exceed its allocated demand: " + scenario +
                        " at " + priceAdjustmentBasisPoints + " bps",
                    soldUnits <= demandUnits
                )
                assertTrue(
                    "Sales fill rate must remain between zero and one: " + scenario +
                        " at " + priceAdjustmentBasisPoints + " bps",
                    salesFillRate in 0.0..1.0
                )
                if (priceAdjustmentBasisPoints >= 16_000L) {
                    assertTrue(
                        "Higher prices must reduce sales below full requested output in this fixed-seed sweep: " +
                            scenario + " at " + priceAdjustmentBasisPoints + " bps",
                        soldUnits < producedUnits
                    )
                    assertTrue(
                        "Unsold output must be represented by closing inventory: " + scenario +
                            " at " + priceAdjustmentBasisPoints + " bps",
                        finalProduct.inventoryUnits > 0L
                    )
                }
                observations[priceAdjustmentBasisPoints] = PriceObservation(
                    allocatedDemandUnits = demandUnits,
                    producedUnits = producedUnits,
                    soldUnits = soldUnits
                )

                println(
                    "PRICE_SENSITIVITY|" + scenario.profile.name +
                        "|" + scenario.targetSegment.name +
                        "|seed=" + scenario.seed +
                        "|priceAdjustmentBps=" + priceAdjustmentBasisPoints +
                        "|targetUtilizationBps=" + PRICE_SWEEP_PRODUCTION_TARGET_BASIS_POINTS +
                        "|actualUtilizationBps=" + actualUtilizationBasisPoints +
                        "|quarters=" + run.reports.size +
                        "|demandAllocatedUnits=" + demandUnits +
                        "|unservedAllocatedDemandUnits=" + unservedAllocatedDemandUnits +
                        "|salesFillRate=" + salesFillRate +
                        "|producedUnits=" + producedUnits +
                        "|soldUnits=" + soldUnits +
                        "|peakInventoryUnits=" + peakInventoryUnits +
                        "|inventoryUnitQuarters=" + inventoryUnitQuarters +
                        "|closingInventoryUnits=" + finalProduct.inventoryUnits +
                        "|closingInventoryValueMinor=" + finalProduct.inventoryBookValue.minorUnits +
                        "|revenueMinor=" + revenue.minorUnits +
                        "|productionCashSpendMinor=" + productionCashSpend.minorUnits +
                        "|cogsMinor=" + cogs.minorUnits +
                        "|fixedCostsMinor=" + fixedCosts.minorUnits +
                        "|storageMinor=" + storage.minorUnits +
                        "|obsolescenceMinor=" + obsolescence.minorUnits +
                        "|operatingCostsMinor=" + operatingCosts.minorUnits +
                        "|operatingProfitMinor=" + operatingProfit.minorUnits +
                        "|averageRealizedPriceMinor=" + averageRealizedPriceMinor +
                        "|breakEvenUnitPriceMinor=" + breakEvenUnitPriceMinor +
                        "|finalMarketShare=" + run.reports.last().playerMarketShare +
                        "|closingCashMinor=" + finalPlayer.cash.minorUnits
                )
            }

            val baseline = observations.getValue(10_000L)
            val doubledPrice = observations.getValue(20_000L)
            assertTrue(
                "Doubling the initial list price must reduce player-allocated demand: " + scenario,
                doubledPrice.allocatedDemandUnits < baseline.allocatedDemandUnits
            )
            assertTrue(
                "Doubling the initial list price must reduce realized sales: " + scenario,
                doubledPrice.soldUnits < baseline.soldUnits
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
        initialCapitalMajorUnits: Long,
        productionTargetBasisPoints: Long = DEFAULT_PRODUCTION_TARGET_BASIS_POINTS,
        priceAdjustmentBasisPoints: Long = DEFAULT_PRICE_ADJUSTMENT_BASIS_POINTS,
        aiProductDevelopmentEnabled: Boolean = true
    ): ScenarioRun {
        require(productionTargetBasisPoints in 0L..10_000L)
        require(priceAdjustmentBasisPoints in 10_000L..20_000L)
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
        val initialListPrices = state.products.mapValues { it.value.listPrice }
        val reports = mutableListOf<QuarterReport>()

        repeat(HORIZON_QUARTERS) {
            val player = state.companies.getValue(state.playerCompanyId)
            if (player.status != CompanyStatus.ACTIVE) {
                return ScenarioRun(state, reports)
            }

            val product = state.products.getValue(player.productIds.single())
            val capacity = state.productionCapacityFor(player.id, state.calendar).totalCapacityUnits
            val productionTarget = (capacity * productionTargetBasisPoints) / 10_000L
            val orders = QuarterOrders(
                productOrders = mapOf(
                    product.id to ProductQuarterOrder(
                        plannedListPrice = adjustPrice(initialListPrices.getValue(product.id), priceAdjustmentBasisPoints),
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

            val resolution = if (aiProductDevelopmentEnabled) {
                QuarterResolutionEngine.resolve(state, plan)
            } else {
                QuarterResolutionEngine.resolveWithoutAiProductDevelopmentForRegression(state, plan)
            }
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

    private fun capacitySweepScenarios(): List<Scenario> = listOf(
        Scenario(StrategicProfile.MASS_MARKET, MarketSegment.ECONOMY, 9_001L),
        Scenario(StrategicProfile.FAMILY, MarketSegment.FAMILY, 9_003L),
        Scenario(StrategicProfile.SUV, MarketSegment.SUV, 9_005L),
        Scenario(StrategicProfile.SPORT, MarketSegment.SPORT, 9_007L),
        Scenario(StrategicProfile.PREMIUM, MarketSegment.PREMIUM, 9_009L),
        Scenario(StrategicProfile.NICHE, MarketSegment.SPORT, 9_011L)
    )


    private fun adjustPrice(price: Money, adjustmentBasisPoints: Long): Money {
        val adjustedMinorUnits = BigDecimal.valueOf(price.minorUnits)
            .multiply(BigDecimal.valueOf(adjustmentBasisPoints))
            .divide(BigDecimal.valueOf(10_000L), 0, RoundingMode.HALF_UP)
            .longValueExact()
        return Money(adjustedMinorUnits, price.currency)
    }

    private fun ceilingDivide(numerator: Long, denominator: Long): Long {
        require(numerator >= 0L && denominator > 0L)
        return if (numerator == 0L) 0L else 1L + (numerator - 1L) / denominator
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
        const val DEFAULT_PRODUCTION_TARGET_BASIS_POINTS = 4_000L
        const val DEFAULT_PRICE_ADJUSTMENT_BASIS_POINTS = 10_000L
        const val PRICE_SWEEP_PRODUCTION_TARGET_BASIS_POINTS = 10_000L
        const val DIAGNOSTIC_CAPITAL_MAJOR_UNITS = 5_000_000_000L
    }
}
