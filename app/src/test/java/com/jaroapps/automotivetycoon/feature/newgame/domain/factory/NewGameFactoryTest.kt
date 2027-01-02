package com.jaroapps.automotivetycoon.feature.newgame.domain.factory

import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.ManagementMode
import com.jaroapps.automotivetycoon.core.domain.model.managementMode
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.PlayerStartScenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewGameFactoryTest {

    @Test
    fun contractStartupHasNoOwnedFactoryAndUsesExistingContractAgreement() {
        val state = NewGameFactory().create(
            config(director = null, capital = 80_000_000L)
                .copy(startScenario = PlayerStartScenario.CONTRACT_STARTUP)
        )
        val company = state.companies.getValue(state.playerCompanyId)
        val capacity = state.productionCapacityFor(company.id, GameCalendar(2027, 1))
        val contract = state.contractManufacturingAgreements.values.single()

        assertEquals(0L, company.productionCapacityUnitsPerQuarter)
        assertEquals(Money.fromMajorUnits(78_500_000L, CurrencyCode.USD), company.cash)
        assertTrue(state.factoryFacilities.values.none { it.companyId == company.id })
        assertTrue(state.productionLines.values.none { line ->
            state.factoryFacilities[line.facilityId]?.companyId == company.id
        })
        assertEquals(0L, capacity.ownedCapacityUnits)
        assertEquals(3_000L, capacity.contractedCapacityUnits)
        assertEquals(Money.fromMajorUnits(200_000L, CurrencyCode.USD), capacity.fixedOperatingCosts)
        assertEquals(12_500L, contract.unitCostMultiplierBasisPoints)
        assertEquals(GameCalendar(2027, 1), contract.effectiveFrom)
        assertTrue(contract.isActiveFor(GameCalendar(2027, 2)))
        assertTrue(!contract.isActiveFor(GameCalendar(2027, 3)))
        assertEquals(Money.zero(CurrencyCode.USD), company.debt)
        assertTrue(GameStateValidator.validate(state).isEmpty())
    }

    @Test
    fun smallManufacturerStartsWithOneOwnedLineAndNoPartnerAgreement() {
        val state = NewGameFactory().create(
            config(director = null, capital = 140_000_000L)
                .copy(startScenario = PlayerStartScenario.SMALL_MANUFACTURER)
        )
        val company = state.companies.getValue(state.playerCompanyId)
        val capacity = state.productionCapacityFor(company.id)

        assertEquals(2_500L, company.productionCapacityUnitsPerQuarter)
        assertEquals(Money.fromMajorUnits(140_000_000L, CurrencyCode.USD), company.cash)
        assertEquals(2_500L, capacity.ownedCapacityUnits)
        assertEquals(0L, capacity.contractedCapacityUnits)
        assertEquals(Money.fromMajorUnits(412_500L, CurrencyCode.USD), capacity.fixedOperatingCosts)
        assertEquals(1, state.factoryFacilities.values.count { it.companyId == company.id })
        assertEquals(1, state.productionLines.values.count { line ->
            state.factoryFacilities[line.facilityId]?.companyId == company.id
        })
        assertTrue(state.contractManufacturingAgreements.values.none { it.companyId == company.id })
    }

    @Test
    fun regionalManufacturerRetainsReferenceCapacityAndOwnedFactory() {
        val state = NewGameFactory().create(
            config(director = null).copy(startScenario = PlayerStartScenario.REGIONAL_MANUFACTURER)
        )
        val company = state.companies.getValue(state.playerCompanyId)
        val capacity = state.productionCapacityFor(company.id)

        assertEquals(8_775L, company.productionCapacityUnitsPerQuarter)
        assertEquals(Money.fromMajorUnits(250_000_000L, CurrencyCode.USD), company.cash)
        assertEquals(8_775L, capacity.ownedCapacityUnits)
        assertEquals(Money.fromMajorUnits(1_447_875L, CurrencyCode.USD), capacity.fixedOperatingCosts)
        assertEquals(1, state.factoryFacilities.values.count { it.companyId == company.id })
        assertTrue(state.contractManufacturingAgreements.values.none { it.companyId == company.id })
    }

    @Test
    fun contractStartupCapitalMustCoverItsSigningFee() {
        val result = runCatching {
            config(director = null, capital = 1_000_000L)
                .copy(startScenario = PlayerStartScenario.CONTRACT_STARTUP)
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun createsValidWorldForManualManagement() {
        val state = NewGameFactory().create(config(director = null))
        val company = state.companies.getValue(state.playerCompanyId)

        assertNull(company.directorId)
        assertEquals(DirectorArchetype.entries.toSet(), state.directors.values.map { it.archetype }.toSet())
        assertEquals(DirectorArchetype.entries.size, state.directors.size)
        assertEquals(ManagementMode.MANUAL, company.managementMode)
        assertEquals(GamePhase.PLANNING, state.phase)
        assertEquals(2027, state.calendar.year)
        assertEquals(1, state.calendar.quarter)
        assertTrue(GameStateValidator.validate(state).isEmpty())
    }

    @Test
    fun assignsSelectedDirectorAndRetainsItsArchetype() {
        val state = NewGameFactory().create(config(DirectorArchetype.MARKET_ADAPTER))
        val company = state.companies.getValue(state.playerCompanyId)
        val director = state.directors.getValue(company.directorId!!)

        assertEquals(DirectorArchetype.MARKET_ADAPTER, director.archetype)
        assertEquals(DirectorArchetype.MARKET_ADAPTER.displayName, director.name)
        assertEquals(DirectorArchetype.entries.size, state.directors.size)
        assertEquals(ManagementMode.DIRECTOR_ASSISTED, company.managementMode)
        assertEquals(company.id, state.playerCompanyId)
        assertEquals(4, state.companies.size - 1)
    }

    @Test
    fun initializesCapitalAndOneLinkedBrandAndProduct() {
        val state = NewGameFactory().create(config(director = null, capital = 375_000_000L))
        val company = state.companies.getValue(state.playerCompanyId)

        assertEquals(
            Money.fromMajorUnits(375_000_000L, CurrencyCode.USD),
            company.cash
        )
        assertEquals(Money.zero(CurrencyCode.USD), company.debt)
        assertEquals(5, state.brands.size)
        assertEquals(5, state.products.size)
        assertTrue(company.brandIds.all { state.brands[it]?.companyId == company.id })
        assertTrue(company.productIds.all { state.brands[state.products.getValue(it).brandId]?.companyId == company.id })
        assertEquals(4, state.companies.keys.count { it != state.playerCompanyId })
        assertEquals(4, state.companies.values.count { it.id != state.playerCompanyId && it.productIds.isNotEmpty() })
    }

    @Test
    fun initializesAllFiveMarketSegmentsWithValidCurrencyAndBounds() {
        val state = NewGameFactory().create(config(director = null))

        assertEquals(MarketSegment.entries.toSet(), state.market.segments.keys)
        state.market.segments.values.forEach { segment ->
            assertEquals(CurrencyCode.USD, segment.averageBuyerBudget.currency)
            assertTrue(segment.potentialBuyers > 0)
            assertTrue(segment.preferenceIndex in 0.0..1.0)
            assertTrue(segment.priceSensitivity in 0.0..1.0)
        }
    }

    @Test
    fun worldCreationIsDeterministicForTheSameConfiguration() {
        val config = config(DirectorArchetype.PRODUCT_VISIONARY)
        val factory = NewGameFactory()

        assertEquals(factory.create(config), factory.create(config))
    }

    @Test
    fun rejectsInvalidConfiguration() {
        val blankName = runCatching { config(director = null).copy(companyName = " ") }
        val negativeCapital = runCatching {
            NewGameConfig(
                companyName = "Test Motors",
                brandName = "Test",
                strategicProfile = StrategicProfile.FAMILY,
                targetSegment = MarketSegment.FAMILY,
                initialCapitalMajorUnits = 0L,
                worldSeed = 42L
            )
        }

        assertTrue(blankName.isFailure)
        assertTrue(negativeCapital.isFailure)
    }

    private fun config(
        director: DirectorArchetype?,
        capital: Long = NewGameConfig.DEFAULT_INITIAL_CAPITAL
    ) = NewGameConfig(
        companyName = "Northstar Automotive",
        brandName = "Northstar",
        strategicProfile = StrategicProfile.MASS_MARKET,
        targetSegment = MarketSegment.ECONOMY,
        initialCapitalMajorUnits = capital,
        directorArchetype = director,
        worldSeed = 42L
    )
}
