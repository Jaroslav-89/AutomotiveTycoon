package com.jaroapps.automotivetycoon.core.domain.model

import java.math.BigInteger
import kotlin.math.roundToInt
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor

@JvmInline
value class LoanId(val value: String) {
    init { require(value.isNotBlank()) { "Loan ID must not be blank." } }
}

enum class LoanStatus { ACTIVE, PAID_OFF }

enum class LoanBank(
    val displayName: String,
    val spreadBasisPoints: Int,
    val exposureBasisPoints: Int,
    val termQuarters: Int,
    val minimumCreditScore: Int,
    val earlyRepaymentFeeBasisPoints: Int
) {
    CONTINENTAL(
        displayName = "Continental Commercial Bank",
        spreadBasisPoints = 280,
        exposureBasisPoints = 8_000,
        termQuarters = 12,
        minimumCreditScore = 600,
        earlyRepaymentFeeBasisPoints = 100
    ),
    INDUSTRIAL(
        displayName = "Industrial Development Finance",
        spreadBasisPoints = 420,
        exposureBasisPoints = 10_000,
        termQuarters = 16,
        minimumCreditScore = 540,
        earlyRepaymentFeeBasisPoints = 200
    ),
    MOBILITY_GROWTH(
        displayName = "Mobility Growth Partners",
        spreadBasisPoints = 750,
        exposureBasisPoints = 11_500,
        termQuarters = 8,
        minimumCreditScore = 480,
        earlyRepaymentFeeBasisPoints = 0
    )
}

data class CreditAssessment(
    val creditScore: Int,
    val rating: String,
    val debtToAssetRatio: Double,
    val collateralBase: Money
)

data class LoanOffer(
    val id: String,
    val bank: LoanBank,
    val maximumAmount: Money,
    val annualInterestRateBasisPoints: Int,
    val termQuarters: Int,
    val earlyRepaymentFeeBasisPoints: Int,
    val creditScore: Int
) {
    init {
        require(id.isNotBlank())
        require(!maximumAmount.isNegative() && !maximumAmount.isZero())
        require(annualInterestRateBasisPoints in 1..10_000)
        require(termQuarters > 0)
        require(earlyRepaymentFeeBasisPoints in 0..10_000)
        require(creditScore in 300..850)
    }

    val bankName: String get() = bank.displayName
}

data class LoanPayment(
    val principal: Money,
    val interest: Money
) {
    val total: Money get() = principal + interest
}

data class LoanContract(
    val id: LoanId,
    val companyId: CompanyId,
    val bank: LoanBank,
    val originalPrincipal: Money,
    val outstandingPrincipal: Money,
    val annualInterestRateBasisPoints: Int,
    val termQuarters: Int,
    val paymentsMade: Int,
    val originatedAt: GameCalendar,
    val earlyRepaymentFeeBasisPoints: Int,
    val status: LoanStatus = LoanStatus.ACTIVE
) {
    init {
        require(originalPrincipal.minorUnits > 0L)
        require(!originalPrincipal.isNegative() && !outstandingPrincipal.isNegative())
        require(originalPrincipal.currency == outstandingPrincipal.currency)
        require(outstandingPrincipal <= originalPrincipal)
        require(annualInterestRateBasisPoints in 1..10_000)
        require(termQuarters > 0)
        require(paymentsMade in 0..termQuarters)
        require(earlyRepaymentFeeBasisPoints in 0..10_000)
        if (status == LoanStatus.PAID_OFF) require(outstandingPrincipal.isZero())
        if (status == LoanStatus.ACTIVE) require(!outstandingPrincipal.isZero())
    }

    /** Payments begin in the quarter after origination, never in the same planning period. */
    fun paymentDue(period: GameCalendar): LoanPayment? {
        if (status != LoanStatus.ACTIVE || quarterIndex(period) <= quarterIndex(originatedAt)) return null
        val remainingPayments = termQuarters - paymentsMade
        if (remainingPayments <= 0) return null
        val quotient = outstandingPrincipal.minorUnits / remainingPayments
        val remainder = outstandingPrincipal.minorUnits % remainingPayments
        val principalMinorUnits = quotient + if (remainder > 0L) 1L else 0L
        val interestMinorUnits = roundedRatio(
            outstandingPrincipal.minorUnits,
            annualInterestRateBasisPoints.toLong(),
            QUARTERLY_INTEREST_DENOMINATOR
        )
        return LoanPayment(
            principal = Money(principalMinorUnits, outstandingPrincipal.currency),
            interest = Money(interestMinorUnits, outstandingPrincipal.currency)
        )
    }

    fun recordPayment(period: GameCalendar): LoanContract {
        val payment = requireNotNull(paymentDue(period)) { "No loan payment is due in this period." }
        val remaining = outstandingPrincipal - payment.principal
        val nextPaymentsMade = paymentsMade + 1
        return copy(
            outstandingPrincipal = remaining,
            paymentsMade = nextPaymentsMade,
            status = if (remaining.isZero()) LoanStatus.PAID_OFF else LoanStatus.ACTIVE
        )
    }

    fun earlyRepaymentFee(): Money = Money(
        roundedRatio(
            outstandingPrincipal.minorUnits,
            earlyRepaymentFeeBasisPoints.toLong(),
            BASIS_POINTS_DENOMINATOR
        ),
        outstandingPrincipal.currency
    )

    fun closeByEarlyRepayment(): LoanContract = copy(
        outstandingPrincipal = Money.zero(outstandingPrincipal.currency),
        status = LoanStatus.PAID_OFF
    )

    private fun quarterIndex(calendar: GameCalendar): Long =
        (calendar.year.toLong() - 1L) * 4L + calendar.quarter

    companion object {
        private const val QUARTERLY_INTEREST_DENOMINATOR = 40_000L
        private const val BASIS_POINTS_DENOMINATOR = 10_000L

        private fun roundedRatio(amount: Long, rate: Long, denominator: Long): Long {
            if (amount == 0L || rate == 0L) return 0L
            return BigInteger.valueOf(amount)
                .multiply(BigInteger.valueOf(rate))
                .add(BigInteger.valueOf(denominator / 2L))
                .divide(BigInteger.valueOf(denominator))
                .longValueExact()
        }
    }
}

object LoanOfferGenerator {
    private val minimumOffer = 100_000L

    fun assess(state: GameState, companyId: CompanyId): CreditAssessment {
        val company = requireNotNull(state.companies[companyId]) { "Company does not exist." }
        val inventory = company.productIds.mapNotNull(state.products::get)
            .fold(Money.zero(state.baseCurrency)) { total, product ->
                total + product.inventoryBookValue
            }
        val capacityCollateral = Money.fromMajorUnits(
            Math.multiplyExact(state.productionCapacityFor(companyId, state.calendar).totalCapacityUnits, 2_500L),
            state.baseCurrency
        )
        val collateral = company.cash + inventory + capacityCollateral
        val debt = company.debt
        val denominator = BigInteger.valueOf(collateral.minorUnits)
            .add(BigInteger.valueOf(debt.minorUnits))
        val debtRatio = if (denominator.signum() <= 0) 1.0
            else debt.minorUnits.toDouble() / denominator.toDouble()
        val liquidityRatio = if (collateral.minorUnits <= 0L) 0.0
            else company.cash.minorUnits.toDouble() / collateral.minorUnits
        val score = (
            835.0 -
                debtRatio * 360.0 -
                state.market.macroEconomy.volatilityIndex * 75.0 +
                liquidityRatio * 35.0 -
                if (company.status == CompanyStatus.BANKRUPT) 300.0 else 0.0
            ).roundToInt().coerceIn(300, 850)
        val rating = when {
            score >= 790 -> "AAA"
            score >= 750 -> "AA"
            score >= 710 -> "A"
            score >= 670 -> "BBB"
            score >= 630 -> "BB"
            score >= 590 -> "B"
            else -> "CCC"
        }
        return CreditAssessment(score, rating, debtRatio.coerceIn(0.0, 1.0), collateral)
    }

    fun generate(state: GameState, companyId: CompanyId): List<LoanOffer> {
        val company = state.companies[companyId] ?: return emptyList()
        if (company.status != CompanyStatus.ACTIVE) return emptyList()
        val assessment = assess(state, companyId)
        if (assessment.collateralBase.isZero()) return emptyList()

        val cyclePremium = when (state.market.macroEconomy.cyclePhase) {
            EconomicCyclePhase.EXPANSION -> 0
            EconomicCyclePhase.PEAK -> 100
            EconomicCyclePhase.CONTRACTION -> 350
            EconomicCyclePhase.TROUGH -> 500
        }
        val riskPremium = ((760 - assessment.creditScore).coerceAtLeast(0)) * 10
        return LoanBank.entries.mapNotNull { bank ->
            if (assessment.creditScore < bank.minimumCreditScore) return@mapNotNull null
            val scoreMultiplier = (5_500L +
                (assessment.creditScore - 400).coerceIn(0, 450) * 10L)
                .coerceIn(5_500L, 10_000L)
            val maximumExposure = assessment.collateralBase
                .scaleByBasisPoints(bank.exposureBasisPoints.toLong())
                .scaleByBasisPoints(scoreMultiplier)
            val available = Money(
                (maximumExposure.minorUnits - company.debt.minorUnits).coerceAtLeast(0L),
                state.baseCurrency
            )
            if (available.minorUnits < Money.fromMajorUnits(minimumOffer, state.baseCurrency).minorUnits) {
                return@mapNotNull null
            }
            val rate = (
                state.market.macroEconomy.annualInterestRateBasisPoints +
                    bank.spreadBasisPoints + cyclePremium + riskPremium
                ).coerceIn(400, 3_600)
            LoanOffer(
                id = "loan-offer-${company.id.value}-${bank.name.lowercase()}-${state.calendar.year}-q${state.calendar.quarter}",
                bank = bank,
                maximumAmount = available,
                annualInterestRateBasisPoints = rate,
                termQuarters = bank.termQuarters,
                earlyRepaymentFeeBasisPoints = bank.earlyRepaymentFeeBasisPoints,
                creditScore = assessment.creditScore
            )
        }
    }
}

private fun Money.scaleByBasisPoints(basisPoints: Long): Money {
    require(basisPoints >= 0L)
    val result = BigInteger.valueOf(minorUnits)
        .multiply(BigInteger.valueOf(basisPoints))
        .add(BigInteger.valueOf(5_000L))
        .divide(BigInteger.valueOf(10_000L))
        .longValueExact()
    return Money(result, currency)
}
