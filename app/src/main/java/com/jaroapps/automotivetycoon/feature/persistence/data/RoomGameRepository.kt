package com.jaroapps.automotivetycoon.feature.persistence.data

import androidx.room.withTransaction
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.GameStateValidator
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameSaveSummary
import com.jaroapps.automotivetycoon.feature.persistence.data.local.ActiveSaveEntity
import com.jaroapps.automotivetycoon.feature.persistence.data.local.AutomotiveTycoonDatabase
import com.jaroapps.automotivetycoon.feature.persistence.data.local.GameSaveEntity
import com.jaroapps.automotivetycoon.feature.persistence.data.snapshot.GamePersistenceCodec
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.ManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterResolutionPersistenceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One Room row represents one complete save slot. State, planning audit and
 * report history are encoded as a single aggregate payload so quarter commits
 * can replace them atomically inside one SQLite transaction.
 */
class RoomGameRepository(
    private val database: AutomotiveTycoonDatabase,
    private val codec: GamePersistenceCodec,
    private val nowEpochMillis: () -> Long = System::currentTimeMillis
) : GameRepository, ManagementPlanningRepository, QuarterReportRepository,
    QuarterResolutionPersistenceRepository, AutoCloseable {

    override fun close() {
        scope.cancel()
    }

    private val dao = database.gameSaveDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    private val _currentGame = MutableStateFlow<GameState?>(null)
    override val currentGame = _currentGame.asStateFlow()

    private val _currentSession = MutableStateFlow<ManagementPlanningSession?>(null)
    override val currentSession = _currentSession.asStateFlow()

    private val _reports = MutableStateFlow<List<QuarterReport>>(emptyList())
    override val reports = _reports.asStateFlow()

    private val _savedGames = MutableStateFlow<List<GameSaveSummary>>(emptyList())
    override val savedGames = _savedGames.asStateFlow()

    private val _persistenceError = MutableStateFlow<String?>(null)
    override val persistenceError = _persistenceError.asStateFlow()

    init {
        scope.launch {
            dao.observeActiveSave().collect { entity ->
                publishActiveSave(entity)
            }
        }
        scope.launch {
            combine(dao.observeAll(), dao.observeActiveSaveId()) { entities, activeId ->
                entities.map { entity ->
                    entity.toSummary(active = entity.saveId == activeId)
                }
            }.collect { summaries ->
                _savedGames.value = summaries
            }
        }
    }

    override suspend fun save(state: GameState) {
        GameStateValidator.requireValid(state)
        writeMutex.withLock {
            database.withTransaction {
                val existing = dao.getById(state.saveId)
                val existingState = existing?.let { codec.decodeGameState(it.gameStatePayload) }
                val sameWorld = existingState?.worldSeed == state.worldSeed
                val preservePlanningSession = existingState?.let { savedState ->
                    savedState.worldSeed == state.worldSeed &&
                        savedState.calendar == state.calendar &&
                        savedState.phase == state.phase
                } == true
                val player = requireNotNull(state.companies[state.playerCompanyId])
                val now = nowEpochMillis()
                dao.upsert(
                    GameSaveEntity(
                        saveId = state.saveId,
                        companyName = existing?.companyName ?: player.name,
                        createdAtEpochMillis = existing?.createdAtEpochMillis ?: now,
                        updatedAtEpochMillis = now,
                        currentYear = state.calendar.year,
                        currentQuarter = state.calendar.quarter,
                        gameStatePayload = codec.encodeGameState(state),
                        planningSessionPayload = existing?.planningSessionPayload
                            .takeIf { preservePlanningSession },
                        quarterReportsPayload = existing?.quarterReportsPayload
                            .takeIf { sameWorld }
                            ?: codec.encodeReports(emptyList())
                    )
                )
                dao.setActiveSave(ActiveSaveEntity(saveId = state.saveId))
            }
            refreshActiveSave()
        }
    }

    override suspend fun load(saveId: String): GameState? = writeMutex.withLock {
        val entity = database.withTransaction {
            val existing = dao.getById(saveId) ?: return@withTransaction null
            dao.setActiveSave(ActiveSaveEntity(saveId = saveId))
            existing
        }
        refreshActiveSave()
        entity?.let { codec.decodeGameState(it.gameStatePayload) }
    }

    override suspend fun delete(saveId: String) {
        writeMutex.withLock {
            database.withTransaction {
                val activeId = dao.getActiveSaveId()
                dao.deleteById(saveId)
                if (activeId == saveId) {
                    val fallback = dao.getAll().firstOrNull()
                    dao.setActiveSave(ActiveSaveEntity(saveId = fallback?.saveId))
                }
            }
            refreshActiveSave()
        }
    }

    override suspend fun rename(saveId: String, newName: String) {
        require(newName.isNotBlank()) { "Save name must not be blank." }
        writeMutex.withLock {
            database.withTransaction {
                val current = requireNotNull(dao.getById(saveId)) {
                    "The selected save slot no longer exists."
                }
                dao.upsert(current.copy(
                    companyName = newName.trim(),
                    updatedAtEpochMillis = nowEpochMillis()
                ))
            }
            refreshActiveSave()
        }
    }

    override suspend fun save(session: ManagementPlanningSession) {
        writeMutex.withLock {
            database.withTransaction {
                val current = requireNotNull(dao.getById(session.gameSaveId)) {
                    "The save slot for this planning session does not exist."
                }
                require(dao.getActiveSaveId() == session.gameSaveId) {
                    "Planning can only be saved for the active game."
                }
                val state = codec.decodeGameState(current.gameStatePayload)
                require(session.period == state.calendar) {
                    "The planning session period does not match the saved game."
                }
                dao.upsert(current.copy(
                    planningSessionPayload = codec.encodePlanningSession(session),
                    updatedAtEpochMillis = nowEpochMillis()
                ))
            }
            refreshActiveSave()
        }
    }

    override suspend fun append(report: QuarterReport) {
        writeMutex.withLock {
            database.withTransaction {
                val current = requireNotNull(dao.getById(report.saveId)) {
                    "The save slot for this quarter report does not exist."
                }
                require(dao.getActiveSaveId() == report.saveId) {
                    "A report can only be appended to the active game."
                }
                val history = codec.decodeReports(current.quarterReportsPayload)
                require(history.none { it.period == report.period }) {
                    "A quarter report already exists for " + report.saveId + " at " + report.period + "."
                }
                val updatedHistory = (history + report).sortedWith(
                    compareBy<QuarterReport> { it.period.year }.thenBy { it.period.quarter }
                )
                dao.upsert(current.copy(
                    quarterReportsPayload = codec.encodeReports(updatedHistory),
                    updatedAtEpochMillis = nowEpochMillis()
                ))
            }
            refreshActiveSave()
        }
    }

    override suspend fun commitResolvedQuarter(
        nextState: GameState,
        updatedSession: ManagementPlanningSession,
        report: QuarterReport
    ) {
        require(nextState.saveId == report.saveId && updatedSession.gameSaveId == report.saveId) {
            "The quarter result, planning session and report must belong to one save slot."
        }
        require(nextState.phase == GamePhase.REPORT && nextState.calendar == report.period) {
            "A resolved quarter must persist its REPORT state for the reported period."
        }
        require(updatedSession.period == report.period) {
            "The updated planning session must retain the period that was just resolved."
        }
        GameStateValidator.requireValid(nextState)

        writeMutex.withLock {
            database.withTransaction {
                val current = requireNotNull(dao.getById(report.saveId)) {
                    "The active save slot no longer exists."
                }
                require(dao.getActiveSaveId() == report.saveId) {
                    "The active save changed while the quarter was being resolved."
                }
                val openingState = codec.decodeGameState(current.gameStatePayload)
                require(openingState.phase == GamePhase.PLANNING &&
                    openingState.calendar == report.period
                ) {
                    "The persisted world is no longer in the planning phase for this quarter."
                }
                val storedSessionPayload = requireNotNull(current.planningSessionPayload) {
                    "The planning session is missing from the save slot."
                }
                val storedSession = codec.decodePlanningSession(storedSessionPayload)
                require(storedSession.gameSaveId == report.saveId &&
                    storedSession.period == report.period
                ) {
                    "The persisted planning session no longer matches the quarter being resolved."
                }
                val history = codec.decodeReports(current.quarterReportsPayload)
                require(history.none { it.period == report.period }) {
                    "This quarter has already been committed."
                }
                val updatedHistory = (history + report).sortedWith(
                    compareBy<QuarterReport> { it.period.year }.thenBy { it.period.quarter }
                )
                val player = requireNotNull(nextState.companies[nextState.playerCompanyId])
                dao.upsert(current.copy(
                    companyName = current.companyName,
                    updatedAtEpochMillis = nowEpochMillis(),
                    currentYear = nextState.calendar.year,
                    currentQuarter = nextState.calendar.quarter,
                    gameStatePayload = codec.encodeGameState(nextState),
                    planningSessionPayload = codec.encodePlanningSession(updatedSession),
                    quarterReportsPayload = codec.encodeReports(updatedHistory)
                ))
            }
            refreshActiveSave()
        }
    }

    private suspend fun refreshActiveSave() {
        val active = dao.getActiveSaveId()?.let { dao.getById(it) }
        publishActiveSave(active)
        val activeId = dao.getActiveSaveId()
        _savedGames.value = dao.getAll().map { it.toSummary(it.saveId == activeId) }
    }

    private fun publishActiveSave(entity: GameSaveEntity?) {
        if (entity == null) {
            _currentSession.value = null
            _reports.value = emptyList()
            _persistenceError.value = null
            // Publish the absence of a game last, after clearing dependent state.
            _currentGame.value = null
            return
        }
        try {
            val restoredGame = codec.decodeGameState(entity.gameStatePayload)
            val restoredSession = entity.planningSessionPayload
                ?.let(codec::decodePlanningSession)
            val restoredReports = codec.decodeReports(entity.quarterReportsPayload)

            // Publish dependent state before the GameState emission. ViewModels
            // reacting to currentGame can then safely read the restored session.
            _currentSession.value = restoredSession
            _reports.value = restoredReports
            _persistenceError.value = null
            _currentGame.value = restoredGame
        } catch (exception: Exception) {
            _currentSession.value = null
            _reports.value = emptyList()
            _persistenceError.value = exception.message
                ?: "Не удалось восстановить сохранённую игру."
            // Do not expose a partially restored slot as an active game.
            _currentGame.value = null
        }
    }

    private fun GameSaveEntity.toSummary(active: Boolean) = GameSaveSummary(
        saveId = saveId,
        companyName = companyName,
        year = currentYear,
        quarter = currentQuarter,
        updatedAtEpochMillis = updatedAtEpochMillis,
        isActive = active
    )
}
