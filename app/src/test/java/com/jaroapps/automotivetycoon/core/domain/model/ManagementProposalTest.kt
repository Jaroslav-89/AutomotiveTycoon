package com.jaroapps.automotivetycoon.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManagementProposalTest {

    @Test
    fun acceptingUnchangedProposalMakesOriginalRecommendationsExecutable() {
        val proposal = quarterlyProposal()
        val reviewed = proposal.acceptUnchanged()

        assertEquals(ManagementProposalResponse.ACCEPTED_UNCHANGED, reviewed.response)
        assertEquals(proposal.proposedDecisions, reviewed.decisionsForExecutionOrNull())
        assertNull(reviewed.approvedDecisions)
    }

    @Test
    fun editingProposalKeepsOriginalAndStoresPlayerApprovedDecisions() {
        val proposal = quarterlyProposal()
        val reviewed = proposal.edit("player-edited-plan")

        assertEquals("director-plan", reviewed.proposedDecisions)
        assertEquals(ManagementProposalResponse.EDITED, reviewed.response)
        assertEquals("player-edited-plan", reviewed.approvedDecisions)
        assertEquals("player-edited-plan", reviewed.decisionsForExecutionOrNull())
    }

    @Test
    fun decliningProposalDoesNotProduceExecutableDecisions() {
        val reviewed = quarterlyProposal().decline()

        assertEquals(ManagementProposalResponse.DECLINED, reviewed.response)
        assertNull(reviewed.decisionsForExecutionOrNull())
    }

    @Test
    fun pendingProposalCannotBeExecutedOrReviewedTwice() {
        val proposal = quarterlyProposal()

        assertNull(proposal.decisionsForExecutionOrNull())
        assertTrue(runCatching { proposal.acceptUnchanged().decline() }.isFailure)
    }

    @Test
    fun annualProposalCannotSpecifyQuarter() {
        val result = runCatching {
            ManagementProposal(
                id = ManagementProposalId("annual-2027"),
                directorId = DirectorId("director-1"),
                period = ManagementProposalPeriod.ANNUAL,
                targetYear = 2027,
                targetQuarter = 1,
                proposedDecisions = "annual-plan"
            )
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun quarterlyProposalRequiresValidQuarter() {
        val result = runCatching {
            ManagementProposal(
                id = ManagementProposalId("quarter-2027-5"),
                directorId = DirectorId("director-1"),
                period = ManagementProposalPeriod.QUARTERLY,
                targetYear = 2027,
                targetQuarter = 5,
                proposedDecisions = "quarter-plan"
            )
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun editedResponseRequiresApprovedDecisions() {
        val result = runCatching {
            ManagementProposal(
                id = ManagementProposalId("quarter-2027-1"),
                directorId = DirectorId("director-1"),
                period = ManagementProposalPeriod.QUARTERLY,
                targetYear = 2027,
                targetQuarter = 1,
                proposedDecisions = "quarter-plan",
                response = ManagementProposalResponse.EDITED
            )
        }

        assertTrue(result.isFailure)
    }

    private fun quarterlyProposal(): ManagementProposal<String> =
        ManagementProposal(
            id = ManagementProposalId("quarter-2027-1"),
            directorId = DirectorId("director-1"),
            period = ManagementProposalPeriod.QUARTERLY,
            targetYear = 2027,
            targetQuarter = 1,
            proposedDecisions = "director-plan"
        )
}
