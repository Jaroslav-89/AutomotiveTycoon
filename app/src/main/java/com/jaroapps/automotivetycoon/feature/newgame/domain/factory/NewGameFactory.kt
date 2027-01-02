package com.jaroapps.automotivetycoon.feature.newgame.domain.factory

import com.jaroapps.automotivetycoon.core.domain.model.Brand
import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.Company
import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement
import com.jaroapps.automotivetycoon.core.domain.model.Director
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.DirectorId
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacility
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityId
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityStatus
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLine
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineId
import com.jaroapps.automotivetycoon.core.domain.model.EconomicCyclePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.MacroEconomicState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.ManufacturingContractId
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegmentState
import com.jaroapps.automotivetycoon.core.domain.model.MarketState
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.PlayerStartScenario
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.initialSegmentProfile
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToLong

/**
 * Builds the initial world as a pure, reproducible domain operation.
 *
 * The player company starts with one brand and one product. Four deterministic
 * AI competitors populate the initial market. The selected player scenario decides
 * whether the player starts with outsourced capacity or owned production assets;
 * AI competitors retain their established factory and line setup.
 */
class NewGameFactory {

    fun create(config: NewGameConfig): GameState {
        val currency = config.currency
        val playerCompanyId = CompanyId("player-company-${config.worldSeed}")
        val playerBrandId = BrandId("player-brand-${config.worldSeed}")
        val playerProductId = ProductId("player-product-${config.worldSeed}")
        // Keep the full director roster in the world so the player can change
        // management style later without inventing a director that does not exist.
        val directors = DirectorArchetype.entries.associate { archetype ->
            val id = directorId(config.worldSeed, archetype)
            id to Director(
                id = id,
                name = archetype.displayName,
                archetype = archetype
            )
        }
        val assignedDirectorId = config.directorArchetype?.let { archetype ->
            directorId(config.worldSeed, archetype)
        }

        val strategy = strategyProfile(config.strategicProfile)
        val segmentProfile = initialSegmentProfile(config.targetSegment)
        val referencePrice = Money.fromMajorUnits(segmentProfile.referencePriceMajorUnits, currency)
        val listPrice = multiplyMoney(referencePrice, strategy.priceMultiplier)
        // The prototype defines productionCostRatio against the actual offer price,
        // not against the segment's reference price.
        val unitCost = multiplyMoney(listPrice, strategy.productionCostRatio)

        val brand = Brand(
            id = playerBrandId,
            companyId = playerCompanyId,
            name = config.brandName.trim(),
            awareness = INITIAL_BRAND_AWARENESS,
            reputation = (0.48 + strategy.quality * 0.22).coerceIn(0.05, 0.95),
            satisfaction = (0.50 + strategy.quality * 0.20).coerceIn(0.05, 0.95),
            loyaltyBySegment = MarketSegment.entries.associateWith { segment ->
                if (segment == config.targetSegment) {
                    (0.15 + INITIAL_BRAND_AWARENESS * 0.10).coerceIn(0.02, 0.95)
                } else {
                    (0.03 + INITIAL_BRAND_AWARENESS * 0.04).coerceIn(0.02, 0.95)
                }
            }
        )

        val product = VehicleModel(
            id = playerProductId,
            brandId = playerBrandId,
            name = "${config.brandName.trim()} One",
            targetSegment = config.targetSegment,
            listPrice = listPrice,
            unitProductionCost = unitCost,
            qualityIndex = strategy.quality
        )

        val company = Company(
            id = playerCompanyId,
            name = config.companyName.trim(),
            foundingYear = config.startingYear,
            strategicProfile = config.strategicProfile,
            cash = Money.fromMajorUnits(
                config.initialCapitalMajorUnits - config.startScenario.initialSigningFeeMajorUnits,
                currency
            ),
            debt = Money.zero(currency),
            brandIds = setOf(playerBrandId),
            productIds = setOf(playerProductId),
            directorId = assignedDirectorId,
            productionCapacityUnitsPerQuarter = startingProductionCapacity(
                config.startScenario,
                strategy.capacityMultiplier
            )
        )

        val playerProductionAssets = if (company.productionCapacityUnitsPerQuarter > 0L) {
            starterProductionAssets(company, currency)
        } else {
            null
        }
        val playerManufacturingContract = initialManufacturingContract(
            config.startScenario,
            company.id,
            currency,
            GameCalendar(config.startingYear, 1)
        )
        val aiCompanies = mutableMapOf<CompanyId, Company>()
        val aiBrands = mutableMapOf<BrandId, Brand>()
        val aiProducts = mutableMapOf<ProductId, VehicleModel>()
        val aiFacilities = mutableMapOf<FactoryFacilityId, FactoryFacility>()
        val aiLines = mutableMapOf<ProductionLineId, ProductionLine>()
        AI_COMPETITOR_TEMPLATES.forEachIndexed { index, template ->
            val suffix = (index + 1).toString()
            val companyId = CompanyId("ai-company-${config.worldSeed}-" + suffix)
            val brandId = BrandId("ai-brand-${config.worldSeed}-" + suffix)
            val productId = ProductId("ai-product-${config.worldSeed}-" + suffix)
            val parameters = strategyProfile(template.profile)
            val marketProfile = initialSegmentProfile(template.segment)
            val competitorReferencePrice = Money.fromMajorUnits(marketProfile.referencePriceMajorUnits, currency)
            val competitorListPrice = multiplyMoney(competitorReferencePrice, parameters.priceMultiplier)
            val competitorBrand = Brand(
                id = brandId,
                companyId = companyId,
                name = template.brandName,
                awareness = 0.31 + index * 0.035,
                reputation = (0.43 + parameters.quality * 0.18).coerceIn(0.05, 0.95),
                satisfaction = (0.45 + parameters.quality * 0.16).coerceIn(0.05, 0.95),
                loyaltyBySegment = MarketSegment.entries.associateWith { segment ->
                    if (segment == template.segment) 0.16 + index * 0.015 else 0.035
                }
            )
            val competitorProduct = VehicleModel(
                id = productId,
                brandId = brandId,
                name = template.brandName + " " + template.modelName,
                targetSegment = template.segment,
                listPrice = competitorListPrice,
                unitProductionCost = multiplyMoney(competitorListPrice, parameters.productionCostRatio),
                qualityIndex = parameters.quality
            )
            val competitorCompany = Company(
                id = companyId,
                name = template.companyName,
                foundingYear = (config.startingYear - 5 - index).coerceAtLeast(1),
                strategicProfile = template.profile,
                cash = Money.fromMajorUnits(115_000_000L + index.toLong() * 20_000_000L, currency),
                debt = Money.zero(currency),
                brandIds = setOf(brandId),
                productIds = setOf(productId),
                productionCapacityUnitsPerQuarter =
                    (STARTING_CAPACITY_UNITS * template.capacityMultiplier).roundToLong()
                        .coerceAtLeast(MINIMUM_STARTING_CAPACITY_UNITS)
            )
            aiCompanies[companyId] = competitorCompany
            aiBrands[brandId] = competitorBrand
            aiProducts[productId] = competitorProduct
            val productionAssets = starterProductionAssets(competitorCompany, currency)
            aiFacilities[productionAssets.first.id] = productionAssets.first
            aiLines[productionAssets.second.id] = productionAssets.second
        }

        val state = GameState(
            schemaVersion = 1,
            saveId = "save-${config.worldSeed}",
            worldSeed = config.worldSeed,
            randomState = config.worldSeed,
            calendar = GameCalendar(config.startingYear, 1),
            phase = GamePhase.PLANNING,
            baseCurrency = currency,
            playerCompanyId = playerCompanyId,
            companies = mapOf(playerCompanyId to company) + aiCompanies,
            brands = mapOf(playerBrandId to brand) + aiBrands,
            market = initialMarket(currency),
            products = mapOf(playerProductId to product) + aiProducts,
            directors = directors,
            factoryFacilities = (playerProductionAssets?.let { mapOf(it.first.id to it.first) } ?: emptyMap()) + aiFacilities,
            productionLines = (playerProductionAssets?.let { mapOf(it.second.id to it.second) } ?: emptyMap()) + aiLines,
            contractManufacturingAgreements = playerManufacturingContract?.let { mapOf(it.id to it) } ?: emptyMap()
        )

        GameStateValidator.requireValid(state)
        return state
    }

    private fun initialMarket(currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode) =
        MarketState(
            macroEconomy = MacroEconomicState(
                cyclePhase = EconomicCyclePhase.EXPANSION,
                purchasingPowerIndex = 1.0,
                inputCostIndex = 1.0,
                annualInterestRateBasisPoints = 500,
                volatilityIndex = 0.25
            ),
            segments = MarketSegment.entries.associateWith { segment ->
                val profile = initialSegmentProfile(segment)
                MarketSegmentState(
                    potentialBuyers = (INITIAL_QUARTERLY_BUYERS * profile.initialPreference).roundToLong(),
                    averageBuyerBudget = Money.fromMajorUnits(
                        profile.buyerBudgetMajorUnits,
                        currency
                    ),
                    preferenceIndex = profile.initialPreference,
                    priceSensitivity = profile.priceSensitivity
                )
            }
        )

    private fun startingProductionCapacity(
        scenario: PlayerStartScenario,
        profileCapacityMultiplier: Double
    ): Long = when (scenario) {
        PlayerStartScenario.CONTRACT_STARTUP -> 0L
        PlayerStartScenario.SMALL_MANUFACTURER -> SMALL_MANUFACTURER_CAPACITY_UNITS
        PlayerStartScenario.REGIONAL_MANUFACTURER ->
            (STARTING_CAPACITY_UNITS * profileCapacityMultiplier)
                .roundToLong()
                .coerceAtLeast(MINIMUM_STARTING_CAPACITY_UNITS)
    }

    /** The contract-only start uses the existing manufacturing agreement aggregate. */
    private fun initialManufacturingContract(
        scenario: PlayerStartScenario,
        companyId: CompanyId,
        currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode,
        start: GameCalendar
    ): ContractManufacturingAgreement? {
        if (scenario != PlayerStartScenario.CONTRACT_STARTUP) return null
        return ContractManufacturingAgreement(
            id = ManufacturingContractId("growth-start-contract-" + companyId.value),
            companyId = companyId,
            manufacturerName = "Atlas Contract Assembly",
            capacityUnitsPerQuarter = STARTUP_CONTRACT_CAPACITY_UNITS,
            unitCostMultiplierBasisPoints = STARTUP_CONTRACT_COST_MULTIPLIER_BPS,
            quarterlyFee = Money.fromMajorUnits(STARTUP_CONTRACT_QUARTERLY_FEE, currency),
            effectiveFrom = start,
            effectiveUntil = start.nextQuarter()
        )
    }

    private fun starterProductionAssets(
        company: Company,
        currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
    ): Pair<FactoryFacility, ProductionLine> {
        val facilityId = FactoryFacilityId("factory-${company.id.value}-starter")
        val lineId = ProductionLineId("line-${company.id.value}-main")
        val facility = FactoryFacility(
            id = facilityId,
            companyId = company.id,
            name = "${company.name} Assembly Plant",
            location = "Home market",
            status = FactoryFacilityStatus.OPERATIONAL
        )
        val line = ProductionLine(
            id = lineId,
            facilityId = facilityId,
            name = "Main assembly line",
            capacityUnitsPerQuarter = company.productionCapacityUnitsPerQuarter,
            unitCostMultiplierBasisPoints = 10_000L,
            fixedOperatingCostPerQuarter = Money.fromMajorUnits(
                Math.multiplyExact(company.productionCapacityUnitsPerQuarter, 165L),
                currency
            )
        )
        return facility to line
    }

    private fun multiplyMoney(amount: Money, factor: Double): Money {
        require(factor.isFinite() && factor >= 0.0) {
            "A new-game monetary multiplier must be finite and non-negative."
        }
        val scaledMinorUnits = BigDecimal.valueOf(amount.minorUnits)
            .multiply(BigDecimal.valueOf(factor))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        return Money(scaledMinorUnits, amount.currency)
    }

    private fun directorId(seed: Long, archetype: DirectorArchetype) =
        DirectorId("director-$seed-${archetype.name.lowercase()}")

    private data class AiCompetitorTemplate(
        val companyName: String,
        val brandName: String,
        val modelName: String,
        val profile: StrategicProfile,
        val segment: MarketSegment,
        val capacityMultiplier: Double
    )

    private data class StrategyProfileParameters(
        val priceMultiplier: Double,
        val quality: Double,
        val productionCostRatio: Double,
        val capacityMultiplier: Double
    )

    private fun strategyProfile(profile: StrategicProfile): StrategyProfileParameters =
        when (profile) {
            StrategicProfile.MASS_MARKET -> StrategyProfileParameters(0.88, 0.62, 0.89, 1.35)
            StrategicProfile.FAMILY -> StrategyProfileParameters(0.98, 0.76, 0.92, 1.00)
            StrategicProfile.SUV -> StrategyProfileParameters(1.02, 0.72, 0.94, 0.95)
            StrategicProfile.SPORT -> StrategyProfileParameters(1.22, 0.88, 0.98, 0.55)
            StrategicProfile.PREMIUM -> StrategyProfileParameters(1.28, 0.92, 1.00, 0.58)
            StrategicProfile.NICHE -> StrategyProfileParameters(1.38, 0.95, 0.91, 0.30)
        }

    private companion object {
        const val INITIAL_BRAND_AWARENESS = 0.52
        const val SMALL_MANUFACTURER_CAPACITY_UNITS = 2_500L
        const val STARTUP_CONTRACT_CAPACITY_UNITS = 3_000L
        const val STARTUP_CONTRACT_COST_MULTIPLIER_BPS = 12_500L
        const val STARTUP_CONTRACT_QUARTERLY_FEE = 200_000L
        const val INITIAL_QUARTERLY_BUYERS = 100_000L
        const val STARTING_CAPACITY_UNITS = 6_500.0
        const val MINIMUM_STARTING_CAPACITY_UNITS = 900L
        val AI_COMPETITOR_TEMPLATES = listOf(
            AiCompetitorTemplate(
                "Aster Motors", "Aster", "City", StrategicProfile.MASS_MARKET,
                MarketSegment.ECONOMY, 0.68
            ),
            AiCompetitorTemplate(
                "Boreal Automotive", "Boreal", "Touring", StrategicProfile.FAMILY,
                MarketSegment.FAMILY, 0.72
            ),
            AiCompetitorTemplate(
                "Canyon Mobility", "Canyon", "Trail", StrategicProfile.SUV,
                MarketSegment.SUV, 0.76
            ),
            AiCompetitorTemplate(
                "Meridian Performance", "Meridian", "Grand", StrategicProfile.PREMIUM,
                MarketSegment.PREMIUM, 0.62
            )
        )
    }
}
