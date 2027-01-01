package com.jaroapps.automotivetycoon.feature.persistence.data.snapshot

import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Domain-free JSON encoding over explicit, versioned persistence DTOs. */
class GamePersistenceCodec(
    private val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }
) {
    fun encodeGameState(state: GameState): String =
        json.encodeToString(GameStateSnapshot.serializer(), state.toSnapshot())

    fun decodeGameState(payload: String): GameState =
        json.decodeFromString(GameStateSnapshot.serializer(), payload).toDomain()

    fun encodePlanningSession(session: ManagementPlanningSession): String =
        json.encodeToString(PlanningSessionSnapshot.serializer(), session.toSnapshot())

    fun decodePlanningSession(payload: String): ManagementPlanningSession =
        json.decodeFromString(PlanningSessionSnapshot.serializer(), payload).toDomain()

    fun encodeReports(reports: List<QuarterReport>): String =
        json.encodeToString(
            ListSerializer(QuarterReportSnapshot.serializer()),
            reports.map(QuarterReport::toSnapshot)
        )

    fun decodeReports(payload: String): List<QuarterReport> =
        json.decodeFromString(
            ListSerializer(QuarterReportSnapshot.serializer()),
            payload
        ).map(QuarterReportSnapshot::toDomain)
}
