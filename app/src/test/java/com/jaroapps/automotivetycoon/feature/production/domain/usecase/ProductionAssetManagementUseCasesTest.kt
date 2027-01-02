package com.jaroapps.automotivetycoon.feature.production.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionAssetManagementUseCasesTest {

    @Test
    fun stoppingLineRemovesItsCapacityAndFixedCostAndCanBeReversed() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val line = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }
        val beforeCapacity = state.productionCapacityFor(company.id).ownedCapacityUnits
        val beforeFixedCosts = state.productionCapacityFor(company.id).fixedOperatingCosts

        val stopped = SetProductionLineOperatingStateUseCase(repository).invoke(
            line.id, active = false, recommissioningCost = Money.zero(state.baseCurrency)
        )

        assertEquals(
            beforeCapacity - line.capacityUnitsPerQuarter,
            stopped.productionCapacityFor(company.id).ownedCapacityUnits
        )
        assertEquals(
            beforeFixedCosts - line.fixedOperatingCostPerQuarter,
            stopped.productionCapacityFor(company.id).fixedOperatingCosts
        )
        assertEquals(ProductionLineStatus.CLOSED, stopped.productionLines.getValue(line.id).status)

        val restartCost = Money.fromMajorUnits(75_000L, state.baseCurrency)
        val reopened = SetProductionLineOperatingStateUseCase(repository).invoke(
            line.id, active = true, recommissioningCost = restartCost
        )
        assertEquals(ProductionLineStatus.ACTIVE, reopened.productionLines.getValue(line.id).status)
        assertEquals(
            stopped.companies.getValue(company.id).cash - restartCost,
            reopened.companies.getValue(company.id).cash
        )
        assertEquals(beforeCapacity, reopened.productionCapacityFor(company.id).ownedCapacityUnits)
    }

    @Test
    fun mothballingFactoryStopsEveryLineAndReopeningChargesQuotedCost() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val facility = state.factoryFacilities.values.single { it.companyId == company.id }
        val beforeCapacity = state.productionCapacityFor(company.id).ownedCapacityUnits

        val mothballed = SetFactoryFacilityOperatingStateUseCase(repository).invoke(
            facility.id, operational = false, recommissioningCost = Money.zero(state.baseCurrency)
        )
        assertEquals(0L, mothballed.productionCapacityFor(company.id).ownedCapacityUnits)
        assertEquals(FactoryFacilityStatus.CLOSED, mothballed.factoryFacilities.getValue(facility.id).status)

        val restartCost = Money.fromMajorUnits(250_000L, state.baseCurrency)
        val reopened = SetFactoryFacilityOperatingStateUseCase(repository).invoke(
            facility.id, operational = true, recommissioningCost = restartCost
        )
        assertEquals(beforeCapacity, reopened.productionCapacityFor(company.id).ownedCapacityUnits)
        assertEquals(
            mothballed.companies.getValue(company.id).cash - restartCost,
            reopened.companies.getValue(company.id).cash
        )
    }

    @Test
    fun modernizationDeductsCapexAndChangesRealQuarterlyCapacityAndFixedCost() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val line = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }
        val investment = Money.fromMajorUnits(4_000_000L, state.baseCurrency)
        val additionalFixed = Money.fromMajorUnits(50_000L, state.baseCurrency)
        val beforeCapacity = state.productionCapacityFor(company.id).ownedCapacityUnits
        val beforeFixed = state.productionCapacityFor(company.id).fixedOperatingCosts

        val upgraded = UpgradeProductionLineUseCase(repository).invoke(
            lineId = line.id,
            addedCapacityUnits = 300L,
            unitCostReductionBasisPoints = 250L,
            investment = investment,
            additionalFixedOperatingCostPerQuarter = additionalFixed
        )

        val upgradedLine = upgraded.productionLines.getValue(line.id)
        assertEquals(line.capacityUnitsPerQuarter + 300L, upgradedLine.capacityUnitsPerQuarter)
        assertEquals(line.unitCostMultiplierBasisPoints - 250L, upgradedLine.unitCostMultiplierBasisPoints)
        assertEquals(line.fixedOperatingCostPerQuarter + additionalFixed, upgradedLine.fixedOperatingCostPerQuarter)
        assertEquals(beforeCapacity + 300L, upgraded.productionCapacityFor(company.id).ownedCapacityUnits)
        assertEquals(beforeFixed + additionalFixed, upgraded.productionCapacityFor(company.id).fixedOperatingCosts)
        assertEquals(
            state.companies.getValue(company.id).cash - investment,
            upgraded.companies.getValue(company.id).cash
        )
    }

    @Test
    fun sellingMothballedLineCreditsNegotiatedProceedsAndRemovesCapacity() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val line = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }
        SetProductionLineOperatingStateUseCase(repository).invoke(
            line.id, active = false, recommissioningCost = Money.zero(state.baseCurrency)
        )
        val saleProceeds = Money.fromMajorUnits(1_250_000L, state.baseCurrency)

        val sold = SellProductionLineUseCase(repository).invoke(line.id, saleProceeds)

        assertFalse(sold.productionLines.containsKey(line.id))
        assertEquals(
            repository.currentGame.value!!.companies.getValue(company.id).cash,
            sold.companies.getValue(company.id).cash
        )
        assertEquals(
            state.companies.getValue(company.id).cash + saleProceeds,
            sold.companies.getValue(company.id).cash
        )
    }

    @Test
    fun sellingMothballedFactoryRemovesTheSiteAndAllItsLines() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val facility = state.factoryFacilities.values.single { it.companyId == company.id }
        val lineIds = state.productionLines.values.filter { it.facilityId == facility.id }.map { it.id }
        SetFactoryFacilityOperatingStateUseCase(repository).invoke(
            facility.id, operational = false, recommissioningCost = Money.zero(state.baseCurrency)
        )
        val saleProceeds = Money.fromMajorUnits(5_000_000L, state.baseCurrency)

        val sold = SellFactoryFacilityUseCase(repository).invoke(facility.id, saleProceeds)

        assertFalse(sold.factoryFacilities.containsKey(facility.id))
        assertTrue(lineIds.none { it in sold.productionLines })
        assertEquals(
            state.companies.getValue(company.id).cash + saleProceeds,
            sold.companies.getValue(company.id).cash
        )
    }

    @Test
    fun sellingLastFactoryClearsLegacyCapacityFallback() = runBlocking {
        val repository = InMemoryGameRepository()
        val initialState = world()
        val company = initialState.companies.getValue(initialState.playerCompanyId)
        val legacyCapacity = 1_800L
        val secondFacility = FactoryFacility(
            id = FactoryFacilityId("secondary-player-factory"),
            companyId = company.id,
            name = "Secondary factory",
            location = "Test location",
            status = FactoryFacilityStatus.CLOSED
        )
        val state = initialState.copy(
            companies = initialState.companies + (
                company.id to company.copy(productionCapacityUnitsPerQuarter = legacyCapacity)
            ),
            factoryFacilities = initialState.factoryFacilities + (secondFacility.id to secondFacility)
        )
        repository.save(state)
        val firstFacility = state.factoryFacilities.values.single {
            it.companyId == company.id && it.id != secondFacility.id
        }

        SetFactoryFacilityOperatingStateUseCase(repository).invoke(
            firstFacility.id, operational = false, recommissioningCost = Money.zero(state.baseCurrency)
        )
        val afterFirstSale = SellFactoryFacilityUseCase(repository).invoke(
            facilityId = firstFacility.id,
            saleProceeds = Money.fromMajorUnits(5_000_000L, state.baseCurrency)
        )

        // Another facility record still suppresses the legacy compatibility fallback.
        assertEquals(
            legacyCapacity,
            afterFirstSale.companies.getValue(company.id).productionCapacityUnitsPerQuarter
        )
        assertEquals(0L, afterFirstSale.productionCapacityFor(company.id).ownedCapacityUnits)

        val sold = SellFactoryFacilityUseCase(repository).invoke(
            facilityId = secondFacility.id,
            saleProceeds = Money.zero(state.baseCurrency)
        )

        assertEquals(0L, sold.companies.getValue(company.id).productionCapacityUnitsPerQuarter)
        assertEquals(0L, sold.productionCapacityFor(company.id).ownedCapacityUnits)
        assertTrue(
            sold.productionCapacityFor(company.id).sources.none {
                it.kind == ProductionSourceKind.LEGACY_CAPACITY
            }
        )
    }

    @Test
    fun operationsAreRejectedOutsidePlanningOrForUnaffordableRestart() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val line = state.productionLines.values.single {
            state.factoryFacilities.getValue(it.facilityId).companyId == company.id
        }
        val stopped = SetProductionLineOperatingStateUseCase(repository).invoke(
            line.id, active = false, recommissioningCost = Money.zero(state.baseCurrency)
        )
        val insufficient = Money.fromMajorUnits(1_000_000_000L, state.baseCurrency)

        assertTrue(runCatching {
            SetProductionLineOperatingStateUseCase(repository).invoke(
                line.id, active = true, recommissioningCost = insufficient
            )
        }.isFailure)

        repository.save(stopped.copy(phase = GamePhase.REPORT))
        assertTrue(runCatching {
            SetProductionLineOperatingStateUseCase(repository).invoke(
                line.id, active = true, recommissioningCost = Money.zero(state.baseCurrency)
            )
        }.isFailure)
    }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Production Management Motors",
            brandName = "Production Management",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_5L
        )
    )
}
