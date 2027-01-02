package com.jaroapps.automotivetycoon.feature.persistence.data.snapshot

import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.core.domain.model.productionCapacityFor
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import com.jaroapps.automotivetycoon.feature.products.domain.model.VehicleDevelopmentProjectFactory
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ApprovedManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.DirectorManagementProposalGenerator
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementDecisionReview
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanApproval
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ProductQuarterOrder
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterResolutionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GamePersistenceCodecTest {

    private val codec = GamePersistenceCodec()

    @Test
    fun gameStateRoundTripPreservesAllCompaniesRandomStateAndRelationships() {
        val game = world().copy(randomState = -723_456_789L)

        val restored = codec.decodeGameState(codec.encodeGameState(game))

        assertEquals(game, restored)
        assertEquals(5, restored.companies.size)
        assertEquals(4, restored.companies.values.count { it.id != restored.playerCompanyId })
        assertEquals(5, restored.factoryFacilities.size)
        assertEquals(5, restored.productionLines.size)
        assertEquals(game.randomState, restored.randomState)
    }

    @Test
    fun gameStateRoundTripPreservesVehicleDevelopmentProjectsAndProgress() {
        val game = world()
        val company = game.companies.getValue(game.playerCompanyId)
        val project = VehicleDevelopmentProjectFactory.create(
            id = com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId("codec-development-project"),
            companyId = company.id,
            brandId = company.brandIds.single(),
            modelName = "Nova",
            targetSegment = MarketSegment.FAMILY,
            duration = com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration.FAST,
            risk = com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk.BALANCED,
            currency = game.baseCurrency
        ).recordPaidQuarter(riskRoll = 0.99)
        val withProject = game.copy(
            vehicleDevelopmentProjects = mapOf(project.id to project)
        )

        val restored = codec.decodeGameState(codec.encodeGameState(withProject))

        assertEquals(withProject, restored)
        assertEquals(project, restored.vehicleDevelopmentProjects[project.id])
        assertEquals(1, restored.vehicleDevelopmentProjects.getValue(project.id).quartersCompleted)
    }

    @Test
    fun legacyGameStatePayloadWithoutProductionFieldsKeepsOriginalCapacity() {
        val legacyState = world().copy(
            factoryFacilities = emptyMap(),
            productionLines = emptyMap(),
            contractManufacturingAgreements = emptyMap()
        )
        val encoded = codec.encodeGameState(legacyState)
        val legacyPayload = encoded.replace(
            ",\"factoryFacilities\":[],\"productionLines\":[],\"manufacturingContracts\":[],\"vehicleDevelopmentProjects\":[]",
            ""
        )
        assertNotEquals(encoded, legacyPayload)

        val restored = codec.decodeGameState(legacyPayload)
        val player = restored.companies.getValue(restored.playerCompanyId)

        assertEquals(legacyState, restored)
        assertTrue(restored.factoryFacilities.isEmpty())
        assertEquals(
            player.productionCapacityUnitsPerQuarter,
            restored.productionCapacityFor(player.id).totalCapacityUnits
        )
    }

    @Test
    fun gameStateRoundTripPreservesManufacturingContracts() {
        val game = world()
        val company = game.companies.getValue(game.playerCompanyId)
        val contract = com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement(
            id = com.jaroapps.automotivetycoon.core.domain.model.ManufacturingContractId("codec-contract"),
            companyId = company.id,
            manufacturerName = "Codec Assembly Partner",
            capacityUnitsPerQuarter = 2_400L,
            unitCostMultiplierBasisPoints = 12_500L,
            quarterlyFee = Money.fromMajorUnits(175_000L, game.baseCurrency),
            effectiveFrom = game.calendar,
            effectiveUntil = game.calendar.nextQuarter()
        )
        val withContract = game.copy(
            contractManufacturingAgreements = mapOf(contract.id to contract)
        )

        val restored = codec.decodeGameState(codec.encodeGameState(withContract))

        assertEquals(withContract, restored)
        assertEquals(contract, restored.contractManufacturingAgreements[contract.id])
        assertEquals(2_400L, restored.productionCapacityFor(company.id).contractedCapacityUnits)
    }

    @Test
    fun gameStateRoundTripPreservesBusinessLoanTermsAndOutstandingBalance() {
        val game = world()
        val company = game.companies.getValue(game.playerCompanyId)
        val principal = Money.fromMajorUnits(8_000_000L, game.baseCurrency)
        val loan = com.jaroapps.automotivetycoon.core.domain.model.LoanContract(
            id = com.jaroapps.automotivetycoon.core.domain.model.LoanId("codec-business-loan"),
            companyId = company.id,
            bank = com.jaroapps.automotivetycoon.core.domain.model.LoanBank.CONTINENTAL,
            originalPrincipal = principal,
            outstandingPrincipal = Money.fromMajorUnits(6_000_000L, game.baseCurrency),
            annualInterestRateBasisPoints = 725,
            termQuarters = 12,
            paymentsMade = 3,
            originatedAt = GameCalendar(game.calendar.year - 1, 2),
            earlyRepaymentFeeBasisPoints = 100
        )
        val withLoan = game.copy(
            companies = game.companies + (company.id to company.copy(debt = company.debt + loan.outstandingPrincipal)),
            loanContracts = mapOf(loan.id to loan)
        )

        val restored = codec.decodeGameState(codec.encodeGameState(withLoan))

        assertEquals(withLoan, restored)
        assertEquals(loan, restored.loanContracts[loan.id])
    }

    @Test
    fun legacyGameStatePayloadWithoutLoanContractsDefaultsToEmpty() {
        val original = world().copy(loanContracts = emptyMap())
        val encoded = codec.encodeGameState(original)
        val legacyPayload = encoded.replace("," + '"' + "loanContracts" + '"' + ":[]", "")
        assertNotEquals(encoded, legacyPayload)

        val restored = codec.decodeGameState(legacyPayload)

        assertEquals(original, restored)
        assertTrue(restored.loanContracts.isEmpty())
    }

    @Test
    fun planningSessionRoundTripPreservesReviewedDirectorProposalsAndYtdSpending() {
        val game = world()
        val annualPending = requireNotNull(DirectorManagementProposalGenerator.annualProposal(game))
        val annualReviewed = annualPending.acceptUnchanged()
        val annualPlan = requireNotNull(annualReviewed.decisionsForExecutionOrNull())
        val quarterlyPending = requireNotNull(
            DirectorManagementProposalGenerator.quarterlyProposal(game, annualPlan)
        )
        val quarterlyReviewed = quarterlyPending.edit(
            quarterlyPending.proposedDecisions.copy(
                marketResearchLevel = MarketResearchLevel.NONE
            )
        )
        val quarterlyOrders = requireNotNull(quarterlyReviewed.decisionsForExecutionOrNull())
        val ytd = ManagementSpending(
            marketing = Money.fromMajorUnits(125_000L, game.baseCurrency),
            marketResearch = Money.fromMajorUnits(250_000L, game.baseCurrency),
            researchAndDevelopment = Money.fromMajorUnits(90_000L, game.baseCurrency),
            capitalInvestment = Money.zero(game.baseCurrency)
        )
        val session = ManagementPlanningSession(
            gameSaveId = game.saveId,
            period = game.calendar,
            annual = ManagementDecisionReview(
                proposal = annualReviewed,
                approvedDecisions = annualPlan,
                source = ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL
            ),
            quarterly = ManagementDecisionReview(
                proposal = quarterlyReviewed,
                approvedDecisions = quarterlyOrders,
                source = ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL
            ),
            yearToDateSpending = ytd
        )

        val restored = codec.decodePlanningSession(codec.encodePlanningSession(session))

        assertEquals(session, restored)
        assertEquals(ManagementProposalResponse.EDITED, restored.quarterly.proposal?.response)
        assertEquals(ytd, restored.yearToDateSpending)
        assertTrue(restored.approvedPlanOrNull() != null)
    }

    @Test
    fun quarterReportRoundTripPreservesPlayerAndCompetitorResults() {
        val original = world()
        val playerCompany = original.companies.getValue(original.playerCompanyId)
        val project = VehicleDevelopmentProjectFactory.create(
            id = com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentProjectId("report-development-project"),
            companyId = playerCompany.id,
            brandId = playerCompany.brandIds.single(),
            modelName = "Nova",
            targetSegment = MarketSegment.FAMILY,
            duration = com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration.FAST,
            risk = com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk.BALANCED,
            currency = original.baseCurrency
        )
        val game = original.copy(vehicleDevelopmentProjects = mapOf(project.id to project))
        val product = game.products.getValue(playerCompany.productIds.single())
        val plan = ApprovedManagementPlan(
            period = game.calendar,
            annualPlan = AnnualManagementPlan(
                year = game.calendar.year,
                strategicFocus = product.targetSegment,
                marketResearchLevel = MarketResearchLevel.NONE,
                annualSpendingLimits = ManagementSpending(
                    marketing = Money.zero(game.baseCurrency),
                    marketResearch = Money.zero(game.baseCurrency),
                    researchAndDevelopment = project.totalBudget,
                    capitalInvestment = Money.zero(game.baseCurrency)
                ),
                minimumCashReserve = Money.zero(game.baseCurrency)
            ),
            quarterOrders = QuarterOrders(
                productOrders = mapOf(
                    product.id to ProductQuarterOrder(
                        plannedListPrice = product.listPrice,
                        targetProductionUnits = playerCompany.productionCapacityUnitsPerQuarter / 2L
                    )
                ),
                marketingBudgetsByBrand = playerCompany.brandIds.associateWith {
                    Money.zero(game.baseCurrency)
                }
            ),
            approval = ManagementPlanApproval.manual()
        )
        val resolvedReport = QuarterResolutionEngine.resolve(game, plan).report
        // Explicitly exercise a non-zero AI capex value through the optional snapshot field.
        val report = resolvedReport.copy(
            competitors = resolvedReport.competitors.mapIndexed { index, competitor ->
                if (index == 0) {
                    competitor.copy(
                        capitalInvestmentSpend = Money.fromMajorUnits(12_000_000L, game.baseCurrency),
                        loanProceeds = Money.fromMajorUnits(22_000_000L, game.baseCurrency),
                        loanPrincipalRepaid = Money.fromMajorUnits(1_750_000L, game.baseCurrency),
                        interestExpense = Money.fromMajorUnits(420_000L, game.baseCurrency),
                        closingDebt = Money.fromMajorUnits(35_000_000L, game.baseCurrency)
                    )
                } else {
                    competitor
                }
            }
        )

        val restored = codec.decodeReports(codec.encodeReports(listOf(report)))

        assertEquals(listOf(report), restored)
        assertEquals(4, restored.single().competitors.size)
        assertEquals(report.ownedProductionCapacityUnits, restored.single().ownedProductionCapacityUnits)
        assertEquals(report.contractedProductionCapacityUnits, restored.single().contractedProductionCapacityUnits)
        assertEquals(report.unitsProducedInOwnedFacilities, restored.single().unitsProducedInOwnedFacilities)
        assertEquals(report.unitsProducedByContractors, restored.single().unitsProducedByContractors)
        assertEquals(report.totalIndustryUnitsSold, restored.single().totalIndustryUnitsSold)
        assertEquals(report.researchAndDevelopmentSpend, restored.single().researchAndDevelopmentSpend)
        assertTrue(report.researchAndDevelopmentSpend > Money.zero(game.baseCurrency))
        assertEquals(report.competitors.map { it.marketShare }, restored.single().competitors.map { it.marketShare })
        assertTrue(report.competitors.any {
            it.researchAndDevelopmentSpend > Money.zero(game.baseCurrency)
        })
        assertEquals(
            report.competitors.map { it.researchAndDevelopmentSpend },
            restored.single().competitors.map { it.researchAndDevelopmentSpend }
        )
        assertEquals(
            report.competitors.map { it.capitalInvestmentSpend },
            restored.single().competitors.map { it.capitalInvestmentSpend }
        )
        assertTrue(report.competitors.any {
            it.capitalInvestmentSpend > Money.zero(game.baseCurrency)
        })
        assertEquals(
            report.competitors.map { it.loanProceeds },
            restored.single().competitors.map { it.loanProceeds }
        )
        assertEquals(
            report.competitors.map { it.loanPrincipalRepaid },
            restored.single().competitors.map { it.loanPrincipalRepaid }
        )
        assertEquals(
            report.competitors.map { it.interestExpense },
            restored.single().competitors.map { it.interestExpense }
        )
        assertEquals(
            report.competitors.map { it.closingDebt },
            restored.single().competitors.map { it.closingDebt }
        )
        assertTrue(report.competitors.any {
            it.loanProceeds > Money.zero(game.baseCurrency) &&
                it.loanPrincipalRepaid > Money.zero(game.baseCurrency) &&
                it.interestExpense > Money.zero(game.baseCurrency) &&
                it.closingDebt > Money.zero(game.baseCurrency)
        })
    }

    private fun world() = NewGameFactory().create(
        NewGameConfig(
            companyName = "Persistence Test Motors",
            brandName = "Persistence",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 250_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = 912_2027L
        )
    )

}
