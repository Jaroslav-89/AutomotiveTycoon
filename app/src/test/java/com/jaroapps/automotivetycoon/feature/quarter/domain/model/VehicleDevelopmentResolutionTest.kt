package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.products.domain.model.VehicleDevelopmentProjectFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleDevelopmentResolutionTest {

    @Test
    fun approvedAnnualRnDBudgetFundsOneInstallmentAndAdvancesProjectOneQuarter() {
        val state = withProject(world())
        val project = state.vehicleDevelopmentProjects.values.single()
        val installment = project.nextInstallment()
        val plan = plan(state, rAndDBudget = project.totalBudget)

        val result = QuarterResolutionEngine.resolve(state, plan)

        val updatedProject = result.nextState.vehicleDevelopmentProjects.getValue(project.id)
        assertEquals(1, updatedProject.quartersCompleted)
        assertEquals(installment, updatedProject.amountPaid)
        assertEquals(installment, result.report.researchAndDevelopmentSpend)
        assertEquals(installment, result.report.actualManagementSpending.researchAndDevelopment)
        assertEquals(
            result.report.operatingProfit,
            result.report.revenue - result.report.costOfGoodsSold -
                result.report.fixedOperatingCosts - result.report.marketingSpend -
                result.report.marketResearchSpend - result.report.researchAndDevelopmentSpend -
                result.report.interestExpense - result.report.storageCosts -
                result.report.obsolescenceCosts
        )
    }

    @Test
    fun projectPausesWhenAnnualRnDBudgetCannotCoverNextInstallment() {
        val state = withProject(world())
        val project = state.vehicleDevelopmentProjects.values.single()
        val result = QuarterResolutionEngine.resolve(
            state,
            plan(state, rAndDBudget = Money.zero(state.baseCurrency))
        )

        val paused = result.nextState.vehicleDevelopmentProjects.getValue(project.id)
        assertEquals(VehicleDevelopmentStatus.PAUSED, paused.status)
        assertEquals(0, paused.quartersCompleted)
        assertEquals(Money.zero(state.baseCurrency), paused.amountPaid)
        assertEquals(Money.zero(state.baseCurrency), result.report.researchAndDevelopmentSpend)
    }

    @Test
    fun projectPausesWhenCompanyCashCannotCoverNextInstallment() {
        val original = withProject(world())
        val player = original.companies.getValue(original.playerCompanyId)
        val poorState = original.copy(
            companies = original.companies + (
                player.id to player.copy(cash = Money.fromMajorUnits(1_000L, original.baseCurrency))
            )
        )
        val project = poorState.vehicleDevelopmentProjects.values.single()
        val result = QuarterResolutionEngine.resolve(
            poorState,
            plan(poorState, rAndDBudget = project.totalBudget)
        )

        val paused = result.nextState.vehicleDevelopmentProjects.getValue(project.id)
        assertEquals(VehicleDevelopmentStatus.PAUSED, paused.status)
        assertEquals(0, paused.quartersCompleted)
        assertEquals(Money.zero(poorState.baseCurrency), paused.amountPaid)
        assertEquals(Money.zero(poorState.baseCurrency), result.report.researchAndDevelopmentSpend)
    }

    @Test
    fun projectCompletesAfterAllFundedQuartersAndRiskOutcomeIsDeterministic() {
        val state = withProject(world())
        val project = state.vehicleDevelopmentProjects.values.single()
        val annualBudget = project.totalBudget
        val first = QuarterResolutionEngine.resolve(
            state,
            plan(state, annualBudget)
        )
        val nextPlanning = first.nextState.copy(
            calendar = first.nextState.calendar.nextQuarter(),
            phase = GamePhase.PLANNING
        )
        val second = QuarterResolutionEngine.resolve(
            nextPlanning,
            plan(nextPlanning, annualBudget),
            yearToDateSpending = ManagementSpending.zero(state.baseCurrency).copy(
                researchAndDevelopment = first.report.researchAndDevelopmentSpend
            )
        )
        val completed = second.nextState.vehicleDevelopmentProjects.getValue(project.id)

        assertEquals(VehicleDevelopmentStatus.COMPLETED, completed.status)
        assertEquals(project.duration.quarters, completed.quartersCompleted)
        assertEquals(project.totalBudget, completed.amountPaid)
        assertTrue(completed.resolvedQualityIndex != null)
        assertEquals(first.nextState.randomState != state.randomState, true)
    }

    @Test
    fun aiCompetitorFundsDevelopmentAndLaunchesCompletedModelIntoItsPortfolio() {
        val original = world()
        val aiCompany = original.companies.values.first {
            it.id != original.playerCompanyId && it.strategicProfile == StrategicProfile.FAMILY
        }
        val wellFundedAi = aiCompany.copy(
            cash = Money.fromMajorUnits(1_000_000_000L, original.baseCurrency)
        )
        var state = original.copy(
            companies = original.companies + (aiCompany.id to wellFundedAi)
        )

        repeat(VehicleDevelopmentDuration.STANDARD.quarters) { quarterIndex ->
            val resolution = QuarterResolutionEngine.resolve(
                state,
                plan(state, rAndDBudget = Money.zero(state.baseCurrency))
            )
            val competitorResult = resolution.report.competitors.single {
                it.companyId == aiCompany.id
            }
            assertTrue(
                "AI R&D should be charged in quarter ${quarterIndex + 1}",
                competitorResult.researchAndDevelopmentSpend.minorUnits > 0L
            )
            state = resolution.nextState.copy(
                calendar = resolution.nextState.calendar.nextQuarter(),
                phase = GamePhase.PLANNING
            )
        }

        val launchedProject = state.vehicleDevelopmentProjects.values.single {
            it.companyId == aiCompany.id
        }
        assertEquals(VehicleDevelopmentStatus.LAUNCHED, launchedProject.status)
        assertEquals(launchedProject.totalBudget, launchedProject.amountPaid)
        val launchedProductId = requireNotNull(launchedProject.launchedProductId)
        val launchedProduct = state.products.getValue(launchedProductId)
        assertEquals(ProductStatus.ACTIVE, launchedProduct.status)
        assertEquals(launchedProject.modelName, launchedProduct.name)
        assertTrue(state.companies.getValue(aiCompany.id).productIds.contains(launchedProductId))
        assertTrue(launchedProduct.targetSegment != MarketSegment.FAMILY)
    }

    private fun withProject(state: GameState): GameState {
        val company = state.companies.getValue(state.playerCompanyId)
        val project = VehicleDevelopmentProjectFactory.create(
            id = VehicleDevelopmentProjectId("project-${state.saveId}"),
            companyId = company.id,
            brandId = company.brandIds.single(),
            modelName = "Nova",
            targetSegment = MarketSegment.FAMILY,
            duration = VehicleDevelopmentDuration.FAST,
            risk = VehicleDevelopmentRisk.BALANCED,
            currency = state.baseCurrency
        )
        return state.copy(vehicleDevelopmentProjects = mapOf(project.id to project))
    }

    private fun plan(state: GameState, rAndDBudget: Money): ApprovedManagementPlan {
        val company = state.companies.getValue(state.playerCompanyId)
        val product = state.products.getValue(company.productIds.single())
        return ApprovedManagementPlan(
            period = state.calendar,
            annualPlan = AnnualManagementPlan(
                year = state.calendar.year,
                strategicFocus = product.targetSegment,
                marketResearchLevel = MarketResearchLevel.NONE,
                annualSpendingLimits = ManagementSpending(
                    marketing = Money.zero(state.baseCurrency),
                    marketResearch = Money.zero(state.baseCurrency),
                    researchAndDevelopment = rAndDBudget,
                    capitalInvestment = Money.zero(state.baseCurrency)
                ),
                minimumCashReserve = Money.zero(state.baseCurrency)
            ),
            quarterOrders = QuarterOrders(
                productOrders = mapOf(
                    product.id to ProductQuarterOrder(
                        plannedListPrice = product.listPrice,
                        targetProductionUnits = 100L
                    )
                ),
                marketingBudgetsByBrand = company.brandIds.associateWith {
                    Money.zero(state.baseCurrency)
                }
            ),
            approval = ManagementPlanApproval.manual()
        )
    }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Development Test Motors",
            brandName = "Development",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_6L
        )
    )
}
