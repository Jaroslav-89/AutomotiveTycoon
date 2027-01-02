package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.market.domain.model.MarketAnalyticsFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFinancialManagementResolutionTest {

    @Test
    fun AIOriginationFundsAnOwnedLineWithoutSameQuarterDebtService() {
        val state = investmentWorld()
        val competitor = massMarketCompany(state)
        val openingCapacity = state.productionCapacityFor(competitor.id).totalCapacityUnits

        val resolution = QuarterResolutionEngine.resolve(state, playerPlan(state))
        val report = resolution.report.competitors.single { it.companyId == competitor.id }
        val loan = resolution.nextState.loanContracts.values.single { it.companyId == competitor.id }

        assertTrue(report.loanProceeds > Money.zero(state.baseCurrency))
        assertEquals(Money.zero(state.baseCurrency), report.loanPrincipalRepaid)
        assertEquals(Money.zero(state.baseCurrency), report.interestExpense)
        assertEquals(
            Money.fromMajorUnits(12_000_000L, state.baseCurrency),
            report.capitalInvestmentSpend
        )
        assertTrue(report.productionCapacityUnits > openingCapacity)
        assertEquals(report.openingCash + report.netCashFlow, report.closingCash)
        assertEquals(LoanStatus.ACTIVE, loan.status)
        assertEquals(0, loan.paymentsMade)
        assertEquals(state.calendar, loan.originatedAt)
        assertEquals(report.loanProceeds, loan.originalPrincipal)
        assertEquals(competitor.debt + report.loanProceeds, report.closingDebt)

        val analytics = MarketAnalyticsFactory.create(
            state = resolution.nextState,
            reportHistory = listOf(resolution.report)
        )
        val insight = analytics.companies.single { it.companyId == competitor.id }
        assertEquals(report.loanProceeds, insight.loanProceeds)
        assertEquals(report.loanPrincipalRepaid, insight.loanPrincipalRepaid)
        assertEquals(report.interestExpense, insight.loanInterestExpense)
        assertEquals(resolution.nextState.companies.getValue(competitor.id).debt, insight.debtOutstanding)
        assertEquals(1, insight.activeLoans)
        assertTrue(insight.creditScore in 300..850)
        assertTrue(insight.creditRating.isNotBlank())
    }

    @Test
    fun AIEarlyRepaymentClosesSelectedLoanAndAvoidsItsScheduledInstallment() {
        val state = debtWorld()
        val competitor = massMarketCompany(state)
        val highRate = state.loanContracts.getValue(LoanId("ai-high-rate-loan"))
        val otherLoan = state.loanContracts.getValue(LoanId("ai-low-rate-loan"))
        val otherPayment = requireNotNull(otherLoan.paymentDue(state.calendar))

        val resolution = QuarterResolutionEngine.resolve(state, playerPlan(state))
        val report = resolution.report.competitors.single { it.companyId == competitor.id }
        val highRateAfter = resolution.nextState.loanContracts.getValue(highRate.id)
        val otherLoanAfter = resolution.nextState.loanContracts.getValue(otherLoan.id)

        assertEquals(
            highRate.outstandingPrincipal + otherPayment.principal,
            report.loanPrincipalRepaid
        )
        assertEquals(
            highRate.earlyRepaymentFee() + otherPayment.interest,
            report.interestExpense
        )
        assertEquals(
            competitor.debt - report.loanPrincipalRepaid,
            report.closingDebt
        )
        assertEquals(LoanStatus.PAID_OFF, highRateAfter.status)
        assertEquals(Money.zero(state.baseCurrency), highRateAfter.outstandingPrincipal)
        assertEquals(1, otherLoanAfter.paymentsMade)
        assertEquals(report.openingCash + report.netCashFlow, report.closingCash)
    }

    private fun investmentWorld(): GameState {
        val original = world()
        val competitor = massMarketCompany(original)
        val product = original.products.getValue(competitor.productIds.single())
        val adjustedProduct = product.copy(
            unitProductionCost = product.listPrice.scaleByBasisPoints(5_000L)
        )
        val adjustedCompany = competitor.copy(
            cash = Money.fromMajorUnits(25_000_000L, original.baseCurrency)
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
            val required = AiCompetitorManagementPolicy.projectedProductionNeed(candidate, competitor.id)
            require(required > 1_000L)
            val revisedCapacity = required - 1_000L
            if (revisedCapacity == lineCapacity) return candidate
            lineCapacity = revisedCapacity
        }
        return candidate.copy(
            productionLines = candidate.productionLines + (
                line.id to line.copy(capacityUnitsPerQuarter = lineCapacity)
            )
        )
    }

    private fun debtWorld(): GameState {
        val original = world()
        val competitor = massMarketCompany(original)
        val product = original.products.getValue(competitor.productIds.single())
        val highRate = loan(
            id = "ai-high-rate-loan",
            companyId = competitor.id,
            principalMajorUnits = 5_000_000L,
            annualRateBasisPoints = 3_000,
            termQuarters = 8,
            earlyFeeBasisPoints = 100,
            currency = original.baseCurrency
        )
        val lowRate = loan(
            id = "ai-low-rate-loan",
            companyId = competitor.id,
            principalMajorUnits = 5_000_000L,
            annualRateBasisPoints = 400,
            termQuarters = 8,
            earlyFeeBasisPoints = 0,
            currency = original.baseCurrency
        )
        val adjustedCompany = competitor.copy(
            cash = Money.fromMajorUnits(150_000_000L, original.baseCurrency),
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

    private fun loan(
        id: String,
        companyId: CompanyId,
        principalMajorUnits: Long,
        annualRateBasisPoints: Int,
        termQuarters: Int,
        earlyFeeBasisPoints: Int,
        currency: CurrencyCode
    ) = LoanContract(
        id = LoanId(id),
        companyId = companyId,
        bank = LoanBank.MOBILITY_GROWTH,
        originalPrincipal = Money.fromMajorUnits(principalMajorUnits, currency),
        outstandingPrincipal = Money.fromMajorUnits(principalMajorUnits, currency),
        annualInterestRateBasisPoints = annualRateBasisPoints,
        termQuarters = termQuarters,
        paymentsMade = 0,
        originatedAt = GameCalendar(2026, 4),
        earlyRepaymentFeeBasisPoints = earlyFeeBasisPoints
    )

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
            companyName = "AI Finance Resolution Player",
            brandName = "Finance Resolution",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_13L
        )
    )
}
