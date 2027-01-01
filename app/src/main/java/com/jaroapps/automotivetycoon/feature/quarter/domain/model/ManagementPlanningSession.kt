package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposal
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalPeriod
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment

/**
 * Separates a director's recommendation from the decision that the company
 * has approved. A declined proposal may remain as audit history while the
 * player supplies a manual alternative.
 */
data class ManagementDecisionReview<T : Any>(
    val proposal: ManagementProposal<T>? = null,
    val approvedDecisions: T? = null,
    val source: ManagementPlanSource? = null
) {
    init {
        require((approvedDecisions == null) == (source == null)) {
            "Approved decisions and their source must either both exist or both be absent."
        }
        when (source) {
            ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL -> {
                require(proposal != null &&
                    proposal.decisionsForExecutionOrNull() == approvedDecisions) {
                    "Director-approved decisions must match a reviewed proposal."
                }
            }
            ManagementPlanSource.PLAYER_MANUAL -> require(
                proposal == null || proposal.response == ManagementProposalResponse.DECLINED
            ) {
                "A manual decision may replace only a declined proposal."
            }
            ManagementPlanSource.AI_POLICY -> require(proposal == null) {
                "AI policy decisions do not retain a player director proposal."
            }
            null -> require(
                proposal == null || proposal.response == ManagementProposalResponse.PENDING ||
                    proposal.response == ManagementProposalResponse.DECLINED
            ) {
                "A reviewed proposal must have approved decisions or be declined."
            }
        }
    }

    val isPending: Boolean
        get() = proposal?.response == ManagementProposalResponse.PENDING

    val isDeclined: Boolean
        get() = proposal?.response == ManagementProposalResponse.DECLINED

    val isApproved: Boolean
        get() = approvedDecisions != null
}

/** Temporary planning workspace for the current year/quarter. */
data class ManagementPlanningSession(
    val period: GameCalendar,
    val annual: ManagementDecisionReview<AnnualManagementPlan> = ManagementDecisionReview(),
    val quarterly: ManagementDecisionReview<QuarterOrders> = ManagementDecisionReview(),
    val yearToDateSpending: ManagementSpending
) {
    init {
        annual.proposal?.let { proposal ->
            require(proposal.period == ManagementProposalPeriod.ANNUAL)
            require(proposal.targetYear == period.year)
        }
        annual.approvedDecisions?.let { plan ->
            require(plan.year == period.year) {
                "The approved annual plan must target the session year."
            }
        }
        quarterly.proposal?.let { proposal ->
            require(proposal.period == ManagementProposalPeriod.QUARTERLY)
            require(proposal.targetYear == period.year && proposal.targetQuarter == period.quarter)
        }
        require(yearToDateSpending.marketing.currency ==
            annual.approvedDecisions?.annualSpendingLimits?.marketing?.currency
                ?: yearToDateSpending.marketing.currency
        ) {
            "Year-to-date spending and the annual plan must use the same currency."
        }
    }

    /** Available only after both annual and quarterly decisions have been reviewed. */
    fun approvedPlanOrNull(): ApprovedManagementPlan? {
        val annualPlan = annual.approvedDecisions ?: return null
        val quarterOrders = quarterly.approvedDecisions ?: return null
        val annualSource = requireNotNull(annual.source)
        val quarterlySource = requireNotNull(quarterly.source)
        val annualDirectorProposal = annual.proposal.takeIf {
            annualSource == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL
        }
        val quarterlyDirectorProposal = quarterly.proposal.takeIf {
            quarterlySource == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL
        }

        return ApprovedManagementPlan(
            period = period,
            annualPlan = annualPlan,
            quarterOrders = quarterOrders,
            approval = ManagementPlanApproval(
                annualSource = annualSource,
                quarterlySource = quarterlySource,
                annualProposalId = annualDirectorProposal?.id,
                quarterlyProposalId = quarterlyDirectorProposal?.id,
                annualModifiedFromProposal = annualDirectorProposal?.response ==
                    ManagementProposalResponse.EDITED,
                quarterlyModifiedFromProposal = quarterlyDirectorProposal?.response ==
                    ManagementProposalResponse.EDITED
            )
        )
    }

    companion object {
        fun manualAnnualTemplate(
            period: GameCalendar,
            strategicFocus: MarketSegment,
            spending: ManagementSpending
        ) = AnnualManagementPlan(
            year = period.year,
            strategicFocus = strategicFocus,
            marketResearchLevel = MarketResearchLevel.NONE,
            annualSpendingLimits = spending,
            minimumCashReserve = spending.marketing.copy(minorUnits = 0L)
        )
    }
}
