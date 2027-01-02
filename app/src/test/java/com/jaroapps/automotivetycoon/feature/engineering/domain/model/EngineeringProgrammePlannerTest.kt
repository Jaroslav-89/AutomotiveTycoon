package com.jaroapps.automotivetycoon.feature.engineering.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProject
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineeringProgrammePlannerTest {

    @Test
    fun phaseBudgetEstimatesReconcileExactlyToExistingProjectBudget() {
        val project = project(totalBudgetMinorUnits = 10_000_003L)

        val plan = EngineeringProgrammePlanner.plan(project)

        assertEquals(
            project.totalBudget,
            plan.phases
                .filter { it.phase != EngineeringProgrammePhase.MANUAL_LAUNCH }
                .map { it.budgetEstimate }
                .fold(Money.zero(CurrencyCode.USD), Money::plus)
        )
        assertEquals(Money.zero(CurrencyCode.USD),
            plan.phases.last { it.phase == EngineeringProgrammePhase.MANUAL_LAUNCH }.budgetEstimate)
    }

    @Test
    fun fastProgrammeAdvancesFromConceptToPrototypeThenWaitsForManualLaunch() {
        val initial = project()
        val concept = EngineeringProgrammePlanner.plan(initial)

        assertEquals(EngineeringProgrammePhase.CONCEPT, concept.currentPhase)
        assertEquals(EngineeringPhaseStatus.IN_PROGRESS,
            concept.currentPhaseProgress?.status)

        val halfway = initial.recordPaidQuarter(riskRoll = 0.99)
        val prototype = EngineeringProgrammePlanner.plan(halfway)
        assertEquals(EngineeringProgrammePhase.PROTOTYPE, prototype.currentPhase)
        assertTrue(prototype.completedEngineeringPhases > 0)

        val completedProject = halfway.recordPaidQuarter(riskRoll = 0.99)
        val waitingForPlayer = EngineeringProgrammePlanner.plan(completedProject)
        assertEquals(VehicleDevelopmentStatus.COMPLETED, completedProject.status)
        assertEquals(EngineeringProgrammePhase.MANUAL_LAUNCH, waitingForPlayer.currentPhase)
        assertEquals(EngineeringPhaseStatus.WAITING_FOR_PLAYER,
            waitingForPlayer.currentPhaseProgress?.status)
        assertEquals(7, waitingForPlayer.completedEngineeringPhases)

        val launchedProject = completedProject.markLaunched(ProductId("manual-launch-product"))
        val launched = EngineeringProgrammePlanner.plan(launchedProject)
        assertNull(launched.currentPhase)
        assertEquals(
            EngineeringPhaseStatus.COMPLETED,
            launched.phases.last { it.phase == EngineeringProgrammePhase.MANUAL_LAUNCH }.status
        )
    }

    @Test
    fun pausedProjectRetainsItsQuarterProgressAndMarksCurrentPhasePaused() {
        val paused = project().pause()

        val plan = EngineeringProgrammePlanner.plan(paused)

        assertEquals(0, paused.quartersCompleted)
        assertEquals(EngineeringProgrammePhase.CONCEPT, plan.currentPhase)
        assertEquals(EngineeringPhaseStatus.PAUSED, plan.currentPhaseProgress?.status)
    }

    @Test
    fun fundedPhaseSharesCoverTheWholeBudgetAndLaunchHasNoResearchAllocation() {
        val funded = EngineeringProgrammePhase.entries
            .filter { it != EngineeringProgrammePhase.MANUAL_LAUNCH }

        assertEquals(10_000, funded.sumOf { it.budgetShareBasisPoints })
        assertEquals(10_000, funded.sumOf { it.timelineShareBasisPoints })
        assertEquals(0, EngineeringProgrammePhase.MANUAL_LAUNCH.budgetShareBasisPoints)
        assertEquals(0, EngineeringProgrammePhase.MANUAL_LAUNCH.timelineShareBasisPoints)
    }

    private fun project(totalBudgetMinorUnits: Long = 1_000_000L) = VehicleDevelopmentProject(
        id = VehicleDevelopmentProjectId("engineering-test"),
        companyId = CompanyId("player-company"),
        brandId = BrandId("player-brand"),
        modelName = "Nova",
        targetSegment = MarketSegment.FAMILY,
        listPrice = Money.fromMajorUnits(31_000L, CurrencyCode.USD),
        unitProductionCost = Money.fromMajorUnits(22_000L, CurrencyCode.USD),
        targetQualityIndex = 0.78,
        duration = VehicleDevelopmentDuration.FAST,
        risk = VehicleDevelopmentRisk.BALANCED,
        totalBudget = Money(totalBudgetMinorUnits, CurrencyCode.USD)
    )
}
