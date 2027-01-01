package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.Company
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.Director
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposal
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalId
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalPeriod
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import kotlin.math.roundToInt

/**
 * Deterministic first-pass director recommendations.
 *
 * Annual recommendations set strategic focus and financial envelopes. Quarterly
 * recommendations allocate remaining annual budgets and propose product prices
 * and initial production targets within the abstract company capacity. The player
 * can edit them; actual output remains constrained by demand, capacity and cash.
 *
 * These are proposals only. The caller must persist and present them for review;
 * this generator never accepts or executes a recommendation.
 */
object DirectorManagementProposalGenerator {

    fun annualProposal(state: GameState): ManagementProposal<AnnualManagementPlan>? {
        requirePlanning(state)
        require(state.calendar.quarter == 1) {
            "Annual management proposals are generated at the start of an in-game year."
        }

        val (company, director) = assignedPlayerManagement(state) ?: return null
        val traits = director.traits
        val cash = company.cash

        val annualBudgetBasisPoints = (
            250.0 +
                traits.riskTolerance * 750.0 +
                (1.0 - traits.financialDiscipline) * 250.0
            ).roundToInt().coerceIn(250, 1_250)
        val reserveBasisPoints = (
            5_500.0 +
                traits.financialDiscipline * 1_000.0 -
                traits.riskTolerance * 2_000.0
            ).roundToInt().coerceIn(3_500, 6_500)

        val annualBudget = amountAtBasisPoints(cash, annualBudgetBasisPoints)
        val spendingLimits = allocateAnnualBudget(annualBudget, director)
        val plan = AnnualManagementPlan(
            year = state.calendar.year,
            strategicFocus = chooseStrategicFocus(state, company, director),
            marketResearchLevel = researchLevelFor(director),
            annualSpendingLimits = spendingLimits,
            minimumCashReserve = amountAtBasisPoints(cash, reserveBasisPoints)
        )

        return ManagementProposal(
            id = ManagementProposalId(
                "director-annual-${company.id.value}-${state.calendar.year}-${director.id.value}"
            ),
            directorId = director.id,
            period = ManagementProposalPeriod.ANNUAL,
            targetYear = state.calendar.year,
            proposedDecisions = plan
        )
    }

    fun quarterlyProposal(
        state: GameState,
        annualPlan: AnnualManagementPlan,
        yearToDateSpending: ManagementSpending = ManagementSpending.zero(state.baseCurrency)
    ): ManagementProposal<QuarterOrders>? {
        requirePlanning(state)
        require(annualPlan.year == state.calendar.year) {
            "Quarterly recommendations require the approved annual plan for the current year."
        }
        require(annualPlan.annualSpendingLimits.marketing.currency == state.baseCurrency &&
            annualPlan.minimumCashReserve.currency == state.baseCurrency &&
            yearToDateSpending.marketing.currency == state.baseCurrency
        ) {
            "Annual limits, year-to-date spending and cash must use the world's base currency."
        }

        val (company, director) = assignedPlayerManagement(state) ?: return null
        val quartersRemaining = 5 - state.calendar.quarter
        val marketingRemaining = remaining(
            annualPlan.annualSpendingLimits.marketing,
            yearToDateSpending.marketing
        )
        val researchRemaining = remaining(
            annualPlan.annualSpendingLimits.marketResearch,
            yearToDateSpending.marketResearch
        )

        // Protect the annual cash reserve before recommending new discretionary spending.
        val cashAboveReserve = (company.cash.minorUnits -
            annualPlan.minimumCashReserve.minorUnits).coerceAtLeast(0L)
        val researchBudgetForQuarter = researchRemaining.minorUnits / quartersRemaining
        val affordableResearchBudget = minOf(researchBudgetForQuarter, cashAboveReserve)
        val requestedResearchLevel = lowerResearchLevel(
            researchLevelFor(director),
            annualPlan.marketResearchLevel
        )
        val selectedResearchLevel = MarketResearchLevel.entries
            .filter { it.ordinal <= requestedResearchLevel.ordinal }
            .lastOrNull {
                it.quarterlyCost(state.baseCurrency).minorUnits <= affordableResearchBudget
            } ?: MarketResearchLevel.NONE
        val researchCost = selectedResearchLevel.quarterlyCost(state.baseCurrency)

        val cashAfterResearchAndReserve = cashAboveReserve - researchCost.minorUnits
        val marketingEnvelope = marketingRemaining.minorUnits / quartersRemaining
        val marketingBudget = Money(
            minorUnits = minOf(marketingEnvelope, cashAfterResearchAndReserve),
            currency = state.baseCurrency
        )

        val brandIds = company.brandIds.sortedBy(BrandId::value)
        val marketingByBrand = if (brandIds.isEmpty()) {
            emptyMap()
        } else {
            distributeEvenly(marketingBudget, brandIds)
        }
        val orders = QuarterOrders(
            productOrders = initialProductOrders(state, company),
            marketingBudgetsByBrand = marketingByBrand,
            marketResearchLevel = selectedResearchLevel
        )

        return ManagementProposal(
            id = ManagementProposalId(
                "director-quarterly-${company.id.value}-${state.calendar.year}-Q${state.calendar.quarter}-${director.id.value}"
            ),
            directorId = director.id,
            period = ManagementProposalPeriod.QUARTERLY,
            targetYear = state.calendar.year,
            targetQuarter = state.calendar.quarter,
            proposedDecisions = orders
        )
    }

    /**
     * The current starter economy has one abstract company-wide capacity pool.
     * Until demand/factory planning becomes richer, the director reserves 75%
     * of that pool and distributes it deterministically across active models.
     */
    private fun initialProductOrders(
        state: GameState,
        company: Company
    ): Map<ProductId, ProductQuarterOrder> {
        val products = company.productIds
            .mapNotNull(state.products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        if (products.isEmpty()) return emptyMap()

        val availableCapacity = state.productionCapacityFor(company.id, state.calendar).totalCapacityUnits
        val targetUnits = availableCapacity - availableCapacity / 4L
        val base = targetUnits / products.size
        val remainder = (targetUnits % products.size).toInt()
        return products.mapIndexed { index, product ->
            product.id to ProductQuarterOrder(
                plannedListPrice = product.listPrice,
                targetProductionUnits = base + if (index < remainder) 1L else 0L
            )
        }.toMap()
    }

    private fun assignedPlayerManagement(state: GameState): Pair<Company, Director>? {
        val company = requireNotNull(state.companies[state.playerCompanyId]) {
            "Player company does not exist."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "Only an active player company can receive director recommendations."
        }
        val directorId = company.directorId ?: return null
        val director = requireNotNull(state.directors[directorId]) {
            "The assigned player-company director does not exist in this world."
        }
        return company to director
    }

    private fun requirePlanning(state: GameState) {
        require(state.phase == GamePhase.PLANNING) {
            "Director recommendations can only be generated during the planning phase."
        }
    }

    private fun chooseStrategicFocus(
        state: GameState,
        company: Company,
        director: Director
    ): MarketSegment {
        val products = company.productIds.mapNotNull(state.products::get)
        val brands = company.brandIds.mapNotNull(state.brands::get)
        val maxPotentialBuyers = state.market.segments.values
            .maxOf { it.potentialBuyers }
            .coerceAtLeast(1L)

        return MarketSegment.entries.maxByOrNull { segment ->
            val market = state.market.segments.getValue(segment)
            val matchingProducts = products.filter { it.targetSegment == segment }
            val marketReach = market.potentialBuyers.toDouble() / maxPotentialBuyers.toDouble()
            val averageProductPrice = matchingProducts
                .map { it.listPrice.minorUnits.toDouble() }
                .average()
            val affordability = if (matchingProducts.isEmpty() || averageProductPrice <= 0.0) {
                0.5
            } else {
                (market.averageBuyerBudget.minorUnits.toDouble() / averageProductPrice)
                    .coerceIn(0.0, 1.0)
            }
            val portfolioFit = if (matchingProducts.isEmpty()) {
                0.20
            } else {
                matchingProducts.map { it.qualityIndex }.average()
            }
            val brandLoyalty = if (brands.isEmpty()) {
                0.25
            } else {
                brands.map { it.loyaltyBySegment.getValue(segment) }.average()
            }
            val priceEase = 1.0 - market.priceSensitivity

            marketReach * (0.25 + director.traits.marketInsight * 0.15) +
                market.preferenceIndex * (
                    0.20 + director.traits.marketInsight * 0.10 +
                        director.traits.adaptability * 0.05
                    ) +
                affordability * (0.10 + director.traits.financialDiscipline * 0.10) +
                brandLoyalty * (0.10 + director.traits.commercialSkill * 0.10) +
                portfolioFit * (0.10 + director.traits.productVision * 0.10) +
                priceEase * (0.05 + director.traits.operationalDiscipline * 0.05)
        } ?: error("The game world has no market segments.")
    }

    private fun allocateAnnualBudget(total: Money, director: Director): ManagementSpending {
        val traits = director.traits
        val weights = listOf(
            2_000 + (traits.commercialSkill * 1_500.0).roundToInt(),
            1_000 + (traits.marketInsight * 2_000.0).roundToInt(),
            1_500 + (traits.productVision * 2_000.0).roundToInt(),
            1_000 + (traits.operationalDiscipline * 1_000.0).roundToInt()
        )
        val denominator = weights.sum()
        val marketing = allocateShare(total, weights[0], denominator)
        val marketResearch = allocateShare(total, weights[1], denominator)
        val researchAndDevelopment = allocateShare(total, weights[2], denominator)
        // Assign integer rounding remainder to capital investment so all categories sum to total.
        val capitalInvestment = total - marketing - marketResearch - researchAndDevelopment

        return ManagementSpending(
            marketing = marketing,
            marketResearch = marketResearch,
            researchAndDevelopment = researchAndDevelopment,
            capitalInvestment = capitalInvestment
        )
    }

    private fun allocateShare(total: Money, numerator: Int, denominator: Int): Money {
        val quotient = total.minorUnits / denominator
        val remainder = total.minorUnits % denominator
        val whole = Math.multiplyExact(quotient, numerator.toLong())
        val fraction = Math.multiplyExact(remainder, numerator.toLong()) / denominator
        return Money(Math.addExact(whole, fraction), total.currency)
    }

    private fun amountAtBasisPoints(total: Money, basisPoints: Int): Money {
        require(basisPoints in 0..10_000)
        val quotient = total.minorUnits / 10_000L
        val remainder = total.minorUnits % 10_000L
        val whole = Math.multiplyExact(quotient, basisPoints.toLong())
        val fraction = Math.multiplyExact(remainder, basisPoints.toLong()) / 10_000L
        return Money(Math.addExact(whole, fraction), total.currency)
    }

    private fun remaining(limit: Money, spent: Money): Money {
        require(limit.currency == spent.currency) {
            "Annual limit and year-to-date spending must use the same currency."
        }
        return Money((limit.minorUnits - spent.minorUnits).coerceAtLeast(0L), limit.currency)
    }

    private fun researchLevelFor(director: Director): MarketResearchLevel =
        when {
            director.traits.marketInsight >= 0.85 -> MarketResearchLevel.PREMIUM
            director.traits.marketInsight >= 0.65 -> MarketResearchLevel.ADVANCED
            director.traits.marketInsight >= 0.35 -> MarketResearchLevel.BASIC
            else -> MarketResearchLevel.NONE
        }

    private fun lowerResearchLevel(
        requested: MarketResearchLevel,
        annualMaximum: MarketResearchLevel
    ): MarketResearchLevel =
        if (requested.ordinal <= annualMaximum.ordinal) requested else annualMaximum

    private fun distributeEvenly(
        amount: Money,
        recipients: List<BrandId>
    ): Map<BrandId, Money> {
        val baseAmount = amount.minorUnits / recipients.size
        val remainder = (amount.minorUnits % recipients.size).toInt()
        return recipients.mapIndexed { index, brandId ->
            brandId to Money(
                minorUnits = baseAmount + if (index < remainder) 1L else 0L,
                currency = amount.currency
            )
        }.toMap()
    }
}
