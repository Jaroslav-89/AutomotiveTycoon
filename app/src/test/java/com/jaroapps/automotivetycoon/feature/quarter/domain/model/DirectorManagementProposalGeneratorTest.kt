package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectorManagementProposalGeneratorTest {

    @Test
    fun manualManagementDoesNotGenerateHiddenDirectorProposals() {
        val state = world(DirectorArchetype.BALANCED).let { game ->
            val company = game.companies.getValue(game.playerCompanyId).copy(directorId = null)
            game.copy(companies = game.companies + (company.id to company))
        }

        assertNull(DirectorManagementProposalGenerator.annualProposal(state))
        val annualPlan = fallbackAnnualPlan(state)
        assertNull(DirectorManagementProposalGenerator.quarterlyProposal(state, annualPlan))
    }

    @Test
    fun annualProposalIsCreatedOnlyAtTheStartOfTheYearAndRemainsPending() {
        val q1 = world(DirectorArchetype.MARKET_ADAPTER)
        val proposal = DirectorManagementProposalGenerator.annualProposal(q1)

        assertNotNull(proposal)
        val generated = requireNotNull(proposal)
        assertEquals(ManagementProposalResponse.PENDING, generated.response)
        assertNull(generated.decisionsForExecutionOrNull())
        assertEquals(2027, generated.targetYear)
        assertNull(generated.targetQuarter)
        assertEquals(generated, DirectorManagementProposalGenerator.annualProposal(q1))

        val q2 = q1.copy(calendar = GameCalendar(2027, 2))
        assertTrue(runCatching {
            DirectorManagementProposalGenerator.annualProposal(q2)
        }.isFailure)
    }

    @Test
    fun annualBudgetIsExactAndDirectorTraitsChangeItsRiskEnvelope() {
        val cautious = world(DirectorArchetype.FINANCIAL_STEWARD)
        val ambitious = world(DirectorArchetype.AGGRESSIVE_EXPANSIONIST)
        val cautiousPlan = requireNotNull(
            DirectorManagementProposalGenerator.annualProposal(cautious)
        ).proposedDecisions
        val ambitiousPlan = requireNotNull(
            DirectorManagementProposalGenerator.annualProposal(ambitious)
        ).proposedDecisions

        val cautiousTotal = cautiousPlan.annualSpendingLimits.totalMinorUnits()
        val ambitiousTotal = ambitiousPlan.annualSpendingLimits.totalMinorUnits()

        assertTrue(ambitiousTotal > cautiousTotal)
        assertTrue(cautiousTotal <= cautious.companies.getValue(cautious.playerCompanyId).cash.minorUnits)
        assertTrue(ambitiousTotal <= ambitious.companies.getValue(ambitious.playerCompanyId).cash.minorUnits)
        assertTrue(cautiousPlan.minimumCashReserve.minorUnits > 0L)
        assertEquals(
            cautiousTotal,
            cautiousPlan.annualSpendingLimits.capitalInvestment.minorUnits +
                cautiousPlan.annualSpendingLimits.marketing.minorUnits +
                cautiousPlan.annualSpendingLimits.marketResearch.minorUnits +
                cautiousPlan.annualSpendingLimits.researchAndDevelopment.minorUnits
        )
    }

    @Test
    fun annualFocusRespondsToMarketOpportunityAndDirectorProfile() {
        val state = world(DirectorArchetype.MARKET_ADAPTER)
        val sport = state.market.segments.getValue(MarketSegment.SPORT).copy(
            potentialBuyers = 1_000_000_000L,
            averageBuyerBudget = Money.fromMajorUnits(300_000L, CurrencyCode.USD),
            preferenceIndex = 1.0,
            priceSensitivity = 0.05
        )
        val changedMarket = state.market.copy(
            segments = state.market.segments + (MarketSegment.SPORT to sport)
        )
        val changedState = state.copy(market = changedMarket)

        val proposal = requireNotNull(
            DirectorManagementProposalGenerator.annualProposal(changedState)
        )

        assertEquals(MarketSegment.SPORT, proposal.proposedDecisions.strategicFocus)
    }

    @Test
    fun quarterlyProposalRespectsAnnualBudgetsCashReserveAndProposalReview() {
        val state = world(DirectorArchetype.MARKET_ADAPTER)
        val annual = requireNotNull(
            DirectorManagementProposalGenerator.annualProposal(state)
        ).proposedDecisions
        val proposal = requireNotNull(
            DirectorManagementProposalGenerator.quarterlyProposal(state, annual)
        )
        val orders = proposal.proposedDecisions
        val validation = ManagementPlanValidator.validate(
            state = state,
            period = state.calendar,
            annualPlan = annual,
            quarterOrders = orders,
            yearToDateSpending = ManagementSpending.zero(state.baseCurrency)
        )

        assertEquals(ManagementProposalResponse.PENDING, proposal.response)
        assertNull(proposal.decisionsForExecutionOrNull())
        assertEquals(2027, proposal.targetYear)
        assertEquals(1, proposal.targetQuarter)
        val company = state.companies.getValue(state.playerCompanyId)
        assertEquals(company.productIds, orders.productOrders.keys)
        assertEquals(
            company.productionCapacityUnitsPerQuarter -
                company.productionCapacityUnitsPerQuarter / 4L,
            orders.productOrders.values.sumOf { it.targetProductionUnits }
        )
        orders.productOrders.forEach { (productId, order) ->
            assertEquals(state.products.getValue(productId).listPrice, order.plannedListPrice)
        }
        assertEquals(company.brandIds, orders.marketingBudgetsByBrand.keys)
        assertTrue(validation.isValid)
        assertTrue(validation.issues.none { it.severity == ManagementPlanIssueSeverity.ERROR })
    }

    @Test
    fun quarterlyProposalIsDeterministicAndUsesTheCurrentQuarter() {
        val q1 = world(DirectorArchetype.PRODUCT_VISIONARY)
        val annual = requireNotNull(
            DirectorManagementProposalGenerator.annualProposal(q1)
        ).proposedDecisions
        val q3 = q1.copy(calendar = GameCalendar(2027, 3))

        val first = DirectorManagementProposalGenerator.quarterlyProposal(q3, annual)
        val second = DirectorManagementProposalGenerator.quarterlyProposal(q3, annual)

        assertNotNull(first)
        assertEquals(first, second)
        assertEquals(3, requireNotNull(first).targetQuarter)
    }

    @Test
    fun spentAnnualEnvelopesProduceNoAdditionalQuarterlyBudget() {
        val state = world(DirectorArchetype.BALANCED)
        val annual = requireNotNull(
            DirectorManagementProposalGenerator.annualProposal(state)
        ).proposedDecisions
        val spent = annual.annualSpendingLimits

        val proposal = requireNotNull(
            DirectorManagementProposalGenerator.quarterlyProposal(
                state = state,
                annualPlan = annual,
                yearToDateSpending = spent
            )
        )
        val orders = proposal.proposedDecisions

        assertEquals(MarketResearchLevel.NONE, orders.marketResearchLevel)
        assertTrue(orders.marketingBudgetsByBrand.values.all { it.isZero() })
        val company = state.companies.getValue(state.playerCompanyId)
        assertEquals(company.productIds, orders.productOrders.keys)
        assertEquals(
            company.productionCapacityUnitsPerQuarter -
                company.productionCapacityUnitsPerQuarter / 4L,
            orders.productOrders.values.sumOf { it.targetProductionUnits }
        )
    }

    @Test
    fun generatorRequiresPlanningPhaseAndTheCurrentAnnualPlan() {
        val state = world(DirectorArchetype.BALANCED)
        val annual = requireNotNull(
            DirectorManagementProposalGenerator.annualProposal(state)
        ).proposedDecisions

        assertTrue(runCatching {
            DirectorManagementProposalGenerator.quarterlyProposal(
                state.copy(phase = GamePhase.REPORT),
                annual
            )
        }.isFailure)
        assertTrue(runCatching {
            DirectorManagementProposalGenerator.quarterlyProposal(
                state,
                annual.copy(year = annual.year + 1)
            )
        }.isFailure)
    }

    private fun world(
        archetype: DirectorArchetype,
        year: Int = 2027,
        quarter: Int = 1
    ): GameState {
        val config = NewGameConfig(
            companyName = "Northstar Automotive",
            brandName = "Northstar",
            strategicProfile = StrategicProfile.MASS_MARKET,
            targetSegment = MarketSegment.ECONOMY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = archetype,
            worldSeed = 7401L
        )
        return NewGameFactory().create(config).copy(
            calendar = GameCalendar(year, quarter)
        )
    }

    private fun fallbackAnnualPlan(state: GameState) = AnnualManagementPlan(
        year = state.calendar.year,
        strategicFocus = MarketSegment.ECONOMY,
        marketResearchLevel = MarketResearchLevel.NONE,
        annualSpendingLimits = ManagementSpending.zero(state.baseCurrency),
        minimumCashReserve = Money.zero(state.baseCurrency)
    )

    private fun ManagementSpending.totalMinorUnits(): Long =
        marketing.minorUnits + marketResearch.minorUnits +
            researchAndDevelopment.minorUnits + capitalInvestment.minorUnits
}
