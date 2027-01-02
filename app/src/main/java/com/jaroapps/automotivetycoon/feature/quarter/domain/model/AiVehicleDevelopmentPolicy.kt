package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.CompanyStatus
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentStatus
import com.jaroapps.automotivetycoon.feature.products.domain.model.VehicleDevelopmentProjectFactory

/**
 * Deterministic product-development decisions for AI competitors.
 *
 * One programme may be active at a time and the portfolio is capped at three
 * active models in this first stage. R&D commitments are limited to 2% of
 * current cash per quarter; the regular settlement still checks actual cash
 * after fixed costs, marketing, research and loan payments.
 */
object AiVehicleDevelopmentPolicy {
    const val MAX_ACTIVE_PRODUCTS = 3
    const val QUARTERLY_R_AND_D_BUDGET_BASIS_POINTS = 200L

    fun quarterlyBudget(cash: Money): Money =
        cash.scaleByBasisPoints(QUARTERLY_R_AND_D_BUDGET_BASIS_POINTS)

    fun annualBudget(cash: Money): Money = quarterlyBudget(cash) * 4L

    fun proposedProject(state: GameState, companyId: CompanyId) =
        proposedProjectOrNull(state, companyId)

    private fun proposedProjectOrNull(
        state: GameState,
        companyId: CompanyId
    ): com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProject? {
        require(state.phase == GamePhase.PLANNING) {
            "AI product-development decisions can only be made during planning."
        }
        require(companyId != state.playerCompanyId) {
            "The AI development policy cannot create projects for the player company."
        }
        val company = requireNotNull(state.companies[companyId]) {
            "AI company does not exist in this world."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "Only active AI companies can start development projects."
        }

        val activeProjects = state.vehicleDevelopmentProjects.values.filter {
            it.companyId == companyId && it.status in setOf(
                VehicleDevelopmentStatus.IN_PROGRESS,
                VehicleDevelopmentStatus.PAUSED,
                VehicleDevelopmentStatus.COMPLETED
            )
        }
        if (activeProjects.isNotEmpty()) return null

        val activeProducts = company.productIds.mapNotNull(state.products::get)
            .filter { it.status == ProductStatus.ACTIVE }
            .sortedBy { it.id.value }
        if (activeProducts.size >= MAX_ACTIVE_PRODUCTS) return null

        val targetSegment = chooseExpansionSegment(state, company, activeProducts) ?: return null
        val brandId = company.brandIds.minByOrNull { it.value } ?: return null
        val brand = requireNotNull(state.brands[brandId])
        val (duration, risk, pricePositionBasisPoints) = strategy(company.strategicProfile)
        val currentQuality = activeProducts.maxOfOrNull { it.qualityIndex } ?: 0.65
        val targetQuality = (currentQuality + profileQualityStep(company.strategicProfile))
            .coerceIn(0.50, 0.98)
        val projectId = VehicleDevelopmentProjectId(
            "ai-rnd-${company.id.value}-${state.calendar.year}-q${state.calendar.quarter}-${targetSegment.name.lowercase()}"
        )
        if (projectId in state.vehicleDevelopmentProjects) return null

        val segmentName = targetSegment.name.lowercase()
            .replaceFirstChar { it.uppercase() }
        val modelName = "${brand.name} ${segmentName} ${state.calendar.year}"
        val project = VehicleDevelopmentProjectFactory.create(
            id = projectId,
            companyId = companyId,
            brandId = brandId,
            modelName = modelName,
            targetSegment = targetSegment,
            duration = duration,
            risk = risk,
            pricePositionBasisPoints = pricePositionBasisPoints,
            targetQualityIndex = targetQuality,
            currency = state.baseCurrency
        )
        return project.takeIf {
            it.nextInstallment().minorUnits <= quarterlyBudget(company.cash).minorUnits
        }
    }

    private fun chooseExpansionSegment(
        state: GameState,
        company: com.jaroapps.automotivetycoon.core.domain.model.Company,
        products: List<com.jaroapps.automotivetycoon.core.domain.model.VehicleModel>
    ): MarketSegment? {
        val coveredSegments = products.map { it.targetSegment }.toSet()
        val candidates = MarketSegment.entries.filterNot { it in coveredSegments }
        if (candidates.isEmpty()) return null
        val activeOffersBySegment = state.products.values
            .filter { it.status == ProductStatus.ACTIVE }
            .groupingBy { it.targetSegment }
            .eachCount()

        return candidates.maxByOrNull { segment ->
            val market = state.market.segments.getValue(segment)
            val strategicFit = segmentPreference(company.strategicProfile, segment)
            val competitionPenalty = 1.0 + (activeOffersBySegment[segment] ?: 0) * 0.30
            market.potentialBuyers.toDouble() * market.preferenceIndex *
                strategicFit / competitionPenalty
        }?.takeIf { state.market.segments.getValue(it).potentialBuyers > 0L }
    }

    private fun segmentPreference(profile: StrategicProfile, segment: MarketSegment): Double =
        when (profile) {
            StrategicProfile.MASS_MARKET -> when (segment) {
                MarketSegment.ECONOMY -> 0.0
                MarketSegment.FAMILY -> 1.22
                MarketSegment.SUV -> 0.98
                MarketSegment.SPORT -> 0.62
                MarketSegment.PREMIUM -> 0.48
            }
            StrategicProfile.FAMILY -> when (segment) {
                MarketSegment.ECONOMY -> 1.08
                MarketSegment.FAMILY -> 0.0
                MarketSegment.SUV -> 1.18
                MarketSegment.SPORT -> 0.76
                MarketSegment.PREMIUM -> 0.64
            }
            StrategicProfile.SUV -> when (segment) {
                MarketSegment.ECONOMY -> 0.66
                MarketSegment.FAMILY -> 1.14
                MarketSegment.SUV -> 0.0
                MarketSegment.SPORT -> 1.10
                MarketSegment.PREMIUM -> 0.88
            }
            StrategicProfile.SPORT -> when (segment) {
                MarketSegment.ECONOMY -> 0.40
                MarketSegment.FAMILY -> 0.72
                MarketSegment.SUV -> 1.18
                MarketSegment.SPORT -> 0.0
                MarketSegment.PREMIUM -> 1.12
            }
            StrategicProfile.PREMIUM -> when (segment) {
                MarketSegment.ECONOMY -> 0.38
                MarketSegment.FAMILY -> 0.72
                MarketSegment.SUV -> 1.04
                MarketSegment.SPORT -> 1.18
                MarketSegment.PREMIUM -> 0.0
            }
            StrategicProfile.NICHE -> when (segment) {
                MarketSegment.ECONOMY -> 0.30
                MarketSegment.FAMILY -> 0.58
                MarketSegment.SUV -> 0.92
                MarketSegment.SPORT -> 1.28
                MarketSegment.PREMIUM -> 1.16
            }
        }

    private fun strategy(profile: StrategicProfile): Triple<
        VehicleDevelopmentDuration,
        VehicleDevelopmentRisk,
        Long
    > = when (profile) {
        StrategicProfile.MASS_MARKET -> Triple(
            VehicleDevelopmentDuration.STANDARD,
            VehicleDevelopmentRisk.AGGRESSIVE,
            8_800L
        )
        StrategicProfile.FAMILY -> Triple(
            VehicleDevelopmentDuration.STANDARD,
            VehicleDevelopmentRisk.BALANCED,
            9_800L
        )
        StrategicProfile.SUV -> Triple(
            VehicleDevelopmentDuration.STANDARD,
            VehicleDevelopmentRisk.BALANCED,
            10_200L
        )
        StrategicProfile.SPORT -> Triple(
            VehicleDevelopmentDuration.ECONOMICAL,
            VehicleDevelopmentRisk.CONSERVATIVE,
            12_200L
        )
        StrategicProfile.PREMIUM -> Triple(
            VehicleDevelopmentDuration.ECONOMICAL,
            VehicleDevelopmentRisk.CONSERVATIVE,
            12_800L
        )
        StrategicProfile.NICHE -> Triple(
            VehicleDevelopmentDuration.ECONOMICAL,
            VehicleDevelopmentRisk.AGGRESSIVE,
            13_800L
        )
    }

    private fun profileQualityStep(profile: StrategicProfile): Double = when (profile) {
        StrategicProfile.MASS_MARKET -> 0.015
        StrategicProfile.FAMILY -> 0.020
        StrategicProfile.SUV -> 0.020
        StrategicProfile.SPORT -> 0.025
        StrategicProfile.PREMIUM -> 0.015
        StrategicProfile.NICHE -> 0.025
    }
}
