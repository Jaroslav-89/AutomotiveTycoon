package com.jaroapps.automotivetycoon.feature.quarter.domain.repository

import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import kotlinx.coroutines.flow.StateFlow

/** Persistence boundary for proposals and their player-reviewed decisions. */
interface ManagementPlanningRepository {
    val currentSession: StateFlow<ManagementPlanningSession?>

    suspend fun save(session: ManagementPlanningSession)
}
