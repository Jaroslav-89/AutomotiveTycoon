package com.jaroapps.automotivetycoon.feature.market.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.feature.market.domain.model.MarketAnalyticsFactory
import com.jaroapps.automotivetycoon.feature.market.domain.model.MarketHistoryPoint
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository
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
    val segmentShares: List<Pair<String, String>>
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

data class MarketUiState(
    val hasActiveGame: Boolean = false,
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
    val history: List<MarketHistoryUiPoint> = emptyList()
)

class MarketViewModel(
    private val gameRepository: GameRepository,
    private val quarterReportRepository: QuarterReportRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(MarketUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                gameRepository.currentGame,
                quarterReportRepository.reports
            ) { game, reports ->
                game?.let { state ->
                    val analytics = MarketAnalyticsFactory.create(state, reports)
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
                                }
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
