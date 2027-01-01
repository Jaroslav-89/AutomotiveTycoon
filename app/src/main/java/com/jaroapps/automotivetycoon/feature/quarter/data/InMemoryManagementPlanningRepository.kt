package com.jaroapps.automotivetycoon.feature.quarter.data

import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Temporary adapter matching the current in-memory game repository.
 * Room persistence will replace this when the complete save schema is added.
 */
class InMemoryManagementPlanningRepository : ManagementPlanningRepository {
    private val _currentSession = MutableStateFlow<ManagementPlanningSession?>(null)
    override val currentSession = _currentSession.asStateFlow()

    override suspend fun save(session: ManagementPlanningSession) {
        _currentSession.value = session
    }
}
