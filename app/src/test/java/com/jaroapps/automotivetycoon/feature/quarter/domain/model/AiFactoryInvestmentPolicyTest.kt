package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFactoryInvestmentPolicyTest {

    @Test
    fun smallPersistentCapacityGapSelectsOwnedLineExpansionDeterministically() {
        val state = stateWithGap(600L)
        val competitor = massMarketCompany(state)

        val first = AiFactoryInvestmentPolicy.investmentDecision(state, competitor.id)
        val second = AiFactoryInvestmentPolicy.investmentDecision(state, competitor.id)

        assertTrue(first is AiFactoryInvestmentDecision.ExpandLine)
        assertEquals(first, second)
        val decision = first as AiFactoryInvestmentDecision.ExpandLine
        assertEquals(AiFactoryInvestmentPolicy.LINE_CAPACITY_UNITS, decision.line.capacityUnitsPerQuarter)
        assertEquals(9_500L, decision.line.unitCostMultiplierBasisPoints)
        assertEquals(
            Money.fromMajorUnits(12_000_000L, state.baseCurrency),
            decision.investment
        )
    }

    @Test
    fun mediumTemporaryCapacityGapSelectsTwoQuarterContract() {
        val state = stateWithGap(2_000L)
        val competitor = massMarketCompany(state)

        val decision = AiFactoryInvestmentPolicy.investmentDecision(state, competitor.id)

        assertTrue(decision is AiFactoryInvestmentDecision.SignContract)
        val contract = (decision as AiFactoryInvestmentDecision.SignContract).contract
        assertEquals(AiFactoryInvestmentPolicy.CONTRACT_CAPACITY_UNITS, contract.capacityUnitsPerQuarter)
        assertEquals(12_500L, contract.unitCostMultiplierBasisPoints)
        assertEquals(2, contract.effectiveUntil.toQuarterOrdinal().minus(
            contract.effectiveFrom.toQuarterOrdinal()
        ).toInt() + 1)
        assertEquals(Money.fromMajorUnits(200_000L, state.baseCurrency), contract.quarterlyFee)
        assertEquals(Money.fromMajorUnits(1_500_000L, state.baseCurrency), decision.signingFee)
    }

    @Test
    fun largeStructuralCapacityGapSelectsFactoryWithConstructionLeadTime() {
        val state = stateWithGap(4_000L)
        val competitor = massMarketCompany(state)

        val decision = AiFactoryInvestmentPolicy.investmentDecision(state, competitor.id)

        assertTrue(decision is AiFactoryInvestmentDecision.BuildFactory)
        val factory = (decision as AiFactoryInvestmentDecision.BuildFactory).facility
        assertEquals(FactoryFacilityStatus.UNDER_CONSTRUCTION, factory.status)
        assertEquals(2, factory.constructionQuartersRemaining)
        assertEquals(AiFactoryInvestmentPolicy.FACTORY_CAPACITY_UNITS,
            (decision as AiFactoryInvestmentDecision.BuildFactory).line.capacityUnitsPerQuarter)
        assertEquals(
            Money.fromMajorUnits(35_000_000L, state.baseCurrency),
            decision.investment
        )
    }

    @Test
    fun inventoryThatCoversProjectedDemandPreventsCapacityExpansion() {
        val state = stateWithGap(600L)
        val competitor = massMarketCompany(state)
        val product = state.products.getValue(competitor.productIds.single())
        val stocked = state.copy(
            products = state.products + (product.id to product.copy(inventoryUnits = 1_000_000L))
        )

        assertEquals(null, AiFactoryInvestmentPolicy.investmentDecision(stocked, competitor.id))
    }

    @Test
    fun smallCapacityGapBelowMinimumDoesNotTriggerInvestment() {
        val state = stateWithGap(100L)
        val competitor = massMarketCompany(state)

        assertEquals(null, AiFactoryInvestmentPolicy.investmentDecision(state, competitor.id))
    }

    @Test
    fun investmentDoesNotConsumeProtectedLiquidityReserve() {
        val state = stateWithGap(2_000L)
        val competitor = massMarketCompany(state)
        val constrained = state.copy(
            companies = state.companies + (
                competitor.id to competitor.copy(
                    cash = Money.fromMajorUnits(20_000_000L, state.baseCurrency)
                )
            )
        )

        assertEquals(null, AiFactoryInvestmentPolicy.investmentDecision(constrained, competitor.id))
    }

    @Test
    fun rejectsPlayerCompanyAndNonPlanningStates() {
        val state = stateWithGap(600L)
        val competitor = massMarketCompany(state)

        assertTrue(runCatching {
            AiFactoryInvestmentPolicy.investmentDecision(state, state.playerCompanyId)
        }.isFailure)
        assertTrue(runCatching {
            AiFactoryInvestmentPolicy.investmentDecision(
                state.copy(phase = GamePhase.REPORT),
                competitor.id
            )
        }.isFailure)
    }

    private fun stateWithGap(gap: Long): GameState {
        val initial = world()
        val competitor = massMarketCompany(initial)
        val company = competitor.copy(
            cash = Money.fromMajorUnits(250_000_000L, initial.baseCurrency)
        )
        val economy = initial.market.segments.getValue(MarketSegment.ECONOMY)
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

    private fun massMarketCompany(state: GameState) =
        state.companies.values.single {
            it.id != state.playerCompanyId && it.strategicProfile == StrategicProfile.MASS_MARKET
        }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "AI Factory Test Player",
            brandName = "Factory Test",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_9L
        )
    )
}
