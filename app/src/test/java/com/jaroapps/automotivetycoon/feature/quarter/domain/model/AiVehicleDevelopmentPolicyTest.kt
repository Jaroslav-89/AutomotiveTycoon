package com.jaroapps.automotivetycoon.feature.quarter.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.*
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiVehicleDevelopmentPolicyTest {

    @Test
    fun createsDeterministicCompanyOwnedProjectsWithinQuarterlyCashBudget() {
        val state = world()
        val competitors = state.companies.values
            .filter { it.id != state.playerCompanyId }
            .sortedBy { it.id.value }

        assertEquals(4, competitors.size)
        competitors.forEach { company ->
            val first = AiVehicleDevelopmentPolicy.proposedProject(state, company.id)
            val second = AiVehicleDevelopmentPolicy.proposedProject(state, company.id)

            assertNotNull("Expected an R&D project for ${company.strategicProfile}", first)
            assertEquals(first, second)
            val project = requireNotNull(first)
            assertEquals(company.id, project.companyId)
            assertTrue(project.targetSegment !in company.productIds.map {
                state.products.getValue(it).targetSegment
            })
            assertTrue(
                project.nextInstallment().minorUnits <=
                    AiVehicleDevelopmentPolicy.quarterlyBudget(company.cash).minorUnits
            )
            assertEquals(state.baseCurrency, project.totalBudget.currency)
        }
    }

    @Test
    fun profileChangesDevelopmentStrategyAndModelPositioning() {
        val state = world()
        val projects = state.companies.values
            .filter { it.id != state.playerCompanyId }
            .map { company ->
                requireNotNull(AiVehicleDevelopmentPolicy.proposedProject(state, company.id))
            }

        assertEquals(4, projects.size)
        assertTrue(projects.map { it.listPrice.minorUnits }.distinct().size > 1)
        assertTrue(projects.map { it.duration }.distinct().size > 1)
        assertTrue(projects.map { it.targetSegment }.distinct().size > 1)
        assertTrue(projects.all { it.targetQualityIndex > 0.0 })
    }

    @Test
    fun doesNotStartAnotherProgrammeWhileCompanyHasAnUnfinishedProject() {
        val state = world()
        val company = state.companies.values.first { it.id != state.playerCompanyId }
        val project = requireNotNull(AiVehicleDevelopmentPolicy.proposedProject(state, company.id))
        val activeState = state.copy(
            vehicleDevelopmentProjects = mapOf(project.id to project)
        )

        assertNull(AiVehicleDevelopmentPolicy.proposedProject(activeState, company.id))
    }

    @Test
    fun doesNotStartProjectWhenQuarterlyResearchBudgetIsTooSmall() {
        val state = world()
        val company = state.companies.values.first { it.id != state.playerCompanyId }
        val cashConstrainedCompany = company.copy(
            cash = Money.fromMajorUnits(100_000L, state.baseCurrency)
        )
        val constrainedState = state.copy(
            companies = state.companies + (company.id to cashConstrainedCompany)
        )

        assertNull(AiVehicleDevelopmentPolicy.proposedProject(constrainedState, company.id))
    }

    @Test
    fun doesNotStartProjectWhenAllUncoveredSegmentsHaveNoBuyers() {
        val state = world()
        val company = state.companies.values.first { it.id != state.playerCompanyId }
        val covered = company.productIds.map { state.products.getValue(it).targetSegment }.toSet()
        val noExpansionDemand = state.copy(
            market = state.market.copy(
                segments = state.market.segments.mapValues { (segment, market) ->
                    if (segment in covered) market else market.copy(potentialBuyers = 0L)
                }
            )
        )

        assertNull(AiVehicleDevelopmentPolicy.proposedProject(noExpansionDemand, company.id))
    }

    @Test
    fun rejectsPlayerAndNonPlanningCalls() {
        val state = world()
        val competitor = state.companies.values.first { it.id != state.playerCompanyId }

        assertTrue(runCatching {
            AiVehicleDevelopmentPolicy.proposedProject(state, state.playerCompanyId)
        }.isFailure)
        assertTrue(runCatching {
            AiVehicleDevelopmentPolicy.proposedProject(
                state.copy(phase = GamePhase.REPORT),
                competitor.id
            )
        }.isFailure)
    }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Development Test Motors",
            brandName = "Development Test",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 6_201_270_8L
        )
    )
}
