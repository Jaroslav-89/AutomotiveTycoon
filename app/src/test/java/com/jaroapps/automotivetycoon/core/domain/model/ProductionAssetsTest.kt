package com.jaroapps.automotivetycoon.core.domain.model

import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionAssetsTest {

    @Test
    fun newWorldCreatesAnOperationalFactoryAndLineForEveryCompany() {
        val state = world()

        assertEquals(state.companies.size, state.factoryFacilities.size)
        assertEquals(state.companies.size, state.productionLines.size)
        state.companies.values.forEach { company ->
            val factory = state.factoryFacilities.values.single { it.companyId == company.id }
            val line = state.productionLines.values.single { it.facilityId == factory.id }

            assertEquals(FactoryFacilityStatus.OPERATIONAL, factory.status)
            assertEquals(company.productionCapacityUnitsPerQuarter, line.capacityUnitsPerQuarter)
            assertEquals(10_000L, line.unitCostMultiplierBasisPoints)
            assertEquals(
                company.productionCapacityUnitsPerQuarter,
                state.productionCapacityFor(company.id).ownedCapacityUnits
            )
        }
        assertTrue(GameStateValidator.validate(state).isEmpty())
    }

    @Test
    fun factoryUnderConstructionContributesNoCapacityUntilItsFinalQuarterCloses() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val factory = state.factoryFacilities.values.single { it.companyId == company.id }
        val building = factory.copy(
            status = FactoryFacilityStatus.UNDER_CONSTRUCTION,
            constructionQuartersRemaining = 2
        )
        val stateWithBuilding = state.copy(
            factoryFacilities = state.factoryFacilities + (factory.id to building)
        )

        assertEquals(0L, stateWithBuilding.productionCapacityFor(company.id).ownedCapacityUnits)

        val afterFirstQuarter = building.afterQuarterResolution()
        assertEquals(FactoryFacilityStatus.UNDER_CONSTRUCTION, afterFirstQuarter.status)
        assertEquals(1, afterFirstQuarter.constructionQuartersRemaining)

        val afterSecondQuarter = afterFirstQuarter.afterQuarterResolution()
        assertEquals(FactoryFacilityStatus.OPERATIONAL, afterSecondQuarter.status)
        assertEquals(0, afterSecondQuarter.constructionQuartersRemaining)

        val commissionedState = stateWithBuilding.copy(
            factoryFacilities = stateWithBuilding.factoryFacilities + (factory.id to afterSecondQuarter)
        )
        assertEquals(
            state.productionLines.values.single { it.facilityId == factory.id }.capacityUnitsPerQuarter,
            commissionedState.productionCapacityFor(company.id).ownedCapacityUnits
        )
    }

    @Test
    fun closedFactoriesAndLinesDoNotContributeCapacityOrFixedOperatingCosts() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val factory = state.factoryFacilities.values.single { it.companyId == company.id }
        val line = state.productionLines.values.single { it.facilityId == factory.id }
        val closedState = state.copy(
            factoryFacilities = state.factoryFacilities + (
                factory.id to factory.copy(status = FactoryFacilityStatus.CLOSED)
            )
        )

        val capacity = closedState.productionCapacityFor(company.id)

        assertEquals(0L, capacity.ownedCapacityUnits)
        assertTrue(capacity.sources.isEmpty())
        assertEquals(Money.zero(state.baseCurrency), capacity.fixedOperatingCosts)
        assertEquals(0L, state.productionLines[line.id]?.capacityUnitsPerQuarter ?: 0L)
            .let { /* source remains in state, but its closed factory makes it unavailable */ }
    }

    @Test
    fun manufacturingContractCapacityAndRecurringFeeApplyOnlyDuringContractPeriod() {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val current = state.calendar
        val contract = ContractManufacturingAgreement(
            id = ManufacturingContractId("short-term-overflow"),
            companyId = company.id,
            manufacturerName = "Rapid Assembly Partners",
            capacityUnitsPerQuarter = 2_500L,
            unitCostMultiplierBasisPoints = 12_500L,
            quarterlyFee = Money.fromMajorUnits(300_000L, state.baseCurrency),
            effectiveFrom = current,
            effectiveUntil = current.nextQuarter()
        )
        val withContract = state.copy(
            contractManufacturingAgreements = mapOf(contract.id to contract)
        )

        val active = withContract.productionCapacityFor(company.id, current)
        val nextQuarter = withContract.productionCapacityFor(company.id, current.nextQuarter())
        val expired = withContract.productionCapacityFor(company.id, current.nextQuarter().nextQuarter())

        assertEquals(2_500L, active.contractedCapacityUnits)
        assertEquals(contract.quarterlyFee, active.fixedOperatingCosts - state.productionCapacityFor(company.id).fixedOperatingCosts)
        assertEquals(2_500L, nextQuarter.contractedCapacityUnits)
        assertEquals(0L, expired.contractedCapacityUnits)
        assertTrue(active.sources.any { it.kind == ProductionSourceKind.CONTRACT_MANUFACTURING })
    }

    @Test
    fun gameStateValidatorRejectsProductionLinesWithoutAnExistingFactory() {
        val state = world()
        val orphan = state.productionLines.values.single().copy(
            facilityId = FactoryFacilityId("missing-factory")
        )
        val invalid = state.copy(
            productionLines = mapOf(orphan.id to orphan)
        )

        assertTrue(
            GameStateValidator.validate(invalid).any {
                it.code == "production_line_facility_missing"
            }
        )
    }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Production Test Motors",
            brandName = "Production",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_1L
        )
    )
}
