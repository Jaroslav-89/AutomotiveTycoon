package com.jaroapps.automotivetycoon.feature.production.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.FactoryFacilityStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineId
import com.jaroapps.automotivetycoon.core.domain.model.ProductionLineStatus
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import java.math.BigInteger

/**
 * A planning-only assignment of one model's volume to one owned production line.
 *
 * It deliberately does not settle production or mutate GameState. The integration
 * layer must persist accepted plans and pass them to the shared quarter resolver.
 */
data class ProductionLineAllocation(
    val lineId: ProductionLineId,
    val productId: ProductId,
    val units: Long
)

data class ProductionAllocationPlan(
    /** Requested total production by player-owned model for the planning quarter. */
    val requestedUnitsByProduct: Map<ProductId, Long>,
    /** Distribution of requested model volume across the player's owned lines. */
    val lineAllocations: List<ProductionLineAllocation>
)

data class ProductionAllocationIssue(
    val code: String,
    val path: String,
    val message: String
)

data class ProductionLineAllocationPreview(
    val lineId: ProductionLineId,
    val facilityId: String,
    val lineName: String,
    val nominalCapacityUnits: Long,
    val availableCapacityUnits: Long,
    val allocatedUnits: Long,
    val idleCapacityUnits: Long,
    val utilizationBasisPoints: Int,
    val fixedOperatingCostPerQuarter: Money,
    val estimatedVariableCost: Money
)

data class ProductAllocationPreview(
    val productId: ProductId,
    val requestedUnits: Long,
    val allocatedUnits: Long,
    val unallocatedUnits: Long,
    val estimatedVariableCost: Money
)

data class ProductionAllocationPreview(
    val lines: List<ProductionLineAllocationPreview>,
    val products: List<ProductAllocationPreview>,
    val requestedUnits: Long,
    val allocatedUnits: Long,
    val unallocatedUnits: Long,
    val availableOwnedCapacityUnits: Long,
    val idleOwnedCapacityUnits: Long,
    val utilizationBasisPoints: Int,
    val ownedFixedOperatingCosts: Money,
    val otherFixedOperatingCosts: Money,
    val totalFixedOperatingCosts: Money,
    val estimatedVariableProductionCost: Money,
    val estimatedTotalProductionCost: Money,
    val issues: List<ProductionAllocationIssue>
) {
    val isValid: Boolean
        get() = issues.isEmpty()
}

/**
 * Validates and previews a player-only line allocation.
 *
 * This is not a second production resolver: it does not calculate sales, inventory,
 * cash settlement, market supply or quarter reports. Costs are estimates used to
 * explain the selected plan; the shared quarter engine remains the source of truth.
 */
object ProductionAllocationPlanner {

    fun preview(
        state: GameState,
        plan: ProductionAllocationPlan
    ): ProductionAllocationPreview {
        val currency = state.baseCurrency
        val zero = Money.zero(currency)
        val issues = mutableListOf<ProductionAllocationIssue>()
        val company = state.companies[state.playerCompanyId]

        if (state.phase != GamePhase.PLANNING) {
            issues += issue(
                "invalid_game_phase",
                "phase",
                "Production allocations can only be prepared during planning."
            )
        }
        if (company == null) {
            issues += issue(
                "player_company_missing",
                "playerCompanyId",
                "The player company does not exist in this game."
            )
        } else if (company.status != CompanyStatus.ACTIVE) {
            issues += issue(
                "player_company_not_active",
                "playerCompanyId",
                "Only an active player company can allocate production."
            )
        }

        val ownedProducts = company?.productIds.orEmpty()
        plan.requestedUnitsByProduct.forEach { (productId, requested) ->
            if (requested < 0L) {
                issues += issue(
                    "negative_requested_units",
                    "requestedUnitsByProduct[${productId.value}]",
                    "Requested production cannot be negative."
                )
            }
            val product = state.products[productId]
            if (product == null || productId !in ownedProducts ||
                state.brands[product.brandId]?.companyId != company?.id
            ) {
                issues += issue(
                    "product_not_owned",
                    "requestedUnitsByProduct[${productId.value}]",
                    "Only products owned by the player company can be allocated."
                )
            } else if (product.status != ProductStatus.ACTIVE) {
                issues += issue(
                    "product_not_active",
                    "requestedUnitsByProduct[${productId.value}]",
                    "Discontinued products cannot receive production allocations."
                )
            }
        }

        val companyFacilities = state.factoryFacilities.values
            .filter { it.companyId == company?.id }
            .associateBy { it.id }
        val ownedLines = state.productionLines.values
            .filter { it.facilityId in companyFacilities.keys }
            .sortedBy { it.id.value }
        val lineById = ownedLines.associateBy { it.id }

        val allocationsByLine = mutableMapOf<ProductionLineId, MutableList<ProductionLineAllocation>>()
        val allocationsByProduct = mutableMapOf<ProductId, MutableList<ProductionLineAllocation>>()
        val seenPairs = mutableSetOf<Pair<ProductionLineId, ProductId>>()

        plan.lineAllocations.forEachIndexed { index, allocation ->
            val path = "lineAllocations[$index]"
            if (allocation.units <= 0L) {
                issues += issue(
                    "invalid_allocation_units",
                    "$path.units",
                    "An allocation must contain at least one unit."
                )
                return@forEachIndexed
            }

            val line = lineById[allocation.lineId]
            val facility = line?.let { companyFacilities[it.facilityId] }
            if (line == null || facility == null) {
                issues += issue(
                    "line_not_owned",
                    "$path.lineId",
                    "The selected line is not owned by the player company."
                )
                return@forEachIndexed
            }
            if (facility.status != FactoryFacilityStatus.OPERATIONAL ||
                line.status != ProductionLineStatus.ACTIVE
            ) {
                issues += issue(
                    "line_not_available",
                    "$path.lineId",
                    "Only active lines at operational player-owned factories can receive production."
                )
                return@forEachIndexed
            }

            val product = state.products[allocation.productId]
            if (product == null || allocation.productId !in ownedProducts ||
                state.brands[product.brandId]?.companyId != company?.id
            ) {
                issues += issue(
                    "product_not_owned",
                    "$path.productId",
                    "The selected model is not owned by the player company."
                )
                return@forEachIndexed
            }
            if (product.status != ProductStatus.ACTIVE) {
                issues += issue(
                    "product_not_active",
                    "$path.productId",
                    "Discontinued models cannot be assigned to production."
                )
                return@forEachIndexed
            }
            if (allocation.productId !in plan.requestedUnitsByProduct) {
                issues += issue(
                    "product_target_missing",
                    "$path.productId",
                    "Set a requested production target before assigning this model to a line."
                )
                return@forEachIndexed
            }

            val pair = allocation.lineId to allocation.productId
            if (!seenPairs.add(pair)) {
                issues += issue(
                    "duplicate_line_product_assignment",
                    path,
                    "A model can appear only once on a given line in one allocation plan."
                )
                return@forEachIndexed
            }

            allocationsByLine.getOrPut(allocation.lineId) { mutableListOf() } += allocation
            allocationsByProduct.getOrPut(allocation.productId) { mutableListOf() } += allocation
        }

        val modelAllocatedUnits = allocationsByProduct.mapValues { (_, entries) ->
            entries.fold(0L) { total, entry -> Math.addExact(total, entry.units) }
        }
        modelAllocatedUnits.forEach { (productId, allocated) ->
            val requested = plan.requestedUnitsByProduct[productId] ?: 0L
            if (allocated > requested) {
                issues += issue(
                    "model_allocation_exceeds_target",
                    "lineAllocations[${productId.value}]",
                    "Allocated model volume exceeds the requested production target."
                )
            }
        }

        val linePreviews = ownedLines.map { line ->
            val facility = companyFacilities.getValue(line.facilityId)
            val available = if (
                facility.status == FactoryFacilityStatus.OPERATIONAL &&
                line.status == ProductionLineStatus.ACTIVE
            ) line.capacityUnitsPerQuarter else 0L
            val allocations = allocationsByLine[line.id].orEmpty()
            val allocated = allocations.fold(0L) { total, entry ->
                Math.addExact(total, entry.units)
            }
            if (allocated > available) {
                issues += issue(
                    "line_capacity_exceeded",
                    "productionLines[${line.id.value}]",
                    "Assigned production exceeds this line's available quarterly capacity."
                )
            }
            val variableCost = allocations.fold(zero) { total, allocation ->
                val product = state.products.getValue(allocation.productId)
                total + scaledCost(
                    product.unitProductionCost,
                    allocation.units,
                    line.unitCostMultiplierBasisPoints
                )
            }
            val idle = (available - allocated).coerceAtLeast(0L)
            ProductionLineAllocationPreview(
                lineId = line.id,
                facilityId = facility.id.value,
                lineName = line.name,
                nominalCapacityUnits = line.capacityUnitsPerQuarter,
                availableCapacityUnits = available,
                allocatedUnits = allocated,
                idleCapacityUnits = idle,
                utilizationBasisPoints = utilizationBasisPoints(allocated, available),
                fixedOperatingCostPerQuarter = if (available > 0L) {
                    line.fixedOperatingCostPerQuarter
                } else {
                    zero
                },
                estimatedVariableCost = variableCost
            )
        }

        val productIds = (plan.requestedUnitsByProduct.keys + allocationsByProduct.keys)
            .distinct()
            .sortedBy { it.value }
        val productPreviews = productIds.map { productId ->
            val requested = plan.requestedUnitsByProduct[productId]?.coerceAtLeast(0L) ?: 0L
            val allocated = modelAllocatedUnits[productId] ?: 0L
            val variableCost = allocationsByProduct[productId].orEmpty().fold(zero) { total, allocation ->
                val product = state.products[productId]
                val line = lineById[allocation.lineId]
                if (product == null || line == null) total else total + scaledCost(
                    product.unitProductionCost,
                    allocation.units,
                    line.unitCostMultiplierBasisPoints
                )
            }
            ProductAllocationPreview(
                productId = productId,
                requestedUnits = requested,
                allocatedUnits = allocated,
                unallocatedUnits = (requested - allocated).coerceAtLeast(0L),
                estimatedVariableCost = variableCost
            )
        }

        val totalAvailableCapacity = linePreviews.fold(0L) { total, line ->
            Math.addExact(total, line.availableCapacityUnits)
        }
        val totalIdleCapacity = linePreviews.fold(0L) { total, line ->
            Math.addExact(total, line.idleCapacityUnits)
        }
        val totalAllocated = linePreviews.fold(0L) { total, line ->
            Math.addExact(total, line.allocatedUnits)
        }
        val totalRequested = plan.requestedUnitsByProduct.values
            .filter { it > 0L }
            .fold(0L) { total, value -> Math.addExact(total, value) }
        val totalUnallocated = productPreviews.fold(0L) { total, product ->
            Math.addExact(total, product.unallocatedUnits)
        }
        val ownedFixed = linePreviews.fold(zero) { total, line ->
            total + line.fixedOperatingCostPerQuarter
        }
        val totalFixed = company?.let {
            state.productionCapacityFor(it.id, state.calendar).fixedOperatingCosts
        } ?: zero
        val otherFixed = totalFixed - ownedFixed
        val variableTotal = linePreviews.fold(zero) { total, line ->
            total + line.estimatedVariableCost
        }
        val availableOwnedCapacity = totalAvailableCapacity

        return ProductionAllocationPreview(
            lines = linePreviews,
            products = productPreviews,
            requestedUnits = totalRequested,
            allocatedUnits = totalAllocated,
            unallocatedUnits = totalUnallocated,
            availableOwnedCapacityUnits = availableOwnedCapacity,
            idleOwnedCapacityUnits = totalIdleCapacity,
            utilizationBasisPoints = utilizationBasisPoints(totalAllocated, availableOwnedCapacity),
            ownedFixedOperatingCosts = ownedFixed,
            otherFixedOperatingCosts = otherFixed,
            totalFixedOperatingCosts = totalFixed,
            estimatedVariableProductionCost = variableTotal,
            estimatedTotalProductionCost = totalFixed + variableTotal,
            issues = issues
        )
    }

    private fun issue(code: String, path: String, message: String) =
        ProductionAllocationIssue(code, path, message)

    private fun utilizationBasisPoints(allocated: Long, capacity: Long): Int {
        if (capacity <= 0L || allocated <= 0L) return 0
        val ratio = BigInteger.valueOf(allocated)
            .multiply(BigInteger.valueOf(10_000L))
            .divide(BigInteger.valueOf(capacity))
        return ratio.min(BigInteger.valueOf(10_000L)).toInt()
    }

    /** Round estimated cash cost up to the next minor currency unit. */
    private fun scaledCost(unitCost: Money, units: Long, multiplierBasisPoints: Long): Money {
        require(units >= 0L)
        val numerator = BigInteger.valueOf(unitCost.minorUnits)
            .multiply(BigInteger.valueOf(units))
            .multiply(BigInteger.valueOf(multiplierBasisPoints))
        val denominator = BigInteger.valueOf(10_000L)
        val rounded = numerator.add(denominator.subtract(BigInteger.ONE)).divide(denominator)
        return Money(rounded.longValueExact(), unitCost.currency)
    }
}
