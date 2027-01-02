package com.jaroapps.automotivetycoon.feature.persistence.data.snapshot

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.CompetitorQuarterResult
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ProductQuarterResult
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.SegmentQuarterResult
import kotlinx.serialization.Serializable

@Serializable
internal data class QuarterReportSnapshot(
    val saveId: String,
    val year: Int,
    val quarter: Int,
    val openingCash: MoneySnapshot,
    val closingCash: MoneySnapshot,
    val revenue: MoneySnapshot,
    val productionCashSpend: MoneySnapshot,
    val costOfGoodsSold: MoneySnapshot,
    val fixedOperatingCosts: MoneySnapshot,
    val marketingSpend: MoneySnapshot,
    val marketResearchSpend: MoneySnapshot,
    val interestExpense: MoneySnapshot,
    val storageCosts: MoneySnapshot,
    val obsolescenceCosts: MoneySnapshot,
    val operatingProfit: MoneySnapshot,
    val netCashFlow: MoneySnapshot,
    val productionCapacityUnits: Long,
    val requestedProductionUnits: Long,
    val unitsProduced: Long,
    val unitsSold: Long,
    val endingInventoryUnits: Long,
    val actualManagementSpending: ManagementSpendingSnapshot,
    val products: List<ProductQuarterResultSnapshot>,
    val segments: List<SegmentQuarterResultSnapshot>,
    val warnings: List<String>,
    val totalIndustryUnitsSold: Long,
    val playerMarketShare: Double,
    val competitors: List<CompetitorQuarterResultSnapshot>,
    val ownedProductionCapacityUnits: Long = productionCapacityUnits,
    val contractedProductionCapacityUnits: Long = 0L,
    val unitsProducedInOwnedFacilities: Long = unitsProduced,
    val unitsProducedByContractors: Long = 0L,
    val researchAndDevelopmentSpend: MoneySnapshot? = null,
    val loanPrincipalRepaid: MoneySnapshot? = null
)

@Serializable
internal data class ProductQuarterResultSnapshot(
    val productId: String,
    val productName: String,
    val segment: String,
    val openingInventoryUnits: Long,
    val openingInventoryBookValue: MoneySnapshot,
    val requestedProductionUnits: Long,
    val producedUnits: Long,
    val demandUnits: Long,
    val unitsSold: Long,
    val closingInventoryUnits: Long,
    val closingInventoryBookValue: MoneySnapshot,
    val listPrice: MoneySnapshot,
    val revenue: MoneySnapshot,
    val productionCashCost: MoneySnapshot,
    val costOfGoodsSold: MoneySnapshot,
    val inventoryWriteDown: MoneySnapshot
)

@Serializable
internal data class SegmentQuarterResultSnapshot(
    val segment: String,
    val potentialBuyers: Long,
    val averageBuyerBudget: MoneySnapshot,
    val marketDemandUnits: Long,
    val playerDemandUnits: Long,
    val playerUnitsSold: Long,
    val unmetDemandUnits: Long,
    val affordabilityIndex: Double,
    val totalUnitsSold: Long,
    val playerMarketShare: Double
)

@Serializable
internal data class CompetitorQuarterResultSnapshot(
    val companyId: String,
    val companyName: String,
    val openingCash: MoneySnapshot,
    val closingCash: MoneySnapshot,
    val revenue: MoneySnapshot,
    val operatingProfit: MoneySnapshot,
    val netCashFlow: MoneySnapshot,
    val productionCapacityUnits: Long,
    val requestedProductionUnits: Long,
    val unitsProduced: Long,
    val unitsSold: Long,
    val endingInventoryUnits: Long,
    val marketShare: Double,
    val marketShareBySegment: List<SegmentValueSnapshot>,
    val status: String,
    val ownedProductionCapacityUnits: Long = productionCapacityUnits,
    val contractedProductionCapacityUnits: Long = 0L,
    val unitsProducedInOwnedFacilities: Long = unitsProduced,
    val unitsProducedByContractors: Long = 0L,
    val researchAndDevelopmentSpend: MoneySnapshot? = null,
    val capitalInvestmentSpend: MoneySnapshot? = null,
    val loanProceeds: MoneySnapshot? = null,
    val loanPrincipalRepaid: MoneySnapshot? = null,
    val interestExpense: MoneySnapshot? = null,
    val closingDebt: MoneySnapshot? = null
)

internal fun QuarterReport.toSnapshot() = QuarterReportSnapshot(
    saveId = saveId,
    year = period.year,
    quarter = period.quarter,
    openingCash = openingCash.toSnapshot(),
    closingCash = closingCash.toSnapshot(),
    revenue = revenue.toSnapshot(),
    productionCashSpend = productionCashSpend.toSnapshot(),
    costOfGoodsSold = costOfGoodsSold.toSnapshot(),
    fixedOperatingCosts = fixedOperatingCosts.toSnapshot(),
    marketingSpend = marketingSpend.toSnapshot(),
    marketResearchSpend = marketResearchSpend.toSnapshot(),
    interestExpense = interestExpense.toSnapshot(),
    storageCosts = storageCosts.toSnapshot(),
    obsolescenceCosts = obsolescenceCosts.toSnapshot(),
    operatingProfit = operatingProfit.toSnapshot(),
    netCashFlow = netCashFlow.toSnapshot(),
    productionCapacityUnits = productionCapacityUnits,
    requestedProductionUnits = requestedProductionUnits,
    unitsProduced = unitsProduced,
    unitsSold = unitsSold,
    endingInventoryUnits = endingInventoryUnits,
    actualManagementSpending = actualManagementSpending.toSnapshot(),
    products = products.map { it.toSnapshot() },
    segments = segments.map { it.toSnapshot() },
    warnings = warnings,
    totalIndustryUnitsSold = totalIndustryUnitsSold,
    playerMarketShare = playerMarketShare,
    competitors = competitors.map { it.toSnapshot() },
    ownedProductionCapacityUnits = ownedProductionCapacityUnits,
    contractedProductionCapacityUnits = contractedProductionCapacityUnits,
    unitsProducedInOwnedFacilities = unitsProducedInOwnedFacilities,
    unitsProducedByContractors = unitsProducedByContractors,
    researchAndDevelopmentSpend = researchAndDevelopmentSpend.toSnapshot(),
    loanPrincipalRepaid = loanPrincipalRepaid.toSnapshot()
)

internal fun QuarterReportSnapshot.toDomain() = QuarterReport(
    saveId = saveId,
    period = GameCalendar(year, quarter),
    openingCash = openingCash.toDomain(),
    closingCash = closingCash.toDomain(),
    revenue = revenue.toDomain(),
    productionCashSpend = productionCashSpend.toDomain(),
    costOfGoodsSold = costOfGoodsSold.toDomain(),
    fixedOperatingCosts = fixedOperatingCosts.toDomain(),
    marketingSpend = marketingSpend.toDomain(),
    marketResearchSpend = marketResearchSpend.toDomain(),
    interestExpense = interestExpense.toDomain(),
    storageCosts = storageCosts.toDomain(),
    obsolescenceCosts = obsolescenceCosts.toDomain(),
    operatingProfit = operatingProfit.toDomain(),
    netCashFlow = netCashFlow.toDomain(),
    productionCapacityUnits = productionCapacityUnits,
    requestedProductionUnits = requestedProductionUnits,
    unitsProduced = unitsProduced,
    unitsSold = unitsSold,
    endingInventoryUnits = endingInventoryUnits,
    actualManagementSpending = actualManagementSpending.toDomain(),
    products = products.map { it.toDomain() },
    segments = segments.map { it.toDomain() },
    warnings = warnings,
    totalIndustryUnitsSold = totalIndustryUnitsSold,
    playerMarketShare = playerMarketShare,
    competitors = competitors.map { it.toDomain() },
    ownedProductionCapacityUnits = ownedProductionCapacityUnits,
    contractedProductionCapacityUnits = contractedProductionCapacityUnits,
    unitsProducedInOwnedFacilities = unitsProducedInOwnedFacilities,
    unitsProducedByContractors = unitsProducedByContractors,
    researchAndDevelopmentSpend = researchAndDevelopmentSpend?.toDomain()
        ?: actualManagementSpending.researchAndDevelopment.toDomain(),
    loanPrincipalRepaid = loanPrincipalRepaid?.toDomain() ?: Money.zero(openingCash.toDomain().currency)
)

private fun ProductQuarterResult.toSnapshot() = ProductQuarterResultSnapshot(
    productId = productId.value,
    productName = productName,
    segment = segment.name,
    openingInventoryUnits = openingInventoryUnits,
    openingInventoryBookValue = openingInventoryBookValue.toSnapshot(),
    requestedProductionUnits = requestedProductionUnits,
    producedUnits = producedUnits,
    demandUnits = demandUnits,
    unitsSold = unitsSold,
    closingInventoryUnits = closingInventoryUnits,
    closingInventoryBookValue = closingInventoryBookValue.toSnapshot(),
    listPrice = listPrice.toSnapshot(),
    revenue = revenue.toSnapshot(),
    productionCashCost = productionCashCost.toSnapshot(),
    costOfGoodsSold = costOfGoodsSold.toSnapshot(),
    inventoryWriteDown = inventoryWriteDown.toSnapshot()
)

private fun ProductQuarterResultSnapshot.toDomain() = ProductQuarterResult(
    productId = ProductId(productId),
    productName = productName,
    segment = enumValueOf<MarketSegment>(segment),
    openingInventoryUnits = openingInventoryUnits,
    openingInventoryBookValue = openingInventoryBookValue.toDomain(),
    requestedProductionUnits = requestedProductionUnits,
    producedUnits = producedUnits,
    demandUnits = demandUnits,
    unitsSold = unitsSold,
    closingInventoryUnits = closingInventoryUnits,
    closingInventoryBookValue = closingInventoryBookValue.toDomain(),
    listPrice = listPrice.toDomain(),
    revenue = revenue.toDomain(),
    productionCashCost = productionCashCost.toDomain(),
    costOfGoodsSold = costOfGoodsSold.toDomain(),
    inventoryWriteDown = inventoryWriteDown.toDomain()
)

private fun SegmentQuarterResult.toSnapshot() = SegmentQuarterResultSnapshot(
    segment = segment.name,
    potentialBuyers = potentialBuyers,
    averageBuyerBudget = averageBuyerBudget.toSnapshot(),
    marketDemandUnits = marketDemandUnits,
    playerDemandUnits = playerDemandUnits,
    playerUnitsSold = playerUnitsSold,
    unmetDemandUnits = unmetDemandUnits,
    affordabilityIndex = affordabilityIndex,
    totalUnitsSold = totalUnitsSold,
    playerMarketShare = playerMarketShare
)

private fun SegmentQuarterResultSnapshot.toDomain() = SegmentQuarterResult(
    segment = enumValueOf<MarketSegment>(segment),
    potentialBuyers = potentialBuyers,
    averageBuyerBudget = averageBuyerBudget.toDomain(),
    marketDemandUnits = marketDemandUnits,
    playerDemandUnits = playerDemandUnits,
    playerUnitsSold = playerUnitsSold,
    unmetDemandUnits = unmetDemandUnits,
    affordabilityIndex = affordabilityIndex,
    totalUnitsSold = totalUnitsSold,
    playerMarketShare = playerMarketShare
)

private fun CompetitorQuarterResult.toSnapshot() = CompetitorQuarterResultSnapshot(
    companyId = companyId.value,
    companyName = companyName,
    openingCash = openingCash.toSnapshot(),
    closingCash = closingCash.toSnapshot(),
    revenue = revenue.toSnapshot(),
    operatingProfit = operatingProfit.toSnapshot(),
    netCashFlow = netCashFlow.toSnapshot(),
    productionCapacityUnits = productionCapacityUnits,
    requestedProductionUnits = requestedProductionUnits,
    unitsProduced = unitsProduced,
    unitsSold = unitsSold,
    endingInventoryUnits = endingInventoryUnits,
    marketShare = marketShare,
    marketShareBySegment = marketShareBySegment.entries.sortedBy { it.key.name }
        .map { SegmentValueSnapshot(it.key.name, it.value) },
    status = status.name,
    ownedProductionCapacityUnits = ownedProductionCapacityUnits,
    contractedProductionCapacityUnits = contractedProductionCapacityUnits,
    unitsProducedInOwnedFacilities = unitsProducedInOwnedFacilities,
    unitsProducedByContractors = unitsProducedByContractors,
    researchAndDevelopmentSpend = researchAndDevelopmentSpend.toSnapshot(),
    capitalInvestmentSpend = capitalInvestmentSpend.toSnapshot(),
    loanProceeds = loanProceeds.toSnapshot(),
    loanPrincipalRepaid = loanPrincipalRepaid.toSnapshot(),
    interestExpense = interestExpense.toSnapshot(),
    closingDebt = closingDebt.toSnapshot()
)

private fun CompetitorQuarterResultSnapshot.toDomain() = CompetitorQuarterResult(
    companyId = CompanyId(companyId),
    companyName = companyName,
    openingCash = openingCash.toDomain(),
    closingCash = closingCash.toDomain(),
    revenue = revenue.toDomain(),
    operatingProfit = operatingProfit.toDomain(),
    netCashFlow = netCashFlow.toDomain(),
    productionCapacityUnits = productionCapacityUnits,
    requestedProductionUnits = requestedProductionUnits,
    unitsProduced = unitsProduced,
    unitsSold = unitsSold,
    endingInventoryUnits = endingInventoryUnits,
    marketShare = marketShare,
    marketShareBySegment = marketShareBySegment.associate {
        enumValueOf<MarketSegment>(it.key) to it.value
    },
    status = enumValueOf<CompanyStatus>(status),
    ownedProductionCapacityUnits = ownedProductionCapacityUnits,
    contractedProductionCapacityUnits = contractedProductionCapacityUnits,
    unitsProducedInOwnedFacilities = unitsProducedInOwnedFacilities,
    unitsProducedByContractors = unitsProducedByContractors,
    researchAndDevelopmentSpend = researchAndDevelopmentSpend?.toDomain()
        ?: Money.zero(openingCash.toDomain().currency),
    capitalInvestmentSpend = capitalInvestmentSpend?.toDomain()
        ?: Money.zero(openingCash.toDomain().currency),
    loanProceeds = loanProceeds?.toDomain()
        ?: Money.zero(openingCash.toDomain().currency),
    loanPrincipalRepaid = loanPrincipalRepaid?.toDomain()
        ?: Money.zero(openingCash.toDomain().currency),
    interestExpense = interestExpense?.toDomain()
        ?: Money.zero(openingCash.toDomain().currency),
    closingDebt = closingDebt?.toDomain()
        ?: Money.zero(openingCash.toDomain().currency)
)

