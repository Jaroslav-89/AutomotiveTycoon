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
    val directors: Map<DirectorId, Director> = emptyMap(),
    /** Scheduled and applied director changes; applied entries are retained as history. */
    val directorAppointments: List<DirectorAppointment> = emptyList(),
    val factoryFacilities: Map<FactoryFacilityId, FactoryFacility> = emptyMap(),
    val productionLines: Map<ProductionLineId, ProductionLine> = emptyMap(),
    val contractManufacturingAgreements: Map<ManufacturingContractId, ContractManufacturingAgreement> = emptyMap(),
    val vehicleDevelopmentProjects: Map<VehicleDevelopmentProjectId, VehicleDevelopmentProject> = emptyMap(),
    val loanContracts: Map<LoanId, LoanContract> = emptyMap()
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

            if (product.inventoryBookValue.currency != state.baseCurrency) {
                add(
                    GameStateValidationIssue(
                        code = "product_inventory_currency_mismatch",
                        path = "products[$key].inventoryBookValue",
                        message = "Product inventory book value must use the game world's base currency."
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

        state.directorAppointments.forEachIndexed { index, appointment ->
            val path = "directorAppointments[$index]"
            if (state.companies[appointment.companyId] == null) {
                add(
                    GameStateValidationIssue(
                        code = "director_appointment_company_missing",
                        path = "$path.companyId",
                        message = "Director appointment references a company that does not exist."
                    )
                )
            }
            appointment.previousDirectorId?.let { directorId ->
                if (state.directors[directorId] == null) {
                    add(
                        GameStateValidationIssue(
                            code = "director_appointment_previous_director_missing",
                            path = "$path.previousDirectorId",
                            message = "Director appointment references a previous director that does not exist."
                        )
                    )
                }
            }
            appointment.newDirectorId?.let { directorId ->
                if (state.directors[directorId] == null) {
                    add(
                        GameStateValidationIssue(
                            code = "director_appointment_new_director_missing",
                            path = "$path.newDirectorId",
                            message = "Director appointment references a new director that does not exist."
                        )
                    )
                }
            }
            when (appointment.status) {
                DirectorAppointmentStatus.SCHEDULED -> if (
                    appointment.effectiveFrom.toQuarterIndex() <= state.calendar.toQuarterIndex()
                ) {
                    add(
                        GameStateValidationIssue(
                            code = "director_appointment_overdue",
                            path = "$path.effectiveFrom",
                            message = "A scheduled director appointment must be applied at its quarter boundary."
                        )
                    )
                }
                DirectorAppointmentStatus.APPLIED -> if (
                    appointment.effectiveFrom.toQuarterIndex() > state.calendar.toQuarterIndex()
                ) {
                    add(
                        GameStateValidationIssue(
                            code = "director_appointment_applied_early",
                            path = "$path.status",
                            message = "A director appointment cannot be applied before its effective quarter."
                        )
                    )
                }
            }
        }

        if (state.directorAppointments.map { it.effectiveFrom.toQuarterIndex() } !=
            state.directorAppointments.map { it.effectiveFrom.toQuarterIndex() }.sorted()
        ) {
            add(
                GameStateValidationIssue(
                    code = "director_appointments_out_of_order",
                    path = "directorAppointments",
                    message = "Director appointment history must be stored chronologically."
                )
            )
        }

        state.directorAppointments
            .groupBy { it.companyId to it.effectiveFrom }
            .filterValues { it.size > 1 }
            .keys
            .forEach { (companyId, effectiveFrom) ->
                add(
                    GameStateValidationIssue(
                        code = "duplicate_director_appointment",
                        path = "directorAppointments[$companyId,$effectiveFrom]",
                        message = "Only one director change can be scheduled for a company in a quarter."
                    )
                )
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

        state.factoryFacilities.forEach { (key, facility) ->
            if (key != facility.id) {
                add(
                    GameStateValidationIssue(
                        code = "factory_facility_key_mismatch",
                        path = "factoryFacilities[$key]",
                        message = "Factory facility map key does not match the facility ID."
                    )
                )
            }
            if (state.companies[facility.companyId] == null) {
                add(
                    GameStateValidationIssue(
                        code = "factory_owner_missing",
                        path = "factoryFacilities[$key].companyId",
                        message = "Factory facility references a company that does not exist."
                    )
                )
            }
        }

        state.productionLines.forEach { (key, line) ->
            if (key != line.id) {
                add(
                    GameStateValidationIssue(
                        code = "production_line_key_mismatch",
                        path = "productionLines[$key]",
                        message = "Production line map key does not match the line ID."
                    )
                )
            }
            val facility = state.factoryFacilities[line.facilityId]
            if (facility == null) {
                add(
                    GameStateValidationIssue(
                        code = "production_line_facility_missing",
                        path = "productionLines[$key].facilityId",
                        message = "Production line references a factory that does not exist."
                    )
                )
            }
            if (line.fixedOperatingCostPerQuarter.currency != state.baseCurrency) {
                add(
                    GameStateValidationIssue(
                        code = "production_line_currency_mismatch",
                        path = "productionLines[$key].fixedOperatingCostPerQuarter",
                        message = "Production line operating cost must use the game world's base currency."
                    )
                )
            }
        }

        state.contractManufacturingAgreements.forEach { (key, contract) ->
            if (key != contract.id) {
                add(
                    GameStateValidationIssue(
                        code = "manufacturing_contract_key_mismatch",
                        path = "contractManufacturingAgreements[$key]",
                        message = "Manufacturing contract map key does not match the contract ID."
                    )
                )
            }
            if (state.companies[contract.companyId] == null) {
                add(
                    GameStateValidationIssue(
                        code = "manufacturing_contract_company_missing",
                        path = "contractManufacturingAgreements[$key].companyId",
                        message = "Manufacturing contract references a company that does not exist."
                    )
                )
            }
            if (contract.quarterlyFee.currency != state.baseCurrency) {
                add(
                    GameStateValidationIssue(
                        code = "manufacturing_contract_currency_mismatch",
                        path = "contractManufacturingAgreements[$key].quarterlyFee",
                        message = "Manufacturing contract fee must use the game world's base currency."
                    )
                )
            }
        }

        state.vehicleDevelopmentProjects.forEach { (key, project) ->
            if (key != project.id) {
                add(
                    GameStateValidationIssue(
                        code = "vehicle_development_project_key_mismatch",
                        path = "vehicleDevelopmentProjects[$key]",
                        message = "Development project map key does not match the project's own ID."
                    )
                )
            }
            val company = state.companies[project.companyId]
            if (company == null) {
                add(
                    GameStateValidationIssue(
                        code = "vehicle_development_company_missing",
                        path = "vehicleDevelopmentProjects[$key].companyId",
                        message = "Development project references a company that does not exist."
                    )
                )
            }
            val brand = state.brands[project.brandId]
            if (brand == null || company == null ||
                brand.companyId != company.id ||
                project.brandId !in company.brandIds
            ) {
                add(
                    GameStateValidationIssue(
                        code = "vehicle_development_brand_not_owned",
                        path = "vehicleDevelopmentProjects[$key].brandId",
                        message = "Development project must reference a brand owned by its company."
                    )
                )
            }
            if (listOf(
                project.listPrice,
                project.unitProductionCost,
                project.totalBudget,
                project.amountPaid
            ).any { it.currency != state.baseCurrency }) {
                add(
                    GameStateValidationIssue(
                        code = "vehicle_development_currency_mismatch",
                        path = "vehicleDevelopmentProjects[$key]",
                        message = "Development project money values must use the game world's base currency."
                    )
                )
            }
            project.launchedProductId?.let { productId ->
                val product = state.products[productId]
                if (product == null || company == null ||
                    product.brandId != project.brandId ||
                    productId !in company.productIds
                ) {
                    add(
                        GameStateValidationIssue(
                            code = "vehicle_development_launched_product_missing",
                            path = "vehicleDevelopmentProjects[$key].launchedProductId",
                            message = "Launched development project must reference a product owned by its company."
                        )
                    )
                }
            }
        }

        state.loanContracts.forEach { (key, loan) ->
            if (key != loan.id) {
                add(GameStateValidationIssue(
                    code = "loan_contract_key_mismatch",
                    path = "loanContracts[$key]",
                    message = "Loan contract map key does not match the contract ID."
                ))
            }
            val company = state.companies[loan.companyId]
            if (company == null) {
                add(GameStateValidationIssue(
                    code = "loan_contract_company_missing",
                    path = "loanContracts[$key].companyId",
                    message = "Loan contract references a company that does not exist."
                ))
            } else if (loan.outstandingPrincipal.currency != company.debt.currency) {
                add(GameStateValidationIssue(
                    code = "loan_contract_currency_mismatch",
                    path = "loanContracts[$key].outstandingPrincipal",
                    message = "Loan contract currency must match the owning company's debt currency."
                ))
            }
            if (loan.originalPrincipal.currency != state.baseCurrency ||
                loan.outstandingPrincipal.currency != state.baseCurrency
            ) {
                add(GameStateValidationIssue(
                    code = "loan_contract_base_currency_mismatch",
                    path = "loanContracts[$key]",
                    message = "Loan contract amounts must use the game world's base currency."
                ))
            }
        }
        state.companies.values.forEach { company ->
            val recordedDebt = state.loanContracts.values
                .filter { it.companyId == company.id && it.status == LoanStatus.ACTIVE }
                .fold(Money.zero(state.baseCurrency)) { total, loan ->
                    total + loan.outstandingPrincipal
                }
            if (recordedDebt > company.debt) {
                add(GameStateValidationIssue(
                    code = "loan_contracts_exceed_company_debt",
                    path = "companies[${company.id}].debt",
                    message = "Active loan principal cannot exceed the company's aggregate debt."
                ))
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
