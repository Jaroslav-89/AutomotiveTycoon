package com.jaroapps.automotivetycoon.core.domain.model

@JvmInline
value class ManagementProposalId(val value: String) {
    init {
        require(value.isNotBlank()) { "Management proposal ID must not be blank." }
    }
}

enum class ManagementProposalPeriod {
    ANNUAL,
    QUARTERLY
}

enum class ManagementProposalResponse {
    PENDING,
    ACCEPTED_UNCHANGED,
    EDITED,
    DECLINED
}

/**
 * A director's recommendation is a reviewable draft, never an executed order.
 *
 * The payload is feature-specific: an annual proposal can carry an annual plan,
 * while a quarterly proposal can carry QuarterOrders. The player must explicitly
 * accept, edit, or decline it before its decisions can be applied.
 */
data class ManagementProposal<T : Any>(
    val id: ManagementProposalId,
    val directorId: DirectorId,
    val period: ManagementProposalPeriod,
    val targetYear: Int,
    val targetQuarter: Int? = null,
    val proposedDecisions: T,
    val response: ManagementProposalResponse = ManagementProposalResponse.PENDING,
    val approvedDecisions: T? = null
) {
    init {
        require(targetYear >= 1) { "Proposal target year must be positive." }
        when (period) {
            ManagementProposalPeriod.ANNUAL -> require(targetQuarter == null) {
                "Annual proposals must not target a specific quarter."
            }
            ManagementProposalPeriod.QUARTERLY -> require(targetQuarter != null && targetQuarter in 1..4) {
                "Quarterly proposals must target a quarter between 1 and 4."
            }
        }
        require((response == ManagementProposalResponse.EDITED) == (approvedDecisions != null)) {
            "Only edited proposals must contain approved decisions."
        }
    }

    fun acceptUnchanged(): ManagementProposal<T> =
        requirePending().copy(response = ManagementProposalResponse.ACCEPTED_UNCHANGED)

    fun edit(decisions: T): ManagementProposal<T> =
        requirePending().copy(
            response = ManagementProposalResponse.EDITED,
            approvedDecisions = decisions
        )

    fun decline(): ManagementProposal<T> =
        requirePending().copy(response = ManagementProposalResponse.DECLINED)

    /**
     * Returns the reviewed decisions that may be passed to the game workflow.
     * Pending and declined recommendations never produce executable decisions.
     */
    fun decisionsForExecutionOrNull(): T? =
        when (response) {
            ManagementProposalResponse.PENDING,
            ManagementProposalResponse.DECLINED -> null
            ManagementProposalResponse.ACCEPTED_UNCHANGED -> proposedDecisions
            ManagementProposalResponse.EDITED -> approvedDecisions
        }

    private fun requirePending(): ManagementProposal<T> {
        require(response == ManagementProposalResponse.PENDING) {
            "Only a pending management proposal can be reviewed."
        }
        return this
    }
}
