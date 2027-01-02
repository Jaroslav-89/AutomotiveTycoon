package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.Brand
import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.Company
import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.LoanContract
import com.jaroapps.automotivetycoon.core.domain.model.LoanStatus
import com.jaroapps.automotivetycoon.core.domain.model.EconomicCyclePhase
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProject
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel
import com.jaroapps.automotivetycoon.core.domain.model.ProductionCapacityBreakdown
import com.jaroapps.automotivetycoon.core.domain.model.ProductionSourceKind
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Immutable competitive quarter transition.
 *
 * Player and AI management plans are formed from the pre-resolution state.
 * Only after every company has committed its plan does the engine evolve the
 * market, allocate shared segment demand and settle production, sales and cash.
 *
 * Competitors use the same QuarterOrders, ManagementPlanValidator and executor
 * as the player. Their internal P&L is summarized separately from the player's
 * detailed report so company accounting is never mixed.
 */
object QuarterResolutionEngine {

    fun resolve(
        state: GameState,
        approvedPlan: ApprovedManagementPlan,
        yearToDateSpending: ManagementSpending = ManagementSpending.zero(state.baseCurrency)
    ): QuarterResolution = resolveInternal(
        state = state,
        approvedPlan = approvedPlan,
        yearToDateSpending = yearToDateSpending,
        matchedInputs = null,
        aiProductDevelopmentEnabled = true,
        aiFactoryInvestmentEnabled = true,
        aiFinancialManagementEnabled = true
    )

    /**
     * Regression-only control for long-horizon experiments that isolate price,
     * capacity or accounting effects. Normal gameplay enables AI product development,
     * factory investment and financial management; this path freezes all three.
     */
    internal fun resolveWithoutAiProductDevelopmentForRegression(
        state: GameState,
        approvedPlan: ApprovedManagementPlan,
        yearToDateSpending: ManagementSpending = ManagementSpending.zero(state.baseCurrency)
    ): QuarterResolution = resolveInternal(
        state = state,
        approvedPlan = approvedPlan,
        yearToDateSpending = yearToDateSpending,
        matchedInputs = null,
        aiProductDevelopmentEnabled = false,
        aiFactoryInvestmentEnabled = false,
        aiFinancialManagementEnabled = false
    )

    /**
     * Controlled exogenous inputs for matched-scenario tests. AI development is
     * also suppressed so explicit fixture runs remain stage-comparable.
     */
    internal fun resolveWithMatchedInputs(
        state: GameState,
        approvedPlan: ApprovedManagementPlan,
        matchedInputs: MatchedQuarterResolutionInputs,
        yearToDateSpending: ManagementSpending = ManagementSpending.zero(state.baseCurrency)
    ): QuarterResolution = resolveInternal(
        state = state,
        approvedPlan = approvedPlan,
        yearToDateSpending = yearToDateSpending,
        matchedInputs = matchedInputs,
        aiProductDevelopmentEnabled = false,
        aiFactoryInvestmentEnabled = false,
        aiFinancialManagementEnabled = false
    )

    private fun resolveInternal(
        state: GameState,
        approvedPlan: ApprovedManagementPlan,
        yearToDateSpending: ManagementSpending,
        matchedInputs: MatchedQuarterResolutionInputs?,
        aiProductDevelopmentEnabled: Boolean,
        aiFactoryInvestmentEnabled: Boolean,
        aiFinancialManagementEnabled: Boolean
    ): QuarterResolution {
        require(state.phase == GamePhase.PLANNING) {
            "A quarter can only be resolved from the planning phase."
        }
        val playerCompany = requireNotNull(state.companies[state.playerCompanyId]) {
            "Player company does not exist."
        }
        require(playerCompany.status == CompanyStatus.ACTIVE) {
            "Only an active player company can resolve a quarter."
        }

        val playerPrepared = ManagementPlanExecutor.prepareExecution(
            state = state,
            approvedPlan = approvedPlan,
            yearToDateSpending = yearToDateSpending,
            companyId = state.playerCompanyId
        )
        require(playerPrepared.isExecutable) {
            playerPrepared.validation.errors.joinToString(separator = "\n") { it.message }
        }

        // All AI policies observe the same pre-surprise state as the player.
        val executableByCompany = mutableMapOf<CompanyId, ExecutableManagementOrders>()
        executableByCompany[state.playerCompanyId] = requireNotNull(playerPrepared.orders)
        val activeCompetitorIds = state.companies.values
            .filter { it.id != state.playerCompanyId && it.status == CompanyStatus.ACTIVE }
            .map { it.id }
            .sortedBy { it.value }
        if (matchedInputs != null) {
            require(matchedInputs.competitorPlans.keys == activeCompetitorIds.toSet()) {
                "Matched fixture must provide exactly one approved plan for every active competitor."
            }
            require(matchedInputs.competitorPlans.values.all { it.period == state.calendar }) {
                "Every matched competitor plan must target the current quarter."
            }
        }
        // Financial and capacity decisions use the shared pre-surprise planning snapshot.
        val aiFinancialPlansByCompany = if (
            matchedInputs == null && aiFactoryInvestmentEnabled && aiFinancialManagementEnabled
        ) {
            activeCompetitorIds.associateWith { companyId ->
                AiFinancialManagementPolicy.plan(state, companyId)
            }
        } else if (matchedInputs == null && aiFactoryInvestmentEnabled) {
            activeCompetitorIds.associateWith { companyId ->
                AiFinancialManagementPlan(
                    companyId = companyId,
                    investment = AiFactoryInvestmentPolicy.investmentDecision(state, companyId)
                )
            }
        } else {
            emptyMap()
        }
        val aiFactoryInvestments = aiFinancialPlansByCompany.values.mapNotNull { it.investment }
        val newAiLoans = aiFinancialPlansByCompany.values.mapNotNull { it.newLoan }
        val loanProceedsByCompany = newAiLoans.associate { it.companyId to it.originalPrincipal }
        val earlyRepaymentByCompany = aiFinancialPlansByCompany.mapNotNull { (companyId, plan) ->
            plan.earlyRepaymentLoan?.let { companyId to it }
        }.toMap()

        val committedFacilities = state.factoryFacilities.toMutableMap()
        val committedLines = state.productionLines.toMutableMap()
        val committedContracts = state.contractManufacturingAgreements.toMutableMap()
        aiFactoryInvestments.forEach { decision ->
            when (decision) {
                is AiFactoryInvestmentDecision.ExpandLine ->
                    committedLines[decision.line.id] = decision.line
                is AiFactoryInvestmentDecision.BuildFactory -> {
                    committedFacilities[decision.facility.id] = decision.facility
                    committedLines[decision.line.id] = decision.line
                }
                is AiFactoryInvestmentDecision.SignContract ->
                    committedContracts[decision.contract.id] = decision.contract
            }
        }
        val capacityState = state.copy(
            factoryFacilities = committedFacilities,
            productionLines = committedLines,
            contractManufacturingAgreements = committedContracts
        )
        val financiallyAdjustedCompanies = state.companies.toMutableMap()
        val financiallyAdjustedLoans = state.loanContracts.toMutableMap()
        newAiLoans.forEach { loan ->
            val company = requireNotNull(financiallyAdjustedCompanies[loan.companyId])
            financiallyAdjustedCompanies[loan.companyId] = company.copy(
                cash = company.cash + loan.originalPrincipal,
                debt = company.debt + loan.originalPrincipal
            )
            financiallyAdjustedLoans[loan.id] = loan
        }
        earlyRepaymentByCompany.forEach { (companyId, loan) ->
            val company = requireNotNull(financiallyAdjustedCompanies[companyId])
            val payoff = loan.outstandingPrincipal + loan.earlyRepaymentFee()
            financiallyAdjustedCompanies[companyId] = company.copy(
                cash = company.cash - payoff,
                debt = company.debt - loan.outstandingPrincipal
            )
            financiallyAdjustedLoans[loan.id] = loan.closeByEarlyRepayment()
        }
        val financialPlanningState = capacityState.copy(
            companies = financiallyAdjustedCompanies,
            loanContracts = financiallyAdjustedLoans
        )

        activeCompetitorIds.forEach { companyId ->
            val aiPlan = matchedInputs?.competitorPlans?.get(companyId)
                ?: if (matchedInputs == null) {
                    AiCompetitorManagementPolicy.approvedPlan(
                        state = financialPlanningState,
                        companyId = companyId
                    )
                } else {
                    error("Matched fixture is missing competitor plan for " + companyId.value)
                }
            val aiPrepared = ManagementPlanExecutor.prepareExecution(
                state = financialPlanningState,
                approvedPlan = aiPlan,
                yearToDateSpending = ManagementSpending.zero(state.baseCurrency),
                companyId = companyId
            )
            require(aiPrepared.isExecutable) {
                "AI plan for " + companyId.value + " is invalid: " +
                    aiPrepared.validation.errors.joinToString("; ") { it.message }
            }
            executableByCompany[companyId] = requireNotNull(aiPrepared.orders)
        }

        // AI may start one cash-backed R&D programme from the same pre-surprise snapshot.
        // Matched-reference fixtures deliberately suppress these lifecycle decisions.
        val aiDevelopmentProjects = if (matchedInputs == null && aiProductDevelopmentEnabled) {
            activeCompetitorIds.mapNotNull { companyId ->
                AiVehicleDevelopmentPolicy.proposedProject(financialPlanningState, companyId)
            }
        } else {
            emptyList()
        }
        val aiDevelopmentProjectsByCompany = aiDevelopmentProjects.groupBy { it.companyId }

        val capitalInvestmentByCompany = aiFactoryInvestments.associate {
            it.companyId to it.upfrontSpend
        }

        val random = QuarterRandom(state.randomState)
        val nextMarket = matchedInputs?.marketAfterPlanning ?: advanceMarket(state.market, random)
        val currency = state.baseCurrency
        val capacityProfiles = financialPlanningState.companies.keys.associateWith { companyId ->
            financialPlanningState.productionCapacityFor(companyId, state.calendar)
        }

        // Apply every company's already-committed prices and age active models.
        val agedProducts = state.products.mapValues { (_, product) ->
            if (product.status != ProductStatus.ACTIVE) {
                product
            } else {
                val ownerId = state.brands[product.brandId]?.companyId
                val order = ownerId?.let(executableByCompany::get)
                    ?.quarterOrders?.productOrders?.get(product.id)
                product.copy(
                    listPrice = order?.plannedListPrice ?: product.listPrice,
                    modelAgeQuarters = (product.modelAgeQuarters + 1).coerceAtMost(240)
                )
            }
        }
        val agedState = state.copy(products = agedProducts, market = nextMarket)
        val activeOffers = agedProducts.values.filter { product ->
            val owner = state.brands[product.brandId]?.companyId?.let(state.companies::get)
            product.status == ProductStatus.ACTIVE && owner?.status == CompanyStatus.ACTIVE
        }.sortedBy { it.id.value }

        val demandBySegment = mutableMapOf<MarketSegment, Long>()
        val affordabilityBySegment = mutableMapOf<MarketSegment, Double>()
        val demandByProduct = mutableMapOf<ProductId, Long>()
        MarketSegment.entries.forEach { segment ->
            val marketSegment = nextMarket.segments.getValue(segment)
            val offers = activeOffers.filter { it.targetSegment == segment }
            val averageOfferPrice = capacityWeightedAveragePrice(offers, agedState, capacityProfiles)
            val affordability = affordabilityMultiplier(
                priceSensitivity = marketSegment.priceSensitivity,
                averageOfferPriceMajorUnits = averageOfferPrice,
                averageBuyerBudgetMajorUnits = marketSegment.averageBuyerBudget.toMajorUnits()
            )
            val surprise = if (matchedInputs == null) {
                val surpriseAmplitude = 0.01 + nextMarket.macroEconomy.volatilityIndex * 0.08
                1.0 + random.nextDouble(-surpriseAmplitude, surpriseAmplitude)
            } else {
                matchedInputs.demandMultipliersBySegment.getValue(segment)
            }
            val realizedDemand = (
                marketSegment.potentialBuyers.toDouble() * affordability * surprise
            ).roundToLong().coerceIn(0L, marketSegment.potentialBuyers)

            demandBySegment[segment] = realizedDemand
            affordabilityBySegment[segment] = affordability
            val scores = offers.map { product ->
                product.id.value to offerAttractiveness(product, agedState, segment)
            }
            demandByProduct.putAll(
                weightedLongAllocation(realizedDemand, scores).map { (id, amount) ->
                    ProductId(id) to amount
                }
            )
        }

        // Resolve every active company against its own approved/AI-prepared orders.
        val settlements = mutableMapOf<CompanyId, CompanyQuarterSettlement>()
        val productsAfterSales = agedProducts.toMutableMap()
        val updatedCompanies = state.companies.toMutableMap()
        val updatedDevelopmentProjects = state.vehicleDevelopmentProjects.toMutableMap().apply {
            aiDevelopmentProjects.forEach { project -> put(project.id, project) }
        }
        val updatedLoanContracts = state.loanContracts.toMutableMap().apply {
            newAiLoans.forEach { loan -> put(loan.id, loan) }
        }
        val playerAnnualRAndDBudget = approvedPlan.annualPlan.annualSpendingLimits.researchAndDevelopment
        val playerRAndDBudgetRemaining = Money(
            (playerAnnualRAndDBudget.minorUnits -
                yearToDateSpending.researchAndDevelopment.minorUnits).coerceAtLeast(0L),
            currency
        )
        val soldByProduct = mutableMapOf<ProductId, Long>()
        val marketingByBrand = mutableMapOf<BrandId, Money>()

        state.companies.values.sortedBy { it.id.value }.forEach { company ->
            if (company.status != CompanyStatus.ACTIVE) return@forEach
            val executable = requireNotNull(executableByCompany[company.id]) {
                "No approved orders were prepared for active company " + company.id.value
            }
            val settlement = settleCompany(
                company = company,
                products = agedProducts,
                demandByProduct = demandByProduct,
                executable = executable,
                macroInputCostIndex = nextMarket.macroEconomy.inputCostIndex,
                annualInterestRateBasisPoints = nextMarket.macroEconomy.annualInterestRateBasisPoints,
                loanContracts = (state.loanContracts.values + newAiLoans)
                    .filter { it.companyId == company.id },
                period = state.calendar,
                currency = currency,
                capacityProfile = capacityProfiles.getValue(company.id),
                developmentProjects = (
                    state.vehicleDevelopmentProjects.values.filter { it.companyId == company.id } +
                        aiDevelopmentProjectsByCompany[company.id].orEmpty()
                    ).sortedBy { it.id.value },
                capitalInvestmentSpend = capitalInvestmentByCompany[company.id] ?: Money.zero(currency),
                loanProceeds = loanProceedsByCompany[company.id] ?: Money.zero(currency),
                earlyRepaymentLoans = listOfNotNull(earlyRepaymentByCompany[company.id]),
                developmentBudgetRemaining = if (company.id == state.playerCompanyId) {
                    playerRAndDBudgetRemaining
                } else if (matchedInputs == null && aiProductDevelopmentEnabled) {
                    AiVehicleDevelopmentPolicy.quarterlyBudget(
                        financialPlanningState.companies.getValue(company.id).cash
                    )
                } else {
                    Money.zero(currency)
                },
                autoLaunchCompletedProjects = matchedInputs == null && aiProductDevelopmentEnabled &&
                    company.id != state.playerCompanyId,
                random = random
            )
            settlements[company.id] = settlement
            updatedDevelopmentProjects.putAll(settlement.updatedDevelopmentProjects)
            updatedLoanContracts.putAll(settlement.updatedLoanContracts)
            updatedCompanies[company.id] = settlement.updatedCompany
            productsAfterSales.putAll(settlement.updatedProducts)
            settlement.soldByProduct.forEach { (productId, units) -> soldByProduct[productId] = units }
            settlement.marketingByBrand.forEach { (brandId, amount) ->
                marketingByBrand[brandId] = amount
            }
        }

        val updatedBrands = updateBrands(
            state = state,
            products = productsAfterSales,
            soldByProduct = soldByProduct,
            demandByProduct = demandByProduct,
            marketingByBrand = marketingByBrand,
            currency = currency
        )
        val nextState = state.copy(
            randomState = random.state,
            phase = GamePhase.REPORT,
            companies = updatedCompanies,
            products = productsAfterSales,
            brands = updatedBrands,
            market = nextMarket,
            factoryFacilities = capacityState.factoryFacilities.mapValues { (_, facility) ->
                facility.afterQuarterResolution()
            },
            productionLines = capacityState.productionLines,
            contractManufacturingAgreements = capacityState.contractManufacturingAgreements,
            vehicleDevelopmentProjects = updatedDevelopmentProjects,
            loanContracts = updatedLoanContracts
        )
        GameStateValidator.requireValid(nextState)

        val playerSettlement = requireNotNull(settlements[state.playerCompanyId])
        val totalSalesBySegment = MarketSegment.entries.associateWith { segment ->
            settlements.values.sumOf { settlement ->
                settlement.products.filter { it.segment == segment }.sumOf { it.unitsSold }
            }
        }
        val playerDemandBySegment = MarketSegment.entries.associateWith { segment ->
            playerSettlement.products.filter { it.segment == segment }.sumOf { it.demandUnits }
        }
        val playerSalesBySegment = MarketSegment.entries.associateWith { segment ->
            playerSettlement.products.filter { it.segment == segment }.sumOf { it.unitsSold }
        }

        val segmentReports = MarketSegment.entries.map { segment ->
            val marketSegment = nextMarket.segments.getValue(segment)
            val playerDemand = playerDemandBySegment.getValue(segment)
            val playerSales = playerSalesBySegment.getValue(segment)
            val totalSales = totalSalesBySegment.getValue(segment)
            SegmentQuarterResult(
                segment = segment,
                potentialBuyers = marketSegment.potentialBuyers,
                averageBuyerBudget = marketSegment.averageBuyerBudget,
                marketDemandUnits = demandBySegment.getValue(segment),
                playerDemandUnits = playerDemand,
                playerUnitsSold = playerSales,
                unmetDemandUnits = (playerDemand - playerSales).coerceAtLeast(0L),
                affordabilityIndex = affordabilityBySegment.getValue(segment),
                totalUnitsSold = totalSales,
                playerMarketShare = share(playerSales, totalSales)
            )
        }

        val totalIndustryUnitsSold = totalSalesBySegment.values.fold(0L, Math::addExact)
        val competitorReports = state.companies.values
            .filter { it.id != state.playerCompanyId }
            .sortedBy { it.id.value }
            .map { company ->
                val settlement = settlements[company.id]
                val companySalesBySegment = MarketSegment.entries.associateWith { segment ->
                    settlement?.products?.filter { it.segment == segment }?.sumOf { it.unitsSold } ?: 0L
                }
                val competitorStatus = updatedCompanies.getValue(company.id).status
                if (settlement == null) {
                    CompetitorQuarterResult(
                        companyId = company.id,
                        companyName = company.name,
                        openingCash = company.cash,
                        closingCash = company.cash,
                        revenue = Money.zero(currency),
                        operatingProfit = Money.zero(currency),
                        netCashFlow = Money.zero(currency),
                        productionCapacityUnits = capacityProfiles.getValue(company.id).totalCapacityUnits,
                        requestedProductionUnits = 0L,
                        ownedProductionCapacityUnits = capacityProfiles.getValue(company.id).ownedCapacityUnits,
                        contractedProductionCapacityUnits = capacityProfiles.getValue(company.id).contractedCapacityUnits,
                        unitsProducedInOwnedFacilities = 0L,
                        unitsProducedByContractors = 0L,
                        unitsProduced = 0L,
                        unitsSold = 0L,
                        endingInventoryUnits = company.productIds.mapNotNull(productsAfterSales::get)
                            .sumOf { it.inventoryUnits },
                        marketShare = 0.0,
                        marketShareBySegment = MarketSegment.entries.associateWith { 0.0 },
                        status = competitorStatus,
                        capitalInvestmentSpend = Money.zero(currency),
                        closingDebt = company.debt
                    )
                } else {
                    val unitsSold = settlement.unitsSold
                    CompetitorQuarterResult(
                        companyId = company.id,
                        companyName = company.name,
                        openingCash = company.cash,
                        closingCash = settlement.updatedCompany.cash,
                        revenue = settlement.revenue,
                        operatingProfit = settlement.operatingProfit,
                        netCashFlow = settlement.netCashFlow,
                        productionCapacityUnits = settlement.productionCapacityUnits,
                        requestedProductionUnits = settlement.requestedProductionUnits,
                        ownedProductionCapacityUnits = settlement.ownedProductionCapacityUnits,
                        contractedProductionCapacityUnits = settlement.contractedProductionCapacityUnits,
                        unitsProducedInOwnedFacilities = settlement.unitsProducedInOwnedFacilities,
                        unitsProducedByContractors = settlement.unitsProducedByContractors,
                        unitsProduced = settlement.unitsProduced,
                        unitsSold = unitsSold,
                        endingInventoryUnits = settlement.endingInventoryUnits,
                        marketShare = share(unitsSold, totalIndustryUnitsSold),
                        marketShareBySegment = MarketSegment.entries.associateWith { segment ->
                            share(companySalesBySegment.getValue(segment), totalSalesBySegment.getValue(segment))
                        },
                        status = competitorStatus,
                        researchAndDevelopmentSpend = settlement.researchAndDevelopmentSpend,
                        capitalInvestmentSpend = settlement.capitalInvestmentSpend,
                        loanProceeds = settlement.loanProceeds,
                        loanPrincipalRepaid = settlement.loanPrincipalRepaid,
                        interestExpense = settlement.interestExpense,
                        closingDebt = settlement.updatedCompany.debt
                    )
                }
            }

        val player = playerSettlement.updatedCompany
        val playerShare = share(playerSettlement.unitsSold, totalIndustryUnitsSold)
        val warnings = buildList {
            if (state.factoryFacilities.isEmpty()) {
                add("Этот мир использует устаревшую общую квоту производства; физические заводы и линии отсутствуют.")
            } else {
                add("Производство учитывает собственные заводы и линии; контрактные мощности доступны как более дорогой внешний источник.")
            }
            if (playerSettlement.unitsProducedByContractors > 0L) {
                add("Часть выпуска выполнена внешним контрактным производителем по повышенной переменной себестоимости.")
            }
            add("AI-конкуренты используют детерминированные цены, адаптивный выпуск, маркетинг, исследования, разработку моделей, инвестиции в производственные мощности и управление кредитами; финансовые решения основаны на прогнозируемом вкладе выпуска и ограничениях ликвидности.")
            add("Постоянные расходы учитывают базовый отраслевой overhead; зарплаты, дилерская сеть, гарантия и налоги ещё не моделируются.")
            if (activeCompetitorIds.isEmpty()) {
                add("В игровом мире нет активных AI-конкурентов.")
            }
            if (player.status == CompanyStatus.BANKRUPT) {
                add("Компания игрока стала неплатёжеспособной: расчётный остаток денежных средств опустился ниже нуля.")
            }
            if (competitorReports.any { it.status == CompanyStatus.BANKRUPT }) {
                add("Одна или несколько конкурирующих компаний стали неплатёжеспособными.")
            }
        }
        val actualManagementSpending = playerSettlement.actualManagementSpending
        val report = QuarterReport(
            saveId = state.saveId,
            period = state.calendar,
            openingCash = playerCompany.cash,
            closingCash = player.cash,
            revenue = playerSettlement.revenue,
            productionCashSpend = playerSettlement.productionCashSpend,
            costOfGoodsSold = playerSettlement.costOfGoodsSold,
            fixedOperatingCosts = playerSettlement.fixedOperatingCosts,
            marketingSpend = playerSettlement.marketingSpend,
            marketResearchSpend = playerSettlement.marketResearchSpend,
            interestExpense = playerSettlement.interestExpense,
            storageCosts = playerSettlement.storageCosts,
            obsolescenceCosts = playerSettlement.obsolescenceCosts,
            operatingProfit = playerSettlement.operatingProfit,
            netCashFlow = playerSettlement.netCashFlow,
            productionCapacityUnits = playerSettlement.productionCapacityUnits,
            requestedProductionUnits = playerSettlement.requestedProductionUnits,
            unitsProduced = playerSettlement.unitsProduced,
            unitsSold = playerSettlement.unitsSold,
            endingInventoryUnits = playerSettlement.endingInventoryUnits,
            actualManagementSpending = actualManagementSpending,
            products = playerSettlement.products,
            segments = segmentReports,
            warnings = warnings,
            totalIndustryUnitsSold = totalIndustryUnitsSold,
            playerMarketShare = playerShare,
            competitors = competitorReports,
            ownedProductionCapacityUnits = playerSettlement.ownedProductionCapacityUnits,
            contractedProductionCapacityUnits = playerSettlement.contractedProductionCapacityUnits,
            unitsProducedInOwnedFacilities = playerSettlement.unitsProducedInOwnedFacilities,
            unitsProducedByContractors = playerSettlement.unitsProducedByContractors,
            researchAndDevelopmentSpend = playerSettlement.researchAndDevelopmentSpend,
            loanPrincipalRepaid = playerSettlement.loanPrincipalRepaid
        )
        return QuarterResolution(nextState, report, playerPrepared.validation)
    }

    private data class CompanyQuarterSettlement(
        val updatedCompany: Company,
        val products: List<ProductQuarterResult>,
        val updatedProducts: Map<ProductId, VehicleModel>,
        val soldByProduct: Map<ProductId, Long>,
        val marketingByBrand: Map<BrandId, Money>,
        val revenue: Money,
        val productionCashSpend: Money,
        val costOfGoodsSold: Money,
        val fixedOperatingCosts: Money,
        val marketingSpend: Money,
        val marketResearchSpend: Money,
        val interestExpense: Money,
        val storageCosts: Money,
        val obsolescenceCosts: Money,
        val operatingProfit: Money,
        val netCashFlow: Money,
        val productionCapacityUnits: Long,
        val ownedProductionCapacityUnits: Long,
        val contractedProductionCapacityUnits: Long,
        val unitsProducedInOwnedFacilities: Long,
        val unitsProducedByContractors: Long,
        val requestedProductionUnits: Long,
        val unitsProduced: Long,
        val unitsSold: Long,
        val endingInventoryUnits: Long,
        val actualManagementSpending: ManagementSpending,
        val researchAndDevelopmentSpend: Money,
        val capitalInvestmentSpend: Money,
        val loanProceeds: Money,
        val updatedDevelopmentProjects: Map<VehicleDevelopmentProjectId, VehicleDevelopmentProject>,
        val loanPrincipalRepaid: Money,
        val updatedLoanContracts: Map<com.jaroapps.automotivetycoon.core.domain.model.LoanId, LoanContract>
    )

    private fun settleCompany(
        company: Company,
        products: Map<ProductId, VehicleModel>,
        demandByProduct: Map<ProductId, Long>,
        executable: ExecutableManagementOrders,
        macroInputCostIndex: Double,
        annualInterestRateBasisPoints: Int,
        loanContracts: List<LoanContract>,
        period: GameCalendar,
        currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode,
        capacityProfile: ProductionCapacityBreakdown,
        developmentProjects: List<VehicleDevelopmentProject>,
        developmentBudgetRemaining: Money,
        capitalInvestmentSpend: Money,
        loanProceeds: Money,
        earlyRepaymentLoans: List<LoanContract>,
        autoLaunchCompletedProjects: Boolean,
        random: QuarterRandom
    ): CompanyQuarterSettlement {
        val companyProducts = company.productIds
            .mapNotNull(products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        val orders = executable.quarterOrders
        val marketingByBrand = orders.marketingBudgetsByBrand
        val marketingSpend = marketingByBrand.values.fold(Money.zero(currency)) { total, amount ->
            total + amount
        }
        val researchSpend = orders.marketResearchLevel.quarterlyCost(currency)
        val allActiveLoanContracts = loanContracts.filter { it.status == LoanStatus.ACTIVE }
        val earlyRepaymentIds = earlyRepaymentLoans.map { it.id }.toSet()
        require(earlyRepaymentLoans.all { repayment ->
            repayment.companyId == company.id &&
                allActiveLoanContracts.any { it.id == repayment.id }
        }) { "AI early repayment must reference an active loan owned by the settling company." }
        val loansRepaidEarly = allActiveLoanContracts.filter { it.id in earlyRepaymentIds }
        val activeLoanContracts = allActiveLoanContracts.filterNot { it.id in earlyRepaymentIds }
        val loanPayments = activeLoanContracts.mapNotNull { loan ->
            loan.paymentDue(period)?.let { payment -> loan to payment }
        }
        val scheduledPrincipalRepaid = loanPayments.fold(Money.zero(currency)) { total, (_, payment) ->
            total + payment.principal
        }
        val earlyPrincipalRepaid = loansRepaidEarly.fold(Money.zero(currency)) { total, loan ->
            total + loan.outstandingPrincipal
        }
        val loanPrincipalRepaid = scheduledPrincipalRepaid + earlyPrincipalRepaid
        val earlyRepaymentFees = loansRepaidEarly.fold(Money.zero(currency)) { total, loan ->
            total + loan.earlyRepaymentFee()
        }
        val contractedLoanInterest = loanPayments.fold(Money.zero(currency)) { total, (_, payment) ->
            total + payment.interest
        }
        // Count early-paid loans when reconciling aggregate legacy debt so they
        // are not treated as an additional untracked borrowing in this quarter.
        val recordedLoanPrincipal = allActiveLoanContracts.fold(Money.zero(currency)) { total, loan ->
            total + loan.outstandingPrincipal
        }
        val openingDebtIncludingNewLoans = company.debt + loanProceeds
        val legacyDebt = Money(
            (openingDebtIncludingNewLoans.minorUnits - recordedLoanPrincipal.minorUnits)
                .coerceAtLeast(0L),
            currency
        )
        val legacyInterest = legacyDebt.scaleByBasisPoints(
            (annualInterestRateBasisPoints / 4.0).roundToLong()
        )
        val interestExpense = legacyInterest + contractedLoanInterest + earlyRepaymentFees
        val updatedLoanContracts = loanPayments.associate { (loan, _) ->
            loan.id to loan.recordPayment(period)
        } + loansRepaidEarly.associate { it.id to it.closeByEarlyRepayment() }
        val fixedCosts = estimateFixedOperatingCosts(
            company = company,
            products = companyProducts,
            productionFixedCosts = capacityProfile.fixedOperatingCosts,
            currency = currency
        )
        val mandatoryBeforeProduction = marketingSpend + researchSpend + interestExpense +
            loanPrincipalRepaid + fixedCosts + capitalInvestmentSpend
        var cashAvailableForProduction = (
            company.cash + loanProceeds - mandatoryBeforeProduction
            ).minorUnits.coerceAtLeast(0L)
        var rAndDBudgetAvailable = developmentBudgetRemaining.minorUnits.coerceAtLeast(0L)
        var developmentSpendMinorUnits = 0L
        val updatedDevelopmentProjects = mutableMapOf<VehicleDevelopmentProjectId, VehicleDevelopmentProject>()
        val developmentLaunchProducts = mutableMapOf<ProductId, VehicleModel>()
        var updatedProductIds = company.productIds

        developmentProjects.forEach { project ->
            if (project.status != VehicleDevelopmentStatus.IN_PROGRESS &&
                project.status != VehicleDevelopmentStatus.PAUSED
            ) return@forEach

            val installment = project.nextInstallment().minorUnits
            if (cashAvailableForProduction >= installment &&
                rAndDBudgetAvailable >= installment
            ) {
                cashAvailableForProduction -= installment
                rAndDBudgetAvailable -= installment
                developmentSpendMinorUnits = Math.addExact(
                    developmentSpendMinorUnits,
                    installment
                )
                val riskRoll = if (project.quartersCompleted + 1 == project.duration.quarters) {
                    random.nextDouble()
                } else {
                    0.0
                }
                val advancedProject = project.recordPaidQuarter(riskRoll)
                if (autoLaunchCompletedProjects &&
                    advancedProject.status == VehicleDevelopmentStatus.COMPLETED
                ) {
                    val productId = ProductId("product-from-${project.id.value}")
                    require(productId !in products && productId !in developmentLaunchProducts) {
                        "AI development project generated a duplicate product ID."
                    }
                    val launchedProduct = VehicleModel(
                        id = productId,
                        brandId = advancedProject.brandId,
                        name = advancedProject.modelName,
                        targetSegment = advancedProject.targetSegment,
                        listPrice = advancedProject.listPrice,
                        unitProductionCost = advancedProject.unitProductionCost,
                        qualityIndex = requireNotNull(advancedProject.resolvedQualityIndex)
                    )
                    updatedDevelopmentProjects[project.id] = advancedProject.markLaunched(productId)
                    developmentLaunchProducts[productId] = launchedProduct
                    updatedProductIds = updatedProductIds + productId
                } else {
                    updatedDevelopmentProjects[project.id] = advancedProject
                }
            } else {
                updatedDevelopmentProjects[project.id] = project.pause()
            }
        }
        val researchAndDevelopmentSpend = Money(developmentSpendMinorUnits, currency)
        val productionCashAvailable = cashAvailableForProduction

        data class RemainingSource(
            val source: com.jaroapps.automotivetycoon.core.domain.model.ProductionCapacitySource,
            var remainingUnits: Long
        )
        val remainingSources = capacityProfile.sources.map {
            RemainingSource(it, it.capacityUnitsPerQuarter)
        }
        var remainingProductionCash = productionCashAvailable
        var productionCashSpend = Money.zero(currency)
        var unitsProducedInOwnedFacilities = 0L
        var unitsProducedByContractors = 0L
        val producedByProduct = mutableMapOf<ProductId, Long>()
        val productionCostByProduct = mutableMapOf<ProductId, Money>()
        val requestedByProduct = mutableMapOf<ProductId, Long>()

        companyProducts.forEach { product ->
            val requested = orders.productOrders[product.id]?.targetProductionUnits ?: 0L
            requestedByProduct[product.id] = requested
            val baselineUnitCost = product.unitProductionCost.scaleByFactor(macroInputCostIndex)
            var remainingRequest = requested
            var productProduced = 0L
            var productCashCost = Money.zero(currency)

            remainingSources.forEach sourceLoop@ { source ->
                if (remainingRequest <= 0L ||
                    (remainingProductionCash <= 0L && baselineUnitCost.minorUnits > 0L) ||
                    source.remainingUnits <= 0L
                ) return@sourceLoop

                val unitCost = baselineUnitCost.scaleByBasisPoints(
                    source.source.unitCostMultiplierBasisPoints
                )
                val affordableUnits = if (unitCost.isZero()) remainingRequest
                    else remainingProductionCash / unitCost.minorUnits
                val produced = minOf(remainingRequest, source.remainingUnits, affordableUnits)
                if (produced <= 0L) return@sourceLoop

                val cashCost = unitCost * produced
                source.remainingUnits -= produced
                remainingRequest -= produced
                productProduced = Math.addExact(productProduced, produced)
                productCashCost += cashCost
                productionCashSpend += cashCost
                remainingProductionCash -= cashCost.minorUnits
                when (source.source.kind) {
                    ProductionSourceKind.CONTRACT_MANUFACTURING ->
                        unitsProducedByContractors = Math.addExact(unitsProducedByContractors, produced)
                    ProductionSourceKind.OWNED_FACTORY, ProductionSourceKind.LEGACY_CAPACITY ->
                        unitsProducedInOwnedFacilities = Math.addExact(unitsProducedInOwnedFacilities, produced)
                }
            }

            producedByProduct[product.id] = productProduced
            productionCostByProduct[product.id] = productCashCost
        }

        val productResults = mutableListOf<ProductQuarterResult>()
        val updatedProducts = mutableMapOf<ProductId, VehicleModel>()
        val soldByProduct = mutableMapOf<ProductId, Long>()
        var revenue = Money.zero(currency)
        var costOfGoodsSold = Money.zero(currency)
        var storageCosts = Money.zero(currency)
        var obsolescenceCosts = Money.zero(currency)

        companyProducts.forEach { product ->
            val produced = producedByProduct[product.id] ?: 0L
            val available = Math.addExact(product.inventoryUnits, produced)
            val demand = demandByProduct[product.id] ?: 0L
            val sold = minOf(available, demand)
            val closingInventory = available - sold
            val productRevenue = product.listPrice * sold
            val productProductionCost = productionCostByProduct[product.id] ?: Money.zero(currency)
            val availableBookValue = product.inventoryBookValue + productProductionCost
            val productCogs = if (available == 0L || sold == 0L) {
                Money.zero(currency)
            } else {
                availableBookValue.proportionalShare(sold, available)
            }
            val inventoryValueBeforeWriteDown = availableBookValue - productCogs
            val productStorage = inventoryValueBeforeWriteDown.scaleByBasisPoints(80L)
            val productObsolescence = inventoryValueBeforeWriteDown.scaleByBasisPoints(40L)
            val closingBookValue = inventoryValueBeforeWriteDown - productObsolescence

            updatedProducts[product.id] = product.copy(
                inventoryUnits = closingInventory,
                inventoryBookValue = closingBookValue
            )
            soldByProduct[product.id] = sold
            revenue += productRevenue
            costOfGoodsSold += productCogs
            storageCosts += productStorage
            obsolescenceCosts += productObsolescence
            productResults += ProductQuarterResult(
                productId = product.id,
                productName = product.name,
                segment = product.targetSegment,
                openingInventoryUnits = product.inventoryUnits,
                openingInventoryBookValue = product.inventoryBookValue,
                requestedProductionUnits = requestedByProduct[product.id] ?: 0L,
                producedUnits = produced,
                demandUnits = demand,
                unitsSold = sold,
                closingInventoryUnits = closingInventory,
                closingInventoryBookValue = closingBookValue,
                listPrice = product.listPrice,
                revenue = productRevenue,
                productionCashCost = productProductionCost,
                costOfGoodsSold = productCogs,
                inventoryWriteDown = productObsolescence
            )
        }

        val operatingProfit = revenue - costOfGoodsSold - fixedCosts - marketingSpend -
            researchSpend - researchAndDevelopmentSpend - interestExpense - storageCosts - obsolescenceCosts
        // Inventory write-downs affect book value/profit but are not a cash payment.
        val netCashFlow = revenue - productionCashSpend - fixedCosts - marketingSpend -
            researchSpend - researchAndDevelopmentSpend - capitalInvestmentSpend -
            interestExpense - loanPrincipalRepaid - storageCosts + loanProceeds
        val projectedCash = company.cash + netCashFlow
        val insolvent = projectedCash.isNegative()
        val closingCash = if (insolvent) Money.zero(currency) else projectedCash
        val updatedCompany = company.copy(
            cash = closingCash,
            debt = openingDebtIncludingNewLoans - loanPrincipalRepaid,
            productIds = updatedProductIds,
            status = if (insolvent) CompanyStatus.BANKRUPT else company.status
        )
        val actualSpending = ManagementSpending(
            marketing = marketingSpend,
            marketResearch = researchSpend,
            researchAndDevelopment = researchAndDevelopmentSpend,
            capitalInvestment = capitalInvestmentSpend
        )
        return CompanyQuarterSettlement(
            updatedCompany = updatedCompany,
            updatedLoanContracts = updatedLoanContracts,
            loanPrincipalRepaid = loanPrincipalRepaid,
            loanProceeds = loanProceeds,
            products = productResults,
            updatedProducts = updatedProducts + developmentLaunchProducts,
            soldByProduct = soldByProduct,
            marketingByBrand = marketingByBrand,
            revenue = revenue,
            productionCashSpend = productionCashSpend,
            costOfGoodsSold = costOfGoodsSold,
            fixedOperatingCosts = fixedCosts,
            marketingSpend = marketingSpend,
            marketResearchSpend = researchSpend,
            interestExpense = interestExpense,
            storageCosts = storageCosts,
            obsolescenceCosts = obsolescenceCosts,
            operatingProfit = operatingProfit,
            netCashFlow = netCashFlow,
            productionCapacityUnits = capacityProfile.totalCapacityUnits,
            ownedProductionCapacityUnits = capacityProfile.ownedCapacityUnits,
            contractedProductionCapacityUnits = capacityProfile.contractedCapacityUnits,
            unitsProducedInOwnedFacilities = unitsProducedInOwnedFacilities,
            unitsProducedByContractors = unitsProducedByContractors,
            requestedProductionUnits = requestedByProduct.values.fold(0L, Math::addExact),
            unitsProduced = producedByProduct.values.fold(0L, Math::addExact),
            unitsSold = productResults.sumOf { it.unitsSold },
            endingInventoryUnits = productResults.sumOf { it.closingInventoryUnits },
            actualManagementSpending = actualSpending,
            researchAndDevelopmentSpend = researchAndDevelopmentSpend,
            capitalInvestmentSpend = capitalInvestmentSpend,
            loanProceeds = loanProceeds,
            updatedDevelopmentProjects = updatedDevelopmentProjects
        )
    }

    private fun share(units: Long, total: Long): Double =
        if (total <= 0L) 0.0 else units.toDouble() / total.toDouble()

    private fun capacityWeightedAveragePrice(
        products: List<VehicleModel>,
        state: GameState,
        capacityProfiles: Map<CompanyId, ProductionCapacityBreakdown>
    ): Double {
        if (products.isEmpty()) return 0.0
        val countsByOwner = products.groupingBy { product ->
            state.brands[product.brandId]?.companyId
        }.eachCount()
        var weightedPrice = 0.0
        var totalCapacity = 0.0
        products.forEach { product ->
            val ownerId = state.brands[product.brandId]?.companyId
            val divisor = (countsByOwner[ownerId] ?: 1).coerceAtLeast(1)
            val weight = ((ownerId?.let(capacityProfiles::get)?.totalCapacityUnits ?: 0L).toDouble() / divisor)
                .coerceAtLeast(1.0)
            weightedPrice += product.listPrice.toMajorUnits() * weight
            totalCapacity += weight
        }
        return if (totalCapacity <= 0.0) 0.0 else weightedPrice / totalCapacity
    }

    private fun estimateFixedOperatingCosts(
        company: Company,
        products: List<VehicleModel>,
        productionFixedCosts: Money,
        currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
    ): Money {
        val overheadMultiplier = if (products.isEmpty()) 1.0 else {
            products.map { it.targetSegment.economyParameters().fixedOverheadMultiplier }.average()
        }
        val baseCosts = Money.fromMajorUnits(5_800_000L, currency) + productionFixedCosts
        return baseCosts.scaleByFactor(overheadMultiplier)
    }

    private fun updateBrands(
        state: GameState,
        products: Map<ProductId, VehicleModel>,
        soldByProduct: Map<ProductId, Long>,
        demandByProduct: Map<ProductId, Long>,
        marketingByBrand: Map<BrandId, Money>,
        currency: com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
    ): Map<BrandId, Brand> = state.brands.mapValues { (brandId, brand) ->
        val company = state.companies[brand.companyId]
        val brandProducts = company?.productIds.orEmpty().mapNotNull(products::get)
            .filter { it.brandId == brandId && it.status == ProductStatus.ACTIVE }
        if (brandProducts.isEmpty()) return@mapValues brand

        val sold = brandProducts.sumOf { soldByProduct[it.id] ?: 0L }
        val demand = brandProducts.sumOf { demandByProduct[it.id] ?: 0L }
        val focus = brandProducts.groupBy { it.targetSegment }
            .mapValues { (_, items) -> items.sumOf { soldByProduct[it.id] ?: 0L } }
            .maxByOrNull { it.value }?.key ?: brandProducts.first().targetSegment
        val quality = brandProducts.map { it.qualityIndex }.average()
        val freshness = brandProducts.map {
            modelAgeAppealMultiplier(it.targetSegment, it.modelAgeQuarters)
        }.average()
        val averagePrice = brandProducts.map { it.listPrice.toMajorUnits() }.average()
        val referencePrice = brandProducts.map {
            it.targetSegment.economyParameters().referencePriceMajorUnits.toDouble()
        }.average()
        val valueFit = (1.0 - abs(averagePrice / referencePrice - 1.0) * 0.35).coerceIn(0.55, 1.0)
        val fulfilment = if (demand <= 0L) 1.0 else (sold.toDouble() / demand).coerceIn(0.0, 1.0)
        val satisfactionTarget = (
            quality * 0.42 + freshness * 0.18 + valueFit * 0.18 + fulfilment * 0.22
        ).coerceIn(0.05, 0.98)
        val satisfaction = approach(brand.satisfaction, satisfactionTarget, 0.04)
        val reputationTarget = (
            quality * 0.42 + satisfaction * 0.22 + freshness * 0.16 +
                valueFit * 0.12 + brand.awareness * 0.08
        ).coerceIn(0.05, 0.98)
        val reputation = approach(brand.reputation, reputationTarget, 0.025)
        val marketingMajor = (marketingByBrand[brandId] ?: Money.zero(currency)).toMajorUnits()
        val marketingIntensity = (marketingMajor / 1_500_000.0).coerceIn(0.0, 2.0)
        val salesVisibility = (sold / 7_000.0).coerceIn(0.0, 1.0)
        val awareness = (
            brand.awareness + marketingIntensity * 0.0030 * (1.0 - brand.awareness) +
                salesVisibility * 0.0007 - 0.0010
        ).coerceIn(0.05, 0.98)
        val loyalty = MarketSegment.entries.associateWith { segment ->
            val target = if (segment == focus) {
                (0.08 + satisfaction * 0.36 + reputation * 0.26 + awareness * 0.18).coerceIn(0.02, 0.95)
            } else {
                (0.015 + awareness * 0.10).coerceIn(0.02, 0.95)
            }
            val rate = if (segment == focus) 0.025 else 0.01
            (brand.loyaltyBySegment.getValue(segment) +
                (target - brand.loyaltyBySegment.getValue(segment)) * rate).coerceIn(0.02, 0.95)
        }
        brand.copy(
            awareness = awareness,
            reputation = reputation,
            satisfaction = satisfaction,
            loyaltyBySegment = loyalty
        )
    }

    private fun approach(current: Double, target: Double, rate: Double): Double =
        (current + (target - current) * rate).coerceIn(0.0, 1.0)

    private fun advanceMarket(market: com.jaroapps.automotivetycoon.core.domain.model.MarketState, random: QuarterRandom): com.jaroapps.automotivetycoon.core.domain.model.MarketState {
        val oldMacro = market.macroEconomy
        val purchasingPowerTarget = when (oldMacro.cyclePhase) {
            EconomicCyclePhase.EXPANSION -> 1.18
            EconomicCyclePhase.PEAK -> 1.08
            EconomicCyclePhase.CONTRACTION -> 0.82
            EconomicCyclePhase.TROUGH -> 0.95
        }
        val purchasingNoise = random.nextDouble(-1.0, 1.0) *
            (0.004 + oldMacro.volatilityIndex * 0.035)
        val purchasingPower = (
            oldMacro.purchasingPowerIndex +
                (purchasingPowerTarget - oldMacro.purchasingPowerIndex) * 0.035 +
                purchasingNoise
            ).coerceIn(0.58, 1.45)
        val nextPhase = when (oldMacro.cyclePhase) {
            EconomicCyclePhase.EXPANSION ->
                if (purchasingPower >= 1.12) EconomicCyclePhase.PEAK else EconomicCyclePhase.EXPANSION
            EconomicCyclePhase.PEAK ->
                if (purchasingPower <= 1.02) EconomicCyclePhase.CONTRACTION else EconomicCyclePhase.PEAK
            EconomicCyclePhase.CONTRACTION ->
                if (purchasingPower <= 0.90) EconomicCyclePhase.TROUGH else EconomicCyclePhase.CONTRACTION
            EconomicCyclePhase.TROUGH ->
                if (purchasingPower >= 0.98) EconomicCyclePhase.EXPANSION else EconomicCyclePhase.TROUGH
        }
        val inputCostTarget = when (oldMacro.cyclePhase) {
            EconomicCyclePhase.EXPANSION -> 1.05
            EconomicCyclePhase.PEAK -> 1.12
            EconomicCyclePhase.CONTRACTION -> 0.95
            EconomicCyclePhase.TROUGH -> 0.90
        }
        val inputNoise = random.nextDouble(-1.0, 1.0) *
            (0.0015 + oldMacro.volatilityIndex * 0.008)
        val inputCost = (
            oldMacro.inputCostIndex +
                (inputCostTarget - oldMacro.inputCostIndex) * 0.045 +
                inputNoise
            ).coerceIn(0.82, 1.22)

        val targets = preferenceTargets(nextPhase)
        val preferenceNoise = 0.001 + oldMacro.volatilityIndex * 0.003
        val rawPreferences = MarketSegment.entries.associateWith { segment ->
            val current = market.segments.getValue(segment).preferenceIndex
            (
                current + (targets.getValue(segment) - current) * 0.045 +
                    random.nextDouble(-preferenceNoise, preferenceNoise)
                ).coerceAtLeast(0.018)
        }
        val preferenceTotal = rawPreferences.values.sum().coerceAtLeast(0.0001)
        val normalized = rawPreferences.mapValues { it.value / preferenceTotal }
        val buyerPool = market.segments.values.fold(0L) { total, segment ->
            Math.addExact(total, segment.potentialBuyers)
        }
        val buyerCounts = weightedLongAllocation(
            buyerPool,
            MarketSegment.entries.map { it.name to normalized.getValue(it) }
        )
        val updatedSegments = MarketSegment.entries.associateWith { segment ->
            val old = market.segments.getValue(segment)
            val budgetScale = purchasingPower / oldMacro.purchasingPowerIndex
            segment to old.copy(
                potentialBuyers = buyerCounts.getValue(segment.name),
                averageBuyerBudget = old.averageBuyerBudget.scaleByFactor(budgetScale),
                preferenceIndex = normalized.getValue(segment)
            )
        }.mapValues { it.value.second }
        return market.copy(
            macroEconomy = oldMacro.copy(
                cyclePhase = nextPhase,
                purchasingPowerIndex = purchasingPower,
                inputCostIndex = inputCost
            ),
            segments = updatedSegments
        )
    }

    private fun preferenceTargets(phase: EconomicCyclePhase): Map<MarketSegment, Double> = when (phase) {
        EconomicCyclePhase.EXPANSION, EconomicCyclePhase.PEAK -> mapOf(
            MarketSegment.ECONOMY to 0.25,
            MarketSegment.FAMILY to 0.24,
            MarketSegment.SUV to 0.20,
            MarketSegment.SPORT to 0.13,
            MarketSegment.PREMIUM to 0.18
        )
        EconomicCyclePhase.CONTRACTION, EconomicCyclePhase.TROUGH -> mapOf(
            MarketSegment.ECONOMY to 0.35,
            MarketSegment.FAMILY to 0.27,
            MarketSegment.SUV to 0.19,
            MarketSegment.SPORT to 0.08,
            MarketSegment.PREMIUM to 0.11
        )
    }
}
