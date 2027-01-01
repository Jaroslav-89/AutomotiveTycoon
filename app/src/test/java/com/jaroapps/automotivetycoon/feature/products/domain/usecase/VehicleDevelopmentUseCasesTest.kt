package com.jaroapps.automotivetycoon.feature.products.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.quarter.data.InMemoryManagementPlanningRepository
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementDecisionReview
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleDevelopmentUseCasesTest {

    @Test
    fun startingProjectRequiresApprovedAnnualRnDBudgetAndStoresProject() = runBlocking {
        val state = world()
        val games = InMemoryGameRepository()
        val planning = InMemoryManagementPlanningRepository()
        games.save(state)
        planning.save(session(state, rAndDBudgetMajorUnits = 20_000_000L))
        val project = newProject(state)

        val updated = StartVehicleDevelopmentProjectUseCase(games, planning).invoke(project)

        assertEquals(project, updated.vehicleDevelopmentProjects[project.id])
        assertEquals(state.companies.getValue(state.playerCompanyId).cash,
            updated.companies.getValue(state.playerCompanyId).cash)
        assertEquals(updated, games.currentGame.value)
    }

    @Test
    fun startingProjectRejectsMissingAnnualApprovalOrInsufficientRAndDBudget() = runBlocking {
        val state = world()
        val games = InMemoryGameRepository()
        val planning = InMemoryManagementPlanningRepository()
        games.save(state)
        planning.save(
            ManagementPlanningSession(
                gameSaveId = state.saveId,
                period = state.calendar,
                yearToDateSpending = ManagementSpending.zero(state.baseCurrency)
            )
        )
        val useCase = StartVehicleDevelopmentProjectUseCase(games, planning)
        assertTrue(runCatching { useCase.invoke(newProject(state)) }.isFailure)

        planning.save(session(state, rAndDBudgetMajorUnits = 1L))
        assertTrue(runCatching { useCase.invoke(newProject(state)) }.isFailure)
        assertTrue(games.currentGame.value?.vehicleDevelopmentProjects.isNullOrEmpty())
    }

    @Test
    fun launchRefreshesPendingDirectorProposalWithNewlyLaunchedModel() = runBlocking {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val project = newProject(state)
            .recordPaidQuarter(0.99)
            .recordPaidQuarter(0.99)
        val withProject = state.copy(
            vehicleDevelopmentProjects = mapOf(project.id to project)
        )
        val games = InMemoryGameRepository()
        val planning = InMemoryManagementPlanningRepository()
        games.save(withProject)
        val annualPending = com.jaroapps.automotivetycoon.feature.quarter.domain.model.DirectorManagementProposalGenerator
            .annualProposal(state)!!
        val annualReviewed = annualPending.acceptUnchanged()
        val annualPlan = annualReviewed.decisionsForExecutionOrNull()!!
        val pendingQuarter = com.jaroapps.automotivetycoon.feature.quarter.domain.model.DirectorManagementProposalGenerator
            .quarterlyProposal(state, annualPlan)!!
        planning.save(
            ManagementPlanningSession(
                gameSaveId = state.saveId,
                period = state.calendar,
                annual = ManagementDecisionReview(
                    proposal = annualReviewed,
                    approvedDecisions = annualPlan,
                    source = ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL
                ),
                quarterly = ManagementDecisionReview(proposal = pendingQuarter),
                yearToDateSpending = ManagementSpending.zero(state.baseCurrency)
            )
        )

        LaunchVehicleDevelopmentProjectUseCase(games, planning).invoke(project.id)

        val refreshed = requireNotNull(planning.currentSession.value?.quarterly?.proposal)
        assertEquals(com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse.PENDING, refreshed.response)
        val launchedProductId = requireNotNull(
            games.currentGame.value!!.vehicleDevelopmentProjects.getValue(project.id).launchedProductId
        )
        assertTrue(refreshed.proposedDecisions.productOrders.containsKey(launchedProductId))
        assertEquals(2, games.currentGame.value!!.companies.getValue(company.id).productIds.size)
    }

    @Test
    fun launchCannotChangeAQuarterPlanThatHasAlreadyBeenApproved() = runBlocking {
        val state = world()
        val project = newProject(state)
            .recordPaidQuarter(0.99)
            .recordPaidQuarter(0.99)
        val games = InMemoryGameRepository()
        val planning = InMemoryManagementPlanningRepository()
        games.save(state.copy(vehicleDevelopmentProjects = mapOf(project.id to project)))
        val annual = AnnualManagementPlan(
            year = state.calendar.year,
            strategicFocus = MarketSegment.FAMILY,
            marketResearchLevel = com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel.NONE,
            annualSpendingLimits = ManagementSpending.zero(state.baseCurrency),
            minimumCashReserve = Money.zero(state.baseCurrency)
        )
        val product = state.products.values.single { it.brandId == state.companies.getValue(state.playerCompanyId).brandIds.single() }
        val quarterlyOrders = com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders(
            productOrders = mapOf(product.id to com.jaroapps.automotivetycoon.feature.quarter.domain.model.ProductQuarterOrder(product.listPrice, 100L))
        )
        planning.save(
            ManagementPlanningSession(
                gameSaveId = state.saveId,
                period = state.calendar,
                annual = ManagementDecisionReview(
                    approvedDecisions = annual,
                    source = ManagementPlanSource.PLAYER_MANUAL
                ),
                quarterly = ManagementDecisionReview(
                    approvedDecisions = quarterlyOrders,
                    source = ManagementPlanSource.PLAYER_MANUAL
                ),
                yearToDateSpending = ManagementSpending.zero(state.baseCurrency)
            )
        )

        assertTrue(runCatching {
            LaunchVehicleDevelopmentProjectUseCase(games, planning).invoke(project.id)
        }.isFailure)
        assertTrue(games.currentGame.value!!.products.values.none { it.name == project.modelName })
    }

    @Test
    fun startingProjectRejectsInsufficientCompanyCashEvenWhenAnnualRnDBudgetIsAvailable() = runBlocking {
        val original = world()
        val player = original.companies.getValue(original.playerCompanyId)
        val poorState = original.copy(
            companies = original.companies + (
                player.id to player.copy(cash = Money.fromMajorUnits(1L, original.baseCurrency))
            )
        )
        val games = InMemoryGameRepository()
        val planning = InMemoryManagementPlanningRepository()
        games.save(poorState)
        planning.save(session(poorState, rAndDBudgetMajorUnits = 20_000_000L))

        assertTrue(runCatching {
            StartVehicleDevelopmentProjectUseCase(games, planning).invoke(newProject(poorState))
        }.isFailure)
        assertTrue(games.currentGame.value!!.vehicleDevelopmentProjects.isEmpty())
    }

    @Test
    fun completedProjectLaunchAddsActiveProductToCompanyPortfolio() = runBlocking {
        val state = world()
        val company = state.companies.getValue(state.playerCompanyId)
        val baseProject = newProject(state)
        val completed = baseProject
            .recordPaidQuarter(riskRoll = 0.99)
            .recordPaidQuarter(riskRoll = 0.99)
        val withCompletedProject = state.copy(
            vehicleDevelopmentProjects = mapOf(completed.id to completed)
        )
        val games = InMemoryGameRepository()
        val planning = InMemoryManagementPlanningRepository()
        games.save(withCompletedProject)
        planning.save(session(state, rAndDBudgetMajorUnits = 20_000_000L))

        val updated = LaunchVehicleDevelopmentProjectUseCase(games, planning).invoke(completed.id)
        val launched = updated.vehicleDevelopmentProjects.getValue(completed.id)
        val product = updated.products.getValue(requireNotNull(launched.launchedProductId))

        assertEquals(VehicleDevelopmentStatus.LAUNCHED, launched.status)
        assertEquals(ProductStatus.ACTIVE, product.status)
        assertEquals(completed.resolvedQualityIndex, product.qualityIndex)
        assertTrue(updated.companies.getValue(company.id).productIds.contains(product.id))
        assertEquals(completed.modelName, product.name)
        assertEquals(completed.targetSegment, product.targetSegment)
    }

    private fun session(
        state: GameState,
        rAndDBudgetMajorUnits: Long
    ) = ManagementPlanningSession(
        gameSaveId = state.saveId,
        period = state.calendar,
        annual = ManagementDecisionReview(
            approvedDecisions = AnnualManagementPlan(
                year = state.calendar.year,
                strategicFocus = MarketSegment.FAMILY,
                marketResearchLevel = com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel.NONE,
                annualSpendingLimits = ManagementSpending(
                    marketing = Money.zero(state.baseCurrency),
                    marketResearch = Money.zero(state.baseCurrency),
                    researchAndDevelopment = Money.fromMajorUnits(rAndDBudgetMajorUnits, state.baseCurrency),
                    capitalInvestment = Money.zero(state.baseCurrency)
                ),
                minimumCashReserve = Money.zero(state.baseCurrency)
            ),
            source = ManagementPlanSource.PLAYER_MANUAL
        ),
        yearToDateSpending = ManagementSpending.zero(state.baseCurrency)
    )

    private fun newProject(state: GameState) =
        com.jaroapps.automotivetycoon.feature.products.domain.model.VehicleDevelopmentProjectFactory.create(
            id = VehicleDevelopmentProjectId("development-${state.saveId}-nova"),
            companyId = state.playerCompanyId,
            brandId = state.companies.getValue(state.playerCompanyId).brandIds.single(),
            modelName = "Nova",
            targetSegment = MarketSegment.FAMILY,
            duration = VehicleDevelopmentDuration.FAST,
            risk = VehicleDevelopmentRisk.BALANCED,
            currency = state.baseCurrency
        )

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Development Motors",
            brandName = "Development",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_5L
        )
    )
}
