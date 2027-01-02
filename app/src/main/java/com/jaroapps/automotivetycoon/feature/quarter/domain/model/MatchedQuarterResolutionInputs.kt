package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.MarketState

/**
 * Explicit exogenous inputs for a controlled cross-engine quarter fixture.
 * This is an internal seam, not a second production ruleset.
 */
internal data class MatchedQuarterResolutionInputs(
    val marketAfterPlanning: MarketState,
    val demandMultipliersBySegment: Map<MarketSegment, Double>,
    val competitorPlans: Map<CompanyId, ApprovedManagementPlan>
) {
    init {
        require(demandMultipliersBySegment.keys == MarketSegment.entries.toSet()) {
            "Matched demand multipliers must define every market segment exactly once."
        }
        require(demandMultipliersBySegment.values.all { it.isFinite() && it >= 0.0 }) {
            "Matched demand multipliers must be finite and non-negative."
        }
    }
}
