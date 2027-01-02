package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * Deterministic, profile-led competitor policy.
 *
 * Every competitor observes the same pre-surprise market snapshot. It prices
 * toward a stable profile position, estimates its share of segment demand,
 * adjusts output for demand and stock on hand, and commits a cash-limited
 * marketing/research budget. It never consumes the game's random stream.
 */
object AiCompetitorManagementPolicy {

    private data class Strategy(
        val pricePositionBasisPoints: Long,
        val targetStockBuffer: Double,
        val marketingCashShare: Double,
        val preferredResearch: MarketResearchLevel
    )

    fun approvedPlan(
        state: GameState,
        companyId: CompanyId,
        additionalCapacityUnits: Long = 0L
    ): ApprovedManagementPlan {
        require(additionalCapacityUnits >= 0L) {
            "Additional AI production capacity cannot be negative."
        }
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
            "Only active AI companies can create orders."
        }

        val products = company.productIds
            .mapNotNull(state.products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        val strategy = strategyFor(company.strategicProfile)
        val activeCompanies = state.companies.values
            .filter { it.status == CompanyStatus.ACTIVE }
        val capacityByCompany = activeCompanies.associate { competitor ->
            competitor.id to state.productionCapacityFor(competitor.id, state.calendar).totalCapacityUnits
        }

        // Price is anchored to the profile's segment position rather than
        // compounded quarter after quarter. The 1.5% step limit avoids abrupt changes.
        val plannedPrices = products.associate { product ->
            product.id to plannedPrice(product, state, strategy)
        }
        val projection = productionProjection(
            state = state,
            company = company,
            products = products,
            strategy = strategy,
            capacityByCompany = capacityByCompany
        )
        val expectedDemandByProduct = projection.expectedDemandByProduct
        val desiredProductionByProduct = projection.desiredProductionByProduct
        val researchLevel = affordableResearchLevel(
            preferred = strategy.preferredResearch,
            cash = company.cash
        )
        val availableCapacity = saturatingAdd(
            capacityByCompany[companyId] ?: 0L,
            additionalCapacityUnits
        )
        val requestedUnits = allocateProduction(
            desiredProductionByProduct = desiredProductionByProduct,
            capacityUnits = availableCapacity
        )

        val focus = products.groupBy { it.targetSegment }
            .maxByOrNull { (segment, items) ->
                items.sumOf { expectedDemandByProduct[it.id] ?: 0L }
                    .toDouble() * state.market.segments.getValue(segment).preferenceIndex
            }?.key ?: MarketSegment.entries.maxBy {
                state.market.segments.getValue(it).preferenceIndex
            }

        val quarterlyBudgetCap = company.cash.scaleByFactor(MAX_DISCRETIONARY_CASH_SHARE)
        val researchCost = researchLevel.quarterlyCost(state.baseCurrency)
        val remainingMarketingEnvelope = (quarterlyBudgetCap - researchCost)
            .minorUnits.coerceAtLeast(0L)
        val desiredMarketing = company.cash.scaleByFactor(strategy.marketingCashShare)
        val marketingCap = Money.fromMajorUnits(MAX_MARKETING_MAJOR_UNITS, state.baseCurrency)
        val marketingTotal = Money(
            minOf(desiredMarketing.minorUnits, marketingCap.minorUnits, remainingMarketingEnvelope),
            state.baseCurrency
        )
        val marketingByBrand = allocateMarketingByBrand(
            companyBrandIds = company.brandIds,
            products = products,
            demandByProduct = expectedDemandByProduct,
            marketingTotal = marketingTotal
        )

        val orders = QuarterOrders(
            productOrders = products.associate { product ->
                product.id to ProductQuarterOrder(
                    plannedListPrice = plannedPrices.getValue(product.id),
                    targetProductionUnits = requestedUnits[product.id] ?: 0L
                )
            },
            marketingBudgetsByBrand = marketingByBrand,
            marketResearchLevel = researchLevel
        )
        val spending = orders.plannedSpending(state.baseCurrency).copy(
            researchAndDevelopment = AiVehicleDevelopmentPolicy.annualBudget(company.cash)
        )
        val quarterlyDevelopmentBudget = AiVehicleDevelopmentPolicy.quarterlyBudget(company.cash)
        val minimumCashReserve = company.cash - quarterlyBudgetCap - quarterlyDevelopmentBudget

        return ApprovedManagementPlan(
            period = state.calendar,
            annualPlan = AnnualManagementPlan(
                year = state.calendar.year,
                strategicFocus = focus,
                marketResearchLevel = researchLevel,
                annualSpendingLimits = spending,
                minimumCashReserve = minimumCashReserve
            ),
            quarterOrders = orders,
            approval = ManagementPlanApproval.aiPolicy()
        )
    }


    /**
     * Uncapped production need using the same profile pricing, demand allocation,
     * research quality and inventory buffer as the actual AI order.
     */
    internal fun projectedProductionNeed(state: GameState, companyId: CompanyId): Long {
        require(state.phase == GamePhase.PLANNING) {
            "AI production projections can only be calculated during planning."
        }
        require(companyId != state.playerCompanyId) {
            "The AI production projection cannot be requested for the player company."
        }
        val company = requireNotNull(state.companies[companyId]) {
            "AI company does not exist in this world."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "Only active AI companies can request a production projection."
        }
        val products = company.productIds.mapNotNull(state.products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        if (products.isEmpty()) return 0L
        val capacityByCompany = state.companies.values
            .filter { it.status == CompanyStatus.ACTIVE }
            .associate { competitor ->
                competitor.id to state.productionCapacityFor(competitor.id, state.calendar).totalCapacityUnits
            }
        return productionProjection(
            state = state,
            company = company,
            products = products,
            strategy = strategyFor(company.strategicProfile),
            capacityByCompany = capacityByCompany
        ).desiredProductionByProduct.values.fold(0L) { total, amount ->
            saturatingAdd(total, amount)
        }
    }

    /**
     * Estimates the gross cash contribution from additional vehicles that the
     * shared no-surprise demand projection can allocate beyond current capacity.
     */
    internal fun projectedContributionForAdditionalCapacity(
        state: GameState,
        companyId: CompanyId,
        additionalCapacityUnits: Long,
        unitCostMultiplierBasisPoints: Long
    ): Money {
        require(additionalCapacityUnits >= 0L)
        require(unitCostMultiplierBasisPoints in 1_000L..100_000L)
        val company = requireNotNull(state.companies[companyId])
        val products = company.productIds.mapNotNull(state.products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        if (products.isEmpty() || additionalCapacityUnits == 0L) {
            return Money.zero(state.baseCurrency)
        }
        val strategy = strategyFor(company.strategicProfile)
        val capacityByCompany = state.companies.values
            .filter { it.status == CompanyStatus.ACTIVE }
            .associate { competitor ->
                competitor.id to state.productionCapacityFor(competitor.id, state.calendar).totalCapacityUnits
            }
        val projection = productionProjection(
            state = state,
            company = company,
            products = products,
            strategy = strategy,
            capacityByCompany = capacityByCompany
        )
        val currentCapacity = capacityByCompany[companyId] ?: 0L
        val expandedCapacity = saturatingAdd(currentCapacity, additionalCapacityUnits)
        val currentAllocation = allocateProduction(projection.desiredProductionByProduct, currentCapacity)
        val expandedAllocation = allocateProduction(projection.desiredProductionByProduct, expandedCapacity)
        var contribution = Money.zero(state.baseCurrency)
        products.forEach { product ->
            val incrementalUnits = (
                (expandedAllocation[product.id] ?: 0L) -
                    (currentAllocation[product.id] ?: 0L)
                ).coerceAtLeast(0L)
            if (incrementalUnits == 0L) return@forEach
            val plannedProduct = product.copy(listPrice = plannedPrice(product, state, strategy))
            val variableUnitCost = plannedProduct.unitProductionCost
                .scaleByFactor(state.market.macroEconomy.inputCostIndex)
                .scaleByBasisPoints(unitCostMultiplierBasisPoints)
            val contributionPerUnit = (
                plannedProduct.listPrice.minorUnits - variableUnitCost.minorUnits
                ).coerceAtLeast(0L)
            contribution += Money(contributionPerUnit, state.baseCurrency) * incrementalUnits
        }
        return contribution
    }

    private data class ProductionProjection(
        val expectedDemandByProduct: Map<ProductId, Long>,
        val desiredProductionByProduct: Map<ProductId, Long>
    )

    private fun productionProjection(
        state: GameState,
        company: com.jaroapps.automotivetycoon.core.domain.model.Company,
        products: List<VehicleModel>,
        strategy: Strategy,
        capacityByCompany: Map<CompanyId, Long>
    ): ProductionProjection {
        val plannedPrices = products.associate { product ->
            product.id to plannedPrice(product, state, strategy)
        }
        val pricedProducts = state.products.mapValues { (productId, product) ->
            product.copy(listPrice = plannedPrices[productId] ?: product.listPrice)
        }
        val expectedDemandByProduct = estimateDemandByProduct(
            state = state.copy(products = pricedProducts),
            capacityByCompany = capacityByCompany
        )
        val researchLevel = affordableResearchLevel(
            preferred = strategy.preferredResearch,
            cash = company.cash
        )
        val uncertaintyBuffer = (1.0 - researchLevel.forecastAccuracy) * 0.15
        val desiredProductionByProduct = products.associate { product ->
            val expectedDemand = expectedDemandByProduct[product.id] ?: 0L
            val stockBufferUnits = (expectedDemand.toDouble() *
                (strategy.targetStockBuffer + uncertaintyBuffer))
                .coerceAtMost(Long.MAX_VALUE.toDouble())
                .roundToLong()
                .coerceAtLeast(0L)
            val desiredSupply = saturatingAdd(expectedDemand, stockBufferUnits)
            product.id to (desiredSupply - product.inventoryUnits).coerceAtLeast(0L)
        }
        return ProductionProjection(expectedDemandByProduct, desiredProductionByProduct)
    }

    private fun strategyFor(profile: StrategicProfile): Strategy = when (profile) {
        StrategicProfile.MASS_MARKET -> Strategy(
            pricePositionBasisPoints = 8_800L,
            targetStockBuffer = 0.045,
            marketingCashShare = 0.0055,
            preferredResearch = MarketResearchLevel.BASIC
        )
        StrategicProfile.FAMILY -> Strategy(
            pricePositionBasisPoints = 9_800L,
            targetStockBuffer = 0.075,
            marketingCashShare = 0.0045,
            preferredResearch = MarketResearchLevel.BASIC
        )
        StrategicProfile.SUV -> Strategy(
            pricePositionBasisPoints = 10_200L,
            targetStockBuffer = 0.085,
            marketingCashShare = 0.0050,
            preferredResearch = MarketResearchLevel.ADVANCED
        )
        StrategicProfile.SPORT -> Strategy(
            pricePositionBasisPoints = 12_200L,
            targetStockBuffer = 0.060,
            marketingCashShare = 0.0035,
            preferredResearch = MarketResearchLevel.ADVANCED
        )
        StrategicProfile.PREMIUM -> Strategy(
            pricePositionBasisPoints = 12_800L,
            targetStockBuffer = 0.075,
            marketingCashShare = 0.0060,
            preferredResearch = MarketResearchLevel.PREMIUM
        )
        StrategicProfile.NICHE -> Strategy(
            pricePositionBasisPoints = 13_800L,
            targetStockBuffer = 0.110,
            marketingCashShare = 0.0065,
            preferredResearch = MarketResearchLevel.PREMIUM
        )
    }

    private fun plannedPrice(
        product: VehicleModel,
        state: GameState,
        strategy: Strategy
    ): Money {
        val segment = state.market.segments.getValue(product.targetSegment)
        val referencePrice = Money.fromMajorUnits(
            product.targetSegment.economyParameters().referencePriceMajorUnits,
            state.baseCurrency
        )
        var targetPrice = referencePrice.scaleByBasisPoints(strategy.pricePositionBasisPoints)
        val targetAffordability = if (targetPrice.minorUnits <= 0L) 1.0 else {
            segment.averageBuyerBudget.minorUnits.toDouble() / targetPrice.minorUnits.toDouble()
        }
        val correctionBasisPoints = when {
            targetAffordability < 0.82 && segment.priceSensitivity >= 0.45 -> 9_700L
            targetAffordability > 1.45 && segment.priceSensitivity <= 0.55 -> 10_150L
            else -> 10_000L
        }
        targetPrice = targetPrice.scaleByBasisPoints(correctionBasisPoints)

        val minimumStep = product.listPrice.scaleByBasisPoints(MINIMUM_PRICE_STEP_BASIS_POINTS)
        val maximumStep = product.listPrice.scaleByBasisPoints(MAXIMUM_PRICE_STEP_BASIS_POINTS)
        return when {
            targetPrice > product.listPrice -> minOf(targetPrice, maximumStep)
            targetPrice < product.listPrice -> maxOf(targetPrice, minimumStep)
            else -> product.listPrice
        }
    }

    /**
     * Estimates the same no-surprise segment demand and within-segment offer
     * allocation used by the quarter engine. Competitors see only the common
     * pre-resolution market snapshot and public product/brand information.
     */
    private fun estimateDemandByProduct(
        state: GameState,
        capacityByCompany: Map<CompanyId, Long>
    ): Map<ProductId, Long> {
        val activeOffers = state.products.values.filter { product ->
            val owner = state.brands[product.brandId]?.companyId?.let(state.companies::get)
            product.status == ProductStatus.ACTIVE && owner?.status == CompanyStatus.ACTIVE
        }.sortedBy { it.id.value }
        val demandByProduct = mutableMapOf<ProductId, Long>()

        MarketSegment.entries.forEach { segment ->
            val market = state.market.segments.getValue(segment)
            val offers = activeOffers.filter { it.targetSegment == segment }
            if (offers.isEmpty()) return@forEach
            val averagePrice = capacityWeightedAveragePrice(offers, state, capacityByCompany)
            val affordability = affordabilityMultiplier(
                priceSensitivity = market.priceSensitivity,
                averageOfferPriceMajorUnits = averagePrice,
                averageBuyerBudgetMajorUnits = market.averageBuyerBudget.toMajorUnits()
            )
            val marketDemand = (market.potentialBuyers.toDouble() * affordability)
                .roundToLong().coerceIn(0L, market.potentialBuyers)
            val attractiveness = offers.map { product ->
                product.id.value to offerAttractiveness(product, state, segment)
            }
            weightedLongAllocation(marketDemand, attractiveness).forEach { (id, demand) ->
                demandByProduct[ProductId(id)] = demand
            }
        }
        return demandByProduct
    }

    private fun capacityWeightedAveragePrice(
        products: List<VehicleModel>,
        state: GameState,
        capacityByCompany: Map<CompanyId, Long>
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
            val weight = ((ownerId?.let(capacityByCompany::get) ?: 0L).toDouble() / divisor)
                .coerceAtLeast(1.0)
            weightedPrice += product.listPrice.toMajorUnits() * weight
            totalCapacity += weight
        }
        return if (totalCapacity <= 0.0) 0.0 else weightedPrice / totalCapacity
    }

    private fun allocateProduction(
        desiredProductionByProduct: Map<ProductId, Long>,
        capacityUnits: Long
    ): Map<ProductId, Long> {
        if (desiredProductionByProduct.isEmpty() || capacityUnits <= 0L) {
            return desiredProductionByProduct.keys.associateWith { 0L }
        }
        val desiredTotal = desiredProductionByProduct.values.fold(0L) { total, units ->
            saturatingAdd(total, units)
        }
        if (desiredTotal <= capacityUnits) return desiredProductionByProduct
        return weightedLongAllocation(
            total = capacityUnits,
            weights = desiredProductionByProduct.entries.sortedBy { it.key.value }.map { (id, units) ->
                id.value to units.toDouble()
            }
        ).mapKeys { ProductId(it.key) }
    }

    private fun allocateMarketingByBrand(
        companyBrandIds: Set<BrandId>,
        products: List<VehicleModel>,
        demandByProduct: Map<ProductId, Long>,
        marketingTotal: Money
    ): Map<BrandId, Money> {
        if (companyBrandIds.isEmpty()) return emptyMap()
        val weights = companyBrandIds.sortedBy { it.value }.map { brandId ->
            val demand = products.asSequence()
                .filter { it.brandId == brandId }
                .sumOf { demandByProduct[it.id] ?: 0L }
            brandId.value to if (demand > 0L) demand.toDouble() else 1.0
        }
        return weightedLongAllocation(marketingTotal.minorUnits, weights).entries.associate { (id, amount) ->
            BrandId(id) to Money(amount, marketingTotal.currency)
        }
    }

    private fun affordableResearchLevel(
        preferred: MarketResearchLevel,
        cash: Money
    ): MarketResearchLevel {
        val researchEnvelope = cash.scaleByFactor(MAX_RESEARCH_CASH_SHARE)
        val preferenceOrder = when (preferred) {
            MarketResearchLevel.NONE -> listOf(MarketResearchLevel.NONE)
            MarketResearchLevel.BASIC -> listOf(MarketResearchLevel.BASIC, MarketResearchLevel.NONE)
            MarketResearchLevel.ADVANCED -> listOf(
                MarketResearchLevel.ADVANCED,
                MarketResearchLevel.BASIC,
                MarketResearchLevel.NONE
            )
            MarketResearchLevel.PREMIUM -> listOf(
                MarketResearchLevel.PREMIUM,
                MarketResearchLevel.ADVANCED,
                MarketResearchLevel.BASIC,
                MarketResearchLevel.NONE
            )
        }
        return preferenceOrder.first { it.quarterlyCost(cash.currency) <= researchEnvelope }
    }

    private fun saturatingAdd(left: Long, right: Long): Long =
        try {
            Math.addExact(left, right)
        } catch (_: ArithmeticException) {
            Long.MAX_VALUE
        }

    private const val MINIMUM_PRICE_STEP_BASIS_POINTS = 9_850L
    private const val MAXIMUM_PRICE_STEP_BASIS_POINTS = 10_150L
    private const val MAX_DISCRETIONARY_CASH_SHARE = 0.02
    private const val MAX_RESEARCH_CASH_SHARE = 0.012
    private const val MAX_MARKETING_MAJOR_UNITS = 1_500_000L
}
