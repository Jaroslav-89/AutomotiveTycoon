package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposal
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalId
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalPeriod
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money

/** Annual ceilings and year-to-date actual spending share the same exact-money type. */
data class ManagementSpending(
    val marketing: Money,
    val marketResearch: Money,
    val researchAndDevelopment: Money,
    val capitalInvestment: Money
) {
    init {
        val amounts = listOf(marketing, marketResearch, researchAndDevelopment, capitalInvestment)
        require(amounts.map { it.currency }.distinct().size == 1) {
            "All management spending categories must use the same currency."
        }
        require(amounts.none { it.isNegative() }) {
            "Management spending cannot be negative."
        }
    }

    companion object {
        fun zero(currency: CurrencyCode) = ManagementSpending(
            marketing = Money.zero(currency),
            marketResearch = Money.zero(currency),
            researchAndDevelopment = Money.zero(currency),
            capitalInvestment = Money.zero(currency)
        )
    }
}

/** Annual strategic direction and spending ceilings. */
data class AnnualManagementPlan(
    val year: Int,
    val strategicFocus: MarketSegment,
    val marketResearchLevel: MarketResearchLevel,
    val annualSpendingLimits: ManagementSpending,
    val minimumCashReserve: Money
) {
    init {
        require(year >= 1) { "Management-plan year must be positive." }
        require(minimumCashReserve.currency == annualSpendingLimits.marketing.currency) {
            "Minimum cash reserve and annual spending limits must use the same currency."
        }
        require(!minimumCashReserve.isNegative()) {
            "Minimum cash reserve cannot be negative."
        }
    }
}

enum class ManagementPlanSource { PLAYER_MANUAL, PLAYER_DIRECTOR_PROPOSAL, AI_POLICY }

data class ManagementPlanApproval(
    val annualSource: ManagementPlanSource,
    val quarterlySource: ManagementPlanSource,
    val annualProposalId: ManagementProposalId? = null,
    val quarterlyProposalId: ManagementProposalId? = null,
    val annualModifiedFromProposal: Boolean = false,
    val quarterlyModifiedFromProposal: Boolean = false
) {
    init {
        require((annualSource == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL) ==
            (annualProposalId != null)) {
            "Annual director-approved decisions must retain their proposal ID."
        }
        require((quarterlySource == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL) ==
            (quarterlyProposalId != null)) {
            "Quarterly director-approved decisions must retain their proposal ID."
        }
        require(!annualModifiedFromProposal ||
            annualSource == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL) {
            "Only a director proposal can be marked as modified for the annual plan."
        }
        require(!quarterlyModifiedFromProposal ||
            quarterlySource == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL) {
            "Only a director proposal can be marked as modified for quarterly orders."
        }
    }

    companion object {
        fun manual() = ManagementPlanApproval(
            annualSource = ManagementPlanSource.PLAYER_MANUAL,
            quarterlySource = ManagementPlanSource.PLAYER_MANUAL
        )

        fun aiPolicy() = ManagementPlanApproval(
            annualSource = ManagementPlanSource.AI_POLICY,
            quarterlySource = ManagementPlanSource.AI_POLICY
        )
    }
}

data class ApprovedManagementPlan(
    val period: GameCalendar,
    val annualPlan: AnnualManagementPlan,
    val quarterOrders: QuarterOrders,
    val approval: ManagementPlanApproval
)

/** Converts only reviewed director proposals into an approved plan. */
object ManagementPlanApprovalFactory {
    fun fromReviewedProposals(
        period: GameCalendar,
        annualProposal: ManagementProposal<AnnualManagementPlan>?,
        quarterlyProposal: ManagementProposal<QuarterOrders>?,
        annualPlan: AnnualManagementPlan,
        quarterOrders: QuarterOrders
    ): ApprovedManagementPlan {
        require(annualPlan.year == period.year) {
            "The annual plan must target the selected in-game year."
        }
        require(annualProposal != null || quarterlyProposal != null) {
            "At least one reviewed director proposal is required."
        }
        annualProposal?.let { proposal ->
            require(proposal.period == ManagementProposalPeriod.ANNUAL)
            require(proposal.targetYear == period.year)
            require(proposal.decisionsForExecutionOrNull() == annualPlan) {
                "A pending or declined proposal cannot approve an annual plan."
            }
        }
        quarterlyProposal?.let { proposal ->
            require(proposal.period == ManagementProposalPeriod.QUARTERLY)
            require(proposal.targetYear == period.year && proposal.targetQuarter == period.quarter) {
                "Quarterly proposal must target the selected in-game quarter."
            }
            require(proposal.decisionsForExecutionOrNull() == quarterOrders) {
                "A pending or declined proposal cannot approve quarterly orders."
            }
        }

        return ApprovedManagementPlan(
            period = period,
            annualPlan = annualPlan,
            quarterOrders = quarterOrders,
            approval = ManagementPlanApproval(
                annualSource = if (annualProposal == null) ManagementPlanSource.PLAYER_MANUAL
                    else ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL,
                quarterlySource = if (quarterlyProposal == null) ManagementPlanSource.PLAYER_MANUAL
                    else ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL,
                annualProposalId = annualProposal?.id,
                quarterlyProposalId = quarterlyProposal?.id,
                annualModifiedFromProposal = annualProposal?.response == ManagementProposalResponse.EDITED,
                quarterlyModifiedFromProposal = quarterlyProposal?.response == ManagementProposalResponse.EDITED
            )
        )
    }
}

enum class ManagementPlanIssueSeverity { ERROR, WARNING }

enum class ManagementPlanIssueCode {
    PERIOD_MISMATCH,
    CURRENCY_MISMATCH,
    INVALID_QUARTER_ORDERS,
    ANNUAL_BUDGET_EXCEEDED,
    INSUFFICIENT_CASH,
    MINIMUM_CASH_RESERVE_AT_RISK,
    MONEY_OVERFLOW
}

data class ManagementPlanValidationIssue(
    val code: ManagementPlanIssueCode,
    val severity: ManagementPlanIssueSeverity,
    val field: String,
    val message: String
)

data class ManagementPlanValidationResult(val issues: List<ManagementPlanValidationIssue>) {
    val errors get() = issues.filter { it.severity == ManagementPlanIssueSeverity.ERROR }
    val warnings get() = issues.filter { it.severity == ManagementPlanIssueSeverity.WARNING }
    val isValid get() = errors.isEmpty()
}

/** Sum of the expenses already modeled by QuarterOrders. */
fun QuarterOrders.plannedSpending(currency: CurrencyCode): ManagementSpending {
    val marketing = marketingBudgetsByBrand.values.fold(Money.zero(currency)) { total, amount ->
        total + amount
    }
    return ManagementSpending(
        marketing = marketing,
        marketResearch = marketResearchLevel.quarterlyCost(currency),
        researchAndDevelopment = Money.zero(currency),
        capitalInvestment = Money.zero(currency)
    )
}

/**
 * Shared feasibility checks for manual, player-approved director and AI plans.
 * This prepares commands; it is not the game's quarter-resolution engine.
 */
object ManagementPlanValidator {
    fun validate(
        state: GameState,
        period: GameCalendar,
        annualPlan: AnnualManagementPlan,
        quarterOrders: QuarterOrders,
        yearToDateSpending: ManagementSpending = ManagementSpending.zero(state.baseCurrency),
        companyId: CompanyId = state.playerCompanyId
    ): ManagementPlanValidationResult {
        val issues = mutableListOf<ManagementPlanValidationIssue>()
        fun issue(
            code: ManagementPlanIssueCode,
            field: String,
            message: String,
            severity: ManagementPlanIssueSeverity = ManagementPlanIssueSeverity.ERROR
        ) {
            issues += ManagementPlanValidationIssue(code, severity, field, message)
        }

        if (period != state.calendar || annualPlan.year != period.year) {
            issue(
                ManagementPlanIssueCode.PERIOD_MISMATCH,
                "period",
                "The approved plan must target the current planning year and quarter."
            )
        }

        val owningCompany = state.companies[companyId]
        if (owningCompany == null) {
            issue(
                ManagementPlanIssueCode.INVALID_QUARTER_ORDERS,
                "companies[$companyId]",
                "The company submitting the plan does not exist."
            )
        }
        QuarterOrdersValidator.validate(state, quarterOrders, companyId).forEach { orderIssue ->
            issue(
                ManagementPlanIssueCode.INVALID_QUARTER_ORDERS,
                "quarterOrders.${orderIssue.path}",
                orderIssue.message
            )
        }

        val currency = state.baseCurrency
        val limitsCurrencyMatches =
            annualPlan.annualSpendingLimits.marketing.currency == currency &&
                annualPlan.minimumCashReserve.currency == currency
        val ytdCurrencyMatches = yearToDateSpending.marketing.currency == currency
        val ordersCurrencyMatches =
            quarterOrders.marketingBudgetsByBrand.values.all { it.currency == currency }
        val companyCurrencyMatches = owningCompany?.cash?.currency == currency
        if (!limitsCurrencyMatches || !ytdCurrencyMatches || !ordersCurrencyMatches ||
            !companyCurrencyMatches
        ) {
            issue(
                ManagementPlanIssueCode.CURRENCY_MISMATCH,
                "spending",
                "All plan budgets, current cash and quarter orders must use the game's base currency."
            )
        }

        if (limitsCurrencyMatches && ytdCurrencyMatches && ordersCurrencyMatches &&
            companyCurrencyMatches && owningCompany != null
        ) {
            val planned = try {
                quarterOrders.plannedSpending(currency)
            } catch (_: ArithmeticException) {
                issue(
                    ManagementPlanIssueCode.MONEY_OVERFLOW,
                    "quarterOrders",
                    "Quarter spending exceeds the supported money range."
                )
                null
            }
            if (planned != null) {
                val limits = annualPlan.annualSpendingLimits
                val categories = listOf(
                    "marketing" to Triple(limits.marketing, yearToDateSpending.marketing, planned.marketing),
                    "marketResearch" to Triple(limits.marketResearch, yearToDateSpending.marketResearch, planned.marketResearch),
                    "researchAndDevelopment" to Triple(
                        limits.researchAndDevelopment,
                        yearToDateSpending.researchAndDevelopment,
                        planned.researchAndDevelopment
                    ),
                    "capitalInvestment" to Triple(
                        limits.capitalInvestment,
                        yearToDateSpending.capitalInvestment,
                        planned.capitalInvestment
                    )
                )
                categories.forEach { (field, values) ->
                    val (annualLimit, spentBefore, quarterAmount) = values
                    val cumulative = try { spentBefore + quarterAmount } catch (_: ArithmeticException) { null }
                    if (cumulative == null) {
                        issue(
                            ManagementPlanIssueCode.MONEY_OVERFLOW,
                            "yearToDateSpending.$field",
                            "Cumulative annual spending exceeds the supported money range."
                        )
                    } else if (cumulative > annualLimit) {
                        issue(
                            ManagementPlanIssueCode.ANNUAL_BUDGET_EXCEEDED,
                            "plannedSpending.$field",
                            "Year-to-date plus this quarter's spending exceeds the approved annual limit."
                        )
                    }
                }

                val quarterSpend = try {
                    planned.marketing + planned.marketResearch
                } catch (_: ArithmeticException) {
                    null
                }
                if (quarterSpend == null) {
                    issue(
                        ManagementPlanIssueCode.MONEY_OVERFLOW,
                        "plannedSpending.total",
                        "Quarterly commitments exceed the supported money range."
                    )
                } else if (owningCompany.cash < quarterSpend) {
                    issue(
                        ManagementPlanIssueCode.INSUFFICIENT_CASH,
                        "plannedSpending",
                        "Marketing and market-research commitments exceed current cash."
                    )
                } else if (owningCompany.cash - quarterSpend < annualPlan.minimumCashReserve) {
                    issue(
                        ManagementPlanIssueCode.MINIMUM_CASH_RESERVE_AT_RISK,
                        "minimumCashReserve",
                        "The planned commitments would reduce cash below the desired reserve.",
                        ManagementPlanIssueSeverity.WARNING
                    )
                }
            }
        }

        return ManagementPlanValidationResult(issues)
    }
}

data class ExecutableManagementOrders(
    val period: GameCalendar,
    val annualPlan: AnnualManagementPlan,
    val quarterOrders: QuarterOrders,
    val plannedSpending: ManagementSpending,
    val approval: ManagementPlanApproval
)

data class ManagementPlanExecutionResult(
    val validation: ManagementPlanValidationResult,
    val orders: ExecutableManagementOrders?
) {
    val isExecutable get() = orders != null && validation.isValid
}

object ManagementPlanExecutor {
    fun prepareExecution(
        state: GameState,
        approvedPlan: ApprovedManagementPlan,
        yearToDateSpending: ManagementSpending = ManagementSpending.zero(state.baseCurrency),
        companyId: CompanyId = state.playerCompanyId
    ): ManagementPlanExecutionResult {
        val validation = ManagementPlanValidator.validate(
            state = state,
            period = approvedPlan.period,
            annualPlan = approvedPlan.annualPlan,
            quarterOrders = approvedPlan.quarterOrders,
            yearToDateSpending = yearToDateSpending,
            companyId = companyId
        )
        if (!validation.isValid) return ManagementPlanExecutionResult(validation, null)

        return ManagementPlanExecutionResult(
            validation = validation,
            orders = ExecutableManagementOrders(
                period = approvedPlan.period,
                annualPlan = approvedPlan.annualPlan,
                quarterOrders = approvedPlan.quarterOrders,
                plannedSpending = approvedPlan.quarterOrders.plannedSpending(state.baseCurrency),
                approval = approvedPlan.approval
            )
        )
    }
}
