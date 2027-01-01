package com.jaroapps.automotivetycoon.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectorAppointmentTest {

    @Test
    fun replacementIsScheduledForNextQuarterAndDoesNotRewriteCurrentAssignment() {
        val state = stateWithRoster()
        val company = state.companies.getValue(state.playerCompanyId)
        val nextDirector = state.directors.values.first { it.archetype == DirectorArchetype.MARKET_ADAPTER }

        val scheduled = DirectorAppointmentPolicy.scheduleForNextQuarter(state, nextDirector.id)

        assertEquals(company.directorId, scheduled.companies.getValue(company.id).directorId)
        assertEquals(GameCalendar(2027, 2), scheduled.directorAppointments.single().effectiveFrom)
        assertEquals(company.directorId, scheduled.directorAppointments.single().previousDirectorId)
        assertEquals(nextDirector.id, scheduled.directorAppointments.single().newDirectorId)
        assertEquals(DirectorAppointmentStatus.SCHEDULED, scheduled.directorAppointments.single().status)
    }

    @Test
    fun appointmentIsAppliedOnlyAtItsEffectiveQuarterAndHistoryIsRetained() {
        val scheduled = DirectorAppointmentPolicy.scheduleForNextQuarter(stateWithRoster(), null)
        val beforeEffectiveQuarter = DirectorAppointmentPolicy.applyAtQuarterStart(scheduled)
        assertEquals(
            scheduled.companies.getValue(scheduled.playerCompanyId).directorId,
            beforeEffectiveQuarter.companies.getValue(beforeEffectiveQuarter.playerCompanyId).directorId
        )

        val nextQuarter = beforeEffectiveQuarter.copy(
            calendar = beforeEffectiveQuarter.calendar.nextQuarter(),
            phase = GamePhase.PLANNING
        )
        val applied = DirectorAppointmentPolicy.applyAtQuarterStart(nextQuarter)

        assertNull(applied.companies.getValue(applied.playerCompanyId).directorId)
        assertEquals(DirectorAppointmentStatus.APPLIED, applied.directorAppointments.single().status)
        assertEquals(
            scheduled.directorAppointments.single().previousDirectorId,
            applied.directorAppointments.single().previousDirectorId
        )
        assertTrue(GameStateValidator.validate(applied).isEmpty())
    }

    @Test
    fun scheduleRejectsUnknownUnavailableOrUnchangedDirector() {
        val state = stateWithRoster()
        val unknown = runCatching {
            DirectorAppointmentPolicy.scheduleForNextQuarter(state, DirectorId("missing"))
        }
        val same = runCatching {
            DirectorAppointmentPolicy.scheduleForNextQuarter(
                state,
                state.companies.getValue(state.playerCompanyId).directorId
            )
        }

        assertTrue(unknown.isFailure)
        assertTrue(same.isFailure)
    }

    @Test
    fun onlyOneChangeCanBeScheduledForACompanyAndQuarter() {
        val state = stateWithRoster()
        val first = DirectorAppointmentPolicy.scheduleForNextQuarter(
            state,
            state.directors.values.first { it.archetype == DirectorArchetype.MARKET_ADAPTER }.id
        )
        val second = runCatching {
            DirectorAppointmentPolicy.scheduleForNextQuarter(
                first,
                first.directors.values.first { it.archetype == DirectorArchetype.FINANCIAL_STEWARD }.id
            )
        }

        assertTrue(second.isFailure)
    }

    @Test
    fun changingDirectorToNullSelectsManualManagementAfterEffectiveQuarter() {
        val state = stateWithRoster()
        val scheduled = DirectorAppointmentPolicy.scheduleForNextQuarter(state, null)
        val nextQuarter = scheduled.copy(
            calendar = scheduled.calendar.nextQuarter(),
            phase = GamePhase.PLANNING
        )
        val applied = DirectorAppointmentPolicy.applyAtQuarterStart(nextQuarter)

        assertEquals(ManagementMode.DIRECTOR_ASSISTED, state.companies.getValue(state.playerCompanyId).managementMode)
        assertEquals(ManagementMode.MANUAL, applied.companies.getValue(applied.playerCompanyId).managementMode)
    }

    private fun stateWithRoster(): GameState {
        val companyId = CompanyId("player")
        val brandId = BrandId("brand")
        val directors = DirectorArchetype.entries.associate { archetype ->
            val id = DirectorId("director-${archetype.name.lowercase()}")
            id to Director(id, archetype.displayName, archetype)
        }
        val selected = directors.values.first { it.archetype == DirectorArchetype.BALANCED }
        val company = Company(
            id = companyId,
            name = "Northstar Automotive",
            foundingYear = 2027,
            strategicProfile = StrategicProfile.FAMILY,
            cash = Money.fromMajorUnits(250_000_000L, CurrencyCode.USD),
            debt = Money.zero(CurrencyCode.USD),
            brandIds = setOf(brandId),
            directorId = selected.id
        )
        val brand = Brand(
            id = brandId,
            companyId = companyId,
            name = "Northstar",
            awareness = 0.2,
            reputation = 0.5,
            satisfaction = 0.5,
            loyaltyBySegment = MarketSegment.entries.associateWith { 0.1 }
        )
        val market = MarketState(
            macroEconomy = MacroEconomicState(EconomicCyclePhase.EXPANSION, 1.0, 1.0, 500, 0.25),
            segments = MarketSegment.entries.associateWith {
                MarketSegmentState(
                    potentialBuyers = 100_000L,
                    averageBuyerBudget = Money.fromMajorUnits(30_000L, CurrencyCode.USD),
                    preferenceIndex = 0.5,
                    priceSensitivity = 0.5
                )
            }
        )
        return GameState(
            schemaVersion = 1,
            saveId = "appointment-test",
            worldSeed = 1L,
            randomState = 1L,
            calendar = GameCalendar(2027, 1),
            phase = GamePhase.PLANNING,
            baseCurrency = CurrencyCode.USD,
            playerCompanyId = companyId,
            companies = mapOf(companyId to company),
            brands = mapOf(brandId to brand),
            market = market,
            directors = directors
        )
    }
}
