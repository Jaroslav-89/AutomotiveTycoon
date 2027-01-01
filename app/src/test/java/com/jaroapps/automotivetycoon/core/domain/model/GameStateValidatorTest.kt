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
