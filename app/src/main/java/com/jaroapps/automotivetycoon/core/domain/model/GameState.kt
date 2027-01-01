package com.jaroapps.automotivetycoon.core.domain.model

data class GameState(
    val schemaVersion: Int,
    val saveId: String,
    val worldSeed: Long,
    val randomState: Long,
    val calendar: GameCalendar,
    val phase: GamePhase,
    val baseCurrency: CurrencyCode,
    val playerCompanyId: CompanyId,
    val companies: Map<CompanyId, Company>,
    val brands: Map<BrandId, Brand>,
    val market: MarketState,
    val products: Map<ProductId, VehicleModel> = emptyMap(),
    val directors: Map<DirectorId, Director> = emptyMap()
) {
    init {
        require(schemaVersion > 0) { "Save schema version must be positive." }
        require(saveId.isNotBlank()) { "Save ID must not be blank." }
    }
}

data class GameStateValidationIssue(
    val code: String,
    val path: String,
    val message: String
)

/**
 * Validates relationships across the game-state aggregate.
 *
 * Individual model constructors validate their own fields. This validator
 * checks references between companies, brands, products, the player company
 * and market currencies.
 */
object GameStateValidator {

    fun validate(state: GameState): List<GameStateValidationIssue> = buildList {
        if (state.companies[state.playerCompanyId] == null) {
            add(
                GameStateValidationIssue(
                    code = "player_company_missing",
                    path = "playerCompanyId",
                    message = "The selected player company does not exist in the game state."
                )
            )
        }

        state.companies.forEach { (key, company) ->
            if (key != company.id) {
                add(
                    GameStateValidationIssue(
                        code = "company_key_mismatch",
                        path = "companies[$key]",
                        message = "Company map key does not match the company's own ID."
                    )
                )
            }

            company.directorId?.let { directorId ->
                if (state.directors[directorId] == null) {
                    add(
                        GameStateValidationIssue(
                            code = "company_director_missing",
                            path = "companies[$key].directorId",
                            message = "Company references a director that does not exist: ${directorId.value}."
                        )
                    )
                }
            }

            if (company.cash.currency != state.baseCurrency) {
                add(
                    GameStateValidationIssue(
                        code = "company_cash_currency_mismatch",
                        path = "companies[$key].cash",
                        message = "Company cash must use the game world's base currency."
                    )
                )
            }

            if (company.debt.currency != state.baseCurrency) {
                add(
                    GameStateValidationIssue(
                        code = "company_debt_currency_mismatch",
                        path = "companies[$key].debt",
                        message = "Company debt must use the game world's base currency."
                    )
                )
            }

            company.brandIds.forEach { brandId ->
                val brand = state.brands[brandId]
                if (brand == null) {
                    add(
                        GameStateValidationIssue(
                            code = "company_brand_missing",
                            path = "companies[$key].brandIds",
                            message = "Company references a brand that does not exist: ${brandId.value}."
                        )
                    )
                } else if (brand.companyId != company.id) {
                    add(
                        GameStateValidationIssue(
                            code = "company_brand_owner_mismatch",
                            path = "companies[$key].brandIds",
                            message = "Referenced brand is owned by a different company."
                        )
                    )
                }
            }

            company.productIds.forEach { productId ->
                val product = state.products[productId]
                if (product == null) {
                    add(
                        GameStateValidationIssue(
                            code = "company_product_missing",
                            path = "companies[$key].productIds",
                            message = "Company references a product that does not exist: ${productId.value}."
                        )
                    )
                } else if (product.brandId !in company.brandIds) {
                    add(
                        GameStateValidationIssue(
                            code = "company_product_brand_mismatch",
                            path = "companies[$key].productIds",
                            message = "Company product must use one of the company's brands."
                        )
                    )
                }
            }
        }

        state.brands.forEach { (key, brand) ->
            if (key != brand.id) {
                add(
                    GameStateValidationIssue(
                        code = "brand_key_mismatch",
                        path = "brands[$key]",
                        message = "Brand map key does not match the brand's own ID."
                    )
                )
            }

            val owner = state.companies[brand.companyId]
            if (owner == null) {
                add(
                    GameStateValidationIssue(
                        code = "brand_owner_missing",
                        path = "brands[$key].companyId",
                        message = "Brand owner does not exist in the game state."
                    )
                )
            } else if (brand.id !in owner.brandIds) {
                add(
                    GameStateValidationIssue(
                        code = "brand_not_linked_to_owner",
                        path = "brands[$key].companyId",
                        message = "Brand owner must list this brand in its brand IDs."
                    )
                )
            }
        }

        state.products.forEach { (key, product) ->
            if (key != product.id) {
                add(
                    GameStateValidationIssue(
                        code = "product_key_mismatch",
                        path = "products[$key]",
                        message = "Product map key does not match the product's own ID."
                    )
                )
            }

            if (product.listPrice.currency != state.baseCurrency) {
                add(
                    GameStateValidationIssue(
                        code = "product_price_currency_mismatch",
                        path = "products[$key].listPrice",
                        message = "Product list price must use the game world's base currency."
                    )
                )
            }

            if (product.unitProductionCost.currency != state.baseCurrency) {
                add(
                    GameStateValidationIssue(
                        code = "product_cost_currency_mismatch",
                        path = "products[$key].unitProductionCost",
                        message = "Product unit cost must use the game world's base currency."
                    )
                )
            }

            val brand = state.brands[product.brandId]
            if (brand == null) {
                add(
                    GameStateValidationIssue(
                        code = "product_brand_missing",
                        path = "products[$key].brandId",
                        message = "Product references a brand that does not exist."
                    )
                )
            } else {
                val owner = state.companies[brand.companyId]
                if (owner == null) {
                    add(
                        GameStateValidationIssue(
                            code = "product_owner_missing",
                            path = "products[$key].brandId",
                            message = "Product brand owner does not exist."
                        )
                    )
                } else if (product.id !in owner.productIds) {
                    add(
                        GameStateValidationIssue(
                            code = "product_not_linked_to_owner",
                            path = "products[$key].brandId",
                            message = "The company that owns the product brand must list this product."
                        )
                    )
                }
            }
        }

        state.directors.forEach { (key, director) ->
            if (key != director.id) {
                add(
                    GameStateValidationIssue(
                        code = "director_key_mismatch",
                        path = "directors[$key]",
                        message = "Director map key does not match the director's own ID."
                    )
                )
            }
        }

        state.companies.values.mapNotNull { it.directorId }
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { directorId ->
                add(
                    GameStateValidationIssue(
                        code = "director_assigned_to_multiple_companies",
                        path = "directors[$directorId]",
                        message = "A director can only be assigned to one company at a time."
                    )
                )
            }

        state.market.segments.forEach { (segment, marketSegment) ->
            if (marketSegment.averageBuyerBudget.currency != state.baseCurrency) {
                add(
                    GameStateValidationIssue(
                        code = "market_budget_currency_mismatch",
                        path = "market.segments[$segment].averageBuyerBudget",
                        message = "Market budgets must use the game world's base currency."
                    )
                )
            }
        }
    }

    fun requireValid(state: GameState) {
        val issues = validate(state)
        require(issues.isEmpty()) {
            issues.joinToString(separator = "\n") { "${it.path}: ${it.message}" }
        }
    }
}
