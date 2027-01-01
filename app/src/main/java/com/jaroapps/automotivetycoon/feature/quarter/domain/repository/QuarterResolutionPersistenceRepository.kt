package com.jaroapps.automotivetycoon.feature.quarter.domain.repository

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport

/**
 * Atomic persistence boundary for one completed quarter.
 * The next world state, updated planning audit/YTD spending and report history
 * must either all be committed or all remain unchanged.
 */
interface QuarterResolutionPersistenceRepository {
    suspend fun commitResolvedQuarter(
        nextState: GameState,
        updatedSession: ManagementPlanningSession,
        report: QuarterReport
    )
}
