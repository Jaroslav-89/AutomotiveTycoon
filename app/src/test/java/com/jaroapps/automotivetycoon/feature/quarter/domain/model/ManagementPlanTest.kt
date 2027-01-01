package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManagementPlanTest {

    @Test
    fun acceptsQuarterOrdersWithinAnnualBudgetsIncludingYearToDateSpend() {
        val state = managementState()
        val annual = annualPlan()
        val quarterly = quarterOrders(marketingMajor = 1_000_000L, research = MarketResearchLevel.BASIC)
        val spent = ManagementSpending(
            marketing = Money.fromMajorUnits(500_000L, CurrencyCode.USD),
            marketResearch = Money.fromMajorUnits(250_000L, CurrencyCode.USD),
            researchAndDevelopment = Money.zero(CurrencyCode.USD),
            capitalInvestment = Money.zero(CurrencyCode.USD)
        )

        val result = ManagementPlanValidator.validate(state, state.calendar, annual, quarterly, spent)

        assertTrue(result.errors.toString(), result.isValid)
    }

    @Test
    fun rejectsAnnualBudgetExceededAfterQuarterlyMarketingAndResearchCosts() {
        val state = managementState()
        val annual = annualPlan(marketingLimit = 1_000_000L, researchLimit = 500_000L)
        val quarterly = quarterOrders(marketingMajor = 750_000L, research = MarketResearchLevel.BASIC)
        val spent = ManagementSpending(
            marketing = Money.fromMajorUnits(500_000L, CurrencyCode.USD),
            marketResearch = Money.fromMajorUnits(250_000L, CurrencyCode.USD),
            researchAndDevelopment = Money.zero(CurrencyCode.USD),
            capitalInvestment = Money.zero(CurrencyCode.USD)
        )

        val result = ManagementPlanValidator.validate(state, state.calendar, annual, quarterly, spent)

        assertTrue(result.errors.any { it.code == ManagementPlanIssueCode.ANNUAL_BUDGET_EXCEEDED })
    }

    @Test
    fun rejectsQuarterlyPlanWhenDiscretionarySpendExceedsCurrentCash() {
        val state = managementState(cashMajor = 100L)
        val annual = annualPlan(marketingLimit = 5_000_000L, researchLimit = 5_000_000L)
        val quarterly = quarterOrders(marketingMajor = 200L, research = MarketResearchLevel.BASIC)

        val result = ManagementPlanValidator.validate(
            state, state.calendar, annual, quarterly, ManagementSpending.zero(CurrencyCode.USD)
        )

        assertTrue(result.errors.any { it.code == ManagementPlanIssueCode.INSUFFICIENT_CASH })
    }

    @Test
    fun minimumCashReserveShortfallIsAWarningNotAnError() {
        val state = managementState(cashMajor = 2_000_000L)
        val annual = annualPlan(minimumReserveMajor = 1_500_000L)
        val quarterly = quarterOrders(marketingMajor = 1_000_000L, research = MarketResearchLevel.BASIC)

        val result = ManagementPlanValidator.validate(
            state, state.calendar, annual, quarterly, ManagementSpending.zero(CurrencyCode.USD)
        )

        assertTrue(result.isValid)
        assertTrue(result.warnings.any { it.code == ManagementPlanIssueCode.MINIMUM_CASH_RESERVE_AT_RISK })
    }

    @Test
    fun rejectsPlanForAnotherYearAndWrongCurrency() {
        val state = managementState()
        val wrongYear = annualPlan().copy(year = 2028)
        val euroBudget = ManagementSpending(
            marketing = Money.fromMajorUnits(5_000_000L, CurrencyCode.EUR),
            marketResearch = Money.fromMajorUnits(5_000_000L, CurrencyCode.EUR),
            researchAndDevelopment = Money.zero(CurrencyCode.EUR),
            capitalInvestment = Money.zero(CurrencyCode.EUR)
        )
        val wrongCurrency = annualPlan().copy(
            annualSpendingLimits = euroBudget,
            minimumCashReserve = Money.fromMajorUnits(100L, CurrencyCode.EUR)
        )

        val yearResult = ManagementPlanValidator.validate(
            state, state.calendar, wrongYear, quarterOrders(), ManagementSpending.zero(CurrencyCode.USD)
        )
        val currencyResult = ManagementPlanValidator.validate(
            state, state.calendar, wrongCurrency, quarterOrders(), ManagementSpending.zero(CurrencyCode.USD)
        )

        assertTrue(yearResult.errors.any { it.code == ManagementPlanIssueCode.PERIOD_MISMATCH })
        assertTrue(currencyResult.errors.any { it.code == ManagementPlanIssueCode.CURRENCY_MISMATCH })
    }

    @Test
    fun manualDirectorAndAiApprovalsUseSameExecutableOrders() {
        val state = managementState()
        val annual = annualPlan()
        val quarter = quarterOrders(marketingMajor = 100_000L, research = MarketResearchLevel.NONE)
        val approvals = listOf(
            ManagementPlanApproval.manual(),
            ManagementPlanApproval.aiPolicy(),
            ManagementPlanApproval(
                annualSource = ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL,
                quarterlySource = ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL,
                annualProposalId = ManagementProposalId("annual-2027"),
                quarterlyProposalId = ManagementProposalId("quarter-2027-q1")
            )
        )
        val prepared = approvals.map { approval ->
            ManagementPlanExecutor.prepareExecution(
                state,
                ApprovedManagementPlan(state.calendar, annual, quarter, approval),
                ManagementSpending.zero(CurrencyCode.USD)
            )
        }

        assertTrue(prepared.all { it.isExecutable })
        assertEquals(1, prepared.map { it.orders?.quarterOrders }.distinct().size)
        assertEquals(1, prepared.map { it.orders?.plannedSpending }.distinct().size)
        assertEquals(ManagementPlanSource.PLAYER_MANUAL, prepared[0].orders?.approval?.annualSource)
        assertEquals(ManagementPlanSource.AI_POLICY, prepared[1].orders?.approval?.annualSource)
    }

    @Test
    fun pendingOrDeclinedDirectorProposalsCannotBecomeApprovedPlans() {
        val annualProposal = ManagementProposal(
            id = ManagementProposalId("annual-2027"),
            directorId = DirectorId("director"),
            period = ManagementProposalPeriod.ANNUAL,
            targetYear = 2027,
            proposedDecisions = annualPlan()
        )
        val quarterProposal = ManagementProposal(
            id = ManagementProposalId("quarter-2027-q1"),
            directorId = DirectorId("director"),
            period = ManagementProposalPeriod.QUARTERLY,
            targetYear = 2027,
            targetQuarter = 1,
            proposedDecisions = quarterOrders()
        )

        val pending = runCatching {
            ManagementPlanApprovalFactory.fromReviewedProposals(
                GameCalendar(2027, 1),
                annualProposal,
                quarterProposal,
                annualPlan(),
                quarterOrders()
            )
        }
        val declined = runCatching {
            ManagementPlanApprovalFactory.fromReviewedProposals(
                GameCalendar(2027, 1),
                annualProposal.acceptUnchanged(),
                quarterProposal.decline(),
                annualPlan(),
                quarterOrders()
            )
        }

        assertTrue(pending.isFailure)
        assertTrue(declined.isFailure)
    }

    @Test
    fun acceptedAndEditedDirectorProposalsPreserveAuditMetadata() {
        val annual = annualPlan()
        val quarter = quarterOrders()
        val annualProposal = ManagementProposal(
            id = ManagementProposalId("annual-2027"),
            directorId = DirectorId("director"),
            period = ManagementProposalPeriod.ANNUAL,
            targetYear = 2027,
            proposedDecisions = annual
        ).acceptUnchanged()
        val quarterlyProposal = ManagementProposal(
            id = ManagementProposalId("quarter-2027-q1"),
            directorId = DirectorId("director"),
            period = ManagementProposalPeriod.QUARTERLY,
            targetYear = 2027,
            targetQuarter = 1,
            proposedDecisions = quarter
        ).edit(quarter.copy(marketResearchLevel = MarketResearchLevel.BASIC))

        val reviewedQuarter = quarter.copy(marketResearchLevel = MarketResearchLevel.BASIC)
        val approved = ManagementPlanApprovalFactory.fromReviewedProposals(
            GameCalendar(2027, 1),
            annualProposal,
            quarterlyProposal,
            annual,
            reviewedQuarter
        )

        assertEquals(ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL, approved.approval.annualSource)
        assertEquals(ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL, approved.approval.quarterlySource)
        assertEquals(ManagementProposalId("annual-2027"), approved.approval.annualProposalId)
        assertEquals(ManagementProposalId("quarter-2027-q1"), approved.approval.quarterlyProposalId)
        assertTrue(approved.approval.quarterlyModifiedFromProposal)
    }

    @Test
    fun executorRejectsAnApprovedPlanForAnotherQuarter() {
        val state = managementState()
        val approved = ApprovedManagementPlan(
            period = state.calendar.nextQuarter(),
            annualPlan = annualPlan(),
            quarterOrders = quarterOrders(),
            approval = ManagementPlanApproval.manual()
        )

        val result = ManagementPlanExecutor.prepareExecution(state, approved)

        assertTrue(result.validation.errors.any { it.code == ManagementPlanIssueCode.PERIOD_MISMATCH })
        assertTrue(result.orders == null)
    }

    private fun managementState(cashMajor: Long = 250_000_000L): GameState {
        val companyId = CompanyId("player")
        val brandId = BrandId("brand")
        val productId = ProductId("product")
        val directorId = DirectorId("director")
        val company = Company(
            id = companyId,
            name = "Northstar Automotive",
            foundingYear = 2027,
            strategicProfile = StrategicProfile.FAMILY,
            cash = Money.fromMajorUnits(cashMajor, CurrencyCode.USD),
            debt = Money.zero(CurrencyCode.USD),
            brandIds = setOf(brandId),
            productIds = setOf(productId),
            directorId = directorId
        )
        val brand = Brand(
            id = brandId,
            companyId = companyId,
            name = "Northstar",
            awareness = 0.3,
            reputation = 0.5,
            satisfaction = 0.5,
            loyaltyBySegment = MarketSegment.entries.associateWith { 0.1 }
        )
        val product = VehicleModel(
            id = productId,
            brandId = brandId,
            name = "Northstar One",
            targetSegment = MarketSegment.FAMILY,
            listPrice = Money.fromMajorUnits(32_000L, CurrencyCode.USD),
            unitProductionCost = Money.fromMajorUnits(24_000L, CurrencyCode.USD),
            qualityIndex = 0.72
        )
        val director = Director(directorId, "Director", DirectorArchetype.BALANCED)
        val market = MarketState(
            macroEconomy = MacroEconomicState(
                EconomicCyclePhase.EXPANSION, 1.0, 1.0, 500, 0.25
            ),
            segments = MarketSegment.entries.associateWith {
                MarketSegmentState(
                    potentialBuyers = 100_000L,
                    averageBuyerBudget = Money.fromMajorUnits(30_000L, CurrencyCode.USD),
                    preferenceIndex = 0.5,
                    priceSensitivity = 0.5
                )
            }
        )
        return GameState(
            schemaVersion = 1,
            saveId = "management-plan-test",
            worldSeed = 7L,
            randomState = 7L,
            calendar = GameCalendar(2027, 1),
            phase = GamePhase.PLANNING,
            baseCurrency = CurrencyCode.USD,
            playerCompanyId = companyId,
            companies = mapOf(companyId to company),
            brands = mapOf(brandId to brand),
            market = market,
            products = mapOf(productId to product),
            directors = mapOf(directorId to director)
        )
    }

    private fun annualPlan(
        marketingLimit: Long = 5_000_000L,
        researchLimit: Long = 5_000_000L,
        minimumReserveMajor: Long = 0L
    ) = AnnualManagementPlan(
        year = 2027,
        strategicFocus = MarketSegment.FAMILY,
        marketResearchLevel = MarketResearchLevel.ADVANCED,
        annualSpendingLimits = ManagementSpending(
            marketing = Money.fromMajorUnits(marketingLimit, CurrencyCode.USD),
            marketResearch = Money.fromMajorUnits(researchLimit, CurrencyCode.USD),
            researchAndDevelopment = Money.zero(CurrencyCode.USD),
            capitalInvestment = Money.zero(CurrencyCode.USD)
        ),
        minimumCashReserve = Money.fromMajorUnits(minimumReserveMajor, CurrencyCode.USD)
    )

    private fun quarterOrders(
        marketingMajor: Long = 0L,
        research: MarketResearchLevel = MarketResearchLevel.NONE
    ) = QuarterOrders(
        marketingBudgetsByBrand = if (marketingMajor == 0L) emptyMap() else mapOf(
            BrandId("brand") to Money.fromMajorUnits(marketingMajor, CurrencyCode.USD)
        ),
        marketResearchLevel = research
    )
}
