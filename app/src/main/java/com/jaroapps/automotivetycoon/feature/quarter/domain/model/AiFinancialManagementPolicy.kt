package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.LoanContract
import com.jaroapps.automotivetycoon.core.domain.model.LoanId
import com.jaroapps.automotivetycoon.core.domain.model.LoanOfferGenerator
import com.jaroapps.automotivetycoon.core.domain.model.LoanStatus
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor

/**
 * Deterministic AI treasury decisions.
 *
 * Credit is used only when it unlocks an owned line/factory investment whose
 * projected incremental contribution covers debt service and recurring cost.
 * Short manufacturing leases are deliberately not financed with longer bank
 * amortization. When no qualifying investment exists, surplus cash can retire
 * one expensive loan early after protecting operating liquidity.
 */
object AiFinancialManagementPolicy {
    const val MINIMUM_LOAN_MAJOR_UNITS = 100_000L
    const val DEBT_SERVICE_COVERAGE_BASIS_POINTS = 12_500L

    fun plan(state: GameState, companyId: CompanyId): AiFinancialManagementPlan {
        require(state.phase == GamePhase.PLANNING) {
            "AI financial decisions can only be made during planning."
        }
        require(companyId != state.playerCompanyId) {
            "The AI financial policy cannot act for the player company."
        }
        val company = requireNotNull(state.companies[companyId]) {
            "AI company does not exist in this world."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "Only active AI companies can make financial decisions."
        }

        // Available cash is preferred. Credit is never taken just because a bank offers it.
        AiFactoryInvestmentPolicy.investmentDecision(state, companyId)?.let { investment ->
            return AiFinancialManagementPlan(companyId = companyId, investment = investment)
        }

        findDebtFundedInvestment(state, companyId)?.let { (loan, investment) ->
            return AiFinancialManagementPlan(
                companyId = companyId,
                investment = investment,
                newLoan = loan
            )
        }

        return AiFinancialManagementPlan(
            companyId = companyId,
            earlyRepaymentLoan = bestEarlyRepayment(state, companyId)
        )
    }

    private fun findDebtFundedInvestment(
        state: GameState,
        companyId: CompanyId
    ): Pair<LoanContract, AiFactoryInvestmentDecision>? {
        val company = requireNotNull(state.companies[companyId])
        val minimumPrincipal = Money.fromMajorUnits(
            MINIMUM_LOAN_MAJOR_UNITS,
            state.baseCurrency
        ).minorUnits

        val candidates = LoanOfferGenerator.generate(state, companyId).mapNotNull { offer ->
            val maximumPrincipal = offer.maximumAmount.minorUnits
            if (maximumPrincipal < minimumPrincipal) return@mapNotNull null
            val maximumCash = safeAdd(company.cash.minorUnits, maximumPrincipal)
                ?: return@mapNotNull null
            val maximumDecision = AiFactoryInvestmentPolicy.investmentDecision(
                state = state,
                companyId = companyId,
                cashOverride = Money(maximumCash, state.baseCurrency)
            )
            if (!maximumDecision.isOwnedCapacityInvestment()) return@mapNotNull null

            // Find the smallest draw that meets the same investment cash reserve.
            var low = 1L
            var high = maximumPrincipal
            while (low < high) {
                val middle = low + (high - low) / 2L
                val candidateCash = safeAdd(company.cash.minorUnits, middle)
                    ?: return@mapNotNull null
                val decision = AiFactoryInvestmentPolicy.investmentDecision(
                    state = state,
                    companyId = companyId,
                    cashOverride = Money(candidateCash, state.baseCurrency)
                )
                if (decision.isOwnedCapacityInvestment()) high = middle else low = middle + 1L
            }

            val principalMinorUnits = maxOf(low, minimumPrincipal)
            if (principalMinorUnits > maximumPrincipal) return@mapNotNull null
            val fundedCashMinorUnits = safeAdd(company.cash.minorUnits, principalMinorUnits)
                ?: return@mapNotNull null
            val investment = AiFactoryInvestmentPolicy.investmentDecision(
                state = state,
                companyId = companyId,
                cashOverride = Money(fundedCashMinorUnits, state.baseCurrency)
            ) ?: return@mapNotNull null
            if (!investment.isOwnedCapacityInvestment()) return@mapNotNull null

            val loan = LoanContract(
                id = LoanId(
                    "ai-loan-${company.id.value}-${state.calendar.year}-q${state.calendar.quarter}-${offer.bank.name.lowercase()}-${state.loanContracts.size + 1}"
                ),
                companyId = companyId,
                bank = offer.bank,
                originalPrincipal = Money(principalMinorUnits, state.baseCurrency),
                outstandingPrincipal = Money(principalMinorUnits, state.baseCurrency),
                annualInterestRateBasisPoints = offer.annualInterestRateBasisPoints,
                termQuarters = offer.termQuarters,
                paymentsMade = 0,
                originatedAt = state.calendar,
                earlyRepaymentFeeBasisPoints = offer.earlyRepaymentFeeBasisPoints
            )
            val nextPayment = requireNotNull(loan.paymentDue(state.calendar.nextQuarter()))
            val profile = investment.financingProfile()
            val projectedContribution =
                AiCompetitorManagementPolicy.projectedContributionForAdditionalCapacity(
                    state = state,
                    companyId = companyId,
                    additionalCapacityUnits = profile.capacityUnits,
                    unitCostMultiplierBasisPoints = profile.unitCostMultiplierBasisPoints
                )
            val requiredContribution = (nextPayment.total + profile.quarterlyFixedCost)
                .scaleByBasisPoints(DEBT_SERVICE_COVERAGE_BASIS_POINTS)
            if (projectedContribution < requiredContribution) return@mapNotNull null

            val cashAfterInvestment = Money(fundedCashMinorUnits, state.baseCurrency) -
                investment.upfrontSpend
            val bridgeReserve = nextPayment.total * profile.constructionBridgeQuarters.toLong()
            if (cashAfterInvestment < bridgeReserve) return@mapNotNull null

            val estimatedInterest = estimateTotalInterest(loan, state)
            FinancingCandidate(
                loan = loan,
                investment = investment,
                costRatio = estimatedInterest.minorUnits.toDouble() /
                    principalMinorUnits.toDouble()
            )
        }.sortedWith(
            compareBy<FinancingCandidate> { it.costRatio }
                .thenBy { it.loan.bank.name }
                .thenBy { it.loan.originalPrincipal.minorUnits }
        )

        val best = candidates.firstOrNull() ?: return null
        return best.loan to best.investment
    }

    private fun bestEarlyRepayment(state: GameState, companyId: CompanyId): LoanContract? {
        val company = requireNotNull(state.companies[companyId])
        val capacity = state.productionCapacityFor(companyId, state.calendar)
        val protectedCash = AiFactoryInvestmentPolicy.requiredCashReserve(
            cash = company.cash,
            currentProductionFixedCosts = capacity.fixedOperatingCosts,
            currency = state.baseCurrency
        )
        val activeLoans = state.loanContracts.values
            .filter { it.companyId == companyId && it.status == LoanStatus.ACTIVE }
            .sortedBy { it.id.value }

        return activeLoans.mapNotNull { loan ->
            val otherPaymentsDue = activeLoans
                .filter { it.id != loan.id }
                .mapNotNull { it.paymentDue(state.calendar) }
                .fold(Money.zero(state.baseCurrency)) { total, payment -> total + payment.total }
            val fee = loan.earlyRepaymentFee()
            val payoff = loan.outstandingPrincipal + fee
            if (company.cash < payoff + protectedCash + otherPaymentsDue) return@mapNotNull null

            val interestSaved = estimateTotalInterest(loan, state)
            if (interestSaved <= fee) return@mapNotNull null
            loan to (interestSaved - fee)
        }.sortedWith(
            compareByDescending<Pair<LoanContract, Money>> { it.second.minorUnits }
                .thenByDescending { it.first.annualInterestRateBasisPoints }
                .thenBy { it.first.id.value }
        ).firstOrNull()?.first
    }

    private fun estimateTotalInterest(loan: LoanContract, state: GameState): Money {
        var current = loan
        var period = state.calendar
        var total = Money.zero(state.baseCurrency)
        var remainingSteps = loan.termQuarters + 2
        while (current.status == LoanStatus.ACTIVE && remainingSteps > 0) {
            val payment = current.paymentDue(period)
            if (payment != null) {
                total += payment.interest
                current = current.recordPayment(period)
            }
            period = period.nextQuarter()
            remainingSteps--
        }
        return total
    }

    private fun AiFactoryInvestmentDecision?.isOwnedCapacityInvestment(): Boolean =
        this is AiFactoryInvestmentDecision.ExpandLine ||
            this is AiFactoryInvestmentDecision.BuildFactory

    private fun AiFactoryInvestmentDecision.financingProfile(): FinancingProfile = when (this) {
        is AiFactoryInvestmentDecision.ExpandLine -> FinancingProfile(
            capacityUnits = line.capacityUnitsPerQuarter,
            unitCostMultiplierBasisPoints = line.unitCostMultiplierBasisPoints,
            quarterlyFixedCost = line.fixedOperatingCostPerQuarter,
            constructionBridgeQuarters = 0
        )
        is AiFactoryInvestmentDecision.BuildFactory -> FinancingProfile(
            capacityUnits = line.capacityUnitsPerQuarter,
            unitCostMultiplierBasisPoints = line.unitCostMultiplierBasisPoints,
            quarterlyFixedCost = line.fixedOperatingCostPerQuarter,
            constructionBridgeQuarters = 1
        )
        is AiFactoryInvestmentDecision.SignContract ->
            error("AI loans cannot finance short-term manufacturing contracts.")
    }

    private fun safeAdd(left: Long, right: Long): Long? =
        try {
            Math.addExact(left, right)
        } catch (_: ArithmeticException) {
            null
        }

    private data class FinancingProfile(
        val capacityUnits: Long,
        val unitCostMultiplierBasisPoints: Long,
        val quarterlyFixedCost: Money,
        val constructionBridgeQuarters: Int
    )

    private data class FinancingCandidate(
        val loan: LoanContract,
        val investment: AiFactoryInvestmentDecision,
        val costRatio: Double
    )
}

data class AiFinancialManagementPlan(
    val companyId: CompanyId,
    val investment: AiFactoryInvestmentDecision? = null,
    val newLoan: LoanContract? = null,
    val earlyRepaymentLoan: LoanContract? = null
) {
    init {
        require(newLoan == null || earlyRepaymentLoan == null) {
            "AI cannot originate and repay debt in the same quarter."
        }
        require(investment == null || earlyRepaymentLoan == null) {
            "AI cannot invest and repay debt in the same quarter."
        }
        require(newLoan == null || investment is AiFactoryInvestmentDecision.ExpandLine ||
            investment is AiFactoryInvestmentDecision.BuildFactory
        ) {
            "AI borrowing must finance owned production capacity."
        }
        require(newLoan == null || newLoan.companyId == companyId)
        require(earlyRepaymentLoan == null || earlyRepaymentLoan.companyId == companyId)
    }
}
