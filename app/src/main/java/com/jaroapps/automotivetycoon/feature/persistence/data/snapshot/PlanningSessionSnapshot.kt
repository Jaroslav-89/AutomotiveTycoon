package com.jaroapps.automotivetycoon.feature.persistence.data.snapshot

import com.jaroapps.automotivetycoon.core.domain.model.BrandId
import com.jaroapps.automotivetycoon.core.domain.model.DirectorId
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposal
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalId
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalPeriod
import com.jaroapps.automotivetycoon.core.domain.model.ManagementProposalResponse
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.core.domain.model.ProductId
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementDecisionReview
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ProductQuarterOrder
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import kotlinx.serialization.Serializable

@Serializable
internal data class PlanningSessionSnapshot(
    val gameSaveId: String,
    val period: CalendarSnapshot,
    val annual: AnnualReviewSnapshot,
    val quarterly: QuarterlyReviewSnapshot,
    val yearToDateSpending: ManagementSpendingSnapshot
)

@Serializable
internal data class AnnualReviewSnapshot(
    val proposal: AnnualProposalSnapshot?,
    val approvedDecisions: AnnualPlanSnapshot?,
    val source: String?
)

@Serializable
internal data class QuarterlyReviewSnapshot(
    val proposal: QuarterlyProposalSnapshot?,
    val approvedDecisions: QuarterOrdersSnapshot?,
    val source: String?
)

@Serializable
internal data class AnnualProposalSnapshot(
    val id: String,
    val directorId: String,
    val targetYear: Int,
    val proposedDecisions: AnnualPlanSnapshot,
    val response: String,
    val approvedDecisions: AnnualPlanSnapshot?
)

@Serializable
internal data class QuarterlyProposalSnapshot(
    val id: String,
    val directorId: String,
    val targetYear: Int,
    val targetQuarter: Int,
    val proposedDecisions: QuarterOrdersSnapshot,
    val response: String,
    val approvedDecisions: QuarterOrdersSnapshot?
)

@Serializable
internal data class AnnualPlanSnapshot(
    val year: Int,
    val strategicFocus: String,
    val marketResearchLevel: String,
    val annualSpendingLimits: ManagementSpendingSnapshot,
    val minimumCashReserve: MoneySnapshot
)

@Serializable
internal data class ManagementSpendingSnapshot(
    val marketing: MoneySnapshot,
    val marketResearch: MoneySnapshot,
    val researchAndDevelopment: MoneySnapshot,
    val capitalInvestment: MoneySnapshot
)

@Serializable
internal data class QuarterOrdersSnapshot(
    val productOrders: List<ProductOrderSnapshot>,
    val marketingBudgetsByBrand: List<BrandBudgetSnapshot>,
    val marketResearchLevel: String
)

@Serializable
internal data class ProductOrderSnapshot(
    val productId: String,
    val plannedListPrice: MoneySnapshot,
    val targetProductionUnits: Long
)

@Serializable
internal data class BrandBudgetSnapshot(
    val brandId: String,
    val budget: MoneySnapshot
)

internal fun ManagementPlanningSession.toSnapshot() = PlanningSessionSnapshot(
    gameSaveId = gameSaveId,
    period = period.toSnapshot(),
    annual = annual.toSnapshot(),
    quarterly = quarterly.toSnapshot(),
    yearToDateSpending = yearToDateSpending.toSnapshot()
)

internal fun PlanningSessionSnapshot.toDomain() = ManagementPlanningSession(
    gameSaveId = gameSaveId,
    period = period.toDomain(),
    annual = annual.toDomain(),
    quarterly = quarterly.toDomain(),
    yearToDateSpending = yearToDateSpending.toDomain()
)

private fun ManagementDecisionReview<AnnualManagementPlan>.toSnapshot() =
    AnnualReviewSnapshot(
        proposal = proposal?.let { it.toAnnualSnapshot() },
        approvedDecisions = approvedDecisions?.toSnapshot(),
        source = source?.name
    )

private fun ManagementDecisionReview<QuarterOrders>.toSnapshot() =
    QuarterlyReviewSnapshot(
        proposal = proposal?.let { it.toQuarterlySnapshot() },
        approvedDecisions = approvedDecisions?.toSnapshot(),
        source = source?.name
    )

private fun AnnualReviewSnapshot.toDomain() = ManagementDecisionReview(
    proposal = proposal?.toDomain(),
    approvedDecisions = approvedDecisions?.toDomain(),
    source = source?.let { enumValueOf<ManagementPlanSource>(it) }
)

private fun QuarterlyReviewSnapshot.toDomain() = ManagementDecisionReview(
    proposal = proposal?.toDomain(),
    approvedDecisions = approvedDecisions?.toDomain(),
    source = source?.let { enumValueOf<ManagementPlanSource>(it) }
)

private fun ManagementProposal<AnnualManagementPlan>.toAnnualSnapshot() =
    AnnualProposalSnapshot(
        id = id.value,
        directorId = directorId.value,
        targetYear = targetYear,
        proposedDecisions = proposedDecisions.toSnapshot(),
        response = response.name,
        approvedDecisions = approvedDecisions?.toSnapshot()
    )

private fun ManagementProposal<QuarterOrders>.toQuarterlySnapshot() =
    QuarterlyProposalSnapshot(
        id = id.value,
        directorId = directorId.value,
        targetYear = targetYear,
        targetQuarter = requireNotNull(targetQuarter),
        proposedDecisions = proposedDecisions.toSnapshot(),
        response = response.name,
        approvedDecisions = approvedDecisions?.toSnapshot()
    )

private fun AnnualProposalSnapshot.toDomain() = ManagementProposal(
    id = ManagementProposalId(id),
    directorId = DirectorId(directorId),
    period = ManagementProposalPeriod.ANNUAL,
    targetYear = targetYear,
    targetQuarter = null,
    proposedDecisions = proposedDecisions.toDomain(),
    response = enumValueOf<ManagementProposalResponse>(response),
    approvedDecisions = approvedDecisions?.toDomain()
)

private fun QuarterlyProposalSnapshot.toDomain() = ManagementProposal(
    id = ManagementProposalId(id),
    directorId = DirectorId(directorId),
    period = ManagementProposalPeriod.QUARTERLY,
    targetYear = targetYear,
    targetQuarter = targetQuarter,
    proposedDecisions = proposedDecisions.toDomain(),
    response = enumValueOf<ManagementProposalResponse>(response),
    approvedDecisions = approvedDecisions?.toDomain()
)

private fun AnnualManagementPlan.toSnapshot() = AnnualPlanSnapshot(
    year = year,
    strategicFocus = strategicFocus.name,
    marketResearchLevel = marketResearchLevel.name,
    annualSpendingLimits = annualSpendingLimits.toSnapshot(),
    minimumCashReserve = minimumCashReserve.toSnapshot()
)

private fun AnnualPlanSnapshot.toDomain() = AnnualManagementPlan(
    year = year,
    strategicFocus = enumValueOf<MarketSegment>(strategicFocus),
    marketResearchLevel = enumValueOf<MarketResearchLevel>(marketResearchLevel),
    annualSpendingLimits = annualSpendingLimits.toDomain(),
    minimumCashReserve = minimumCashReserve.toDomain()
)

private fun ManagementSpending.toSnapshot() = ManagementSpendingSnapshot(
    marketing = marketing.toSnapshot(),
    marketResearch = marketResearch.toSnapshot(),
    researchAndDevelopment = researchAndDevelopment.toSnapshot(),
    capitalInvestment = capitalInvestment.toSnapshot()
)

private fun ManagementSpendingSnapshot.toDomain() = ManagementSpending(
    marketing = marketing.toDomain(),
    marketResearch = marketResearch.toDomain(),
    researchAndDevelopment = researchAndDevelopment.toDomain(),
    capitalInvestment = capitalInvestment.toDomain()
)

private fun QuarterOrders.toSnapshot() = QuarterOrdersSnapshot(
    productOrders = productOrders.entries.sortedBy { it.key.value }.map { (productId, order) ->
        ProductOrderSnapshot(
            productId = productId.value,
            plannedListPrice = order.plannedListPrice.toSnapshot(),
            targetProductionUnits = order.targetProductionUnits
        )
    },
    marketingBudgetsByBrand = marketingBudgetsByBrand.entries.sortedBy { it.key.value }.map { (brandId, budget) ->
        BrandBudgetSnapshot(brandId.value, budget.toSnapshot())
    },
    marketResearchLevel = marketResearchLevel.name
)

private fun QuarterOrdersSnapshot.toDomain() = QuarterOrders(
    productOrders = productOrders.associate { item ->
        ProductId(item.productId) to ProductQuarterOrder(
            plannedListPrice = item.plannedListPrice.toDomain(),
            targetProductionUnits = item.targetProductionUnits
        )
    },
    marketingBudgetsByBrand = marketingBudgetsByBrand.associate { item ->
        BrandId(item.brandId) to item.budget.toDomain()
    },
    marketResearchLevel = enumValueOf<MarketResearchLevel>(marketResearchLevel)
)
