package com.jaroapps.automotivetycoon.feature.persistence.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.persistence.data.local.AutomotiveTycoonDatabase
import com.jaroapps.automotivetycoon.feature.persistence.data.snapshot.GamePersistenceCodec
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementDecisionReview
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanApproval
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ProductQuarterOrder
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterResolutionEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomGameRepositoryInstrumentedTest {
    private lateinit var database: AutomotiveTycoonDatabase
    private lateinit var repository: RoomGameRepository
    private var clock = 1_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            AutomotiveTycoonDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = RoomGameRepository(database, GamePersistenceCodec()) { clock++ }
    }

    @After
    fun tearDown() {
        repository.close()
        database.close()
    }

    @Test
    fun savesAndLoadsIndependentSlots() = runBlocking {
        val first = newGame(1_001L, "First Automotive")
        val second = newGame(1_002L, "Second Automotive")

        repository.save(first)
        repository.save(second)

        assertEquals(2, repository.savedGames.value.size)
        assertEquals(second.saveId, repository.currentGame.value?.saveId)
        assertEquals(first, repository.load(first.saveId))
        assertEquals(first, repository.currentGame.value)
        assertTrue(repository.savedGames.value.first { it.saveId == first.saveId }.isActive)
        assertTrue(repository.savedGames.value.none { it.saveId == second.saveId && it.isActive })
    }

    @Test
    fun fileBackedSaveSurvivesClosingAndReopeningDatabase() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "room_save_reopen_instrumented_test.db"
        context.deleteDatabase(databaseName)
        val game = newGame(1_501L, "Persistent Automotive")

        val firstDatabase = Room.databaseBuilder(
            context,
            AutomotiveTycoonDatabase::class.java,
            databaseName
        ).allowMainThreadQueries().build()
        val firstRepository = RoomGameRepository(firstDatabase, GamePersistenceCodec())
        try {
            firstRepository.save(game)
        } finally {
            firstRepository.close()
            firstDatabase.close()
        }

        val reopenedDatabase = Room.databaseBuilder(
            context,
            AutomotiveTycoonDatabase::class.java,
            databaseName
        ).allowMainThreadQueries().build()
        val reopenedRepository = RoomGameRepository(reopenedDatabase, GamePersistenceCodec())
        try {
            val restored = reopenedRepository.load(game.saveId)

            assertEquals(game, restored)
            assertEquals(game, reopenedRepository.currentGame.value)
            assertEquals(1, reopenedRepository.savedGames.value.size)
            assertTrue(reopenedRepository.savedGames.value.single().isActive)
        } finally {
            reopenedRepository.close()
            reopenedDatabase.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun quarterStateSessionAndReportAreCommittedAsOneSaveSnapshot() = runBlocking {
        val game = newGame(2_001L, "Quarter Commit Motors")
        val company = game.companies.getValue(game.playerCompanyId)
        val product = game.products.getValue(company.productIds.single())
        val spending = ManagementSpending.zero(game.baseCurrency)
        val session = ManagementPlanningSession(
            gameSaveId = game.saveId,
            period = game.calendar,
            annual = ManagementDecisionReview(
                approvedDecisions = AnnualManagementPlan(
                    year = game.calendar.year,
                    strategicFocus = product.targetSegment,
                    marketResearchLevel = MarketResearchLevel.NONE,
                    annualSpendingLimits = spending,
                    minimumCashReserve = Money.zero(game.baseCurrency)
                ),
                source = ManagementPlanSource.PLAYER_MANUAL
            ),
            quarterly = ManagementDecisionReview(
                approvedDecisions = QuarterOrders(
                    productOrders = mapOf(
                        product.id to ProductQuarterOrder(
                            plannedListPrice = product.listPrice,
                            targetProductionUnits = company.productionCapacityUnitsPerQuarter / 2L
                        )
                    ),
                    marketingBudgetsByBrand = company.brandIds.associateWith {
                        Money.zero(game.baseCurrency)
                    }
                ),
                source = ManagementPlanSource.PLAYER_MANUAL
            ),
            yearToDateSpending = spending
        )
        repository.save(game)
        repository.save(session)

        val resolution = QuarterResolutionEngine.resolve(game, requireNotNull(session.approvedPlanOrNull()))
        val updatedSession = session.copy(
            yearToDateSpending = spending.copy(
                marketing = spending.marketing + resolution.report.actualManagementSpending.marketing,
                marketResearch = spending.marketResearch + resolution.report.actualManagementSpending.marketResearch,
                researchAndDevelopment = spending.researchAndDevelopment +
                    resolution.report.actualManagementSpending.researchAndDevelopment,
                capitalInvestment = spending.capitalInvestment +
                    resolution.report.actualManagementSpending.capitalInvestment
            )
        )

        repository.commitResolvedQuarter(
            nextState = resolution.nextState,
            updatedSession = updatedSession,
            report = resolution.report
        )

        assertEquals(GamePhase.REPORT, repository.currentGame.value?.phase)
        assertEquals(resolution.nextState, repository.currentGame.value)
        assertEquals(updatedSession, repository.currentSession.value)
        assertEquals(listOf(resolution.report), repository.reports.value)
        assertNotNull(repository.savedGames.value.singleOrNull())
        assertTrue(runCatching {
            repository.commitResolvedQuarter(
                nextState = resolution.nextState,
                updatedSession = updatedSession,
                report = resolution.report
            )
        }.isFailure)
        assertEquals(1, repository.reports.value.size)
    }

    private fun newGame(seed: Long, companyName: String) = NewGameFactory().create(
        NewGameConfig(
            companyName = companyName,
            brandName = companyName,
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 200_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = seed
        )
    )
}
