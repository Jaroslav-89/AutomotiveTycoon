package com.jaroapps.automotivetycoon.feature.persistence.data.snapshot

import com.jaroapps.automotivetycoon.core.domain.model.Brand
import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.Company
import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.Director
import com.jaroapps.automotivetycoon.core.domain.model.DirectorAppointment
import com.jaroapps.automotivetycoon.core.domain.model.DirectorAppointmentStatus
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.DirectorId
import com.jaroapps.automotivetycoon.core.domain.model.DirectorTraits
import com.jaroapps.automotivetycoon.core.domain.model.EconomicCyclePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.MacroEconomicState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegmentState
import com.jaroapps.automotivetycoon.core.domain.model.MarketState
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import kotlinx.serialization.Serializable

@Serializable
internal data class GameStateSnapshot(
    val schemaVersion: Int,
    val saveId: String,
    val worldSeed: Long,
    val randomState: Long,
    val calendar: CalendarSnapshot,
    val phase: String,
    val baseCurrency: String,
    val playerCompanyId: String,
    val companies: List<CompanySnapshot>,
    val brands: List<BrandSnapshot>,
    val market: MarketSnapshot,
    val products: List<ProductSnapshot>,
    val directors: List<DirectorSnapshot>,
    val directorAppointments: List<DirectorAppointmentSnapshot>
)

@Serializable
internal data class CompanySnapshot(
    val id: String,
    val name: String,
    val foundingYear: Int,
    val strategicProfile: String,
    val cash: MoneySnapshot,
    val debt: MoneySnapshot,
    val brandIds: List<String>,
    val productIds: List<String>,
    val status: String,
    val directorId: String?,
    val productionCapacityUnitsPerQuarter: Long
)

@Serializable
internal data class BrandSnapshot(
    val id: String,
    val companyId: String,
    val name: String,
    val awareness: Double,
    val reputation: Double,
    val satisfaction: Double,
    val loyaltyBySegment: List<SegmentValueSnapshot>
)

@Serializable
internal data class ProductSnapshot(
    val id: String,
    val brandId: String,
    val name: String,
    val targetSegment: String,
    val listPrice: MoneySnapshot,
    val unitProductionCost: MoneySnapshot,
    val qualityIndex: Double,
    val status: String,
    val inventoryUnits: Long,
    val inventoryBookValue: MoneySnapshot,
    val modelAgeQuarters: Int,
    val generationNumber: Int,
    val refreshCount: Int
)

@Serializable
internal data class MarketSnapshot(
    val macroEconomy: MacroEconomySnapshot,
    val segments: List<MarketSegmentSnapshot>
)

@Serializable
internal data class MacroEconomySnapshot(
    val cyclePhase: String,
    val purchasingPowerIndex: Double,
    val inputCostIndex: Double,
    val annualInterestRateBasisPoints: Int,
    val volatilityIndex: Double
)

@Serializable
internal data class MarketSegmentSnapshot(
    val segment: String,
    val potentialBuyers: Long,
    val averageBuyerBudget: MoneySnapshot,
    val preferenceIndex: Double,
    val priceSensitivity: Double
)

@Serializable
internal data class DirectorSnapshot(
    val id: String,
    val name: String,
    val archetype: String,
    val traits: DirectorTraitsSnapshot
)

@Serializable
internal data class DirectorTraitsSnapshot(
    val marketInsight: Double,
    val operationalDiscipline: Double,
    val financialDiscipline: Double,
    val adaptability: Double,
    val productVision: Double,
    val riskTolerance: Double,
    val commercialSkill: Double
)

@Serializable
internal data class DirectorAppointmentSnapshot(
    val companyId: String,
    val previousDirectorId: String?,
    val newDirectorId: String?,
    val effectiveFrom: CalendarSnapshot,
    val status: String
)

internal fun GameState.toSnapshot(): GameStateSnapshot = GameStateSnapshot(
    schemaVersion = schemaVersion,
    saveId = saveId,
    worldSeed = worldSeed,
    randomState = randomState,
    calendar = calendar.toSnapshot(),
    phase = phase.name,
    baseCurrency = baseCurrency.name,
    playerCompanyId = playerCompanyId.value,
    companies = companies.values.sortedBy { it.id.value }.map { company ->
        CompanySnapshot(
            id = company.id.value,
            name = company.name,
            foundingYear = company.foundingYear,
            strategicProfile = company.strategicProfile.name,
            cash = company.cash.toSnapshot(),
            debt = company.debt.toSnapshot(),
            brandIds = company.brandIds.map { it.value }.sorted(),
            productIds = company.productIds.map { it.value }.sorted(),
            status = company.status.name,
            directorId = company.directorId?.value,
            productionCapacityUnitsPerQuarter = company.productionCapacityUnitsPerQuarter
        )
    },
    brands = brands.values.sortedBy { it.id.value }.map { brand ->
        BrandSnapshot(
            id = brand.id.value,
            companyId = brand.companyId.value,
            name = brand.name,
            awareness = brand.awareness,
            reputation = brand.reputation,
            satisfaction = brand.satisfaction,
            loyaltyBySegment = brand.loyaltyBySegment.entries
                .sortedBy { it.key.name }
                .map { SegmentValueSnapshot(it.key.name, it.value) }
        )
    },
    market = MarketSnapshot(
        macroEconomy = MacroEconomySnapshot(
            cyclePhase = market.macroEconomy.cyclePhase.name,
            purchasingPowerIndex = market.macroEconomy.purchasingPowerIndex,
            inputCostIndex = market.macroEconomy.inputCostIndex,
            annualInterestRateBasisPoints = market.macroEconomy.annualInterestRateBasisPoints,
            volatilityIndex = market.macroEconomy.volatilityIndex
        ),
        segments = market.segments.entries.sortedBy { it.key.name }.map { (segment, state) ->
            MarketSegmentSnapshot(
                segment = segment.name,
                potentialBuyers = state.potentialBuyers,
                averageBuyerBudget = state.averageBuyerBudget.toSnapshot(),
                preferenceIndex = state.preferenceIndex,
                priceSensitivity = state.priceSensitivity
            )
        }
    ),
    products = products.values.sortedBy { it.id.value }.map { product ->
        ProductSnapshot(
            id = product.id.value,
            brandId = product.brandId.value,
            name = product.name,
            targetSegment = product.targetSegment.name,
            listPrice = product.listPrice.toSnapshot(),
            unitProductionCost = product.unitProductionCost.toSnapshot(),
            qualityIndex = product.qualityIndex,
            status = product.status.name,
            inventoryUnits = product.inventoryUnits,
            inventoryBookValue = product.inventoryBookValue.toSnapshot(),
            modelAgeQuarters = product.modelAgeQuarters,
            generationNumber = product.generationNumber,
            refreshCount = product.refreshCount
        )
    },
    directors = directors.values.sortedBy { it.id.value }.map { director ->
        DirectorSnapshot(
            id = director.id.value,
            name = director.name,
            archetype = director.archetype.name,
            traits = director.traits.toSnapshot()
        )
    },
    directorAppointments = directorAppointments.map { appointment ->
        DirectorAppointmentSnapshot(
            companyId = appointment.companyId.value,
            previousDirectorId = appointment.previousDirectorId?.value,
            newDirectorId = appointment.newDirectorId?.value,
            effectiveFrom = appointment.effectiveFrom.toSnapshot(),
            status = appointment.status.name
        )
    }
)

internal fun GameStateSnapshot.toDomain(): GameState {
    val result = GameState(
        schemaVersion = schemaVersion,
        saveId = saveId,
        worldSeed = worldSeed,
        randomState = randomState,
        calendar = calendar.toDomain(),
        phase = enumValueOf<GamePhase>(phase),
        baseCurrency = enumValueOf(phaseSafeCurrency(baseCurrency)),
        playerCompanyId = CompanyId(playerCompanyId),
        companies = companies.associate { item ->
            val company = Company(
                id = CompanyId(item.id),
                name = item.name,
                foundingYear = item.foundingYear,
                strategicProfile = enumValueOf<StrategicProfile>(item.strategicProfile),
                cash = item.cash.toDomain(),
                debt = item.debt.toDomain(),
                brandIds = item.brandIds.map(::BrandId).toSet(),
                productIds = item.productIds.map(::ProductId).toSet(),
                status = enumValueOf<CompanyStatus>(item.status),
                directorId = item.directorId?.let(::DirectorId),
                productionCapacityUnitsPerQuarter = item.productionCapacityUnitsPerQuarter
            )
            company.id to company
        },
        brands = brands.associate { item ->
            val brand = Brand(
                id = BrandId(item.id),
                companyId = CompanyId(item.companyId),
                name = item.name,
                awareness = item.awareness,
                reputation = item.reputation,
                satisfaction = item.satisfaction,
                loyaltyBySegment = item.loyaltyBySegment.associate {
                    enumValueOf<MarketSegment>(it.key) to it.value
                }
            )
            brand.id to brand
        },
        market = MarketState(
            macroEconomy = MacroEconomicState(
                cyclePhase = enumValueOf<EconomicCyclePhase>(market.macroEconomy.cyclePhase),
                purchasingPowerIndex = market.macroEconomy.purchasingPowerIndex,
                inputCostIndex = market.macroEconomy.inputCostIndex,
                annualInterestRateBasisPoints = market.macroEconomy.annualInterestRateBasisPoints,
                volatilityIndex = market.macroEconomy.volatilityIndex
            ),
            segments = market.segments.associate { item ->
                enumValueOf<MarketSegment>(item.segment) to MarketSegmentState(
                    potentialBuyers = item.potentialBuyers,
                    averageBuyerBudget = item.averageBuyerBudget.toDomain(),
                    preferenceIndex = item.preferenceIndex,
                    priceSensitivity = item.priceSensitivity
                )
            }
        ),
        products = products.associate { item ->
            val product = VehicleModel(
                id = ProductId(item.id),
                brandId = BrandId(item.brandId),
                name = item.name,
                targetSegment = enumValueOf<MarketSegment>(item.targetSegment),
                listPrice = item.listPrice.toDomain(),
                unitProductionCost = item.unitProductionCost.toDomain(),
                qualityIndex = item.qualityIndex,
                status = enumValueOf<ProductStatus>(item.status),
                inventoryUnits = item.inventoryUnits,
                inventoryBookValue = item.inventoryBookValue.toDomain(),
                modelAgeQuarters = item.modelAgeQuarters,
                generationNumber = item.generationNumber,
                refreshCount = item.refreshCount
            )
            product.id to product
        },
        directors = directors.associate { item ->
            val director = Director(
                id = DirectorId(item.id),
                name = item.name,
                archetype = enumValueOf<DirectorArchetype>(item.archetype),
                traits = item.traits.toDomain()
            )
            director.id to director
        },
        directorAppointments = directorAppointments.map { item ->
            DirectorAppointment(
                companyId = CompanyId(item.companyId),
                previousDirectorId = item.previousDirectorId?.let(::DirectorId),
                newDirectorId = item.newDirectorId?.let(::DirectorId),
                effectiveFrom = item.effectiveFrom.toDomain(),
                status = enumValueOf<DirectorAppointmentStatus>(item.status)
            )
        }
    )
    GameStateValidator.requireValid(result)
    return result
}

private fun DirectorTraits.toSnapshot() = DirectorTraitsSnapshot(
    marketInsight, operationalDiscipline, financialDiscipline, adaptability,
    productVision, riskTolerance, commercialSkill
)

private fun DirectorTraitsSnapshot.toDomain() = DirectorTraits(
    marketInsight, operationalDiscipline, financialDiscipline, adaptability,
    productVision, riskTolerance, commercialSkill
)

private fun phaseSafeCurrency(value: String): String = value

internal fun GameCalendar.toSnapshot() = CalendarSnapshot(year, quarter)
internal fun CalendarSnapshot.toDomain() = GameCalendar(year, quarter)
