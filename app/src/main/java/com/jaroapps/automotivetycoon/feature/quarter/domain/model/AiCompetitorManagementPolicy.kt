package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor

/**
 * Deterministic competitor policy. It only observes the pre-resolution state:
 * current public market estimates, company cash/capacity, products and brands.
 * It never observes the current quarter's macro/market surprise.
 *
 * The initial AI deliberately has no marketing or market-research spending.
 * Product orders still use QuarterOrders and the same validator/executor
 * used by player-approved plans.
 */
object AiCompetitorManagementPolicy {

    fun approvedPlan(state: GameState, companyId: CompanyId): ApprovedManagementPlan {
        require(state.phase == GamePhase.PLANNING) {
            "AI company policies can only create orders during planning."
        }
        require(companyId != state.playerCompanyId) {
            "The AI policy cannot generate orders for the player company."
        }
        val company = requireNotNull(state.companies[companyId]) {
            "AI company does not exist in this world."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "Only active AI companies can create quarter orders."
        }

        val products = company.productIds
            .mapNotNull(state.products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        val focus = products.groupBy { it.targetSegment }
            .maxByOrNull { (segment, items) ->
                state.market.segments.getValue(segment).potentialBuyers.toDouble() *
                    state.market.segments.getValue(segment).preferenceIndex *
                    items.map { it.qualityIndex }.average()
            }?.key ?: MarketSegment.entries.maxBy {
                state.market.segments.getValue(it).preferenceIndex
            }

        val availableCapacity = state.productionCapacityFor(companyId, state.calendar).totalCapacityUnits
        val targetUnits = availableCapacity - availableCapacity / 4L
        val weights = products.map { product ->
            val segment = state.market.segments.getValue(product.targetSegment)
            val brand = requireNotNull(state.brands[product.brandId])
            val loyalty = brand.loyaltyBySegment.getValue(product.targetSegment)
            product.id.value to (
                segment.potentialBuyers.toDouble().coerceAtLeast(1.0) *
                    segment.preferenceIndex *
                    (0.75 + product.qualityIndex * 0.5) *
                    (0.85 + loyalty * 0.5)
                )
        }
        val allocatedTargets = weightedLongAllocation(targetUnits, weights)
        val orders = QuarterOrders(
            productOrders = products.associate { product ->
                product.id to ProductQuarterOrder(
                    plannedListPrice = plannedPrice(product.id, product.listPrice, state),
                    targetProductionUnits = allocatedTargets[product.id.value] ?: 0L
                )
            },
            marketResearchLevel = MarketResearchLevel.NONE
        )
        return ApprovedManagementPlan(
            period = state.calendar,
            annualPlan = AnnualManagementPlan(
                year = state.calendar.year,
                strategicFocus = focus,
                marketResearchLevel = MarketResearchLevel.NONE,
                annualSpendingLimits = ManagementSpending.zero(state.baseCurrency),
                minimumCashReserve = Money.zero(state.baseCurrency)
            ),
            quarterOrders = orders,
            approval = ManagementPlanApproval.aiPolicy()
        )
    }

    private fun plannedPrice(productId: ProductId, currentPrice: Money, state: GameState): Money {
        val product = requireNotNull(state.products[productId])
        val segment = state.market.segments.getValue(product.targetSegment)
        val affordabilityRatio = if (currentPrice.minorUnits <= 0L) 1.0 else {
            segment.averageBuyerBudget.minorUnits.toDouble() / currentPrice.minorUnits.toDouble()
        }
        val adjustmentBasisPoints = when {
            affordabilityRatio < 0.88 && segment.priceSensitivity >= 0.45 -> 9_600L
            affordabilityRatio > 1.35 && segment.priceSensitivity <= 0.55 -> 10_200L
            else -> 10_000L
        }
        return currentPrice.scaleByBasisPoints(adjustmentBasisPoints)
    }
}
