package com.jaroapps.automotivetycoon.feature.persistence.data.snapshot

import com.jaroapps.automotivetycoon.core.domain.model.Brand
import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.LoanContract
import com.jaroapps.automotivetycoon.core.domain.model.LoanId
import com.jaroapps.automotivetycoon.core.domain.model.LoanBank
import com.jaroapps.automotivetycoon.core.domain.model.LoanStatus
import com.jaroapps.automotivetycoon.core.domain.model.Company
import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.Director
import com.jaroapps.automotivetycoon.core.domain.model.DirectorAppointment
import com.jaroapps.automotivetycoon.core.domain.model.DirectorAppointmentStatus
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.DirectorId
import com.jaroapps.automotivetycoon.core.domain.model.DirectorTraits
import com.jaroapps.automotivetycoon.core.domain.model.EconomicCyclePhase
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.MacroEconomicState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegmentState
import com.jaroapps.automotivetycoon.core.domain.model.MarketState
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacility
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityId
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityStatus
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLine
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineId
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineStatus
import com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement
import com.jaroapps.automotivetycoon.core.domain.model.ManufacturingContractId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProject
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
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
    val directorAppointments: List<DirectorAppointmentSnapshot>,
    val factoryFacilities: List<FactoryFacilitySnapshot> = emptyList(),
    val productionLines: List<ProductionLineSnapshot> = emptyList(),
    val manufacturingContracts: List<ManufacturingContractSnapshot> = emptyList(),
    val vehicleDevelopmentProjects: List<VehicleDevelopmentProjectSnapshot> = emptyList(),
    val loanContracts: List<LoanContractSnapshot> = emptyList()
)

@Serializable
internal data class FactoryFacilitySnapshot(
    val id: String,
    val companyId: String,
    val name: String,
    val location: String,
    val status: String,
    val constructionQuartersRemaining: Int
)

@Serializable
internal data class ProductionLineSnapshot(
    val id: String,
    val facilityId: String,
    val name: String,
    val capacityUnitsPerQuarter: Long,
    val unitCostMultiplierBasisPoints: Long,
    val fixedOperatingCostPerQuarter: MoneySnapshot,
    val status: String
)

@Serializable
internal data class ManufacturingContractSnapshot(
    val id: String,
    val companyId: String,
    val manufacturerName: String,
    val capacityUnitsPerQuarter: Long,
    val unitCostMultiplierBasisPoints: Long,
    val quarterlyFee: MoneySnapshot,
    val effectiveFrom: CalendarSnapshot,
    val effectiveUntil: CalendarSnapshot
)

@Serializable
internal data class VehicleDevelopmentProjectSnapshot(
    val id: String,
    val companyId: String,
    val brandId: String,
    val modelName: String,
    val targetSegment: String,
    val listPrice: MoneySnapshot,
    val unitProductionCost: MoneySnapshot,
    val targetQualityIndex: Double,
    val duration: String,
    val risk: String,
    val totalBudget: MoneySnapshot,
    val amountPaid: MoneySnapshot,
    val quartersCompleted: Int,
    val status: String,
    val resolvedQualityIndex: Double?,
    val launchedProductId: String?
)

@Serializable
internal data class LoanContractSnapshot(
    val id: String,
    val companyId: String,
    val bank: String,
    val originalPrincipal: MoneySnapshot,
    val outstandingPrincipal: MoneySnapshot,
    val annualInterestRateBasisPoints: Int,
    val termQuarters: Int,
    val paymentsMade: Int,
    val originatedAt: CalendarSnapshot,
    val earlyRepaymentFeeBasisPoints: Int,
    val status: String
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

internal fun GameState.toSnapshot() = GameStateSnapshot(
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
    },
    factoryFacilities = factoryFacilities.values.sortedBy { it.id.value }.map { facility ->
        FactoryFacilitySnapshot(
            id = facility.id.value,
            companyId = facility.companyId.value,
            name = facility.name,
            location = facility.location,
            status = facility.status.name,
            constructionQuartersRemaining = facility.constructionQuartersRemaining
        )
    },
    productionLines = productionLines.values.sortedBy { it.id.value }.map { line ->
        ProductionLineSnapshot(
            id = line.id.value,
            facilityId = line.facilityId.value,
            name = line.name,
            capacityUnitsPerQuarter = line.capacityUnitsPerQuarter,
            unitCostMultiplierBasisPoints = line.unitCostMultiplierBasisPoints,
            fixedOperatingCostPerQuarter = line.fixedOperatingCostPerQuarter.toSnapshot(),
            status = line.status.name
        )
    },
    manufacturingContracts = contractManufacturingAgreements.values.sortedBy { it.id.value }.map { contract ->
        ManufacturingContractSnapshot(
            id = contract.id.value,
            companyId = contract.companyId.value,
            manufacturerName = contract.manufacturerName,
            capacityUnitsPerQuarter = contract.capacityUnitsPerQuarter,
            unitCostMultiplierBasisPoints = contract.unitCostMultiplierBasisPoints,
            quarterlyFee = contract.quarterlyFee.toSnapshot(),
            effectiveFrom = contract.effectiveFrom.toSnapshot(),
            effectiveUntil = contract.effectiveUntil.toSnapshot()
        )
    },
    vehicleDevelopmentProjects = vehicleDevelopmentProjects.values.sortedBy { it.id.value }.map { project ->
        VehicleDevelopmentProjectSnapshot(
            id = project.id.value,
            companyId = project.companyId.value,
            brandId = project.brandId.value,
            modelName = project.modelName,
            targetSegment = project.targetSegment.name,
            listPrice = project.listPrice.toSnapshot(),
            unitProductionCost = project.unitProductionCost.toSnapshot(),
            targetQualityIndex = project.targetQualityIndex,
            duration = project.duration.name,
            risk = project.risk.name,
            totalBudget = project.totalBudget.toSnapshot(),
            amountPaid = project.amountPaid.toSnapshot(),
            quartersCompleted = project.quartersCompleted,
            status = project.status.name,
            resolvedQualityIndex = project.resolvedQualityIndex,
            launchedProductId = project.launchedProductId?.value
        )
    },
    loanContracts = loanContracts.values.sortedBy { it.id.value }.map { loan ->
        LoanContractSnapshot(
            id = loan.id.value,
            companyId = loan.companyId.value,
            bank = loan.bank.name,
            originalPrincipal = loan.originalPrincipal.toSnapshot(),
            outstandingPrincipal = loan.outstandingPrincipal.toSnapshot(),
            annualInterestRateBasisPoints = loan.annualInterestRateBasisPoints,
            termQuarters = loan.termQuarters,
            paymentsMade = loan.paymentsMade,
            originatedAt = loan.originatedAt.toSnapshot(),
            earlyRepaymentFeeBasisPoints = loan.earlyRepaymentFeeBasisPoints,
            status = loan.status.name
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
        baseCurrency = enumValueOf<CurrencyCode>(baseCurrency),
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
        },
        factoryFacilities = factoryFacilities.associate { item ->
            val facility = FactoryFacility(
                id = FactoryFacilityId(item.id),
                companyId = CompanyId(item.companyId),
                name = item.name,
                location = item.location,
                status = enumValueOf<FactoryFacilityStatus>(item.status),
                constructionQuartersRemaining = item.constructionQuartersRemaining
            )
            facility.id to facility
        },
        productionLines = productionLines.associate { item ->
            val line = ProductionLine(
                id = ProductionLineId(item.id),
                facilityId = FactoryFacilityId(item.facilityId),
                name = item.name,
                capacityUnitsPerQuarter = item.capacityUnitsPerQuarter,
                unitCostMultiplierBasisPoints = item.unitCostMultiplierBasisPoints,
                fixedOperatingCostPerQuarter = item.fixedOperatingCostPerQuarter.toDomain(),
                status = enumValueOf<ProductionLineStatus>(item.status)
            )
            line.id to line
        },
        contractManufacturingAgreements = manufacturingContracts.associate { item ->
            val contract = ContractManufacturingAgreement(
                id = ManufacturingContractId(item.id),
                companyId = CompanyId(item.companyId),
                manufacturerName = item.manufacturerName,
                capacityUnitsPerQuarter = item.capacityUnitsPerQuarter,
                unitCostMultiplierBasisPoints = item.unitCostMultiplierBasisPoints,
                quarterlyFee = item.quarterlyFee.toDomain(),
                effectiveFrom = item.effectiveFrom.toDomain(),
                effectiveUntil = item.effectiveUntil.toDomain()
            )
            contract.id to contract
        },
        vehicleDevelopmentProjects = vehicleDevelopmentProjects.associate { item ->
            val project = VehicleDevelopmentProject(
                id = VehicleDevelopmentProjectId(item.id),
                companyId = CompanyId(item.companyId),
                brandId = BrandId(item.brandId),
                modelName = item.modelName,
                targetSegment = enumValueOf<MarketSegment>(item.targetSegment),
                listPrice = item.listPrice.toDomain(),
                unitProductionCost = item.unitProductionCost.toDomain(),
                targetQualityIndex = item.targetQualityIndex,
                duration = enumValueOf<VehicleDevelopmentDuration>(item.duration),
                risk = enumValueOf<VehicleDevelopmentRisk>(item.risk),
                totalBudget = item.totalBudget.toDomain(),
                amountPaid = item.amountPaid.toDomain(),
                quartersCompleted = item.quartersCompleted,
                status = enumValueOf<VehicleDevelopmentStatus>(item.status),
                resolvedQualityIndex = item.resolvedQualityIndex,
                launchedProductId = item.launchedProductId?.let(::ProductId)
            )
            project.id to project
        },
        loanContracts = loanContracts.associate { item ->
            val loan = LoanContract(
                id = LoanId(item.id),
                companyId = CompanyId(item.companyId),
                bank = enumValueOf<LoanBank>(item.bank),
                originalPrincipal = item.originalPrincipal.toDomain(),
                outstandingPrincipal = item.outstandingPrincipal.toDomain(),
                annualInterestRateBasisPoints = item.annualInterestRateBasisPoints,
                termQuarters = item.termQuarters,
                paymentsMade = item.paymentsMade,
                originatedAt = item.originatedAt.toDomain(),
                earlyRepaymentFeeBasisPoints = item.earlyRepaymentFeeBasisPoints,
                status = enumValueOf<LoanStatus>(item.status)
            )
            loan.id to loan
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
