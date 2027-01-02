package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFactoryInvestmentResolutionTest {

    @Test
    fun AIExpansionLineIsAvailableImmediatelyAndCapitalSpendIsSettled() {
        val state = stateWithGap(600L)
        val competitor = massMarketCompany(state)
        val oldCapacity = state.productionCapacityFor(competitor.id).totalCapacityUnits
        val oldLineCount = state.productionLines.values.count {
            state.factoryFacilities.getValue(it.facilityId).companyId == competitor.id
        }

        val result = QuarterResolutionEngine.resolve(state, playerPlan(state))
        val competitorResult = result.report.competitors.single { it.companyId == competitor.id }

        assertEquals(oldCapacity + AiFactoryInvestmentPolicy.LINE_CAPACITY_UNITS,
            competitorResult.productionCapacityUnits)
        assertTrue("New capacity should be used by the same quarter's production plan",
            competitorResult.requestedProductionUnits > oldCapacity)
        assertEquals(
            Money.fromMajorUnits(12_000_000L, state.baseCurrency),
            competitorResult.capitalInvestmentSpend
        )
        assertEquals(
            oldLineCount + 1,
            result.nextState.productionLines.values.count {
                result.nextState.factoryFacilities.getValue(it.facilityId).companyId == competitor.id
            }
        )
        assertEquals(
            competitorResult.openingCash + competitorResult.netCashFlow,
            competitorResult.closingCash
        )
    }

    @Test
    fun AIFactoryConstructionIsPaidNowButCapacityWaitsForConstructionToFinish() {
        val state = stateWithGap(4_000L)
        val competitor = massMarketCompany(state)
        val oldCapacity = state.productionCapacityFor(competitor.id).totalCapacityUnits

        val result = QuarterResolutionEngine.resolve(state, playerPlan(state))
        val competitorResult = result.report.competitors.single { it.companyId == competitor.id }
        val building = result.nextState.factoryFacilities.values.single {
            it.companyId == competitor.id &&
                it.status == FactoryFacilityStatus.UNDER_CONSTRUCTION
        }

        assertEquals(
            Money.fromMajorUnits(35_000_000L, state.baseCurrency),
            competitorResult.capitalInvestmentSpend
        )
        assertEquals(oldCapacity, competitorResult.productionCapacityUnits)
        assertEquals(1, building.constructionQuartersRemaining)
        assertEquals(oldCapacity, result.nextState.productionCapacityFor(competitor.id).totalCapacityUnits)
    }

    private fun stateWithGap(gap: Long): GameState {
        val initial = world()
        val competitor = massMarketCompany(initial)
        val company = competitor.copy(
            cash = Money.fromMajorUnits(250_000_000L, initial.baseCurrency)
        )
        val market = initial.market.copy(
            segments = MarketSegment.entries.associateWith { segment ->
                initial.market.segments.getValue(segment).copy(
                    potentialBuyers = if (segment == MarketSegment.ECONOMY) 60_000L else 0L
                )
            }
        )
        val withDemand = initial.copy(
            companies = initial.companies + (company.id to company),
            market = market
        )
        val required = AiCompetitorManagementPolicy.projectedProductionNeed(withDemand, company.id)
        require(required > gap) { "Test market must create enough demand to exercise investment." }
        val facility = withDemand.factoryFacilities.values.single { it.companyId == company.id }
        val line = withDemand.productionLines.values.single { it.facilityId == facility.id }
        return withDemand.copy(
            productionLines = withDemand.productionLines + (
                line.id to line.copy(capacityUnitsPerQuarter = required - gap)
            )
        )
    }

    private fun playerPlan(state: GameState): ApprovedManagementPlan {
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
                productOrders = mapOf(product.id to ProductQuarterOrder(product.listPrice, 0L)),
                marketingBudgetsByBrand = company.brandIds.associateWith {
                    Money.zero(state.baseCurrency)
                }
            ),
            approval = ManagementPlanApproval.manual()
        )
    }

    private fun massMarketCompany(state: GameState) =
        state.companies.values.single {
            it.id != state.playerCompanyId && it.strategicProfile == StrategicProfile.MASS_MARKET
        }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "AI Factory Resolution Player",
            brandName = "Factory Resolution",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_10L
        )
    )
}
