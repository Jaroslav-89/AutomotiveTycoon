package com.jaroapps.automotivetycoon.core.domain.model

@JvmInline
value class FactoryFacilityId(val value: String) {
    init { require(value.isNotBlank()) { "Factory facility ID must not be blank." } }
}

@JvmInline
value class ProductionLineId(val value: String) {
    init { require(value.isNotBlank()) { "Production line ID must not be blank." } }
}

@JvmInline
value class ManufacturingContractId(val value: String) {
    init { require(value.isNotBlank()) { "Manufacturing contract ID must not be blank." } }
}

enum class FactoryFacilityStatus {
    UNDER_CONSTRUCTION,
    OPERATIONAL,
    CLOSED
}

enum class ProductionLineStatus {
    ACTIVE,
    CLOSED
}

/** A company-owned production site. Lines are separate assets attached by facilityId. */
data class FactoryFacility(
    val id: FactoryFacilityId,
    val companyId: CompanyId,
    val name: String,
    val location: String,
    val status: FactoryFacilityStatus,
    val constructionQuartersRemaining: Int = 0
) {
    init {
        require(name.isNotBlank()) { "Factory name must not be blank." }
        require(location.isNotBlank()) { "Factory location must not be blank." }
        require(constructionQuartersRemaining >= 0) { "Construction time cannot be negative." }
        when (status) {
            FactoryFacilityStatus.UNDER_CONSTRUCTION ->
                require(constructionQuartersRemaining > 0) {
                    "A factory under construction must have at least one quarter remaining."
                }
            FactoryFacilityStatus.OPERATIONAL, FactoryFacilityStatus.CLOSED ->
                require(constructionQuartersRemaining == 0) {
                    "Operational or closed factories cannot have construction time remaining."
                }
        }
    }

    /** Construction advances at quarter close; the site becomes usable next quarter. */
    fun afterQuarterResolution(): FactoryFacility {
        if (status != FactoryFacilityStatus.UNDER_CONSTRUCTION) return this
        val remaining = constructionQuartersRemaining - 1
        return copy(
            status = if (remaining == 0) FactoryFacilityStatus.OPERATIONAL else status,
            constructionQuartersRemaining = remaining
        )
    }
}

/** A production line contributes capacity only while its parent factory is operational. */
data class ProductionLine(
    val id: ProductionLineId,
    val facilityId: FactoryFacilityId,
    val name: String,
    val capacityUnitsPerQuarter: Long,
    val unitCostMultiplierBasisPoints: Long,
    val fixedOperatingCostPerQuarter: Money,
    val status: ProductionLineStatus = ProductionLineStatus.ACTIVE
) {
    init {
        require(name.isNotBlank()) { "Production line name must not be blank." }
        require(capacityUnitsPerQuarter > 0L) { "Production line capacity must be positive." }
        require(unitCostMultiplierBasisPoints in 1_000L..100_000L) {
            "Production unit-cost multiplier must be between 10% and 1000%."
        }
        require(!fixedOperatingCostPerQuarter.isNegative()) {
            "Production line operating cost cannot be negative."
        }
    }
}

/**
 * Temporary third-party capacity. Contract manufacturing is intentionally more
 * expensive than owned production by default, but avoids factory construction lead time.
 */
data class ContractManufacturingAgreement(
    val id: ManufacturingContractId,
    val companyId: CompanyId,
    val manufacturerName: String,
    val capacityUnitsPerQuarter: Long,
    val unitCostMultiplierBasisPoints: Long,
    val quarterlyFee: Money,
    val effectiveFrom: GameCalendar,
    val effectiveUntil: GameCalendar
) {
    init {
        require(manufacturerName.isNotBlank()) { "Manufacturer name must not be blank." }
        require(capacityUnitsPerQuarter > 0L) { "Contract capacity must be positive." }
        require(unitCostMultiplierBasisPoints in 10_000L..100_000L) {
            "Contract manufacturing cannot be cheaper than the standard owned-production cost."
        }
        require(!quarterlyFee.isNegative()) { "Contract quarterly fee cannot be negative." }
        require(effectiveUntil.toQuarterOrdinal() >= effectiveFrom.toQuarterOrdinal()) {
            "Manufacturing contract end period cannot precede its start period."
        }
    }

    fun isActiveFor(period: GameCalendar): Boolean =
        period.toQuarterOrdinal() in effectiveFrom.toQuarterOrdinal()..effectiveUntil.toQuarterOrdinal()
}

/** Stable integer key for comparing simulation calendar periods. */
fun GameCalendar.toQuarterOrdinal(): Long =
    Math.addExact(Math.multiplyExact(year.toLong(), 4L), quarter.toLong() - 1L)

enum class ProductionSourceKind {
    OWNED_FACTORY,
    CONTRACT_MANUFACTURING,
    LEGACY_CAPACITY
}

data class ProductionCapacitySource(
    val sourceId: String,
    val kind: ProductionSourceKind,
    val capacityUnitsPerQuarter: Long,
    val unitCostMultiplierBasisPoints: Long
)

data class ProductionCapacityBreakdown(
    val ownedCapacityUnits: Long,
    val contractedCapacityUnits: Long,
    val sources: List<ProductionCapacitySource>,
    /** Fixed costs charged this quarter for active lines and active contracts. */
    val fixedOperatingCosts: Money
) {
    val totalCapacityUnits: Long
        get() = Math.addExact(ownedCapacityUnits, contractedCapacityUnits)
}

/**
 * Resolves the company's current production capacity.
 *
 * Worlds created before factory assets existed retain their old company-wide
 * capacity as a compatibility fallback. Once a company has any factory records,
 * only operational owned lines and currently active manufacturing contracts count.
 */
fun GameState.productionCapacityFor(
    companyId: CompanyId,
    period: GameCalendar = calendar
): ProductionCapacityBreakdown {
    val company = requireNotNull(companies[companyId]) {
        "Company ${companyId.value} does not exist in this game."
    }
    val facilities = factoryFacilities.values.filter { it.companyId == companyId }
    val hasFactoryModel = facilities.isNotEmpty()
    val operationalFacilityIds = facilities
        .filter { it.status == FactoryFacilityStatus.OPERATIONAL }
        .mapTo(mutableSetOf()) { it.id }

    val ownedLines = if (hasFactoryModel) {
        productionLines.values.filter {
            it.facilityId in operationalFacilityIds && it.status == ProductionLineStatus.ACTIVE
        }.sortedBy { it.id.value }
    } else {
        emptyList()
    }

    val contracts = contractManufacturingAgreements.values
        .filter { it.companyId == companyId && it.isActiveFor(period) }
        .sortedBy { it.id.value }

    val sources = mutableListOf<ProductionCapacitySource>()
    var ownedCapacity = 0L
    var contractedCapacity = 0L
    var fixedCosts = Money.zero(company.cash.currency)

    if (!hasFactoryModel) {
        if (company.productionCapacityUnitsPerQuarter > 0L) {
            sources += ProductionCapacitySource(
                sourceId = "legacy-${company.id.value}",
                kind = ProductionSourceKind.LEGACY_CAPACITY,
                capacityUnitsPerQuarter = company.productionCapacityUnitsPerQuarter,
                unitCostMultiplierBasisPoints = 10_000L
            )
            ownedCapacity = company.productionCapacityUnitsPerQuarter
            fixedCosts += Money.fromMajorUnits(
                Math.multiplyExact(company.productionCapacityUnitsPerQuarter, 165L),
                company.cash.currency
            )
        }
    } else {
        ownedLines.forEach { line ->
            sources += ProductionCapacitySource(
                sourceId = line.id.value,
                kind = ProductionSourceKind.OWNED_FACTORY,
                capacityUnitsPerQuarter = line.capacityUnitsPerQuarter,
                unitCostMultiplierBasisPoints = line.unitCostMultiplierBasisPoints
            )
            ownedCapacity = Math.addExact(ownedCapacity, line.capacityUnitsPerQuarter)
            fixedCosts += line.fixedOperatingCostPerQuarter
        }
    }

    contracts.forEach { contract ->
        sources += ProductionCapacitySource(
            sourceId = contract.id.value,
            kind = ProductionSourceKind.CONTRACT_MANUFACTURING,
            capacityUnitsPerQuarter = contract.capacityUnitsPerQuarter,
            unitCostMultiplierBasisPoints = contract.unitCostMultiplierBasisPoints
        )
        contractedCapacity = Math.addExact(contractedCapacity, contract.capacityUnitsPerQuarter)
        fixedCosts += contract.quarterlyFee
    }

    return ProductionCapacityBreakdown(
        ownedCapacityUnits = ownedCapacity,
        contractedCapacityUnits = contractedCapacity,
        sources = sources.sortedWith(
            compareBy<ProductionCapacitySource> { it.unitCostMultiplierBasisPoints }
                .thenBy { it.kind.ordinal }
                .thenBy { it.sourceId }
        ),
        fixedOperatingCosts = fixedCosts
    )
}
