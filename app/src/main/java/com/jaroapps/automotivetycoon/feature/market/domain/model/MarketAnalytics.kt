package com.jaroapps.automotivetycoon.feature.market.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport

data class MarketAnalyticsSnapshot(
    val currentPeriod: GameCalendar,
    val currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode,
    val cyclePhase: String,
    val purchasingPowerIndex: Double,
    val inputCostIndex: Double,
    val annualInterestRateBasisPoints: Int,
    val volatilityIndex: Double,
    val lastCompletedPeriod: GameCalendar?,
    val segments: List<MarketSegmentInsight>,
    val companies: List<CompanyMarketInsight>,
    val products: List<ProductMarketInsight>,
    val history: List<MarketHistoryPoint>,
    val forecast: MarketForecastSnapshot? = null,
    val competitorDevelopmentProjects: List<MarketDevelopmentProjectInsight> = emptyList()
)

data class MarketSegmentInsight(
    val segment: MarketSegment,
    val potentialBuyers: Long,
    val averageBuyerBudget: Money,
    val preferenceIndex: Double,
    val priceSensitivity: Double,
    val lastMarketDemand: Long,
    val lastIndustrySales: Long,
    val lastPlayerSales: Long,
    val lastPlayerShare: Double,
    val lastAffordabilityIndex: Double
)

data class CompanyMarketInsight(
    val companyId: CompanyId,
    val companyName: String,
    val isPlayer: Boolean,
    val status: CompanyStatus,
    val unitsProduced: Long,
    val unitsSold: Long,
    val revenue: Money,
    val marketShare: Double,
    val marketShareBySegment: Map<MarketSegment, Double>,
    val researchAndDevelopmentSpend: Money = Money.zero(revenue.currency)
)

data class MarketDevelopmentProjectInsight(
    val companyId: CompanyId,
    val companyName: String,
    val brandName: String,
    val modelName: String,
    val targetSegment: MarketSegment,
    val status: VehicleDevelopmentStatus,
    val durationQuarters: Int,
    val quartersCompleted: Int,
    val amountPaid: Money,
    val totalBudget: Money
)

data class ProductMarketInsight(
    val productId: ProductId,
    val productName: String,
    val brandName: String,
    val companyName: String,
    val isPlayer: Boolean,
    val segment: MarketSegment,
    val status: ProductStatus,
    val listPrice: Money,
    val qualityIndex: Double,
    val inventoryUnits: Long,
    val brandAwareness: Double,
    val brandReputation: Double
)

data class MarketHistoryPoint(
    val period: GameCalendar,
    val playerUnitsSold: Long,
    val industryUnitsSold: Long,
    val playerShare: Double,
    val companyShares: List<MarketHistoryShare>
)

data class MarketHistoryShare(
    val companyId: CompanyId,
    val companyName: String,
    val isPlayer: Boolean,
    val unitsSold: Long,
    val share: Double
)

/**
 * Builds a consistent market view from the live world and the persisted report history.
 * Live market conditions are intentionally kept separate from realized results of the
 * last completed quarter so the UI never presents a forecast as an actual result.
 */
object MarketAnalyticsFactory {
    const val HISTORY_LIMIT = 8

    fun create(
        state: GameState,
        reportHistory: List<QuarterReport>,
        planningSession: ManagementPlanningSession? = null
    ): MarketAnalyticsSnapshot {
        val reports = reportHistory
            .asSequence()
            .filter { it.saveId == state.saveId }
            .sortedWith(compareBy<QuarterReport> { it.period.year }.thenBy { it.period.quarter })
            .toList()
        val latest = reports.lastOrNull()
        val competitorResults = latest?.competitors.orEmpty().associateBy { it.companyId }
        val segmentResults = latest?.segments.orEmpty().associateBy { it.segment }

        val companies = state.companies.values
            .sortedWith(
                compareBy<com.jaroapps.automotivetycoon.core.domain.model.Company> {
                    if (it.id == state.playerCompanyId) 0 else 1
                }.thenBy { it.name }
            )
            .map { company ->
                if (company.id == state.playerCompanyId) {
                    CompanyMarketInsight(
                        companyId = company.id,
                        companyName = company.name,
                        isPlayer = true,
                        status = company.status,
                        unitsProduced = latest?.unitsProduced ?: 0L,
                        unitsSold = latest?.unitsSold ?: 0L,
                        revenue = latest?.revenue ?: Money.zero(state.baseCurrency),
                        marketShare = latest?.playerMarketShare ?: 0.0,
                        marketShareBySegment = MarketSegment.entries.associateWith { segment ->
                            segmentResults[segment]?.playerMarketShare ?: 0.0
                        },
                        researchAndDevelopmentSpend = latest?.researchAndDevelopmentSpend
                            ?: Money.zero(state.baseCurrency)
                    )
                } else {
                    val result = competitorResults[company.id]
                    CompanyMarketInsight(
                        companyId = company.id,
                        companyName = company.name,
                        isPlayer = false,
                        status = company.status,
                        unitsProduced = result?.unitsProduced ?: 0L,
                        unitsSold = result?.unitsSold ?: 0L,
                        revenue = result?.revenue ?: Money.zero(state.baseCurrency),
                        marketShare = result?.marketShare ?: 0.0,
                        marketShareBySegment = result?.marketShareBySegment
                            ?: MarketSegment.entries.associateWith { 0.0 },
                        researchAndDevelopmentSpend = result?.researchAndDevelopmentSpend
                            ?: Money.zero(state.baseCurrency)
                    )
                }
            }

        val products = state.products.values.mapNotNull { product ->
            val brand = state.brands[product.brandId] ?: return@mapNotNull null
            val company = state.companies[brand.companyId] ?: return@mapNotNull null
            ProductMarketInsight(
                productId = product.id,
                productName = product.name,
                brandName = brand.name,
                companyName = company.name,
                isPlayer = company.id == state.playerCompanyId,
                segment = product.targetSegment,
                status = product.status,
                listPrice = product.listPrice,
                qualityIndex = product.qualityIndex,
                inventoryUnits = product.inventoryUnits,
                brandAwareness = brand.awareness,
                brandReputation = brand.reputation
            )
        }.sortedWith(
            compareBy<ProductMarketInsight> { it.segment.ordinal }
                .thenBy { it.listPrice.minorUnits }
                .thenBy { it.companyName }
        )

        val developmentProjects = state.vehicleDevelopmentProjects.values
            .asSequence()
            .filter { it.companyId != state.playerCompanyId }
            .filter {
                it.status == VehicleDevelopmentStatus.IN_PROGRESS ||
                    it.status == VehicleDevelopmentStatus.PAUSED ||
                    it.status == VehicleDevelopmentStatus.COMPLETED
            }
            .mapNotNull { project ->
                val company = state.companies[project.companyId] ?: return@mapNotNull null
                val brand = state.brands[project.brandId] ?: return@mapNotNull null
                MarketDevelopmentProjectInsight(
                    companyId = company.id,
                    companyName = company.name,
                    brandName = brand.name,
                    modelName = project.modelName,
                    targetSegment = project.targetSegment,
                    status = project.status,
                    durationQuarters = project.duration.quarters,
                    quartersCompleted = project.quartersCompleted,
                    amountPaid = project.amountPaid,
                    totalBudget = project.totalBudget
                )
            }
            .sortedWith(compareBy<MarketDevelopmentProjectInsight> { it.companyName }.thenBy { it.modelName })
            .toList()

        val segments = MarketSegment.entries.map { segment ->
            val live = state.market.segments.getValue(segment)
            val actual = segmentResults[segment]
            MarketSegmentInsight(
                segment = segment,
                potentialBuyers = live.potentialBuyers,
                averageBuyerBudget = live.averageBuyerBudget,
                preferenceIndex = live.preferenceIndex,
                priceSensitivity = live.priceSensitivity,
                lastMarketDemand = actual?.marketDemandUnits ?: 0L,
                lastIndustrySales = actual?.totalUnitsSold ?: 0L,
                lastPlayerSales = actual?.playerUnitsSold ?: 0L,
                lastPlayerShare = actual?.playerMarketShare ?: 0.0,
                lastAffordabilityIndex = actual?.affordabilityIndex ?: 0.0
            )
        }

        val history = reports.takeLast(HISTORY_LIMIT).map { report ->
            val shares = buildList {
                add(
                    MarketHistoryShare(
                        companyId = state.playerCompanyId,
                        companyName = state.companies[state.playerCompanyId]?.name ?: "Player",
                        isPlayer = true,
                        unitsSold = report.unitsSold,
                        share = report.playerMarketShare
                    )
                )
                report.competitors.forEach { competitor ->
                    add(
                        MarketHistoryShare(
                            companyId = competitor.companyId,
                            companyName = competitor.companyName,
                            isPlayer = false,
                            unitsSold = competitor.unitsSold,
                            share = competitor.marketShare
                        )
                    )
                }
            }.sortedWith(
                compareByDescending<MarketHistoryShare> { it.share }
                    .thenBy { if (it.isPlayer) 0 else 1 }
                    .thenBy { it.companyName }
            )
            MarketHistoryPoint(
                period = report.period,
                playerUnitsSold = report.unitsSold,
                industryUnitsSold = report.totalIndustryUnitsSold,
                playerShare = report.playerMarketShare,
                companyShares = shares
            )
        }

        val macro = state.market.macroEconomy
        return MarketAnalyticsSnapshot(
            currentPeriod = state.calendar,
            currency = state.baseCurrency,
            cyclePhase = macro.cyclePhase.name,
            purchasingPowerIndex = macro.purchasingPowerIndex,
            inputCostIndex = macro.inputCostIndex,
            annualInterestRateBasisPoints = macro.annualInterestRateBasisPoints,
            volatilityIndex = macro.volatilityIndex,
            lastCompletedPeriod = latest?.period,
            segments = segments,
            companies = companies,
            products = products,
            history = history,
            forecast = MarketResearchForecastFactory.create(state, planningSession),
            competitorDevelopmentProjects = developmentProjects
        )
    }
}
