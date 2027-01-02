package com.jaroapps.automotivetycoon.feature.growth.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.Money
import java.math.BigInteger

/**
 * A proposed shared engineering programme. Budget share and IP ownership are
 * independent: paying a larger share does not silently imply extra technical value.
 */
data class CoDevelopmentProposal(
    val id: String,
    val partnerName: String,
    val programmeName: String,
    val totalBudget: Money,
    val playerBudgetShareBasisPoints: Int,
    val partnerBudgetShareBasisPoints: Int,
    val playerIpOwnershipBasisPoints: Int,
    val durationQuarters: Int,
    val rightsSummary: String
) {
    init {
        require(id.isNotBlank())
        require(partnerName.isNotBlank())
        require(programmeName.isNotBlank())
        require(!totalBudget.isNegative() && !totalBudget.isZero())
        require(playerBudgetShareBasisPoints in 1..9_999)
        require(partnerBudgetShareBasisPoints in 1..9_999)
        require(playerBudgetShareBasisPoints + partnerBudgetShareBasisPoints == 10_000)
        require(playerIpOwnershipBasisPoints in 0..10_000)
        require(durationQuarters > 0)
        require(rightsSummary.isNotBlank())
    }
}

data class CoDevelopmentQuote(
    val totalBudget: Money,
    val playerContribution: Money,
    val partnerContribution: Money,
    /** Equal quarterly tranches; any minor-unit remainder is allocated to early quarters. */
    val playerQuarterlyContributions: List<Money>
) {
    init {
        require(playerQuarterlyContributions.isNotEmpty())
        require(playerQuarterlyContributions.fold(Money.zero(totalBudget.currency)) { total, part ->
            total + part
        } == playerContribution)
        require(playerContribution + partnerContribution == totalBudget)
    }
}

object CoDevelopmentQuoteCalculator {
    fun calculate(proposal: CoDevelopmentProposal): CoDevelopmentQuote {
        val playerContribution = scaleByBasisPoints(
            proposal.totalBudget,
            proposal.playerBudgetShareBasisPoints
        )
        val partnerContribution = proposal.totalBudget - playerContribution
        val quarters = proposal.durationQuarters
        val quotient = playerContribution.minorUnits / quarters
        val remainder = playerContribution.minorUnits % quarters
        val schedule = (0 until quarters).map { index ->
            Money(
                quotient + if (index < remainder) 1L else 0L,
                playerContribution.currency
            )
        }
        return CoDevelopmentQuote(
            totalBudget = proposal.totalBudget,
            playerContribution = playerContribution,
            partnerContribution = partnerContribution,
            playerQuarterlyContributions = schedule
        )
    }

    private fun scaleByBasisPoints(amount: Money, basisPoints: Int): Money {
        val scaled = BigInteger.valueOf(amount.minorUnits)
            .multiply(BigInteger.valueOf(basisPoints.toLong()))
            .add(BigInteger.valueOf(5_000L))
            .divide(BigInteger.valueOf(10_000L))
            .longValueExact()
        return Money(scaled, amount.currency)
    }
}
