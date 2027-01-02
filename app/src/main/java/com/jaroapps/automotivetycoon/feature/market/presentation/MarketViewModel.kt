package com.jaroapps.automotivetycoon.feature.market.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import com.jaroapps.automotivetycoon.feature.market.domain.model.MarketAnalyticsFactory
import com.jaroapps.automotivetycoon.feature.market.domain.model.MarketForecastBasis
import com.jaroapps.automotivetycoon.feature.market.domain.model.MarketHistoryPoint
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class MarketSegmentUiItem(
    val segment: MarketSegment,
    val name: String,
    val potentialBuyers: String,
    val averageBudget: String,
    val priceSensitivity: String,
    val preference: String,
    val lastDemand: String,
    val lastSales: String,
    val playerSales: String,
    val playerShare: String,
    val playerShareFraction: Float,
    val affordability: String
)

data class MarketCompanyUiItem(
    val companyId: String,
    val name: String,
    val isPlayer: Boolean,
    val status: String,
    val unitsProduced: String,
    val unitsSold: String,
    val revenue: String,
    val marketShare: String,
    val marketShareFraction: Float,
    val segmentShares: List<Pair<String, String>>,
    val researchAndDevelopmentSpend: String,
    val capitalInvestmentSpend: String,
    val ownedCapacity: String,
    val contractedCapacity: String,
    val factoriesUnderConstruction: Int,
    val activeManufacturingContracts: Int,
    val debtOutstanding: String,
    val creditProfile: String,
    val loanProceeds: String,
    val loanPrincipalRepaid: String,
    val loanInterestExpense: String,
    val activeLoans: Int
)

data class MarketDevelopmentProjectUiItem(
    val companyName: String,
    val brandName: String,
    val modelName: String,
    val segmentName: String,
    val status: String,
    val progressLabel: String,
    val progressFraction: Float,
    val budgetLabel: String
)

data class MarketFactoryConstructionUiItem(
    val companyName: String,
    val factoryName: String,
    val location: String,
    val plannedCapacity: String,
    val quartersRemaining: Int
)

data class MarketProductUiItem(
    val productId: String,
    val name: String,
    val brandAndCompany: String,
    val segment: MarketSegment,
    val segmentName: String,
    val status: String,
    val price: String,
    val quality: String,
    val inventory: String,
    val awareness: String,
    val reputation: String,
    val isPlayer: Boolean
)

data class MarketHistoryUiPoint(
    val period: String,
    val playerShare: Float,
    val industrySales: String,
    val playerSales: String,
    val companies: List<MarketHistoryUiShare>
)

data class MarketHistoryUiShare(
    val companyId: String,
    val companyName: String,
    val share: Float,
    val shareLabel: String,
    val isPlayer: Boolean
)

data class MarketForecastSegmentUiItem(
    val name: String,
    val marketDemand: String,
    val playerDemand: String,
    val estimatedSales: String,
    val plannedSupply: String,
    val expectedClosingInventory: String,
    val estimatedShare: String,
    val alert: String
)

data class MarketForecastUi(
    val basis: String,
    val researchLevel: String,
    val accuracy: String,
    val uncertainty: String,
    val researchCost: String,
    val estimatedMarketDemand: String,
    val estimatedPlayerDemand: String,
    val estimatedPlayerSales: String,
    val playerProduction: String,
    val openingInventory: String,
    val expectedClosingInventory: String,
    val estimatedRevenue: String,
    val explanation: String,
    val segments: List<MarketForecastSegmentUiItem>
)

data class MarketUiState(    val hasActiveGame: Boolean = false,
    val companyName: String? = null,
    val periodLabel: String? = null,
    val lastCompletedPeriodLabel: String? = null,
    val cyclePhaseLabel: String = "—",
    val purchasingPower: String = "—",
    val inputCost: String = "—",
    val annualInterestRate: String = "—",
    val volatility: String = "—",
    val segments: List<MarketSegmentUiItem> = emptyList(),
    val companies: List<MarketCompanyUiItem> = emptyList(),
    val products: List<MarketProductUiItem> = emptyList(),
    val history: List<MarketHistoryUiPoint> = emptyList(),
    val forecast: MarketForecastUi? = null,
    val competitorDevelopmentProjects: List<MarketDevelopmentProjectUiItem> = emptyList(),
    val competitorFactoryProjects: List<MarketFactoryConstructionUiItem> = emptyList()
)

class MarketViewModel(
    private val gameRepository: GameRepository,
    private val quarterReportRepository: QuarterReportRepository,
    private val planningRepository: ManagementPlanningRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(MarketUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                gameRepository.currentGame,
                quarterReportRepository.reports,
                planningRepository.currentSession
            ) { game, reports, planningSession ->
                game?.let { state ->
                    val analytics = MarketAnalyticsFactory.create(state, reports, planningSession)
                    val company = state.companies[state.playerCompanyId]
                    MarketUiState(
                        hasActiveGame = true,
                        companyName = company?.name,
                        periodLabel = "${analytics.currentPeriod.year} · Q${analytics.currentPeriod.quarter}",
                        lastCompletedPeriodLabel = analytics.lastCompletedPeriod?.let {
                            "${it.year} · Q${it.quarter}"
                        },
                        cyclePhaseLabel = cycleLabel(analytics.cyclePhase),
                        purchasingPower = indexLabel(analytics.purchasingPowerIndex),
                        inputCost = indexLabel(analytics.inputCostIndex),
                        annualInterestRate = rateLabel(analytics.annualInterestRateBasisPoints),
                        volatility = "${(analytics.volatilityIndex * 100.0).toInt()}%",
                        segments = analytics.segments.map { item ->
                            MarketSegmentUiItem(
                                segment = item.segment,
                                name = segmentLabel(item.segment),
                                potentialBuyers = units(item.potentialBuyers),
                                averageBudget = money(item.averageBuyerBudget),
                                priceSensitivity = "${(item.priceSensitivity * 100.0).toInt()}%",
                                preference = "${(item.preferenceIndex * 100.0).toInt()}%",
                                lastDemand = units(item.lastMarketDemand),
                                lastSales = units(item.lastIndustrySales),
                                playerSales = units(item.lastPlayerSales),
                                playerShare = percent(item.lastPlayerShare),
                                playerShareFraction = item.lastPlayerShare.toFloat().coerceIn(0f, 1f),
                                affordability = if (analytics.lastCompletedPeriod == null) "—" else percent(item.lastAffordabilityIndex)
                            )
                        },
                        companies = analytics.companies.sortedWith(
                            compareByDescending<com.jaroapps.automotivetycoon.feature.market.domain.model.CompanyMarketInsight> { it.marketShare }
                                .thenBy { if (it.isPlayer) 0 else 1 }
                                .thenBy { it.companyName }
                        ).map { item ->
                            MarketCompanyUiItem(
                                companyId = item.companyId.value,
                                name = item.companyName,
                                isPlayer = item.isPlayer,
                                status = companyStatus(item.status),
                                unitsProduced = units(item.unitsProduced),
                                unitsSold = units(item.unitsSold),
                                revenue = money(item.revenue),
                                marketShare = percent(item.marketShare),
                                marketShareFraction = item.marketShare.toFloat().coerceIn(0f, 1f),
                                segmentShares = MarketSegment.entries.map { segment ->
                                    segmentLabel(segment) to percent(item.marketShareBySegment[segment] ?: 0.0)
                                },
                                researchAndDevelopmentSpend = money(item.researchAndDevelopmentSpend),
                                capitalInvestmentSpend = money(item.capitalInvestmentSpend),
                                ownedCapacity = units(item.ownedCapacityUnits),
                                contractedCapacity = units(item.contractedCapacityUnits),
                                factoriesUnderConstruction = item.factoriesUnderConstruction,
                                activeManufacturingContracts = item.activeManufacturingContracts,
                                debtOutstanding = money(item.debtOutstanding),
                                creditProfile = "${item.creditRating} · ${item.creditScore}",
                                loanProceeds = money(item.loanProceeds),
                                loanPrincipalRepaid = money(item.loanPrincipalRepaid),
                                loanInterestExpense = money(item.loanInterestExpense),
                                activeLoans = item.activeLoans
                            )
                        },
                        products = analytics.products.map { item ->
                            MarketProductUiItem(
                                productId = item.productId.value,
                                name = item.productName,
                                brandAndCompany = "${item.brandName} · ${item.companyName}",
                                segment = item.segment,
                                segmentName = segmentLabel(item.segment),
                                status = if (item.status == ProductStatus.ACTIVE) "В продаже" else "Снята",
                                price = money(item.listPrice),
                                quality = percent(item.qualityIndex),
                                inventory = units(item.inventoryUnits),
                                awareness = percent(item.brandAwareness),
                                reputation = percent(item.brandReputation),
                                isPlayer = item.isPlayer
                            )
                        },
                        history = analytics.history.map { item ->
                            MarketHistoryUiPoint(
                                period = "${item.period.year} Q${item.period.quarter}",
                                playerShare = item.playerShare.toFloat().coerceIn(0f, 1f),
                                industrySales = units(item.industryUnitsSold),
                                playerSales = units(item.playerUnitsSold),
                                companies = item.companyShares.map { share ->
                                    MarketHistoryUiShare(
                                        companyId = share.companyId.value,
                                        companyName = share.companyName,
                                        share = share.share.toFloat().coerceIn(0f, 1f),
                                        shareLabel = percent(share.share),
                                        isPlayer = share.isPlayer
                                    )
                                }
                            )
                        },
                        forecast = analytics.forecast?.let { forecast ->
                            MarketForecastUi(
                                basis = when (forecast.basis) {
                                    MarketForecastBasis.APPROVED_PLAN -> "По утверждённому плану"
                                    MarketForecastBasis.DIRECTOR_PROPOSAL -> "По предложению директора"
                                    MarketForecastBasis.CURRENT_PORTFOLIO -> "По текущему портфелю и базовому выпуску"
                                },
                                researchLevel = when (forecast.researchLevel.name) {
                                    "BASIC" -> "Базовое исследование"
                                    "ADVANCED" -> "Расширенное исследование"
                                    "PREMIUM" -> "Премиальное исследование"
                                    else -> "Без исследования"
                                },
                                accuracy = percent(forecast.forecastAccuracy),
                                uncertainty = "±${uncertaintyPercent(forecast.uncertaintyFraction)}",
                                researchCost = money(forecast.researchCost),
                                estimatedMarketDemand = units(forecast.estimatedMarketDemandUnits),
                                estimatedPlayerDemand = units(forecast.estimatedPlayerDemandUnits),
                                estimatedPlayerSales = units(forecast.estimatedPlayerSalesUnits),
                                playerProduction = units(forecast.playerProductionUnits),
                                openingInventory = units(forecast.playerOpeningInventoryUnits),
                                expectedClosingInventory = units(forecast.expectedClosingInventoryUnits),
                                estimatedRevenue = money(forecast.estimatedPlayerRevenue),
                                explanation = "Диапазон — ориентир игровой модели, а не гарантированный статистический интервал. Он предполагает неизменность текущих условий рынка; экономические события, изменение цен конкурентов и ограничения денежного потока могут изменить фактические выпуск и продажи.",
                                segments = forecast.segments.map { item ->
                                    val alert = when {
                                        item.unservedPlayerDemandUnits > 0L ->
                                            "Риск дефицита: ${units(item.unservedPlayerDemandUnits)} потенциальных продаж могут быть потеряны."
                                        item.excessPlayerSupplyUnits > 0L ->
                                            "Риск избыточного предложения: около ${units(item.excessPlayerSupplyUnits)} машин могут остаться на складе."
                                        else -> "Ожидаемое предложение соответствует прогнозируемому спросу."
                                    }
                                    MarketForecastSegmentUiItem(
                                        name = segmentLabel(item.segment),
                                        marketDemand = rangeLabel(item.estimatedMarketDemandUnits, item.marketDemandLowUnits, item.marketDemandHighUnits),
                                        playerDemand = rangeLabel(item.estimatedPlayerDemandUnits, item.playerDemandLowUnits, item.playerDemandHighUnits),
                                        estimatedSales = rangeLabel(item.estimatedPlayerSalesUnits, item.playerSalesLowUnits, item.playerSalesHighUnits),
                                        plannedSupply = "${units(item.playerProductionUnits)} выпуск + ${units(item.playerOpeningInventoryUnits)} запас",
                                        expectedClosingInventory = units(item.expectedClosingInventoryUnits),
                                        estimatedShare = percent(item.estimatedPlayerMarketShare),
                                        alert = alert
                                    )
                                }
                            )
                        },
                        competitorDevelopmentProjects = analytics.competitorDevelopmentProjects.map { project ->
                            MarketDevelopmentProjectUiItem(
                                companyName = project.companyName,
                                brandName = project.brandName,
                                modelName = project.modelName,
                                segmentName = segmentLabel(project.targetSegment),
                                status = when (project.status) {
                                    VehicleDevelopmentStatus.IN_PROGRESS -> "Разрабатывается"
                                    VehicleDevelopmentStatus.PAUSED -> "Приостановлен"
                                    VehicleDevelopmentStatus.COMPLETED -> "Готов к запуску"
                                    VehicleDevelopmentStatus.LAUNCHED -> "Запущен"
                                },
                                progressLabel = "Этап ${project.quartersCompleted} из ${project.durationQuarters}",
                                progressFraction = (project.quartersCompleted.toFloat() /
                                    project.durationQuarters.toFloat()).coerceIn(0f, 1f),
                                budgetLabel = "${money(project.amountPaid)} / ${money(project.totalBudget)}"
                            )
                        },
                        competitorFactoryProjects = analytics.competitorFactoryProjects.map { project ->
                            MarketFactoryConstructionUiItem(
                                companyName = project.companyName,
                                factoryName = project.factoryName,
                                location = project.location,
                                plannedCapacity = units(project.plannedCapacityUnits),
                                quartersRemaining = project.quartersRemaining
                            )
                        }
                    )
                } ?: MarketUiState()
            }.collect { _uiState.value = it }
        }
    }

    private fun money(amount: Money): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        formatter.currency = Currency.getInstance(amount.currency.name)
        formatter.maximumFractionDigits = 0
        formatter.minimumFractionDigits = 0
        return formatter.format(amount.minorUnits.toDouble() / amount.currency.minorUnitsPerMajorUnit)
    }

    private fun units(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value)

    private fun percent(value: Double): String = "${(value * 100.0).toInt()}%"

    private fun uncertaintyPercent(value: Double): String {
        val formatted = String.format(Locale.US, "%.1f", value * 100.0)
        return formatted.removeSuffix(".0") + "%"
    }

    private fun rangeLabel(estimate: Long, low: Long, high: Long): String =
        "${units(estimate)} (${units(low)}–${units(high)})"

    private fun indexLabel(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun rateLabel(value: Int): String = String.format(Locale.US, "%.2f%%", value / 100.0)

    private fun cycleLabel(value: String): String = when (value) {
        "EXPANSION" -> "Рост"
        "PEAK" -> "Пик"
        "CONTRACTION" -> "Спад"
        "TROUGH" -> "Дно цикла"
        else -> value
    }

    private fun companyStatus(value: CompanyStatus): String = when (value) {
        CompanyStatus.ACTIVE -> "Активна"
        CompanyStatus.DORMANT -> "Неактивна"
        CompanyStatus.BANKRUPT -> "Банкротство"
        CompanyStatus.ACQUIRED -> "Приобретена"
    }

    private fun segmentLabel(value: MarketSegment): String = when (value) {
        MarketSegment.ECONOMY -> "Эконом"
        MarketSegment.FAMILY -> "Семейные"
        MarketSegment.SUV -> "SUV"
        MarketSegment.SPORT -> "Спорт"
        MarketSegment.PREMIUM -> "Премиум"
    }
}
