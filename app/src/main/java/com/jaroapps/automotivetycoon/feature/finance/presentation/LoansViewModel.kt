package com.jaroapps.automotivetycoon.feature.finance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.LoanId
import com.jaroapps.automotivetycoon.core.domain.model.LoanOffer
import com.jaroapps.automotivetycoon.core.domain.model.LoanOfferGenerator
import com.jaroapps.automotivetycoon.core.domain.model.LoanStatus
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.feature.finance.domain.usecase.AcceptLoanOfferUseCase
import com.jaroapps.automotivetycoon.feature.finance.domain.usecase.RepayLoanEarlyUseCase
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import java.math.BigInteger
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoanOfferUiItem(
    val offer: LoanOffer,
    val maximumAmountText: String,
    val interestRateText: String,
    val earlyRepaymentFeeText: String,
    val termLabel: String
)

data class ActiveLoanUiItem(
    val id: LoanId,
    val bankName: String,
    val outstandingPrincipalText: String,
    val originalPrincipalText: String,
    val rateText: String,
    val remainingPaymentsLabel: String,
    val nextPaymentText: String,
    val earlyRepaymentTotalText: String
)

data class LoansUiState(
    val hasActiveGame: Boolean = false,
    val isPlanningPhase: Boolean = false,
    val isCompanyActive: Boolean = false,
    val isBusy: Boolean = false,
    val companyName: String? = null,
    val periodLabel: String? = null,
    val cashText: String = "—",
    val debtText: String = "—",
    val creditScore: Int? = null,
    val creditRating: String? = null,
    val debtRatioText: String? = null,
    val offers: List<LoanOfferUiItem> = emptyList(),
    val activeLoans: List<ActiveLoanUiItem> = emptyList(),
    val errorMessage: String? = null
) {
    val canBorrow: Boolean
        get() = hasActiveGame && isPlanningPhase && isCompanyActive && !isBusy

    val canRepay: Boolean
        get() = hasActiveGame && isPlanningPhase && isCompanyActive && !isBusy
}

class LoansViewModel(
    private val gameRepository: GameRepository,
    private val acceptLoanOffer: AcceptLoanOfferUseCase,
    private val repayLoanEarly: RepayLoanEarlyUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoansUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            gameRepository.currentGame.collect { game ->
                val busy = _uiState.value.isBusy
                _uiState.value = (game?.toLoansUiState() ?: LoansUiState()).copy(
                    isBusy = busy,
                    errorMessage = _uiState.value.errorMessage
                )
            }
        }
        viewModelScope.launch {
            gameRepository.persistenceError.collect { error ->
                if (error != null) _uiState.update { it.copy(errorMessage = error) }
            }
        }
    }

    fun borrow(offerId: String, percentage: Int) = performAction {
        require(percentage in listOf(25, 50, 75, 100)) { "Choose a valid loan amount." }
        val offer = _uiState.value.offers.firstOrNull { it.offer.id == offerId }?.offer
            ?: error("This loan offer is no longer available.")
        val amount = Money(
            BigInteger.valueOf(offer.maximumAmount.minorUnits)
                .multiply(BigInteger.valueOf(percentage.toLong()))
                .divide(BigInteger.valueOf(100L))
                .longValueExact(),
            offer.maximumAmount.currency
        )
        acceptLoanOffer(offerId, amount)
    }

    fun repay(loanId: LoanId) = performAction {
        repayLoanEarly(loanId)
    }

    private fun performAction(action: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                action()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(errorMessage = exception.message ?: "Не удалось выполнить кредитную операцию.")
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun com.jaroapps.automotivetycoon.core.domain.model.GameState.toLoansUiState(): LoansUiState {
        val company = companies[playerCompanyId] ?: return LoansUiState()
        val assessment = LoanOfferGenerator.assess(this, company.id)
        val offers = LoanOfferGenerator.generate(this, company.id).map { offer ->
            LoanOfferUiItem(
                offer = offer,
                maximumAmountText = offer.maximumAmount.formatForFinance(),
                interestRateText = formatRate(offer.annualInterestRateBasisPoints),
                earlyRepaymentFeeText = formatRate(offer.earlyRepaymentFeeBasisPoints),
                termLabel = "${offer.termQuarters} кварталов"
            )
        }
        val activeLoans = loanContracts.values
            .filter { it.companyId == company.id && it.status == LoanStatus.ACTIVE }
            .sortedBy { it.id.value }
            .map { loan ->
                val nextPayment = loan.paymentDue(calendar.nextQuarter())
                ActiveLoanUiItem(
                    id = loan.id,
                    bankName = loan.bank.displayName,
                    outstandingPrincipalText = loan.outstandingPrincipal.formatForFinance(),
                    originalPrincipalText = loan.originalPrincipal.formatForFinance(),
                    rateText = formatRate(loan.annualInterestRateBasisPoints),
                    remainingPaymentsLabel = "${loan.termQuarters - loan.paymentsMade} платежей осталось",
                    nextPaymentText = nextPayment?.total?.formatForFinance() ?: "—",
                    earlyRepaymentTotalText = (loan.outstandingPrincipal + loan.earlyRepaymentFee())
                        .formatForFinance()
                )
            }
        return LoansUiState(
            hasActiveGame = true,
            isPlanningPhase = phase == GamePhase.PLANNING,
            isCompanyActive = company.status == CompanyStatus.ACTIVE,
            companyName = company.name,
            periodLabel = "${calendar.year} · Q${calendar.quarter}",
            cashText = company.cash.formatForFinance(),
            debtText = company.debt.formatForFinance(),
            creditScore = assessment.creditScore,
            creditRating = assessment.rating,
            debtRatioText = "${(assessment.debtToAssetRatio * 100.0).toInt()}%",
            offers = offers,
            activeLoans = activeLoans
        )
    }

    private fun Money.formatForFinance(): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        formatter.currency = Currency.getInstance(currency.name)
        formatter.maximumFractionDigits = 0
        formatter.minimumFractionDigits = 0
        return formatter.format(minorUnits.toDouble() / currency.minorUnitsPerMajorUnit)
    }

    private fun formatRate(basisPoints: Int): String =
        String.format(Locale.US, "%.2f%%", basisPoints / 100.0)
}
