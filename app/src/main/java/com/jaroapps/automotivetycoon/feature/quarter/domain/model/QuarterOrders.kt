package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus

/**
 * Market research affects forecast accuracy, not the actual market outcome.
 * Costs mirror the reference prototype's current nominal baseline and are
 * expressed in major units of the game's base currency.
 */
enum class MarketResearchLevel(
    val forecastAccuracy: Double,
    val quarterlyCostMajorUnits: Long
) {
    NONE(forecastAccuracy = 0.20, quarterlyCostMajorUnits = 0L),
    BASIC(forecastAccuracy = 0.45, quarterlyCostMajorUnits = 250_000L),
    ADVANCED(forecastAccuracy = 0.72, quarterlyCostMajorUnits = 750_000L),
    PREMIUM(forecastAccuracy = 0.90, quarterlyCostMajorUnits = 1_800_000L);

    fun quarterlyCost(currency: CurrencyCode): Money =
        Money.fromMajorUnits(quarterlyCostMajorUnits, currency)
}

/**
 * Player's desired price and production volume for one active model in a quarter.
 *
 * These are planning inputs. Actual production and sales may differ after the
 * engine applies capacity, supply, demand and liquidity constraints.
 */
data class ProductQuarterOrder(
    val plannedListPrice: Money,
    val targetProductionUnits: Long
)

/**
 * Draft/confirmed player decisions for one quarter.
 *
 * Missing product entries leave that model's existing plan unchanged. Marketing
 * budgets are allocated by brand because several products may share a brand.
 */
data class QuarterOrders(
    val productOrders: Map<ProductId, ProductQuarterOrder> = emptyMap(),
    val marketingBudgetsByBrand: Map<BrandId, Money> = emptyMap(),
    val marketResearchLevel: MarketResearchLevel = MarketResearchLevel.NONE
)

data class QuarterOrdersValidationIssue(
    val code: String,
    val path: String,
    val message: String
)

object QuarterOrdersValidator {

    fun validate(
        state: GameState,
        orders: QuarterOrders
    ): List<QuarterOrdersValidationIssue> = buildList {
        if (state.phase != GamePhase.PLANNING) {
            add(
                QuarterOrdersValidationIssue(
                    code = "invalid_game_phase",
                    path = "phase",
                    message = "Quarter orders can only be changed during the planning phase."
                )
            )
        }

        val playerCompany = state.companies[state.playerCompanyId]
        if (playerCompany == null) {
            add(
                QuarterOrdersValidationIssue(
                    code = "player_company_missing",
                    path = "playerCompanyId",
                    message = "The player company does not exist."
                )
            )
        } else if (playerCompany.status != CompanyStatus.ACTIVE) {
            add(
                QuarterOrdersValidationIssue(
                    code = "player_company_not_active",
                    path = "playerCompanyId",
                    message = "A company that is not active cannot submit new quarter orders."
                )
            )
        }

        orders.productOrders.forEach { (productId, productOrder) ->
            val product = state.products[productId]
            if (product == null) {
                add(
                    QuarterOrdersValidationIssue(
                        code = "product_not_found",
                        path = "productOrders[$productId]",
                        message = "The selected product does not exist."
                    )
                )
            } else {
                val brand = state.brands[product.brandId]
                val isPlayerProduct = playerCompany != null &&
                    productId in playerCompany.productIds &&
                    brand?.companyId == playerCompany.id

                if (!isPlayerProduct) {
                    add(
                        QuarterOrdersValidationIssue(
                            code = "product_not_owned_by_player",
                            path = "productOrders[$productId]",
                            message = "Orders can only be submitted for products owned by the player company."
                        )
                    )
                }

                if (product.status != ProductStatus.ACTIVE) {
                    add(
                        QuarterOrdersValidationIssue(
                            code = "product_not_active",
                            path = "productOrders[$productId]",
                            message = "Only active products can receive price and production orders."
                        )
                    )
                }
            }

            if (productOrder.plannedListPrice.minorUnits <= 0L) {
                add(
                    QuarterOrdersValidationIssue(
                        code = "invalid_product_price",
                        path = "productOrders[$productId].plannedListPrice",
                        message = "Planned product price must be greater than zero."
                    )
                )
            }

            if (productOrder.plannedListPrice.currency != state.baseCurrency) {
                add(
                    QuarterOrdersValidationIssue(
                        code = "product_order_currency_mismatch",
                        path = "productOrders[$productId].plannedListPrice",
                        message = "Planned product price must use the game world's base currency."
                    )
                )
            }

            if (productOrder.targetProductionUnits < 0L) {
                add(
                    QuarterOrdersValidationIssue(
                        code = "negative_production_target",
                        path = "productOrders[$productId].targetProductionUnits",
                        message = "Production target cannot be negative."
                    )
                )
            }
        }

        orders.marketingBudgetsByBrand.forEach { (brandId, budget) ->
            val brand = state.brands[brandId]
            if (brand == null || playerCompany == null ||
                brand.companyId != playerCompany.id ||
                brandId !in playerCompany.brandIds
            ) {
                add(
                    QuarterOrdersValidationIssue(
                        code = "brand_not_owned_by_player",
                        path = "marketingBudgetsByBrand[$brandId]",
                        message = "Marketing budgets can only be assigned to brands owned by the player company."
                    )
                )
            }

            if (budget.isNegative()) {
                add(
                    QuarterOrdersValidationIssue(
                        code = "negative_marketing_budget",
                        path = "marketingBudgetsByBrand[$brandId]",
                        message = "Marketing budget cannot be negative."
                    )
                )
            }

            if (budget.currency != state.baseCurrency) {
                add(
                    QuarterOrdersValidationIssue(
                        code = "marketing_budget_currency_mismatch",
                        path = "marketingBudgetsByBrand[$brandId]",
                        message = "Marketing budget must use the game world's base currency."
                    )
                )
            }
        }
    }

    fun requireValid(
        state: GameState,
        orders: QuarterOrders
    ) {
        val issues = validate(state, orders)
        require(issues.isEmpty()) {
            issues.joinToString(separator = "\n") { "${it.path}: ${it.message}" }
        }
    }
}
