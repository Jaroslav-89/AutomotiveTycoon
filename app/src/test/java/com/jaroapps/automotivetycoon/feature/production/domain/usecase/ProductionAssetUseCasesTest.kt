package com.jaroapps.automotivetycoon.feature.production.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionAssetUseCasesTest {

    @Test
    fun factoryConstructionDeductsInvestmentButDoesNotMakeCapacityAvailableImmediately() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val investment = Money.fromMajorUnits(35_000_000L, state.baseCurrency)
        val facility = FactoryFacility(
            id = FactoryFacilityId("new-regional-factory"),
            companyId = company.id,
            name = "Regional Assembly",
            location = "North region",
            status = FactoryFacilityStatus.UNDER_CONSTRUCTION,
            constructionQuartersRemaining = 2
        )
        val line = ProductionLine(
            id = ProductionLineId("regional-line-one"),
            facilityId = facility.id,
            name = "Regional assembly line",
            capacityUnitsPerQuarter = 2_000L,
            unitCostMultiplierBasisPoints = 10_500L,
            fixedOperatingCostPerQuarter = Money.fromMajorUnits(500_000L, state.baseCurrency)
        )

        val updated = BuildFactoryUseCase(repository).invoke(facility, listOf(line), investment)

        assertEquals(company.cash - investment, updated.companies.getValue(company.id).cash)
        assertEquals(facility, updated.factoryFacilities[facility.id])
        assertEquals(line, updated.productionLines[line.id])
        assertEquals(
            state.productionCapacityFor(company.id).totalCapacityUnits,
            updated.productionCapacityFor(company.id).totalCapacityUnits
        )
        assertEquals(updated, repository.currentGame.value)
    }

    @Test
    fun buildingFirstFactoryMigratesLegacyCapacityInsteadOfReplacingIt() = runBlocking {
        val repository = InMemoryGameRepository()
        val completeWorld = world()
        val company = completeWorld.companies.getValue(completeWorld.playerCompanyId)
        val starterFactory = completeWorld.factoryFacilities.values.single {
            it.companyId == company.id
        }
        val starterLine = completeWorld.productionLines.values.single {
            it.facilityId == starterFactory.id
        }
        val legacyWorld = completeWorld.copy(
            factoryFacilities = completeWorld.factoryFacilities - starterFactory.id,
            productionLines = completeWorld.productionLines - starterLine.id
        )
        repository.save(legacyWorld)
        val oldCapacity = legacyWorld.productionCapacityFor(company.id).ownedCapacityUnits
        val newFacility = FactoryFacility(
            id = FactoryFacilityId("first-physical-factory"),
            companyId = company.id,
            name = "First Physical Factory",
            location = "Home market",
            status = FactoryFacilityStatus.UNDER_CONSTRUCTION,
            constructionQuartersRemaining = 2
        )
        val newLine = ProductionLine(
            id = ProductionLineId("first-physical-line"),
            facilityId = newFacility.id,
            name = "New assembly line",
            capacityUnitsPerQuarter = 2_500L,
            unitCostMultiplierBasisPoints = 10_000L,
            fixedOperatingCostPerQuarter = Money.fromMajorUnits(600_000L, legacyWorld.baseCurrency)
        )

        val updated = BuildFactoryUseCase(repository).invoke(
            facility = newFacility,
            productionLines = listOf(newLine),
            constructionInvestment = Money.fromMajorUnits(35_000_000L, legacyWorld.baseCurrency)
        )

        // Legacy capacity is retained immediately; the newly built line is
        // present but unavailable until the factory's two-quarter build completes.
        assertEquals(oldCapacity, updated.productionCapacityFor(company.id).totalCapacityUnits)
        assertTrue(updated.factoryFacilities.values.any {
            it.id.value == "legacy-factory-${company.id.value}" &&
                it.status == FactoryFacilityStatus.OPERATIONAL
        })
        assertTrue(updated.productionLines.values.any {
            it.id.value == "legacy-line-${company.id.value}" &&
                it.capacityUnitsPerQuarter == oldCapacity
        })
        assertTrue(updated.factoryFacilities.values.any {
            it.id == newFacility.id &&
                it.status == FactoryFacilityStatus.UNDER_CONSTRUCTION
        })
        val commissionedFacility = newFacility.afterQuarterResolution().afterQuarterResolution()
        val commissioned = updated.copy(
            factoryFacilities = updated.factoryFacilities + (newFacility.id to commissionedFacility)
        )
        assertEquals(
            oldCapacity + newLine.capacityUnitsPerQuarter,
            commissioned.productionCapacityFor(company.id).totalCapacityUnits
        )
    }

    @Test
    fun newProductionLineExpandsAnOperationalFactory() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val factory = state.factoryFacilities.values.single { it.companyId == company.id }
        val investment = Money.fromMajorUnits(12_000_000L, state.baseCurrency)
        val line = ProductionLine(
            id = ProductionLineId("extra-line"),
            facilityId = factory.id,
            name = "Additional assembly line",
            capacityUnitsPerQuarter = 1_200L,
            unitCostMultiplierBasisPoints = 9_500L,
            fixedOperatingCostPerQuarter = Money.fromMajorUnits(250_000L, state.baseCurrency)
        )
        val beforeCapacity = state.productionCapacityFor(company.id).totalCapacityUnits

        val updated = AddProductionLineUseCase(repository).invoke(line, investment)

        assertEquals(beforeCapacity + 1_200L, updated.productionCapacityFor(company.id).totalCapacityUnits)
        assertEquals(company.cash - investment, updated.companies.getValue(company.id).cash)
        assertTrue(updated.productionLines.containsKey(line.id))
    }

    @Test
    fun contractSigningCreatesTemporaryCapacityAndDeductsSigningFee() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val signingFee = Money.fromMajorUnits(1_500_000L, state.baseCurrency)
        val contract = ContractManufacturingAgreement(
            id = ManufacturingContractId("temporary-overflow"),
            companyId = company.id,
            manufacturerName = "Rapid Assembly Partners",
            capacityUnitsPerQuarter = 3_000L,
            unitCostMultiplierBasisPoints = 12_500L,
            quarterlyFee = Money.fromMajorUnits(200_000L, state.baseCurrency),
            effectiveFrom = state.calendar,
            effectiveUntil = state.calendar.nextQuarter()
        )

        val updated = SignManufacturingContractUseCase(repository).invoke(contract, signingFee)

        assertEquals(company.cash - signingFee, updated.companies.getValue(company.id).cash)
        assertEquals(contract, updated.contractManufacturingAgreements[contract.id])
        assertEquals(3_000L, updated.productionCapacityFor(company.id).contractedCapacityUnits)
    }

    @Test
    fun contractCannotBeSignedForAnInactiveCompanyOrPastPeriod() = runBlocking {
        val repository = InMemoryGameRepository()
        val state = world()
        repository.save(state)
        val company = state.companies.getValue(state.playerCompanyId)
        val pastContract = ContractManufacturingAgreement(
            id = ManufacturingContractId("past-contract"),
            companyId = company.id,
            manufacturerName = "Old Supplier",
            capacityUnitsPerQuarter = 1_000L,
            unitCostMultiplierBasisPoints = 11_000L,
            quarterlyFee = Money.zero(state.baseCurrency),
            effectiveFrom = GameCalendar(state.calendar.year - 1, 1),
            effectiveUntil = GameCalendar(state.calendar.year - 1, 4)
        )

        assertTrue(runCatching {
            SignManufacturingContractUseCase(repository).invoke(
                pastContract,
                Money.zero(state.baseCurrency)
            )
        }.isFailure)
    }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Asset Acquisition Motors",
            brandName = "Acquisition",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_3L
        )
    )
}
