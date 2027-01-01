package com.jaroapps.automotivetycoon.core.domain.model

@JvmInline
value class VehicleDevelopmentProjectId(val value: String) {
    init {
        require(value.isNotBlank()) { "Vehicle development project ID must not be blank." }
    }
}

/** Duration presets trade time-to-market against the total engineering budget. */
enum class VehicleDevelopmentDuration(
    val quarters: Int,
    val baseBudgetMajorUnits: Long,
    val displayName: String
) {
    FAST(2, 7_000_000L, "Быстрая · 2 квартала"),
    STANDARD(4, 6_000_000L, "Стандартная · 4 квартала"),
    ECONOMICAL(6, 5_000_000L, "Экономичная · 6 кварталов")
}

/**
 * Risk is a deliberate cost/quality trade-off. More aggressive programmes
 * require a smaller budget but have a greater chance of a quality shortfall.
 */
enum class VehicleDevelopmentRisk(
    val budgetMultiplierBasisPoints: Long,
    val qualityShortfallChanceBasisPoints: Int,
    val qualityShortfall: Double,
    val displayName: String
) {
    CONSERVATIVE(12_500L, 500, 0.025, "Низкий риск"),
    BALANCED(10_000L, 1_500, 0.055, "Сбалансированный"),
    AGGRESSIVE(8_500L, 3_500, 0.110, "Высокий риск")
}

enum class VehicleDevelopmentStatus {
    IN_PROGRESS,
    PAUSED,
    COMPLETED,
    LAUNCHED
}

/**
 * A funded engineering programme for a future vehicle model.
 *
 * The project is paid in equal quarterly instalments. It advances only when
 * both the current annual R&D envelope and company liquidity can cover the
 * next instalment. Completion creates a ready-to-launch design, not an active
 * market offer; the player must launch it explicitly in the Products feature.
 */
data class VehicleDevelopmentProject(
    val id: VehicleDevelopmentProjectId,
    val companyId: CompanyId,
    val brandId: BrandId,
    val modelName: String,
    val targetSegment: MarketSegment,
    val listPrice: Money,
    val unitProductionCost: Money,
    val targetQualityIndex: Double,
    val duration: VehicleDevelopmentDuration,
    val risk: VehicleDevelopmentRisk,
    val totalBudget: Money,
    val amountPaid: Money = Money.zero(totalBudget.currency),
    val quartersCompleted: Int = 0,
    val status: VehicleDevelopmentStatus = VehicleDevelopmentStatus.IN_PROGRESS,
    /** Set when development completes; includes any realised risk shortfall. */
    val resolvedQualityIndex: Double? = null,
    /** Set only after the player explicitly launches the completed model. */
    val launchedProductId: ProductId? = null
) {
    init {
        require(modelName.isNotBlank()) { "Model name must not be blank." }
        require(listPrice.minorUnits > 0L) { "A model's list price must be greater than zero." }
        require(unitProductionCost.minorUnits >= 0L) { "Unit production cost cannot be negative." }
        require(targetQualityIndex.isFinite() && targetQualityIndex in 0.0..1.0) {
            "Target quality must be a finite value between 0 and 1."
        }
        require(listOf(listPrice, unitProductionCost, totalBudget, amountPaid)
            .all { it.currency == totalBudget.currency }) {
            "All project money values must use the same currency."
        }
        require(totalBudget.minorUnits > 0L) { "Development budget must be positive." }
        require(amountPaid.minorUnits in 0L..totalBudget.minorUnits) {
            "Amount paid must be between zero and the total development budget."
        }
        require(quartersCompleted in 0..duration.quarters) {
            "Completed development quarters exceed the selected duration."
        }

        when (status) {
            VehicleDevelopmentStatus.IN_PROGRESS,
            VehicleDevelopmentStatus.PAUSED -> {
                require(quartersCompleted < duration.quarters) {
                    "An unfinished project must have at least one development quarter remaining."
                }
                require(resolvedQualityIndex == null && launchedProductId == null) {
                    "An unfinished project cannot have a resolved quality or launched product."
                }
            }
            VehicleDevelopmentStatus.COMPLETED -> {
                require(quartersCompleted == duration.quarters && amountPaid == totalBudget) {
                    "A completed project must finish every quarter and pay its full budget."
                }
                require(
                    resolvedQualityIndex != null &&
                        resolvedQualityIndex.isFinite() &&
                        resolvedQualityIndex in 0.0..1.0
                ) {
                    "A completed project must have a resolved quality value."
                }
                require(launchedProductId == null) {
                    "A completed project is not launched until the player takes that action."
                }
            }
            VehicleDevelopmentStatus.LAUNCHED -> {
                require(quartersCompleted == duration.quarters && amountPaid == totalBudget) {
                    "A launched project must have completed and paid for development."
                }
                require(
                    resolvedQualityIndex != null &&
                        resolvedQualityIndex.isFinite() &&
                        resolvedQualityIndex in 0.0..1.0
                ) {
                    "A launched project must retain its resolved quality."
                }
                requireNotNull(launchedProductId) {
                    "A launched project must reference its product."
                }
            }
        }
    }

    /** Exact next instalment; any minor-unit remainder is paid in earlier quarters. */
    fun nextInstallment(): Money {
        require(status == VehicleDevelopmentStatus.IN_PROGRESS ||
            status == VehicleDevelopmentStatus.PAUSED
        ) {
            "Only an unfinished development project has a next instalment."
        }
        val remainingQuarters = duration.quarters - quartersCompleted
        val remainingBudget = totalBudget.minorUnits - amountPaid.minorUnits
        val base = remainingBudget / remainingQuarters
        val remainder = remainingBudget % remainingQuarters
        return Money(base + if (remainder > 0L) 1L else 0L, totalBudget.currency)
    }

    fun pause(): VehicleDevelopmentProject = when (status) {
        VehicleDevelopmentStatus.IN_PROGRESS -> copy(status = VehicleDevelopmentStatus.PAUSED)
        else -> this
    }

    /**
     * Records one paid development quarter and resolves quality risk at completion.
     * [riskRoll] must be deterministic and is consumed only on the final quarter.
     */
    fun recordPaidQuarter(riskRoll: Double): VehicleDevelopmentProject {
        require(status == VehicleDevelopmentStatus.IN_PROGRESS ||
            status == VehicleDevelopmentStatus.PAUSED
        ) {
            "Only an unfinished development project can receive a payment."
        }
        val installment = nextInstallment()
        val updatedPaid = amountPaid + installment
        val updatedQuarters = quartersCompleted + 1
        if (updatedQuarters < duration.quarters) {
            return copy(
                amountPaid = updatedPaid,
                quartersCompleted = updatedQuarters,
                status = VehicleDevelopmentStatus.IN_PROGRESS
            )
        }

        require(riskRoll.isFinite() && riskRoll in 0.0..1.0) {
            "Development risk roll must be between zero and one."
        }
        val hasQualityShortfall =
            riskRoll < risk.qualityShortfallChanceBasisPoints / 10_000.0
        val finalQuality = (targetQualityIndex -
            if (hasQualityShortfall) risk.qualityShortfall else 0.0).coerceIn(0.0, 1.0)
        return copy(
            amountPaid = updatedPaid,
            quartersCompleted = updatedQuarters,
            status = VehicleDevelopmentStatus.COMPLETED,
            resolvedQualityIndex = finalQuality
        )
    }

    fun markLaunched(productId: ProductId): VehicleDevelopmentProject {
        require(status == VehicleDevelopmentStatus.COMPLETED) {
            "Only a completed vehicle development project can be launched."
        }
        return copy(
            status = VehicleDevelopmentStatus.LAUNCHED,
            launchedProductId = productId
        )
    }
}
