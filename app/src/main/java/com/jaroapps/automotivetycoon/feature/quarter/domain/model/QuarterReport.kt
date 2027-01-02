package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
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
        require(closingInventoryBookValue == openingInventoryBookValue +
            productionCashCost - costOfGoodsSold - inventoryWriteDown)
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
    val affordabilityIndex: Double,
    val totalUnitsSold: Long = playerUnitsSold,
    val playerMarketShare: Double = if (totalUnitsSold == 0L) 0.0 else playerUnitsSold.toDouble() / totalUnitsSold
) {
    init {
        require(potentialBuyers >= 0L && marketDemandUnits >= 0L)
        require(playerDemandUnits in 0L..marketDemandUnits)
        require(playerUnitsSold in 0L..playerDemandUnits)
        require(unmetDemandUnits == playerDemandUnits - playerUnitsSold)
        require(totalUnitsSold in playerUnitsSold..marketDemandUnits)
        require(affordabilityIndex.isFinite() && affordabilityIndex in 0.0..1.0)
        val expected = if (totalUnitsSold == 0L) 0.0 else playerUnitsSold.toDouble() / totalUnitsSold
        require(playerMarketShare.isFinite() && playerMarketShare in 0.0..1.0)
        require(playerMarketShare == expected)
    }
}

data class CompetitorQuarterResult(
    val companyId: CompanyId,
    val companyName: String,
    val openingCash: Money,
    val closingCash: Money,
    val revenue: Money,
    val operatingProfit: Money,
    val netCashFlow: Money,
    val productionCapacityUnits: Long,
    val requestedProductionUnits: Long,
    val unitsProduced: Long,
    val unitsSold: Long,
    val endingInventoryUnits: Long,
    val marketShare: Double,
    val marketShareBySegment: Map<MarketSegment, Double>,
    val status: CompanyStatus,
    val ownedProductionCapacityUnits: Long = productionCapacityUnits,
    val contractedProductionCapacityUnits: Long = 0L,
    val unitsProducedInOwnedFacilities: Long = unitsProduced,
    val unitsProducedByContractors: Long = 0L,
    val researchAndDevelopmentSpend: Money = Money.zero(openingCash.currency),
    val capitalInvestmentSpend: Money = Money.zero(openingCash.currency),
    val loanProceeds: Money = Money.zero(openingCash.currency),
    val loanPrincipalRepaid: Money = Money.zero(openingCash.currency),
    val interestExpense: Money = Money.zero(openingCash.currency),
    val closingDebt: Money = Money.zero(openingCash.currency)
) {
    init {
        require(companyName.isNotBlank())
        require(listOf(
            openingCash, closingCash, revenue, operatingProfit, netCashFlow,
            researchAndDevelopmentSpend, capitalInvestmentSpend, loanProceeds,
            loanPrincipalRepaid, interestExpense, closingDebt
        ).all { it.currency == openingCash.currency })
        require(!openingCash.isNegative() && !closingCash.isNegative())
        require(!capitalInvestmentSpend.isNegative())
        require(!loanProceeds.isNegative() && !loanPrincipalRepaid.isNegative())
        require(!interestExpense.isNegative() && !closingDebt.isNegative())
        require(productionCapacityUnits >= 0L && requestedProductionUnits >= 0L)
        require(ownedProductionCapacityUnits >= 0L && contractedProductionCapacityUnits >= 0L)
        require(productionCapacityUnits == Math.addExact(
            ownedProductionCapacityUnits, contractedProductionCapacityUnits
        ))
        require(unitsProduced in 0L..minOf(requestedProductionUnits, productionCapacityUnits))
        require(unitsProduced == Math.addExact(unitsProducedInOwnedFacilities, unitsProducedByContractors))
        require(unitsSold >= 0L && endingInventoryUnits >= 0L)
        require(marketShare.isFinite() && marketShare in 0.0..1.0)
        require(marketShareBySegment.keys == MarketSegment.entries.toSet())
        require(marketShareBySegment.values.all { it.isFinite() && it in 0.0..1.0 })
    }
}

/** Player P&L stays separate from competitor summaries and industry market-share data. */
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
    val warnings: List<String>,
    val totalIndustryUnitsSold: Long = unitsSold,
    val playerMarketShare: Double = if (totalIndustryUnitsSold == 0L) 0.0 else unitsSold.toDouble() / totalIndustryUnitsSold,
    val competitors: List<CompetitorQuarterResult> = emptyList(),
    val ownedProductionCapacityUnits: Long = productionCapacityUnits,
    val contractedProductionCapacityUnits: Long = 0L,
    val unitsProducedInOwnedFacilities: Long = unitsProduced,
    val unitsProducedByContractors: Long = 0L,
    val researchAndDevelopmentSpend: Money = actualManagementSpending.researchAndDevelopment,
    val loanPrincipalRepaid: Money = Money.zero(openingCash.currency)
) {
    init {
        require(saveId.isNotBlank())
        val amounts = listOf(
            openingCash, closingCash, revenue, productionCashSpend, costOfGoodsSold,
            fixedOperatingCosts, marketingSpend, marketResearchSpend, researchAndDevelopmentSpend,
            loanPrincipalRepaid, interestExpense, storageCosts, obsolescenceCosts, operatingProfit, netCashFlow
        )
        require(amounts.all { it.currency == openingCash.currency })
        require(listOf(
            actualManagementSpending.marketing,
            actualManagementSpending.marketResearch,
            actualManagementSpending.researchAndDevelopment,
            actualManagementSpending.capitalInvestment
        ).all { it.currency == openingCash.currency })
        require(productionCapacityUnits >= 0L && requestedProductionUnits >= 0L)
        require(ownedProductionCapacityUnits >= 0L && contractedProductionCapacityUnits >= 0L)
        require(productionCapacityUnits == Math.addExact(
            ownedProductionCapacityUnits, contractedProductionCapacityUnits
        ))
        require(unitsProduced in 0L..productionCapacityUnits)
        require(unitsProduced == Math.addExact(unitsProducedInOwnedFacilities, unitsProducedByContractors))
        require(unitsSold >= 0L && endingInventoryUnits >= 0L)
        require(unitsProduced == products.sumOf { it.producedUnits })
        require(unitsSold == products.sumOf { it.unitsSold })
        require(endingInventoryUnits == products.sumOf { it.closingInventoryUnits })
        require(requestedProductionUnits == products.fold(0L) { total, product ->
            Math.addExact(total, product.requestedProductionUnits)
        })
        require(revenue == products.fold(Money.zero(openingCash.currency)) { total, product -> total + product.revenue })
        require(obsolescenceCosts == products.fold(Money.zero(openingCash.currency)) { total, product -> total + product.inventoryWriteDown })
        require(productionCashSpend == products.fold(Money.zero(openingCash.currency)) { total, product -> total + product.productionCashCost })
        require(costOfGoodsSold == products.fold(Money.zero(openingCash.currency)) { total, product -> total + product.costOfGoodsSold })
        require(actualManagementSpending.marketing == marketingSpend)
        require(actualManagementSpending.marketResearch == marketResearchSpend)
        require(actualManagementSpending.researchAndDevelopment == researchAndDevelopmentSpend)
        require(operatingProfit == revenue - costOfGoodsSold - fixedOperatingCosts -
            marketingSpend - marketResearchSpend - researchAndDevelopmentSpend -
            interestExpense - storageCosts - obsolescenceCosts)
        require(netCashFlow == revenue - productionCashSpend - fixedOperatingCosts -
            marketingSpend - marketResearchSpend - researchAndDevelopmentSpend -
            interestExpense - loanPrincipalRepaid - storageCosts)
        require(segments.sumOf { it.playerUnitsSold } == unitsSold)
        require(segments.sumOf { it.totalUnitsSold } == totalIndustryUnitsSold)
        require(competitors.all { item ->
            listOf(item.openingCash, item.closingCash, item.revenue, item.operatingProfit, item.netCashFlow)
                .all { it.currency == openingCash.currency }
        })
        require(competitors.map { it.companyId }.distinct().size == competitors.size)
        require(totalIndustryUnitsSold == unitsSold + competitors.sumOf { it.unitsSold })
        val expectedShare = if (totalIndustryUnitsSold == 0L) 0.0 else unitsSold.toDouble() / totalIndustryUnitsSold
        require(playerMarketShare.isFinite() && playerMarketShare in 0.0..1.0)
        require(playerMarketShare == expectedShare)
    }
}

data class QuarterResolution(
    val nextState: com.jaroapps.automotivetycoon.core.domain.model.GameState,
    val report: QuarterReport,
    val validation: ManagementPlanValidationResult
)
