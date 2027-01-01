package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.Brand
import com.jaroapps.automotivetycoon.core.domain.model.Company
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.EconomicCyclePhase
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Immutable one-quarter transition for the current single-player world model.
 *
 * Sequence:
 * 1. Validate the explicitly approved plan.
 * 2. Age products and apply submitted prices/production targets.
 * 3. Evolve macro conditions and segment preferences after the player has planned.
 * 4. Estimate actual demand and distribute it across available product offers.
 * 5. Constrain production by company capacity and cash, then resolve sales/inventory.
 * 6. Post operating cash flows, update brand metrics and produce the report.
 *
 * This first runtime slice deliberately rejects worlds with additional companies:
 * AI policies and competitive production/sales must be added before those worlds
 * can be resolved without inventing competitor behaviour.
 */
object QuarterResolutionEngine {

    fun resolve(
        state: GameState,
        approvedPlan: ApprovedManagementPlan,
        yearToDateSpending: ManagementSpending = ManagementSpending.zero(state.baseCurrency)
    ): QuarterResolution {
        require(state.phase == GamePhase.PLANNING) {
            "A quarter can only be resolved from the planning phase."
        }
        require(state.companies.size == 1) {
            "Competitive resolution is not available until AI company policies are implemented."
        }

        val prepared = ManagementPlanExecutor.prepareExecution(
            state = state,
            approvedPlan = approvedPlan,
            yearToDateSpending = yearToDateSpending
        )
        require(prepared.isExecutable) {
            prepared.validation.errors.joinToString(separator = "\n") { it.message }
        }
        val executable = requireNotNull(prepared.orders)
        val company = requireNotNull(state.companies[state.playerCompanyId]) {
            "Player company does not exist."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "Only an active player company can resolve a quarter."
        }

        val random = QuarterRandom(state.randomState)
        val nextMarket = advanceMarket(state.market, random)
        val submittedOrders = executable.quarterOrders
        val currency = state.baseCurrency

        // The player submits targets before this quarter's market surprise is known.
        val agedProducts = state.products.mapValues { (_, product) ->
            if (product.status == ProductStatus.ACTIVE) {
                val newAge = (product.modelAgeQuarters + 1).coerceAtMost(240)
                val order = submittedOrders.productOrders[product.id]
                product.copy(
                    listPrice = order?.plannedListPrice ?: product.listPrice,
                    modelAgeQuarters = newAge
                )
            } else {
                product
            }
        }

        val activeOffers = agedProducts.values.filter { product ->
            val owner = state.brands[product.brandId]?.companyId?.let(state.companies::get)
            product.status == ProductStatus.ACTIVE && owner?.status == CompanyStatus.ACTIVE
        }
        val demandBySegment = mutableMapOf<MarketSegment, Long>()
        val affordabilityBySegment = mutableMapOf<MarketSegment, Double>()
        val demandByProduct = mutableMapOf<ProductId, Long>()

        MarketSegment.entries.forEach { segment ->
            val marketSegment = nextMarket.segments.getValue(segment)
            val offers = activeOffers.filter { it.targetSegment == segment }
            val averageOfferPrice = capacityWeightedAveragePrice(offers, state)
            val buyerBudgetMajor = marketSegment.averageBuyerBudget.toMajorUnits()
            val affordability = affordabilityMultiplier(
                priceSensitivity = marketSegment.priceSensitivity,
                averageOfferPriceMajorUnits = averageOfferPrice,
                averageBuyerBudgetMajorUnits = buyerBudgetMajor
            )
            val surpriseAmplitude = 0.01 + nextMarket.macroEconomy.volatilityIndex * 0.08
            val surprise = 1.0 + random.nextDouble(-surpriseAmplitude, surpriseAmplitude)
            val realizedDemand = (
                marketSegment.potentialBuyers.toDouble() * affordability * surprise
            ).roundToLong().coerceIn(0L, marketSegment.potentialBuyers)

            demandBySegment[segment] = realizedDemand
            affordabilityBySegment[segment] = affordability
            val scores = offers.map { product ->
                product.id.value to offerAttractiveness(product, state, segment)
            }
            demandByProduct.putAll(
                weightedLongAllocation(realizedDemand, scores).map { (id, amount) ->
                    ProductId(id) to amount
                }
            )
        }

        val playerProductIds = company.productIds
            .mapNotNull(agedProducts::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .map { it.id }
            .sortedBy { it.value }
        val playerProducts = playerProductIds.mapNotNull(agedProducts::get)
        val marketingByBrand = submittedOrders.marketingBudgetsByBrand
        val marketingSpend = marketingByBrand.values.fold(Money.zero(currency)) { total, amount ->
            total + amount
        }
        val researchSpend = submittedOrders.marketResearchLevel.quarterlyCost(currency)
        val interestExpense = company.debt.scaleByBasisPoints(
            (nextMarket.macroEconomy.annualInterestRateBasisPoints / 4.0).roundToLong()
        )
        val fixedCosts = estimateFixedOperatingCosts(company, playerProducts, currency)
        val mandatoryBeforeProduction = marketingSpend + researchSpend + interestExpense + fixedCosts
        val productionCashAvailable = (company.cash - mandatoryBeforeProduction)
            .minorUnits.coerceAtLeast(0L)

        var remainingCapacity = company.productionCapacityUnitsPerQuarter
        var remainingProductionCash = productionCashAvailable
        var productionCashSpend = Money.zero(currency)
        val producedByProduct = mutableMapOf<ProductId, Long>()
        val productionCostByProduct = mutableMapOf<ProductId, Money>()
        val requestedByProduct = mutableMapOf<ProductId, Long>()

        playerProductIds.forEach { productId ->
            val requested = submittedOrders.productOrders[productId]?.targetProductionUnits ?: 0L
            requestedByProduct[productId] = requested
            val product = agedProducts.getValue(productId)
            val unitCost = product.unitProductionCost.scaleByFactor(
                nextMarket.macroEconomy.inputCostIndex
            )
            val affordableUnits = if (unitCost.isZero()) {
                requested
            } else {
                remainingProductionCash / unitCost.minorUnits
            }
            val produced = minOf(requested, remainingCapacity, affordableUnits)
            val cashCost = unitCost * produced
            producedByProduct[productId] = produced
            productionCostByProduct[productId] = cashCost
            productionCashSpend += cashCost
            remainingCapacity -= produced
            remainingProductionCash -= cashCost.minorUnits
        }

        val productsAfterSales = agedProducts.toMutableMap()
        val productResults = mutableListOf<ProductQuarterResult>()
        val soldByProduct = mutableMapOf<ProductId, Long>()
        val revenueByProduct = mutableMapOf<ProductId, Money>()
        var revenue = Money.zero(currency)
        var costOfGoodsSold = Money.zero(currency)
        var storageCosts = Money.zero(currency)
        var obsolescenceCosts = Money.zero(currency)

        playerProductIds.forEach { productId ->
            val product = agedProducts.getValue(productId)
            val produced = producedByProduct[productId] ?: 0L
            val available = Math.addExact(product.inventoryUnits, produced)
            val demand = demandByProduct[productId] ?: 0L
            val sold = minOf(available, demand)
            val closingInventory = available - sold
            val unitCost = product.unitProductionCost.scaleByFactor(
                nextMarket.macroEconomy.inputCostIndex
            )
            val productRevenue = product.listPrice * sold
            val productProductionCost = productionCostByProduct[productId] ?: Money.zero(currency)
            val availableBookValue = product.inventoryBookValue + productProductionCost
            val productCogs = if (available == 0L || sold == 0L) {
                Money.zero(currency)
            } else {
                availableBookValue.proportionalShare(sold, available)
            }
            val inventoryValueBeforeWriteDown = availableBookValue - productCogs
            val productStorage = inventoryValueBeforeWriteDown.scaleByBasisPoints(80L)
            val productObsolescence = inventoryValueBeforeWriteDown.scaleByBasisPoints(40L)
            val closingInventoryBookValue = inventoryValueBeforeWriteDown - productObsolescence

            productsAfterSales[productId] = product.copy(
                inventoryUnits = closingInventory,
                inventoryBookValue = closingInventoryBookValue
            )
            soldByProduct[productId] = sold
            revenueByProduct[productId] = productRevenue
            revenue += productRevenue
            costOfGoodsSold += productCogs
            storageCosts += productStorage
            obsolescenceCosts += productObsolescence
            productResults += ProductQuarterResult(
                productId = product.id,
                productName = product.name,
                segment = product.targetSegment,
                openingInventoryUnits = product.inventoryUnits,
                openingInventoryBookValue = product.inventoryBookValue,
                requestedProductionUnits = requestedByProduct[productId] ?: 0L,
                producedUnits = produced,
                demandUnits = demand,
                unitsSold = sold,
                closingInventoryUnits = closingInventory,
                closingInventoryBookValue = closingInventoryBookValue,
                listPrice = product.listPrice,
                revenue = productRevenue,
                productionCashCost = productProductionCost,
                costOfGoodsSold = productCogs,
                inventoryWriteDown = productObsolescence
            )
        }

        val operatingProfit = revenue - costOfGoodsSold - fixedCosts - marketingSpend -
            researchSpend - interestExpense - storageCosts - obsolescenceCosts
        // Inventory write-downs reduce accounting profit and inventory book value,
        // but do not represent a cash payment.
        val netCashFlow = revenue - productionCashSpend - fixedCosts - marketingSpend -
            researchSpend - interestExpense - storageCosts
        val projectedCash = company.cash + netCashFlow
        val isInsolvent = projectedCash.isNegative()
        val closingCash = if (isInsolvent) Money.zero(currency) else projectedCash

        val updatedCompany = company.copy(
            cash = closingCash,
            status = if (isInsolvent) CompanyStatus.BANKRUPT else company.status
        )
        val updatedBrands = updateBrands(
            state = state,
            products = productsAfterSales,
            soldByProduct = soldByProduct,
            demandByProduct = demandByProduct,
            marketingByBrand = marketingByBrand,
            currency = currency
        )
        val updatedCompanies = state.companies + (company.id to updatedCompany)
        val nextState = state.copy(
            randomState = random.state,
            phase = GamePhase.REPORT,
            companies = updatedCompanies,
            products = productsAfterSales,
            brands = updatedBrands,
            market = nextMarket
        )
        GameStateValidator.requireValid(nextState)

        val segmentReports = MarketSegment.entries.map { segment ->
            val demand = demandBySegment.getValue(segment)
            val playerProductIdsInSegment = playerProductIds.filter {
                productsAfterSales.getValue(it).targetSegment == segment
            }
            val playerDemand = playerProductIdsInSegment.sumOf { demandByProduct[it] ?: 0L }
            val playerSales = playerProductIdsInSegment.sumOf { soldByProduct[it] ?: 0L }
            val marketState = nextMarket.segments.getValue(segment)
            SegmentQuarterResult(
                segment = segment,
                potentialBuyers = marketState.potentialBuyers,
                averageBuyerBudget = marketState.averageBuyerBudget,
                marketDemandUnits = demand,
                playerDemandUnits = playerDemand,
                playerUnitsSold = playerSales,
                unmetDemandUnits = (playerDemand - playerSales).coerceAtLeast(0L),
                affordabilityIndex = affordabilityBySegment.getValue(segment)
            )
        }

        val actualMarketing = marketingSpend
        val actualManagementSpending = ManagementSpending(
            marketing = actualMarketing,
            marketResearch = researchSpend,
            researchAndDevelopment = Money.zero(currency),
            capitalInvestment = Money.zero(currency)
        )
        val warnings = buildList {
            add("Производственная мощность пока задана общей квотой компании; отдельные заводы и линии ещё не моделируются.")
            add("Постоянные расходы учитывают базовый отраслевой overhead; зарплаты, дилерская сеть, гарантия и налоги ещё не моделируются.")
            if (state.companies.size == 1) {
                add("В игровом мире пока нет AI-конкурентов: спрос распределяется только между моделями, зарегистрированными в этом сохранении.")
            }
            if (isInsolvent) {
                add("Компания стала неплатёжеспособной: расчётный остаток денежных средств опустился ниже нуля.")
            }
        }

        val report = QuarterReport(
            saveId = state.saveId,
            period = state.calendar,
            openingCash = company.cash,
            closingCash = closingCash,
            revenue = revenue,
            productionCashSpend = productionCashSpend,
            costOfGoodsSold = costOfGoodsSold,
            fixedOperatingCosts = fixedCosts,
            marketingSpend = marketingSpend,
            marketResearchSpend = researchSpend,
            interestExpense = interestExpense,
            storageCosts = storageCosts,
            obsolescenceCosts = obsolescenceCosts,
            operatingProfit = operatingProfit,
            netCashFlow = netCashFlow,
            productionCapacityUnits = company.productionCapacityUnitsPerQuarter,
            requestedProductionUnits = requestedByProduct.values.fold(0L) { total, value -> Math.addExact(total, value) },
            unitsProduced = producedByProduct.values.fold(0L) { total, value -> Math.addExact(total, value) },
            unitsSold = soldByProduct.values.fold(0L) { total, value -> Math.addExact(total, value) },
            endingInventoryUnits = productResults.sumOf { it.closingInventoryUnits },
            actualManagementSpending = actualManagementSpending,
            products = productResults,
            segments = segmentReports,
            warnings = warnings
        )

        return QuarterResolution(
            nextState = nextState,
            report = report,
            validation = prepared.validation
        )
    }

    private fun advanceMarket(market: com.jaroapps.automotivetycoon.core.domain.model.MarketState, random: QuarterRandom): com.jaroapps.automotivetycoon.core.domain.model.MarketState {
        val oldMacro = market.macroEconomy
        val purchasingPowerTarget = when (oldMacro.cyclePhase) {
            EconomicCyclePhase.EXPANSION -> 1.18
            EconomicCyclePhase.PEAK -> 1.08
            EconomicCyclePhase.CONTRACTION -> 0.82
            EconomicCyclePhase.TROUGH -> 0.95
        }
        val purchasingNoise = random.nextDouble(-1.0, 1.0) *
            (0.004 + oldMacro.volatilityIndex * 0.035)
        val purchasingPower = (
            oldMacro.purchasingPowerIndex +
                (purchasingPowerTarget - oldMacro.purchasingPowerIndex) * 0.035 +
                purchasingNoise
            ).coerceIn(0.58, 1.45)
        val nextPhase = when (oldMacro.cyclePhase) {
            EconomicCyclePhase.EXPANSION ->
                if (purchasingPower >= 1.12) EconomicCyclePhase.PEAK else EconomicCyclePhase.EXPANSION
            EconomicCyclePhase.PEAK ->
                if (purchasingPower <= 1.02) EconomicCyclePhase.CONTRACTION else EconomicCyclePhase.PEAK
            EconomicCyclePhase.CONTRACTION ->
                if (purchasingPower <= 0.90) EconomicCyclePhase.TROUGH else EconomicCyclePhase.CONTRACTION
            EconomicCyclePhase.TROUGH ->
                if (purchasingPower >= 0.98) EconomicCyclePhase.EXPANSION else EconomicCyclePhase.TROUGH
        }
        val inputCostTarget = when (oldMacro.cyclePhase) {
            EconomicCyclePhase.EXPANSION -> 1.05
            EconomicCyclePhase.PEAK -> 1.12
            EconomicCyclePhase.CONTRACTION -> 0.95
            EconomicCyclePhase.TROUGH -> 0.90
        }
        val inputNoise = random.nextDouble(-1.0, 1.0) *
            (0.0015 + oldMacro.volatilityIndex * 0.008)
        val inputCost = (
            oldMacro.inputCostIndex +
                (inputCostTarget - oldMacro.inputCostIndex) * 0.045 +
                inputNoise
            ).coerceIn(0.82, 1.22)

        val targets = preferenceTargets(nextPhase)
        val preferenceNoise = 0.001 + oldMacro.volatilityIndex * 0.003
        val rawPreferences = MarketSegment.entries.associateWith { segment ->
            val current = market.segments.getValue(segment).preferenceIndex
            (
                current + (targets.getValue(segment) - current) * 0.045 +
                    random.nextDouble(-preferenceNoise, preferenceNoise)
                ).coerceAtLeast(0.018)
        }
        val preferenceTotal = rawPreferences.values.sum().coerceAtLeast(0.0001)
        val normalized = rawPreferences.mapValues { it.value / preferenceTotal }
        val buyerPool = market.segments.values.fold(0L) { total, segment ->
            Math.addExact(total, segment.potentialBuyers)
        }
        val buyerCounts = weightedLongAllocation(
            buyerPool,
            MarketSegment.entries.map { it.name to normalized.getValue(it) }
        )
        val updatedSegments = MarketSegment.entries.associateWith { segment ->
            val old = market.segments.getValue(segment)
            val budgetScale = purchasingPower / oldMacro.purchasingPowerIndex
            segment to old.copy(
                potentialBuyers = buyerCounts.getValue(segment.name),
                averageBuyerBudget = old.averageBuyerBudget.scaleByFactor(budgetScale),
                preferenceIndex = normalized.getValue(segment)
            )
        }.mapValues { it.value.second }
        return market.copy(
            macroEconomy = oldMacro.copy(
                cyclePhase = nextPhase,
                purchasingPowerIndex = purchasingPower,
                inputCostIndex = inputCost
            ),
            segments = updatedSegments
        )
    }

    private fun preferenceTargets(phase: EconomicCyclePhase): Map<MarketSegment, Double> = when (phase) {
        EconomicCyclePhase.EXPANSION, EconomicCyclePhase.PEAK -> mapOf(
            MarketSegment.ECONOMY to 0.25,
            MarketSegment.FAMILY to 0.24,
            MarketSegment.SUV to 0.20,
            MarketSegment.SPORT to 0.13,
            MarketSegment.PREMIUM to 0.18
        )
        EconomicCyclePhase.CONTRACTION, EconomicCyclePhase.TROUGH -> mapOf(
            MarketSegment.ECONOMY to 0.35,
            MarketSegment.FAMILY to 0.27,
            MarketSegment.SUV to 0.19,
            MarketSegment.SPORT to 0.08,
            MarketSegment.PREMIUM to 0.11
        )
    }

    private fun capacityWeightedAveragePrice(
        products: List<VehicleModel>,
        state: GameState
    ): Double {
        if (products.isEmpty()) return 0.0
        var weightedPrice = 0.0
        var totalCapacity = 0.0
        products.forEach { product ->
            val owner = state.brands[product.brandId]?.companyId?.let(state.companies::get)
            val weight = (owner?.productionCapacityUnitsPerQuarter ?: 0L).coerceAtLeast(1L).toDouble()
            weightedPrice += product.listPrice.toMajorUnits() * weight
            totalCapacity += weight
        }
        return if (totalCapacity <= 0.0) 0.0 else weightedPrice / totalCapacity
    }

    private fun offerAttractiveness(
        product: VehicleModel,
        state: GameState,
        segment: MarketSegment
    ): Double {
        val brand = requireNotNull(state.brands[product.brandId])
        val referencePrice = segment.economyParameters().referencePriceMajorUnits.toDouble()
        val price = product.listPrice.toMajorUnits().coerceAtLeast(1.0)
        val priceFit = (referencePrice / price).coerceIn(0.42, 1.75)
        val qualityFit = 0.68 + product.qualityIndex * 0.58
        val brandFit = brandAppealMultiplier(brand, segment)
        val ageFit = modelAgeAppealMultiplier(segment, product.modelAgeQuarters)
        return (priceFit * qualityFit * brandFit * ageFit).coerceAtLeast(0.015)
    }

    private fun estimateFixedOperatingCosts(
        company: Company,
        products: List<VehicleModel>,
        currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
    ): Money {
        val overheadMultiplier = if (products.isEmpty()) 1.0 else {
            products.map { it.targetSegment.economyParameters().fixedOverheadMultiplier }.average()
        }
        val capacityOverhead = Math.multiplyExact(
            company.productionCapacityUnitsPerQuarter,
            165L
        )
        val baseMajorUnits = Math.addExact(5_800_000L, capacityOverhead)
        return Money.fromMajorUnits(baseMajorUnits, currency).scaleByFactor(overheadMultiplier)
    }

    private fun updateBrands(
        state: GameState,
        products: Map<ProductId, VehicleModel>,
        soldByProduct: Map<ProductId, Long>,
        demandByProduct: Map<ProductId, Long>,
        marketingByBrand: Map<com.jaroapps.automotivetycoon.core.domain.model.BrandId, Money>,
        currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
    ): Map<com.jaroapps.automotivetycoon.core.domain.model.BrandId, Brand> {
        val company = state.companies.getValue(state.playerCompanyId)
        return company.brandIds.associateWith { brandId ->
            val brand = state.brands.getValue(brandId)
            val brandProducts = company.productIds.mapNotNull(products::get)
                .filter { it.brandId == brandId && it.status == ProductStatus.ACTIVE }
            if (brandProducts.isEmpty()) return@associateWith brand

            val sold = brandProducts.sumOf { soldByProduct[it.id] ?: 0L }
            val demand = brandProducts.sumOf { demandByProduct[it.id] ?: 0L }
            val focus = brandProducts.groupBy { it.targetSegment }
                .mapValues { (_, items) -> items.sumOf { soldByProduct[it.id] ?: 0L } }
                .maxByOrNull { it.value }?.key ?: brandProducts.first().targetSegment
            val quality = brandProducts.map { it.qualityIndex }.average()
            val freshness = brandProducts.map {
                modelAgeAppealMultiplier(it.targetSegment, it.modelAgeQuarters)
            }.average()
            val averagePrice = brandProducts.map { it.listPrice.toMajorUnits() }.average()
            val referencePrice = brandProducts.map {
                it.targetSegment.economyParameters().referencePriceMajorUnits.toDouble()
            }.average()
            val valueFit = (1.0 - abs(averagePrice / referencePrice - 1.0) * 0.35)
                .coerceIn(0.55, 1.0)
            val fulfilment = if (demand <= 0L) 1.0 else (sold.toDouble() / demand).coerceIn(0.0, 1.0)
            val satisfactionTarget = (
                quality * 0.42 + freshness * 0.18 + valueFit * 0.18 + fulfilment * 0.22
            ).coerceIn(0.05, 0.98)
            val satisfaction = approach(brand.satisfaction, satisfactionTarget, 0.04)
            val reputationTarget = (
                quality * 0.42 + satisfaction * 0.22 + freshness * 0.16 +
                    valueFit * 0.12 + brand.awareness * 0.08
            ).coerceIn(0.05, 0.98)
            val reputation = approach(brand.reputation, reputationTarget, 0.025)
            val marketingMajor = (marketingByBrand[brandId] ?: Money.zero(currency)).toMajorUnits()
            val marketingIntensity = (marketingMajor / 1_500_000.0).coerceIn(0.0, 2.0)
            val salesVisibility = (sold / 7_000.0).coerceIn(0.0, 1.0)
            val awareness = (
                brand.awareness + marketingIntensity * 0.0030 * (1.0 - brand.awareness) +
                    salesVisibility * 0.0007 - 0.0010
                ).coerceIn(0.05, 0.98)
            val loyalty = MarketSegment.entries.associateWith { segment ->
                val target = if (segment == focus) {
                    (0.08 + satisfaction * 0.36 + reputation * 0.26 + awareness * 0.18)
                        .coerceIn(0.02, 0.95)
                } else {
                    (0.015 + awareness * 0.10).coerceIn(0.02, 0.95)
                }
                val rate = if (segment == focus) 0.025 else 0.01
                (brand.loyaltyBySegment.getValue(segment) +
                    (target - brand.loyaltyBySegment.getValue(segment)) * rate)
                    .coerceIn(0.02, 0.95)
            }
            brand.copy(
                awareness = awareness,
                reputation = reputation,
                satisfaction = satisfaction,
                loyaltyBySegment = loyalty
            )
        }
    }

    private fun approach(current: Double, target: Double, rate: Double): Double =
        (current + (target - current) * rate).coerceIn(0.0, 1.0)

    private fun Money.toMajorUnits(): Double =
        minorUnits.toDouble() / currency.minorUnitsPerMajorUnit
}
