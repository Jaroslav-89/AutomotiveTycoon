package com.jaroapps.automotivetycoon.feature.engineering.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProject
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import java.math.BigInteger

/**
 * Engineering phases are a planning view over the existing project duration and budget.
 * The phase allocations do not create extra payments or a second R&D ledger.
 */
enum class EngineeringProgrammePhase(
    val title: String,
    val timelineShareBasisPoints: Int,
    val budgetShareBasisPoints: Int
) {
    CONCEPT("Концепция", 1_000, 1_000),
    ARCHITECTURE("Архитектура", 1_000, 1_000),
    DESIGN("Проектирование", 1_500, 1_500),
    PROTOTYPE("Прототип", 2_000, 2_000),
    TESTING("Испытания", 1_500, 1_500),
    REFINEMENT("Доработка", 1_500, 1_500),
    PRODUCTION_PREPARATION("Подготовка производства", 1_500, 1_500),
    MANUAL_LAUNCH("Ручной запуск", 0, 0)
}

enum class EngineeringPhaseStatus {
    UPCOMING,
    IN_PROGRESS,
    PAUSED,
    COMPLETED,
    WAITING_FOR_PLAYER
}

data class EngineeringPhaseProgress(
    val phase: EngineeringProgrammePhase,
    val status: EngineeringPhaseStatus,
    val budgetEstimate: Money,
    /** 0..10,000 progress within this phase; a planning indicator, not elapsed work logs. */
    val phaseProgressBasisPoints: Int
)

data class EngineeringProgrammeSnapshot(
    val phases: List<EngineeringPhaseProgress>,
    val currentPhase: EngineeringProgrammePhase?,
    val completedEngineeringPhases: Int,
    val engineeringPhaseCount: Int
) {
    val currentPhaseProgress: EngineeringPhaseProgress?
        get() = phases.firstOrNull { it.phase == currentPhase }
}

/**
 * Converts existing quarterly progress into an eight-step programme timeline.
 *
 * The seven funded phase budgets are estimates allocated from totalBudget. Actual
 * payment timing/amounts remain the equal quarterly instalments of VehicleDevelopmentProject.
 * The eighth phase is only a player-controlled launch gate and has no separate budget.
 */
object EngineeringProgrammePlanner {
    private val fundedPhases = EngineeringProgrammePhase.entries
        .filter { it != EngineeringProgrammePhase.MANUAL_LAUNCH }

    init {
        require(fundedPhases.sumOf { it.budgetShareBasisPoints } == 10_000) {
            "Funded engineering budget shares must sum to 10,000 basis points."
        }
        require(fundedPhases.sumOf { it.timelineShareBasisPoints } == 10_000) {
            "Funded engineering timeline shares must sum to 10,000 basis points."
        }
    }

    fun plan(project: VehicleDevelopmentProject): EngineeringProgrammeSnapshot {
        val allocations = allocateBudget(project.totalBudget)
        val totalProgress = (
            project.quartersCompleted.toLong() * BASIS_POINTS / project.duration.quarters
            ).toInt()

        var phaseStart = 0
        val phaseProgress = fundedPhases.map { phase ->
            val phaseEnd = phaseStart + phase.timelineShareBasisPoints
            val status = when {
                totalProgress >= phaseEnd -> EngineeringPhaseStatus.COMPLETED
                totalProgress >= phaseStart && project.status == VehicleDevelopmentStatus.PAUSED ->
                    EngineeringPhaseStatus.PAUSED
                totalProgress >= phaseStart -> EngineeringPhaseStatus.IN_PROGRESS
                else -> EngineeringPhaseStatus.UPCOMING
            }
            val progressWithinPhase = when {
                status == EngineeringPhaseStatus.COMPLETED -> BASIS_POINTS
                status == EngineeringPhaseStatus.UPCOMING -> 0
                else -> (
                    (totalProgress - phaseStart).coerceIn(0, phase.timelineShareBasisPoints)
                        .toLong() * BASIS_POINTS / phase.timelineShareBasisPoints
                    ).toInt()
            }
            phaseStart = phaseEnd
            EngineeringPhaseProgress(
                phase = phase,
                status = status,
                budgetEstimate = allocations.getValue(phase),
                phaseProgressBasisPoints = progressWithinPhase
            )
        }.toMutableList()

        val launchStatus = when (project.status) {
            VehicleDevelopmentStatus.COMPLETED -> EngineeringPhaseStatus.WAITING_FOR_PLAYER
            VehicleDevelopmentStatus.LAUNCHED -> EngineeringPhaseStatus.COMPLETED
            VehicleDevelopmentStatus.IN_PROGRESS,
            VehicleDevelopmentStatus.PAUSED -> EngineeringPhaseStatus.UPCOMING
        }
        phaseProgress += EngineeringPhaseProgress(
            phase = EngineeringProgrammePhase.MANUAL_LAUNCH,
            status = launchStatus,
            budgetEstimate = Money.zero(project.totalBudget.currency),
            phaseProgressBasisPoints = if (launchStatus == EngineeringPhaseStatus.COMPLETED) {
                BASIS_POINTS
            } else {
                0
            }
        )

        val completedCount = phaseProgress.count {
            it.phase != EngineeringProgrammePhase.MANUAL_LAUNCH &&
                it.status == EngineeringPhaseStatus.COMPLETED
        }
        val currentPhase = when (project.status) {
            VehicleDevelopmentStatus.COMPLETED -> EngineeringProgrammePhase.MANUAL_LAUNCH
            VehicleDevelopmentStatus.LAUNCHED -> null
            VehicleDevelopmentStatus.IN_PROGRESS,
            VehicleDevelopmentStatus.PAUSED -> phaseProgress.firstOrNull {
                it.status == EngineeringPhaseStatus.IN_PROGRESS ||
                    it.status == EngineeringPhaseStatus.PAUSED
            }?.phase
        }

        return EngineeringProgrammeSnapshot(
            phases = phaseProgress,
            currentPhase = currentPhase,
            completedEngineeringPhases = completedCount,
            engineeringPhaseCount = fundedPhases.size
        )
    }

    private fun allocateBudget(totalBudget: Money): Map<EngineeringProgrammePhase, Money> {
        val total = BigInteger.valueOf(totalBudget.minorUnits)
        val denominator = BigInteger.valueOf(BASIS_POINTS.toLong())
        var allocated = BigInteger.ZERO
        return fundedPhases.mapIndexed { index, phase ->
            val amount = if (index == fundedPhases.lastIndex) {
                total.subtract(allocated)
            } else {
                total.multiply(BigInteger.valueOf(phase.budgetShareBasisPoints.toLong()))
                    .divide(denominator)
            }
            allocated = allocated.add(amount)
            phase to Money(amount.longValueExact(), totalBudget.currency)
        }.toMap()
    }

    private const val BASIS_POINTS = 10_000
}
