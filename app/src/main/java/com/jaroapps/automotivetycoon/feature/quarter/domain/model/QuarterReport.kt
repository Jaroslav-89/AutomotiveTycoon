package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId

data class ProductQuarterResult(
    val productId: ProductId,
    val productName: String,
    val segment: MarketSegment,
    val openingInventoryUnits: Long,
    val openingInventoryBookValue: Money,
    val requestedProductionUnits: Long,
    val producedUnits: Long,
    val demandUnits: Long,
    val unitsSold: Long,
    val closingInventoryUnits: Long,
    val closingInventoryBookValue: Money,
    val listPrice: Money,
    val revenue: Money,
    val productionCashCost: Money,
    val costOfGoodsSold: Money,
    val inventoryWriteDown: Money
) {
    init {
        require(openingInventoryUnits >= 0L)
        require(openingInventoryBookValue.currency == listPrice.currency && !openingInventoryBookValue.isNegative())
        require(requestedProductionUnits >= 0L)
        require(producedUnits in 0L..requestedProductionUnits)
        require(demandUnits >= 0L)
        require(unitsSold in 0L..minOf(demandUnits, openingInventoryUnits + producedUnits))
        require(closingInventoryUnits == Math.addExact(openingInventoryUnits, producedUnits) - unitsSold)
        require(closingInventoryBookValue.currency == listPrice.currency && !closingInventoryBookValue.isNegative())
        require(inventoryWriteDown.currency == listPrice.currency && !inventoryWriteDown.isNegative())
        require(
            closingInventoryBookValue == openingInventoryBookValue +
                Money.zero(listPrice.currency) + productionCashCost - costOfGoodsSold - inventoryWriteDown
        )
    }
}

data class SegmentQuarterResult(
    val segment: MarketSegment,
    val potentialBuyers: Long,
    val averageBuyerBudget: Money,
    val marketDemandUnits: Long,
    val playerDemandUnits: Long,
    val playerUnitsSold: Long,
    val unmetDemandUnits: Long,
    val affordabilityIndex: Double
) {
    init {
        require(potentialBuyers >= 0L)
        require(marketDemandUnits >= 0L)
        require(playerDemandUnits in 0L..marketDemandUnits)
        require(playerUnitsSold in 0L..playerDemandUnits)
        require(unmetDemandUnits == playerDemandUnits - playerUnitsSold)
        require(affordabilityIndex.isFinite() && affordabilityIndex in 0.0..1.0)
    }
}

/**
 * Player-facing report for one resolved quarter.
 *
 * The report distinguishes production cash paid from cost of goods sold: the
 * former includes units that remain in inventory, while the latter includes
 * only units actually sold.
 */
data class QuarterReport(
    val saveId: String,
    val period: GameCalendar,
    val openingCash: Money,
    val closingCash: Money,
    val revenue: Money,
    val productionCashSpend: Money,
    val costOfGoodsSold: Money,
    val fixedOperatingCosts: Money,
    val marketingSpend: Money,
    val marketResearchSpend: Money,
    val interestExpense: Money,
    val storageCosts: Money,
    val obsolescenceCosts: Money,
    val operatingProfit: Money,
    val netCashFlow: Money,
    val productionCapacityUnits: Long,
    val requestedProductionUnits: Long,
    val unitsProduced: Long,
    val unitsSold: Long,
    val endingInventoryUnits: Long,
    val actualManagementSpending: ManagementSpending,
    val products: List<ProductQuarterResult>,
    val segments: List<SegmentQuarterResult>,
    val warnings: List<String>
) {
    init {
        require(saveId.isNotBlank())
        val amounts = listOf(
            openingCash, closingCash, revenue, productionCashSpend, costOfGoodsSold,
            fixedOperatingCosts, marketingSpend, marketResearchSpend, interestExpense,
            storageCosts, obsolescenceCosts, operatingProfit, netCashFlow
        )
        require(amounts.all { it.currency == openingCash.currency }) {
            "All quarter report amounts must use one currency."
        }
        require(
            listOf(
                actualManagementSpending.marketing,
                actualManagementSpending.marketResearch,
                actualManagementSpending.researchAndDevelopment,
                actualManagementSpending.capitalInvestment
            ).all { it.currency == openingCash.currency }
        )
        require(productionCapacityUnits >= 0L)
        require(requestedProductionUnits >= 0L)
        require(unitsProduced in 0L..productionCapacityUnits)
        require(unitsSold >= 0L && endingInventoryUnits >= 0L)
        require(unitsProduced == products.sumOf { it.producedUnits })
        require(unitsSold == products.sumOf { it.unitsSold })
        require(endingInventoryUnits == products.sumOf { it.closingInventoryUnits })
        require(requestedProductionUnits == products.fold(0L) { total, product ->
            Math.addExact(total, product.requestedProductionUnits)
        })
        require(revenue == products.fold(Money.zero(openingCash.currency)) { total, product ->
            total + product.revenue
        })
        require(obsolescenceCosts == products.fold(Money.zero(openingCash.currency)) { total, product ->
            total + product.inventoryWriteDown
        })
        require(productionCashSpend == products.fold(Money.zero(openingCash.currency)) { total, product ->
            total + product.productionCashCost
        })
        require(costOfGoodsSold == products.fold(Money.zero(openingCash.currency)) { total, product ->
            total + product.costOfGoodsSold
        })
        require(actualManagementSpending.marketing == marketingSpend)
        require(actualManagementSpending.marketResearch == marketResearchSpend)
        require(
            operatingProfit == revenue - costOfGoodsSold - fixedOperatingCosts -
                marketingSpend - marketResearchSpend - interestExpense - storageCosts - obsolescenceCosts
        )
        require(
            netCashFlow == revenue - productionCashSpend - fixedOperatingCosts -
                marketingSpend - marketResearchSpend - interestExpense - storageCosts
        )
        require(segments.sumOf { it.playerUnitsSold } == unitsSold)
    }
}

data class QuarterResolution(
    val nextState: com.jaroapps.automotivetycoon.core.domain.model.GameState,
    val report: QuarterReport,
    val validation: ManagementPlanValidationResult
)
