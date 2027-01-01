package com.jaroapps.automotivetycoon.feature.finance.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanUseCasesTest {
    @Test
    fun acceptingAnOfferAddsCashDebtAndFixedRateLoanContract() = runBlocking {
        val state = world()
        val repository = InMemoryGameRepository()
        repository.save(state)
        val offer = LoanOfferGenerator.generate(state, state.playerCompanyId).first()
        val amount = Money.fromMajorUnits(1_000_000L, state.baseCurrency)

        val contract = AcceptLoanOfferUseCase(repository).invoke(offer.id, amount)
        val updated = requireNotNull(repository.currentGame.value)
        val company = updated.companies.getValue(state.playerCompanyId)

        assertEquals(amount, contract.outstandingPrincipal)
        assertEquals(amount, company.cash - state.companies.getValue(state.playerCompanyId).cash)
        assertEquals(amount, company.debt)
        assertEquals(offer.annualInterestRateBasisPoints, contract.annualInterestRateBasisPoints)
        assertTrue(GameStateValidator.validate(updated).isEmpty())
    }

    @Test
    fun loanOffersBecomeMoreExpensiveInTroughAndCreditLimitsReflectDebt() {
        val state = world()
        val normal = LoanOfferGenerator.generate(state, state.playerCompanyId)
        val troughState = state.copy(
            market = state.market.copy(
                macroEconomy = state.market.macroEconomy.copy(cyclePhase = EconomicCyclePhase.TROUGH)
            )
        )
        val stressed = LoanOfferGenerator.generate(troughState, troughState.playerCompanyId)

        assertTrue(stressed.first().annualInterestRateBasisPoints > normal.first().annualInterestRateBasisPoints)
        val company = state.companies.getValue(state.playerCompanyId)
        val leveraged = state.copy(
            companies = state.companies + (
                company.id to company.copy(debt = Money.fromMajorUnits(100_000_000L, state.baseCurrency))
            )
        )
        val leveragedOffers = LoanOfferGenerator.generate(leveraged, company.id)
        assertTrue(leveragedOffers.first().maximumAmount < normal.first().maximumAmount)
    }

    @Test
    fun earlyRepaymentClosesLoanAndDeductsPrincipalAndFee() = runBlocking {
        val state = world()
        val repository = InMemoryGameRepository()
        repository.save(state)
        val offer = LoanOfferGenerator.generate(state, state.playerCompanyId).first()
        val principal = Money.fromMajorUnits(2_000_000L, state.baseCurrency)
        val contract = AcceptLoanOfferUseCase(repository).invoke(offer.id, principal)
        val before = requireNotNull(repository.currentGame.value)
        val fee = RepayLoanEarlyUseCase(repository).invoke(contract.id)
        val after = requireNotNull(repository.currentGame.value)
        val companyBefore = before.companies.getValue(state.playerCompanyId)
        val companyAfter = after.companies.getValue(state.playerCompanyId)

        assertEquals(LoanStatus.PAID_OFF, after.loanContracts.getValue(contract.id).status)
        assertEquals(Money.zero(state.baseCurrency), after.loanContracts.getValue(contract.id).outstandingPrincipal)
        assertEquals(companyBefore.cash - principal - fee, companyAfter.cash)
        assertEquals(state.companies.getValue(state.playerCompanyId).debt, companyAfter.debt)
    }

    @Test
    fun earlyRepaymentRejectsWhenCompanyCannotCoverBalanceAndFee() = runBlocking {
        val state = world()
        val repository = InMemoryGameRepository()
        repository.save(state)
        val offer = LoanOfferGenerator.generate(state, state.playerCompanyId).first()
        val principal = Money.fromMajorUnits(2_000_000L, state.baseCurrency)
        val contract = AcceptLoanOfferUseCase(repository).invoke(offer.id, principal)
        val financed = requireNotNull(repository.currentGame.value)
        val company = financed.companies.getValue(state.playerCompanyId)
        repository.save(financed.copy(
            companies = financed.companies + (
                company.id to company.copy(cash = Money.zero(state.baseCurrency))
            )
        ))

        assertTrue(runCatching {
            RepayLoanEarlyUseCase(repository).invoke(contract.id)
        }.isFailure)
        assertEquals(LoanStatus.ACTIVE, repository.currentGame.value!!.loanContracts.getValue(contract.id).status)
    }

    @Test
    fun fixedRateLoanUsesEqualPrincipalPaymentsAndStopsAfterFinalInstallment() {
        val principal = Money.fromMajorUnits(12_000_000L, CurrencyCode.USD)
        val contract = LoanContract(
            id = LoanId("amortization-test"),
            companyId = CompanyId("test-company"),
            bank = LoanBank.CONTINENTAL,
            originalPrincipal = principal,
            outstandingPrincipal = principal,
            annualInterestRateBasisPoints = 800,
            termQuarters = 4,
            paymentsMade = 0,
            originatedAt = GameCalendar(2027, 1),
            earlyRepaymentFeeBasisPoints = 100
        )

        assertEquals(null, contract.paymentDue(GameCalendar(2027, 1)))
        var current = contract
        var principalPaid = Money.zero(CurrencyCode.USD)
        val interests = mutableListOf<Money>()
        repeat(4) { index ->
            val period = GameCalendar(2027 + (index + 1) / 4, (index + 1) % 4 + 1)
            val payment = requireNotNull(current.paymentDue(period))
            principalPaid += payment.principal
            interests += payment.interest
            current = current.recordPayment(period)
        }

        assertEquals(principal, principalPaid)
        assertEquals(LoanStatus.PAID_OFF, current.status)
        assertEquals(Money.zero(CurrencyCode.USD), current.outstandingPrincipal)
        assertEquals(null, current.paymentDue(GameCalendar(2028, 2)))
        assertTrue(interests.first() > interests.last())
    }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Credit Test Motors",
            brandName = "Credit",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_9L
        )
    )
}
