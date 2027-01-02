package com.jaroapps.automotivetycoon.feature.market.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.products.domain.model.VehicleDevelopmentProjectFactory
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ApprovedManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanApproval
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementDecisionReview
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ProductQuarterOrder
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterResolutionEngine
import com.jaroapps.automotivetycoon.core.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketAnalyticsFactoryTest {
    @Test
    fun newGameShowsAllSegmentsCompaniesAndVehicleOffersWithoutFakeSales() {
        val state = world()

        val analytics = MarketAnalyticsFactory.create(state, emptyList())

        assertEquals(GameCalendar(2027, 1), analytics.currentPeriod)
        assertEquals(5, analytics.segments.size)
        assertEquals(5, analytics.companies.size)
        assertEquals(5, analytics.products.size)
        assertEquals(emptyList<MarketHistoryPoint>(), analytics.history)
        assertTrue(analytics.companies.first().isPlayer)
        assertTrue(analytics.companies.all { it.unitsSold == 0L && it.marketShare == 0.0 })
        assertTrue(analytics.segments.all { it.lastIndustrySales == 0L && it.lastPlayerShare == 0.0 })
    }

    @Test
    fun completedQuarterPopulatesSegmentSalesCompetitorRankingsAndMarketShares() {
        val state = world()
        val resolution = QuarterResolutionEngine.resolve(state, approvedPlan(state))
        val analytics = MarketAnalyticsFactory.create(resolution.nextState, listOf(resolution.report))
        val report = resolution.report

        assertEquals(report.period, analytics.lastCompletedPeriod)
        assertEquals(5, analytics.companies.size)
        assertEquals(report.unitsSold, analytics.companies.first { it.isPlayer }.unitsSold)
        assertEquals(report.revenue, analytics.companies.first { it.isPlayer }.revenue)
        assertEquals(report.totalIndustryUnitsSold, analytics.segments.sumOf { it.lastIndustrySales })
        assertEquals(report.unitsSold, analytics.segments.sumOf { it.lastPlayerSales })
        assertTrue(analytics.companies.sumOf { it.marketShare } in 0.999999..1.000001)
        report.competitors.forEach { competitor ->
            assertEquals(
                competitor.researchAndDevelopmentSpend,
                analytics.companies.first { it.companyId == competitor.companyId }.researchAndDevelopmentSpend
            )
        }
        assertEquals(
            report.competitors.sumOf { it.unitsSold },
            analytics.companies.filterNot { it.isPlayer }.sumOf { it.unitsSold }
        )
        assertTrue(analytics.products.any { it.isPlayer })
        assertTrue(analytics.products.any { !it.isPlayer })
        assertTrue(analytics.history.single().companyShares.size == 5)
    }

    @Test
    fun historyIsFilteredBySaveAndLimitedToEightChronologicalQuarters() {
        val state = world()
        val report = QuarterResolutionEngine.resolve(state, approvedPlan(state)).report
        val tenQuarters = (0 until 10).map { index ->
            report.copy(
                period = GameCalendar(
                    year = 2024 + index / 4,
                    quarter = index % 4 + 1
                )
            )
        }
        val foreignSave = report.copy(
            saveId = "another-save-slot",
            period = GameCalendar(2030, 1)
        )

        val analytics = MarketAnalyticsFactory.create(
            state,
            tenQuarters + foreignSave
        )

        assertEquals(8, analytics.history.size)
        assertEquals(GameCalendar(2024, 3), analytics.history.first().period)
        assertEquals(GameCalendar(2026, 2), analytics.history.last().period)
        assertTrue(analytics.history.zipWithNext().all { (left, right) ->
            left.period.year < right.period.year ||
                (left.period.year == right.period.year && left.period.quarter < right.period.quarter)
        })
    }

    @Test
    fun marketShowsActiveCompetitorDevelopmentProjectsAndTheirFundingProgress() {
        val state = world()
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }
        val project = VehicleDevelopmentProjectFactory.create(
            id = VehicleDevelopmentProjectId("ai-market-rnd-${state.saveId}"),
            companyId = competitor.id,
            brandId = competitor.brandIds.single(),
            modelName = "Next Horizon",
            targetSegment = MarketSegment.SPORT,
            duration = VehicleDevelopmentDuration.STANDARD,
            risk = VehicleDevelopmentRisk.BALANCED,
            currency = state.baseCurrency
        ).recordPaidQuarter(0.99)
        val stateWithProject = state.copy(
            vehicleDevelopmentProjects = mapOf(project.id to project)
        )

        val analytics = MarketAnalyticsFactory.create(stateWithProject, emptyList())

        val insight = analytics.competitorDevelopmentProjects.single()
        assertEquals(competitor.id, insight.companyId)
        assertEquals(competitor.name, insight.companyName)
        assertEquals("Next Horizon", insight.modelName)
        assertEquals(MarketSegment.SPORT, insight.targetSegment)
        assertEquals(1, insight.quartersCompleted)
        assertEquals(project.amountPaid, insight.amountPaid)
        assertEquals(project.totalBudget, insight.totalBudget)
    }


    @Test
    fun marketShowsCompetitorFactoryConstructionAndCurrentCapacityCommitments() {
        val state = world()
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }
        val facility = state.factoryFacilities.values.single { it.companyId == competitor.id }
        val underConstruction = facility.copy(
            status = FactoryFacilityStatus.UNDER_CONSTRUCTION,
            constructionQuartersRemaining = 2
        )
        val withFactoryProject = state.copy(
            factoryFacilities = state.factoryFacilities + (facility.id to underConstruction)
        )

        val analytics = MarketAnalyticsFactory.create(withFactoryProject, emptyList())

        val project = analytics.competitorFactoryProjects.single()
        val companyInsight = analytics.companies.single { it.companyId == competitor.id }
        assertEquals(competitor.name, project.companyName)
        assertEquals(underConstruction.name, project.factoryName)
        assertEquals(2, project.quartersRemaining)
        assertTrue(project.plannedCapacityUnits > 0L)
        assertEquals(1, companyInsight.factoriesUnderConstruction)
        assertEquals(0L, companyInsight.ownedCapacityUnits)
    }

    @Test
    fun higherMarketResearchAccuracyNarrowsRangeWithoutChangingCentralForecast() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val product = state.products.getValue(company.productIds.single())
        val production = state.productionCapacityFor(company.id).totalCapacityUnits / 2L

        val none = requireNotNull(
            MarketResearchForecastFactory.create(
                state,
                planningSession(state, product.id, product.listPrice, production, MarketResearchLevel.NONE)
            )
        )
        val premium = requireNotNull(
            MarketResearchForecastFactory.create(
                state,
                planningSession(state, product.id, product.listPrice, production, MarketResearchLevel.PREMIUM)
            )
        )

        assertEquals(none.estimatedMarketDemandUnits, premium.estimatedMarketDemandUnits)
        assertEquals(none.estimatedPlayerDemandUnits, premium.estimatedPlayerDemandUnits)
        assertEquals(none.estimatedPlayerSalesUnits, premium.estimatedPlayerSalesUnits)
        assertTrue(none.uncertaintyFraction > premium.uncertaintyFraction)
        assertEquals(MarketResearchLevel.PREMIUM, premium.researchLevel)
        assertEquals(Money.fromMajorUnits(1_800_000L, state.baseCurrency), premium.researchCost)
        assertEquals(MarketForecastBasis.APPROVED_PLAN, premium.basis)
        assertTrue(premium.segments.any { it.estimatedMarketDemandUnits > 0L })
    }

    @Test
    fun forecastUsesApprovedProductionPlanToEstimateSalesAndInventory() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val product = state.products.getValue(company.productIds.single())
        val price = product.listPrice
        val noProduction = requireNotNull(
            MarketResearchForecastFactory.create(
                state,
                planningSession(state, product.id, price, 0L, MarketResearchLevel.ADVANCED)
            )
        )
        val plannedProduction = requireNotNull(
            MarketResearchForecastFactory.create(
                state,
                planningSession(state, product.id, price, 2_000L, MarketResearchLevel.ADVANCED)
            )
        )

        assertEquals(MarketForecastBasis.APPROVED_PLAN, plannedProduction.basis)
        assertEquals(2_000L, plannedProduction.playerProductionUnits)
        assertEquals(0L, noProduction.estimatedPlayerSalesUnits)
        assertTrue(plannedProduction.estimatedPlayerSalesUnits > noProduction.estimatedPlayerSalesUnits)
        assertEquals(
            plannedProduction.playerOpeningInventoryUnits + plannedProduction.playerProductionUnits,
            plannedProduction.estimatedPlayerSalesUnits + plannedProduction.expectedClosingInventoryUnits
        )
        assertTrue(plannedProduction.estimatedPlayerRevenue.minorUnits > 0L)
    }

    @Test
    fun forecastIsUnavailableOutsidePlanningPhaseAndIsIncludedInMarketSnapshot() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val product = state.products.getValue(company.productIds.single())
        val session = planningSession(
            state, product.id, product.listPrice,
            state.productionCapacityFor(company.id).totalCapacityUnits / 2L,
            MarketResearchLevel.BASIC
        )

        val analytics = MarketAnalyticsFactory.create(state, emptyList(), session)

        assertEquals(MarketResearchLevel.BASIC, analytics.forecast?.researchLevel)
        assertEquals(Money.fromMajorUnits(250_000L, state.baseCurrency), analytics.forecast?.researchCost)
        assertEquals(null, MarketResearchForecastFactory.create(state.copy(phase = GamePhase.REPORT), session))
    }

    private fun planningSession(
        state: GameState,
        productId: ProductId,
        price: Money,
        productionUnits: Long,
        researchLevel: MarketResearchLevel
    ): ManagementPlanningSession {
        val orders = QuarterOrders(
            productOrders = mapOf(productId to ProductQuarterOrder(price, productionUnits)),
            marketResearchLevel = researchLevel
        )
        return ManagementPlanningSession(
            gameSaveId = state.saveId,
            period = state.calendar,
            quarterly = ManagementDecisionReview(
                approvedDecisions = orders,
                source = ManagementPlanSource.PLAYER_MANUAL
            ),
            yearToDateSpending = ManagementSpending.zero(state.baseCurrency)
        )
    }

    private fun approvedPlan(state: GameState): ApprovedManagementPlan {
        val company = state.companies.getValue(state.playerCompanyId)
        val product = state.products.getValue(company.productIds.single())
        val orders = QuarterOrders(
            productOrders = mapOf(
                product.id to ProductQuarterOrder(
                    plannedListPrice = product.listPrice,
                    targetProductionUnits = state.productionCapacityFor(company.id).totalCapacityUnits / 2L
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

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Market Test Motors",
            brandName = "Market Test",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 7_102_027L
        )
    )
}
