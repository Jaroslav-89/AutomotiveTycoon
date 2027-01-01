package com.jaroapps.automotivetycoon.feature.finance.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.LoanContract
import com.jaroapps.automotivetycoon.core.domain.model.LoanId
import com.jaroapps.automotivetycoon.core.domain.model.LoanOfferGenerator
import com.jaroapps.automotivetycoon.core.domain.model.LoanStatus
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository

class AcceptLoanOfferUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(offerId: String, principal: Money): LoanContract {
        val state = requireNotNull(gameRepository.currentGame.value) { "No active game exists." }
        require(state.phase == GamePhase.PLANNING) { "A loan can only be accepted during planning." }
        val company = requireNotNull(state.companies[state.playerCompanyId]) {
            "Player company does not exist."
        }
        require(company.status == CompanyStatus.ACTIVE) { "Only an active company can borrow." }
        require(principal.currency == state.baseCurrency && principal.minorUnits > 0L) {
            "Loan principal must be positive and use the game currency."
        }
        val minimum = Money.fromMajorUnits(MINIMUM_PRINCIPAL_MAJOR_UNITS, state.baseCurrency)
        require(principal >= minimum) { "The minimum loan amount is $MINIMUM_PRINCIPAL_MAJOR_UNITS." }

        val offer = LoanOfferGenerator.generate(state, company.id).firstOrNull { it.id == offerId }
            ?: error("This loan offer is no longer available. Review the current market offers.")
        require(principal <= offer.maximumAmount) {
            "The requested amount exceeds this bank's current credit limit."
        }

        val sequence = state.loanContracts.size + 1
        val contractId = LoanId(
            "loan-${state.saveId}-${state.calendar.year}-q${state.calendar.quarter}-${offer.bank.name.lowercase()}-$sequence"
        )
        require(contractId !in state.loanContracts) { "A loan with this identifier already exists." }
        val contract = LoanContract(
            id = contractId,
            companyId = company.id,
            bank = offer.bank,
            originalPrincipal = principal,
            outstandingPrincipal = principal,
            annualInterestRateBasisPoints = offer.annualInterestRateBasisPoints,
            termQuarters = offer.termQuarters,
            paymentsMade = 0,
            originatedAt = state.calendar,
            earlyRepaymentFeeBasisPoints = offer.earlyRepaymentFeeBasisPoints
        )
        val updatedCompany = company.copy(
            cash = company.cash + principal,
            debt = company.debt + principal
        )
        val updated = state.copy(
            companies = state.companies + (company.id to updatedCompany),
            loanContracts = state.loanContracts + (contract.id to contract)
        )
        gameRepository.save(updated)
        return contract
    }

    private companion object {
        const val MINIMUM_PRINCIPAL_MAJOR_UNITS = 100_000L
    }
}

class RepayLoanEarlyUseCase(
    private val gameRepository: GameRepository
) {
    suspend operator fun invoke(loanId: LoanId): Money {
        val state = requireNotNull(gameRepository.currentGame.value) { "No active game exists." }
        require(state.phase == GamePhase.PLANNING) { "A loan can only be repaid during planning." }
        val company = requireNotNull(state.companies[state.playerCompanyId]) {
            "Player company does not exist."
        }
        val loan = requireNotNull(state.loanContracts[loanId]) { "Loan contract does not exist." }
        require(loan.companyId == company.id) { "Only the player company's loans can be repaid here." }
        require(loan.status == LoanStatus.ACTIVE) { "This loan has already been paid off." }

        val fee = loan.earlyRepaymentFee()
        val totalCashRequired = loan.outstandingPrincipal + fee
        require(company.cash >= totalCashRequired) {
            "Insufficient cash for early repayment, including the bank fee."
        }
        require(company.debt >= loan.outstandingPrincipal) {
            "The loan balance exceeds the company's recorded debt."
        }

        val updatedCompany = company.copy(
            cash = company.cash - totalCashRequired,
            debt = company.debt - loan.outstandingPrincipal
        )
        val updated = state.copy(
            companies = state.companies + (company.id to updatedCompany),
            loanContracts = state.loanContracts + (loan.id to loan.closeByEarlyRepayment())
        )
        gameRepository.save(updated)
        return fee
    }
}
