package com.jaroapps.automotivetycoon.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStateValidatorTest {

    @Test
    fun acceptsConsistentGameState() {
        val state = validState()

        assertTrue(GameStateValidator.validate(state).isEmpty())
    }

    @Test
    fun acceptsBankruptPlayerCompanyAsTerminalGameState() {
        val state = validState()
        val company = state.companies.getValue(state.playerCompanyId)
        val bankruptState = state.copy(
            companies = mapOf(company.id to company.copy(status = CompanyStatus.BANKRUPT))
        )

        assertTrue(GameStateValidator.validate(bankruptState).isEmpty())
    }

    @Test
    fun acceptsManualManagementWithoutAssignedDirector() {
        val state = validState()
        val company = state.companies.getValue(state.playerCompanyId)

        assertEquals(null, company.directorId)
        assertTrue(state.directors.isEmpty())
        assertTrue(GameStateValidator.validate(state).isEmpty())
    }

    @Test
    fun reportsCompanyReferenceToMissingDirector() {
        val state = validState()
        val company = state.companies.getValue(state.playerCompanyId)
        val brokenState = state.copy(
            companies = mapOf(company.id to company.copy(directorId = DirectorId("missing")))
        )

        val issues = GameStateValidator.validate(brokenState)

        assertTrue(issues.any { it.code == "company_director_missing" })
    }

    @Test
    fun reportsDirectorMapKeyMismatch() {
        val state = validState()
        val director = Director(
            id = DirectorId("director-1"),
            name = "Alex Morgan",
            archetype = DirectorArchetype.BALANCED
        )
        val brokenState = state.copy(
            directors = mapOf(DirectorId("wrong-key") to director)
        )

        val issues = GameStateValidator.validate(brokenState)

        assertTrue(issues.any { it.code == "director_key_mismatch" })
    }

    @Test
    fun reportsDirectorAssignedToMultipleCompanies() {
        val state = validState()
        val player = state.companies.getValue(state.playerCompanyId)
        val secondCompanyId = CompanyId("second-company")
        val directorId = DirectorId("shared-director")
        val director = Director(
            id = directorId,
            name = "Alex Morgan",
            archetype = DirectorArchetype.BALANCED
        )
        val secondCompany = Company(
            id = secondCompanyId,
            name = "Second Motors",
            foundingYear = 2027,
            strategicProfile = StrategicProfile.FAMILY,
            cash = Money.fromMajorUnits(100_000L, CurrencyCode.USD),
            debt = Money.zero(CurrencyCode.USD),
            brandIds = emptySet(),
            directorId = directorId
        )
        val updatedPlayer = player.copy(directorId = directorId)
        val updatedState = state.copy(
            companies = mapOf(
                updatedPlayer.id to updatedPlayer,
                secondCompanyId to secondCompany
            ),
            directors = mapOf(directorId to director)
        )

        val issues = GameStateValidator.validate(updatedState)

        assertTrue(issues.any { it.code == "director_assigned_to_multiple_companies" })
    }

    @Test
    fun reportsMissingPlayerCompany() {
        val state = validState().copy(playerCompanyId = CompanyId("missing"))

        val issues = GameStateValidator.validate(state)

        assertEquals(listOf("player_company_missing"), issues.map { it.code })
    }

    @Test
    fun reportsBrandThatIsNotLinkedFromItsOwner() {
        val state = validState()
        val company = state.companies.getValue(state.playerCompanyId)
        val updatedCompany = company.copy(brandIds = emptySet())
        val brokenState = state.copy(companies = mapOf(updatedCompany.id to updatedCompany))

        val issues = GameStateValidator.validate(brokenState)

        assertTrue(issues.any { it.code == "brand_not_linked_to_owner" })
    }

    @Test
    fun reportsCurrencyMismatches() {
        val state = validState()
        val company = state.companies.getValue(state.playerCompanyId)
        val updatedCompany = company.copy(
            cash = Money.fromMajorUnits(100L, CurrencyCode.EUR)
        )
        val brokenState = state.copy(companies = mapOf(updatedCompany.id to updatedCompany))

        val issues = GameStateValidator.validate(brokenState)

        assertTrue(issues.any { it.code == "company_cash_currency_mismatch" })
    }

    private fun validState(): GameState {
        val companyId = CompanyId("player-company")
        val brandId = BrandId("player-brand")
        val currency = CurrencyCode.USD

        val company = Company(
            id = companyId,
            name = "Northstar Automotive",
            foundingYear = 2027,
            strategicProfile = StrategicProfile.FAMILY,
            cash = Money.fromMajorUnits(250_000_000L, currency),
            debt = Money.zero(currency),
            brandIds = setOf(brandId)
        )

        val brand = Brand(
            id = brandId,
            companyId = companyId,
            name = "Northstar",
            awareness = 0.1,
            reputation = 0.5,
            satisfaction = 0.5,
            loyaltyBySegment = MarketSegment.entries.associateWith { 0.1 }
        )

        val market = MarketState(
            macroEconomy = MacroEconomicState(
                cyclePhase = EconomicCyclePhase.EXPANSION,
                purchasingPowerIndex = 1.0,
                inputCostIndex = 1.0,
                annualInterestRateBasisPoints = 500,
                volatilityIndex = 0.25
            ),
            segments = MarketSegment.entries.associateWith {
                MarketSegmentState(
                    potentialBuyers = 100_000L,
                    averageBuyerBudget = Money.fromMajorUnits(30_000L, currency),
                    preferenceIndex = 0.5,
                    priceSensitivity = 0.5
                )
            }
        )

        return GameState(
            schemaVersion = 1,
            saveId = "test-save",
            worldSeed = 42L,
            randomState = 42L,
            calendar = GameCalendar(year = 2027, quarter = 1),
            phase = GamePhase.PLANNING,
            baseCurrency = currency,
            playerCompanyId = companyId,
            companies = mapOf(companyId to company),
            brands = mapOf(brandId to brand),
            market = market
        )
    }
}
