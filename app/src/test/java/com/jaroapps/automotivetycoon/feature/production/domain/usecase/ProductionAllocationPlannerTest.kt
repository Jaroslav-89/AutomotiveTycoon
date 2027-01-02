package com.jaroapps.automotivetycoon.feature.production.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionAllocationPlannerTest {

    @Test
    fun distributesModelVolumeAcrossLinesAndReportsUtilizationCostsAndIdleCapacity() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val productId = company.productIds.first()
        val product = state.products.getValue(productId)
        val originalLine = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }
        val firstLine = originalLine.copy(capacityUnitsPerQuarter = 500L)
        val secondLine = firstLine.copy(
            id = ProductionLineId("second-line"),
            name = "Second line",
            unitCostMultiplierBasisPoints = 11_000L
        )
        val expandedState = state.copy(
            productionLines = state.productionLines +
                (firstLine.id to firstLine) +
                (secondLine.id to secondLine)
        )
        val preview = ProductionAllocationPlanner.preview(
            expandedState,
            ProductionAllocationPlan(
                requestedUnitsByProduct = mapOf(productId to 1_000L),
                lineAllocations = listOf(
                    ProductionLineAllocation(firstLine.id, productId, 400L),
                    ProductionLineAllocation(secondLine.id, productId, 500L)
                )
            )
        )

        assertTrue(preview.isValid)
        assertEquals(1_000L, preview.requestedUnits)
        assertEquals(900L, preview.allocatedUnits)
        assertEquals(100L, preview.unallocatedUnits)
        assertEquals(100L, preview.idleOwnedCapacityUnits)
        assertEquals(9_000, preview.utilizationBasisPoints)
        assertEquals(
            scaledCost(product.unitProductionCost, 400L, firstLine.unitCostMultiplierBasisPoints) +
                scaledCost(product.unitProductionCost, 500L, secondLine.unitCostMultiplierBasisPoints),
            preview.estimatedVariableProductionCost
        )
        assertEquals(2, preview.lines.size)
    }

    @Test
    fun rejectsAssignmentsToClosedLinesAndForeignProducts() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val productId = company.productIds.first()
        val foreignCompany = state.companies.values.first { it.id != company.id }
        val foreignProductId = foreignCompany.productIds.first()
        val line = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }
        val closedState = state.copy(
            productionLines = state.productionLines +
                (line.id to line.copy(status = ProductionLineStatus.CLOSED))
        )
        val preview = ProductionAllocationPlanner.preview(
            closedState,
            ProductionAllocationPlan(
                requestedUnitsByProduct = mapOf(productId to 100L, foreignProductId to 100L),
                lineAllocations = listOf(
                    ProductionLineAllocation(line.id, productId, 100L),
                    ProductionLineAllocation(line.id, foreignProductId, 100L)
                )
            )
        )

        assertFalse(preview.isValid)
        assertTrue(preview.issues.any { it.code == "line_not_available" })
        assertTrue(preview.issues.any { it.code == "product_not_owned" })
    }

    @Test
    fun rejectsLineOverCapacityWhenSeveralModelsAreAssignedToIt() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val firstProductId = company.productIds.first()
        val firstProduct = state.products.getValue(firstProductId)
        val secondProductId = ProductId("second-player-model")
        val secondProduct = firstProduct.copy(id = secondProductId, name = "Second model")
        val updatedCompany = company.copy(productIds = company.productIds + secondProductId)
        val line = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }.copy(capacityUnitsPerQuarter = 500L)
        val expandedState = state.copy(
            companies = state.companies + (company.id to updatedCompany),
            products = state.products + (secondProductId to secondProduct),
            productionLines = state.productionLines + (line.id to line)
        )
        val preview = ProductionAllocationPlanner.preview(
            expandedState,
            ProductionAllocationPlan(
                requestedUnitsByProduct = mapOf(firstProductId to 300L, secondProductId to 300L),
                lineAllocations = listOf(
                    ProductionLineAllocation(line.id, firstProductId, 300L),
                    ProductionLineAllocation(line.id, secondProductId, 300L)
                )
            )
        )

        assertFalse(preview.isValid)
        assertTrue(preview.issues.any { it.code == "line_capacity_exceeded" })
    }

    @Test
    fun rejectsDuplicateLineModelAssignments() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val productId = company.productIds.first()
        val line = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }
        val preview = ProductionAllocationPlanner.preview(
            state,
            ProductionAllocationPlan(
                requestedUnitsByProduct = mapOf(productId to 100L),
                lineAllocations = listOf(
                    ProductionLineAllocation(line.id, productId, 40L),
                    ProductionLineAllocation(line.id, productId, 60L)
                )
            )
        )

        assertFalse(preview.isValid)
        assertTrue(preview.issues.any { it.code == "duplicate_line_product_assignment" })
    }

    @Test
    fun rejectsNegativeTargetsAndAllocationsOutsidePlanningPhase() {
        val state = world().copy(phase = GamePhase.REPORT)
        val company = state.companies.getValue(state.playerCompanyId)
        val productId = company.productIds.first()
        val line = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }
        val preview = ProductionAllocationPlanner.preview(
            state,
            ProductionAllocationPlan(
                requestedUnitsByProduct = mapOf(productId to -1L),
                lineAllocations = listOf(ProductionLineAllocation(line.id, productId, 10L))
            )
        )

        assertFalse(preview.isValid)
        assertTrue(preview.issues.any { it.code == "invalid_game_phase" })
        assertTrue(preview.issues.any { it.code == "negative_requested_units" })
    }

    private fun scaledCost(unit: Money, units: Long, basisPoints: Long): Money =
        Money(
            (unit.minorUnits * units * basisPoints + 9_999L) / 10_000L,
            unit.currency
        )

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Allocation Motors",
            brandName = "Allocation",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_4L
        )
    )
}
