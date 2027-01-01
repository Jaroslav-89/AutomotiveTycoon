package com.jaroapps.automotivetycoon.domain.model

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
    val market: MarketState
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
 * checks references between companies, brands, the player company and market.
 */
object GameStateValidator {

    fun validate(state: GameState): List<GameStateValidationIssue> = buildList {
        val playerCompany = state.companies[state.playerCompanyId]
        if (playerCompany == null) {
            add(
                GameStateValidationIssue(
                    code = "player_company_missing",
                    path = "playerCompanyId",
                    message = "The selected player company does not exist in the game state."
                )
            )
        } else if (playerCompany.status != CompanyStatus.ACTIVE) {
            add(
                GameStateValidationIssue(
                    code = "player_company_not_active",
                    path = "playerCompanyId",
                    message = "The player company must be active."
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
