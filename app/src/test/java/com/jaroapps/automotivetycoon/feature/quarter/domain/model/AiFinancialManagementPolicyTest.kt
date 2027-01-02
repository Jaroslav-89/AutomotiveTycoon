package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFinancialManagementPolicyTest {

    @Test
    fun borrowsMinimumAmountForProductiveLineWhenCashCannotFundIt() {
        val state = investmentWorld(cashMajorUnits = 25_000_000L, capacityGap = 1_000L)
        val competitor = massMarketCompany(state)

        val first = AiFinancialManagementPolicy.plan(state, competitor.id)
        val second = AiFinancialManagementPolicy.plan(state, competitor.id)

        assertEquals(first, second)
        assertTrue(first.investment is AiFactoryInvestmentDecision.ExpandLine)
        assertTrue(first.newLoan != null)
        assertNull(first.earlyRepaymentLoan)
        val loan = requireNotNull(first.newLoan)
        assertEquals(competitor.id, loan.companyId)
        assertTrue(loan.originalPrincipal >= Money.fromMajorUnits(
            AiFinancialManagementPolicy.MINIMUM_LOAN_MAJOR_UNITS,
            state.baseCurrency
        ))
        assertTrue(loan.originalPrincipal < LoanOfferGenerator.generate(state, competitor.id)
            .first { it.bank == loan.bank }.maximumAmount)
        assertEquals(state.calendar, loan.originatedAt)
        assertEquals(0, loan.paymentsMade)
        assertNull(loan.paymentDue(state.calendar))
        assertTrue(requireNotNull(loan.paymentDue(state.calendar.nextQuarter())).total > Money.zero(state.baseCurrency))
    }

    @Test
    fun neverBorrowsToFinanceShortTermContractManufacturing() {
        val state = investmentWorld(cashMajorUnits = 25_000_000L, capacityGap = 2_000L)
        val competitor = massMarketCompany(state)

        val plan = AiFinancialManagementPolicy.plan(state, competitor.id)

        assertNull(plan.newLoan)
        assertTrue(plan.investment !is AiFactoryInvestmentDecision.SignContract)
    }

    @Test
    fun rejectsDebtFundedExpansionWhenIncrementalProductionHasNoContribution() {
        val state = investmentWorld(
            cashMajorUnits = 25_000_000L,
            capacityGap = 1_000L,
            unitCostBasisPoints = 15_000L
        )
        val competitor = massMarketCompany(state)

        val plan = AiFinancialManagementPolicy.plan(state, competitor.id)

        assertNull(plan.newLoan)
        assertNull(plan.investment)
    }

    @Test
    fun earlyRepaysLoanWithGreatestNetInterestSavingWhenCashReserveIsProtected() {
        val state = debtWorld(cashMajorUnits = 150_000_000L)
        val competitor = massMarketCompany(state)

        val plan = AiFinancialManagementPolicy.plan(state, competitor.id)

        assertNull(plan.newLoan)
        assertNull(plan.investment)
        assertEquals("ai-high-rate-loan", plan.earlyRepaymentLoan?.id?.value)
    }

    @Test
    fun doesNotEarlyRepayWhenPayoffWouldConsumeProtectedOperatingCash() {
        val state = debtWorld(cashMajorUnits = 35_000_000L)
        val competitor = massMarketCompany(state)

        val plan = AiFinancialManagementPolicy.plan(state, competitor.id)

        assertNull(plan.newLoan)
        assertNull(plan.earlyRepaymentLoan)
    }

    @Test
    fun rejectsPlayerAndNonPlanningFinancialDecisions() {
        val state = world()
        val competitor = massMarketCompany(state)

        assertTrue(runCatching {
            AiFinancialManagementPolicy.plan(state, state.playerCompanyId)
        }.isFailure)
        assertTrue(runCatching {
            AiFinancialManagementPolicy.plan(state.copy(phase = GamePhase.REPORT), competitor.id)
        }.isFailure)
    }

    private fun investmentWorld(
        cashMajorUnits: Long,
        capacityGap: Long,
        unitCostBasisPoints: Long = 5_000L
    ): GameState {
        val original = world()
        val competitor = massMarketCompany(original)
        val product = original.products.getValue(competitor.productIds.single())
        val adjustedProduct = product.copy(
            unitProductionCost = product.listPrice.scaleByBasisPoints(unitCostBasisPoints)
        )
        val adjustedCompany = competitor.copy(
            cash = Money.fromMajorUnits(cashMajorUnits, original.baseCurrency)
        )
        val market = original.market.copy(
            segments = MarketSegment.entries.associateWith { segment ->
                original.market.segments.getValue(segment).copy(
                    potentialBuyers = if (segment == MarketSegment.ECONOMY) 60_000L else 0L
                )
            }
        )
        var candidate = original.copy(
            companies = original.companies + (competitor.id to adjustedCompany),
            products = original.products + (product.id to adjustedProduct),
            market = market
        )
        val facility = candidate.factoryFacilities.values.single { it.companyId == competitor.id }
        val line = candidate.productionLines.values.single { it.facilityId == facility.id }
        var lineCapacity = line.capacityUnitsPerQuarter
        repeat(8) {
            candidate = candidate.copy(
                productionLines = candidate.productionLines + (
                    line.id to line.copy(capacityUnitsPerQuarter = lineCapacity)
                )
            )
            val projectedNeed = AiCompetitorManagementPolicy.projectedProductionNeed(candidate, competitor.id)
            require(projectedNeed > capacityGap) {
                "Test market must create enough demand for the requested capacity gap."
            }
            val revisedCapacity = projectedNeed - capacityGap
            if (revisedCapacity == lineCapacity) return candidate
            lineCapacity = revisedCapacity
        }
        candidate = candidate.copy(
            productionLines = candidate.productionLines + (
                line.id to line.copy(capacityUnitsPerQuarter = lineCapacity)
            )
        )
        return candidate
    }

    private fun debtWorld(cashMajorUnits: Long): GameState {
        val original = world()
        val competitor = massMarketCompany(original)
        val product = original.products.getValue(competitor.productIds.single())
        val highRate = LoanContract(
            id = LoanId("ai-high-rate-loan"),
            companyId = competitor.id,
            bank = LoanBank.MOBILITY_GROWTH,
            originalPrincipal = Money.fromMajorUnits(5_000_000L, original.baseCurrency),
            outstandingPrincipal = Money.fromMajorUnits(5_000_000L, original.baseCurrency),
            annualInterestRateBasisPoints = 3_000,
            termQuarters = 8,
            paymentsMade = 0,
            originatedAt = GameCalendar(original.calendar.year - 1, 4),
            earlyRepaymentFeeBasisPoints = 0
        )
        val lowRate = LoanContract(
            id = LoanId("ai-low-rate-loan"),
            companyId = competitor.id,
            bank = LoanBank.CONTINENTAL,
            originalPrincipal = Money.fromMajorUnits(5_000_000L, original.baseCurrency),
            outstandingPrincipal = Money.fromMajorUnits(5_000_000L, original.baseCurrency),
            annualInterestRateBasisPoints = 400,
            termQuarters = 8,
            paymentsMade = 0,
            originatedAt = GameCalendar(original.calendar.year - 1, 4),
            earlyRepaymentFeeBasisPoints = 0
        )
        val adjustedCompany = competitor.copy(
            cash = Money.fromMajorUnits(cashMajorUnits, original.baseCurrency),
            debt = highRate.outstandingPrincipal + lowRate.outstandingPrincipal
        )
        val noDemand = original.market.copy(
            segments = MarketSegment.entries.associateWith { segment ->
                original.market.segments.getValue(segment).copy(potentialBuyers = 0L)
            }
        )
        return original.copy(
            companies = original.companies + (competitor.id to adjustedCompany),
            products = original.products + (product.id to product.copy(inventoryUnits = 1_000_000L)),
            market = noDemand,
            loanContracts = mapOf(highRate.id to highRate, lowRate.id to lowRate)
        )
    }

    private fun massMarketCompany(state: GameState) =
        state.companies.values.single {
            it.id != state.playerCompanyId && it.strategicProfile == StrategicProfile.MASS_MARKET
        }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "AI Finance Test Player",
            brandName = "Finance Test",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_12L
        )
    )
}
