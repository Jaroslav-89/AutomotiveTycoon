package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*

import org.junit.Assert.assertTrue
import org.junit.Test

class QuarterOrdersValidatorTest {

    @Test
    fun gameStateValidatorRequiresCompanyToListItsProduct() {
        val state = validState()
        val company = state.companies.getValue(state.playerCompanyId)
        val invalidState = state.copy(
            companies = mapOf(company.id to company.copy(productIds = emptySet()))
        )

        val issues = GameStateValidator.validate(invalidState)

        assertTrue(issues.any { it.code == "product_not_linked_to_owner" })
    }

    @Test
    fun gameStateValidatorChecksProductCurrencies() {
        val state = validState()
        val product = state.products.getValue(ProductId("family-sedan"))
        val invalidState = state.copy(
            products = mapOf(
                product.id to product.copy(
                    listPrice = Money.fromMajorUnits(30_000L, CurrencyCode.EUR)
                )
            )
        )

        val issues = GameStateValidator.validate(invalidState)

        assertTrue(issues.any { it.code == "product_price_currency_mismatch" })
    }

    @Test
    fun acceptsValidPartialQuarterOrders() {
        val state = validState()
        val orders = QuarterOrders(
            productOrders = mapOf(
                ProductId("family-sedan") to ProductQuarterOrder(
                    plannedListPrice = Money.fromMajorUnits(32_000L, CurrencyCode.USD),
                    targetProductionUnits = 4_500L
                )
            ),
            marketingBudgetsByBrand = mapOf(
                BrandId("northstar") to Money.fromMajorUnits(2_000_000L, CurrencyCode.USD)
            ),
            marketResearchLevel = MarketResearchLevel.ADVANCED
        )

        assertTrue(QuarterOrdersValidator.validate(state, orders).isEmpty())
    }

    @Test
    fun acceptsEmptyOrdersForAnUnchangedPlan() {
        assertTrue(QuarterOrdersValidator.validate(validState(), QuarterOrders()).isEmpty())
    }

    @Test
    fun rejectsOrdersForAnotherCompanyProduct() {
        val state = validStateWithCompetitor()
        val orders = QuarterOrders(
            productOrders = mapOf(
                ProductId("competitor-suv") to ProductQuarterOrder(
                    plannedListPrice = Money.fromMajorUnits(45_000L, CurrencyCode.USD),
                    targetProductionUnits = 1_000L
                )
            )
        )

        val issues = QuarterOrdersValidator.validate(state, orders)

        assertTrue(issues.any { it.code == "product_not_owned_by_company" })
    }

    @Test
    fun rejectsMissingProductsAndInactiveProducts() {
        val state = validState().copy(
            products = validState().products +
                (ProductId("old-model") to activeProduct().copy(
                    id = ProductId("old-model"),
                    status = ProductStatus.DISCONTINUED
                ))
        ).let { gameState ->
            val company = gameState.companies.getValue(gameState.playerCompanyId)
            gameState.copy(
                companies = mapOf(
                    company.id to company.copy(
                        productIds = company.productIds + ProductId("old-model")
                    )
                )
            )
        }
        val orders = QuarterOrders(
            productOrders = mapOf(
                ProductId("missing-model") to ProductQuarterOrder(
                    plannedListPrice = Money.fromMajorUnits(20_000L, CurrencyCode.USD),
                    targetProductionUnits = 100L
                ),
                ProductId("old-model") to ProductQuarterOrder(
                    plannedListPrice = Money.fromMajorUnits(20_000L, CurrencyCode.USD),
                    targetProductionUnits = 100L
                )
            )
        )

        val issues = QuarterOrdersValidator.validate(state, orders)

        assertTrue(issues.any { it.code == "product_not_found" })
        assertTrue(issues.any { it.code == "product_not_active" })
    }

    @Test
    fun rejectsInvalidPriceProductionAndCurrency() {
        val state = validState()
        val orders = QuarterOrders(
            productOrders = mapOf(
                ProductId("family-sedan") to ProductQuarterOrder(
                    plannedListPrice = Money.zero(CurrencyCode.EUR),
                    targetProductionUnits = -1L
                )
            )
        )

        val issues = QuarterOrdersValidator.validate(state, orders)

        assertTrue(issues.any { it.code == "invalid_product_price" })
        assertTrue(issues.any { it.code == "product_order_currency_mismatch" })
        assertTrue(issues.any { it.code == "negative_production_target" })
    }

    @Test
    fun rejectsMarketingBudgetForAnotherBrand() {
        val state = validStateWithCompetitor()
        val orders = QuarterOrders(
            marketingBudgetsByBrand = mapOf(
                BrandId("competitor-brand") to Money.fromMajorUnits(1_000L, CurrencyCode.USD)
            )
        )

        val issues = QuarterOrdersValidator.validate(state, orders)

        assertTrue(issues.any { it.code == "brand_not_owned_by_company" })
    }

    @Test
    fun rejectsNegativeMarketingBudgetAndNonPlanningPhase() {
        val state = validState().copy(phase = GamePhase.REPORT)
        val orders = QuarterOrders(
            marketingBudgetsByBrand = mapOf(
                BrandId("northstar") to Money(-100L, CurrencyCode.USD)
            )
        )

        val issues = QuarterOrdersValidator.validate(state, orders)

        assertTrue(issues.any { it.code == "invalid_game_phase" })
        assertTrue(issues.any { it.code == "negative_marketing_budget" })
    }

    @Test
    fun bankruptCompanyCannotSubmitNewOrders() {
        val state = validState()
        val company = state.companies.getValue(state.playerCompanyId)
        val bankruptState = state.copy(
            companies = mapOf(company.id to company.copy(status = CompanyStatus.BANKRUPT))
        )

        val issues = QuarterOrdersValidator.validate(bankruptState, QuarterOrders())

        assertTrue(issues.any { it.code == "player_company_not_active" })
    }

    private fun validState(): GameState {
        val companyId = CompanyId("player-company")
        val brandId = BrandId("northstar")
        val productId = ProductId("family-sedan")
        val currency = CurrencyCode.USD
        val company = Company(
            id = companyId,
            name = "Northstar Automotive",
            foundingYear = 2027,
            strategicProfile = StrategicProfile.FAMILY,
            cash = Money.fromMajorUnits(250_000_000L, currency),
            debt = Money.zero(currency),
            brandIds = setOf(brandId),
            productIds = setOf(productId)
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

        return GameState(
            schemaVersion = 1,
            saveId = "orders-test",
            worldSeed = 42L,
            randomState = 42L,
            calendar = GameCalendar(year = 2027, quarter = 1),
            phase = GamePhase.PLANNING,
            baseCurrency = currency,
            playerCompanyId = companyId,
            companies = mapOf(companyId to company),
            brands = mapOf(brandId to brand),
            market = testMarket(currency),
            products = mapOf(productId to activeProduct())
        )
    }

    private fun validStateWithCompetitor(): GameState {
        val state = validState()
        val competitorId = CompanyId("competitor-company")
        val competitorBrandId = BrandId("competitor-brand")
        val competitorProductId = ProductId("competitor-suv")
        val currency = CurrencyCode.USD
        val competitor = Company(
            id = competitorId,
            name = "Summit Motors",
            foundingYear = 2020,
            strategicProfile = StrategicProfile.SUV,
            cash = Money.fromMajorUnits(100_000_000L, currency),
            debt = Money.zero(currency),
            brandIds = setOf(competitorBrandId),
            productIds = setOf(competitorProductId)
        )
        val competitorBrand = Brand(
            id = competitorBrandId,
            companyId = competitorId,
            name = "Summit",
            awareness = 0.3,
            reputation = 0.6,
            satisfaction = 0.6,
            loyaltyBySegment = MarketSegment.entries.associateWith { 0.2 }
        )
        val competitorProduct = activeProduct().copy(
            id = competitorProductId,
            brandId = competitorBrandId,
            name = "Summit SUV",
            targetSegment = MarketSegment.SUV,
            listPrice = Money.fromMajorUnits(45_000L, currency)
        )

        return state.copy(
            companies = state.companies + (competitorId to competitor),
            brands = state.brands + (competitorBrandId to competitorBrand),
            products = state.products + (competitorProductId to competitorProduct)
        )
    }

    private fun activeProduct(): VehicleModel = VehicleModel(
        id = ProductId("family-sedan"),
        brandId = BrandId("northstar"),
        name = "Northstar Sedan",
        targetSegment = MarketSegment.FAMILY,
        listPrice = Money.fromMajorUnits(32_000L, CurrencyCode.USD),
        unitProductionCost = Money.fromMajorUnits(24_000L, CurrencyCode.USD),
        qualityIndex = 0.72
    )

    private fun testMarket(currency: CurrencyCode): MarketState = MarketState(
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
}
