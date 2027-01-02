package com.jaroapps.automotivetycoon.feature.market.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AiCompetitorManagementPolicy
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.affordabilityMultiplier
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.offerAttractiveness
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.toMajorUnits
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.weightedLongAllocation
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

enum class MarketForecastBasis {
    APPROVED_PLAN,
    DIRECTOR_PROPOSAL,
    CURRENT_PORTFOLIO
}

data class MarketForecastSegmentInsight(
    val segment: MarketSegment,
    val estimatedMarketDemandUnits: Long,
    val marketDemandLowUnits: Long,
    val marketDemandHighUnits: Long,
    val estimatedPlayerDemandUnits: Long,
    val playerDemandLowUnits: Long,
    val playerDemandHighUnits: Long,
    val playerProductionUnits: Long,
    val playerOpeningInventoryUnits: Long,
    val estimatedPlayerSalesUnits: Long,
    val playerSalesLowUnits: Long,
    val playerSalesHighUnits: Long,
    val expectedClosingInventoryUnits: Long,
    val unservedPlayerDemandUnits: Long,
    val excessPlayerSupplyUnits: Long,
    val estimatedPlayerMarketShare: Double
)

data class MarketForecastSnapshot(
    val period: GameCalendar,
    val basis: MarketForecastBasis,
    val researchLevel: MarketResearchLevel,
    val forecastAccuracy: Double,
    val uncertaintyFraction: Double,
    val researchCost: Money,
    val estimatedMarketDemandUnits: Long,
    val estimatedPlayerDemandUnits: Long,
    val estimatedPlayerSalesUnits: Long,
    val playerProductionUnits: Long,
    val playerOpeningInventoryUnits: Long,
    val expectedClosingInventoryUnits: Long,
    val estimatedPlayerRevenue: Money,
    val segments: List<MarketForecastSegmentInsight>
)

/**
 * Builds a planning-phase market forecast using the same demand, affordability,
 * offer-attractiveness and weighted-allocation helpers as quarter resolution.
 *
 * Research accuracy changes only the displayed uncertainty band. It does not
 * alter expected demand, product attractiveness, AI decisions or quarter results.
 * The estimate holds today's market state constant and excludes future market
 * shocks, production cash limits and unexpected events.
 */
object MarketResearchForecastFactory {

    fun create(
        state: GameState,
        planningSession: ManagementPlanningSession? = null
    ): MarketForecastSnapshot? {
        if (state.phase != GamePhase.PLANNING) return null
        val playerCompany = state.companies[state.playerCompanyId] ?: return null
        if (playerCompany.status != CompanyStatus.ACTIVE) return null

        val session = planningSession?.takeIf {
            it.gameSaveId == state.saveId && it.period == state.calendar
        }
        val quarterlyReview = session?.quarterly
        val selectedOrders = quarterlyReview?.approvedDecisions
            ?: quarterlyReview?.proposal?.proposedDecisions
        val basis = when {
            quarterlyReview?.approvedDecisions != null -> MarketForecastBasis.APPROVED_PLAN
            quarterlyReview?.proposal?.proposedDecisions != null -> MarketForecastBasis.DIRECTOR_PROPOSAL
            else -> MarketForecastBasis.CURRENT_PORTFOLIO
        }
        val playerOrders = selectedOrders ?: defaultOrders(state)
        val researchLevel = playerOrders.marketResearchLevel
        val capacityProfiles = state.companies.values
            .filter { it.status == CompanyStatus.ACTIVE }
            .associate { company ->
                company.id to state.productionCapacityFor(company.id, state.calendar)
            }

        val competitorOrders = state.companies.values
            .filter { it.id != state.playerCompanyId && it.status == CompanyStatus.ACTIVE }
            .associate { company ->
                company.id to AiCompetitorManagementPolicy.approvedPlan(state, company.id).quarterOrders
            }

        val projectedProducts = state.products.mapValues { (productId, product) ->
            if (product.status != ProductStatus.ACTIVE) {
                product
            } else {
                val ownerId = state.brands[product.brandId]?.companyId
                val orders = when (ownerId) {
                    state.playerCompanyId -> playerOrders
                    else -> ownerId?.let(competitorOrders::get)
                }
                val order = orders?.productOrders?.get(productId)
                product.copy(
                    listPrice = order?.plannedListPrice ?: product.listPrice,
                    modelAgeQuarters = (product.modelAgeQuarters + 1).coerceAtMost(240)
                )
            }
        }
        val projectedState = state.copy(products = projectedProducts)
        val activeOffers = projectedProducts.values
            .filter { product ->
                if (product.status != ProductStatus.ACTIVE) return@filter false
                val owner = state.brands[product.brandId]?.companyId?.let(state.companies::get)
                owner?.status == CompanyStatus.ACTIVE
            }
            .sortedBy { it.id.value }

        val playerProducts = activeOffers.filter { product ->
            state.brands[product.brandId]?.companyId == state.playerCompanyId
        }
        val playerCapacity = capacityProfiles[state.playerCompanyId]?.totalCapacityUnits ?: 0L
        val producedByProduct = estimatePlayerProduction(
            playerProducts = playerProducts,
            playerOrders = playerOrders,
            productionCapacity = playerCapacity
        )

        val segments = MarketSegment.entries.map { segment ->
            val marketSegment = state.market.segments.getValue(segment)
            val offers = activeOffers.filter { it.targetSegment == segment }
            val averageOfferPrice = capacityWeightedAveragePrice(
                products = offers,
                state = state,
                capacityProfiles = capacityProfiles
            )
            val affordability = affordabilityMultiplier(
                priceSensitivity = marketSegment.priceSensitivity,
                averageOfferPriceMajorUnits = averageOfferPrice,
                averageBuyerBudgetMajorUnits = marketSegment.averageBuyerBudget.toMajorUnits()
            )
            val estimatedDemand = (
                marketSegment.potentialBuyers.toDouble() * affordability
            ).roundToLong().coerceIn(0L, marketSegment.potentialBuyers)
            val uncertainty = (1.0 - researchLevel.forecastAccuracy) * 0.5
            val (demandLow, demandHigh) = range(
                value = estimatedDemand,
                maximum = marketSegment.potentialBuyers,
                uncertainty = uncertainty
            )
            val attractiveness = offers.map { product ->
                product.id.value to offerAttractiveness(product, projectedState, segment)
            }
            val demandByProduct = weightedLongAllocation(estimatedDemand, attractiveness)
            val lowDemandByProduct = weightedLongAllocation(demandLow, attractiveness)
            val highDemandByProduct = weightedLongAllocation(demandHigh, attractiveness)
            val ownOffers = offers.filter { product ->
                state.brands[product.brandId]?.companyId == state.playerCompanyId
            }

            var playerDemand = 0L
            var playerDemandLow = 0L
            var playerDemandHigh = 0L
            var playerProduction = 0L
            var playerOpeningInventory = 0L
            var playerSales = 0L
            var playerSalesLow = 0L
            var playerSalesHigh = 0L
            var expectedClosingInventory = 0L
            var expectedRevenue = Money.zero(state.baseCurrency)

            ownOffers.forEach { product ->
                val demand = demandByProduct[product.id.value] ?: 0L
                val lowDemand = lowDemandByProduct[product.id.value] ?: 0L
                val highDemand = highDemandByProduct[product.id.value] ?: 0L
                val produced = producedByProduct[product.id] ?: 0L
                val available = Math.addExact(product.inventoryUnits, produced)
                val sold = minOf(demand, available)
                val soldLow = minOf(lowDemand, available)
                val soldHigh = minOf(highDemand, available)

                playerDemand = Math.addExact(playerDemand, demand)
                playerDemandLow = Math.addExact(playerDemandLow, lowDemand)
                playerDemandHigh = Math.addExact(playerDemandHigh, highDemand)
                playerProduction = Math.addExact(playerProduction, produced)
                playerOpeningInventory = Math.addExact(playerOpeningInventory, product.inventoryUnits)
                playerSales = Math.addExact(playerSales, sold)
                playerSalesLow = Math.addExact(playerSalesLow, soldLow)
                playerSalesHigh = Math.addExact(playerSalesHigh, soldHigh)
                expectedClosingInventory = Math.addExact(expectedClosingInventory, available - sold)
                expectedRevenue += product.listPrice * sold
            }

            val availableSupply = Math.addExact(playerProduction, playerOpeningInventory)
            MarketForecastSegmentInsight(
                segment = segment,
                estimatedMarketDemandUnits = estimatedDemand,
                marketDemandLowUnits = demandLow,
                marketDemandHighUnits = demandHigh,
                estimatedPlayerDemandUnits = playerDemand,
                playerDemandLowUnits = playerDemandLow,
                playerDemandHighUnits = playerDemandHigh,
                playerProductionUnits = playerProduction,
                playerOpeningInventoryUnits = playerOpeningInventory,
                estimatedPlayerSalesUnits = playerSales,
                playerSalesLowUnits = playerSalesLow,
                playerSalesHighUnits = playerSalesHigh,
                expectedClosingInventoryUnits = expectedClosingInventory,
                unservedPlayerDemandUnits = (playerDemand - availableSupply).coerceAtLeast(0L),
                excessPlayerSupplyUnits = (availableSupply - playerDemand).coerceAtLeast(0L),
                estimatedPlayerMarketShare = if (estimatedDemand == 0L) 0.0
                    else (playerDemand.toDouble() / estimatedDemand).coerceIn(0.0, 1.0)
            )
        }

        return MarketForecastSnapshot(
            period = state.calendar,
            basis = basis,
            researchLevel = researchLevel,
            forecastAccuracy = researchLevel.forecastAccuracy,
            uncertaintyFraction = (1.0 - researchLevel.forecastAccuracy) * 0.5,
            researchCost = researchLevel.quarterlyCost(state.baseCurrency),
            estimatedMarketDemandUnits = segments.sumOf { it.estimatedMarketDemandUnits },
            estimatedPlayerDemandUnits = segments.sumOf { it.estimatedPlayerDemandUnits },
            estimatedPlayerSalesUnits = segments.sumOf { it.estimatedPlayerSalesUnits },
            playerProductionUnits = segments.sumOf { it.playerProductionUnits },
            playerOpeningInventoryUnits = segments.sumOf { it.playerOpeningInventoryUnits },
            expectedClosingInventoryUnits = segments.sumOf { it.expectedClosingInventoryUnits },
            estimatedPlayerRevenue = segments.fold(Money.zero(state.baseCurrency)) { total, item ->
                total + playerRevenueForSegment(item.segment, playerProducts, producedByProduct, item, projectedProducts)
            },
            segments = segments
        )
    }

    private fun defaultOrders(state: GameState): QuarterOrders {
        val company = requireNotNull(state.companies[state.playerCompanyId])
        val products = company.productIds
            .mapNotNull(state.products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        val capacity = state.productionCapacityFor(company.id, state.calendar).totalCapacityUnits
        val defaultTotal = capacity - capacity / 4L
        val base = if (products.isEmpty()) 0L else defaultTotal / products.size
        var remainder = if (products.isEmpty()) 0L else defaultTotal % products.size
        return QuarterOrders(
            productOrders = products.associate { product ->
                val target = base + if (remainder > 0L) 1L else 0L
                if (remainder > 0L) remainder--
                product.id to com.jaroapps.automotivetycoon.feature.quarter.domain.model.ProductQuarterOrder(
                    plannedListPrice = product.listPrice,
                    targetProductionUnits = target
                )
            },
            marketResearchLevel = MarketResearchLevel.NONE
        )
    }

    private fun estimatePlayerProduction(
        playerProducts: List<com.jaroapps.automotivetycoon.core.domain.model.VehicleModel>,
        playerOrders: QuarterOrders,
        productionCapacity: Long
    ): Map<com.jaroapps.automotivetycoon.core.domain.model.ProductId, Long> {
        var remainingCapacity = productionCapacity.coerceAtLeast(0L)
        return buildMap {
            playerProducts.sortedBy { it.id.value }.forEach { product ->
                val requested = playerOrders.productOrders[product.id]?.targetProductionUnits ?: 0L
                val produced = minOf(requested, remainingCapacity)
                put(product.id, produced)
                remainingCapacity -= produced
            }
        }
    }

    private fun capacityWeightedAveragePrice(
        products: List<com.jaroapps.automotivetycoon.core.domain.model.VehicleModel>,
        state: GameState,
        capacityProfiles: Map<CompanyId, com.jaroapps.automotivetycoon.core.domain.model.ProductionCapacityBreakdown>
    ): Double {
        if (products.isEmpty()) return 0.0
        val countsByOwner = products.groupingBy { product ->
            state.brands[product.brandId]?.companyId
        }.eachCount()
        var weightedPrice = 0.0
        var totalCapacity = 0.0
        products.forEach { product ->
            val ownerId = state.brands[product.brandId]?.companyId
            val divisor = (countsByOwner[ownerId] ?: 1).coerceAtLeast(1)
            val weight = (
                (ownerId?.let(capacityProfiles::get)?.totalCapacityUnits ?: 0L).toDouble() / divisor
            ).coerceAtLeast(1.0)
            weightedPrice += product.listPrice.toMajorUnits() * weight
            totalCapacity += weight
        }
        return if (totalCapacity <= 0.0) 0.0 else weightedPrice / totalCapacity
    }

    private fun range(value: Long, maximum: Long, uncertainty: Double): Pair<Long, Long> {
        val low = floor(value.toDouble() * (1.0 - uncertainty))
            .toLong().coerceIn(0L, maximum)
        val high = ceil(value.toDouble() * (1.0 + uncertainty))
            .toLong().coerceIn(value, maximum)
        return low to high
    }

    private fun playerRevenueForSegment(
        segment: MarketSegment,
        playerProducts: List<com.jaroapps.automotivetycoon.core.domain.model.VehicleModel>,
        producedByProduct: Map<com.jaroapps.automotivetycoon.core.domain.model.ProductId, Long>,
        insight: MarketForecastSegmentInsight,
        projectedProducts: Map<com.jaroapps.automotivetycoon.core.domain.model.ProductId, com.jaroapps.automotivetycoon.core.domain.model.VehicleModel>
    ): Money {
        val currency = playerProducts.firstOrNull()?.listPrice?.currency
            ?: projectedProducts.values.first().listPrice.currency
        return playerProducts.filter { it.targetSegment == segment }.fold(Money.zero(currency)) { total, original ->
            val product = projectedProducts[original.id] ?: original
            val available = Math.addExact(original.inventoryUnits, producedByProduct[original.id] ?: 0L)
            val demand = insight.estimatedPlayerDemandUnits
            val segmentSupply = insight.playerProductionUnits + insight.playerOpeningInventoryUnits
            val sold = if (segmentSupply == 0L) 0L else {
                val productShare = if (segmentSupply == available) 1.0 else available.toDouble() / segmentSupply
                minOf(available, (demand.toDouble() * productShare).roundToLong())
            }
            total + product.listPrice * sold
        }
    }
}
