package com.jaroapps.automotivetycoon.feature.growth.domain.catalog

import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.feature.growth.domain.model.CoDevelopmentProposal
import com.jaroapps.automotivetycoon.feature.growth.domain.model.LicensedTechnologyKind
import com.jaroapps.automotivetycoon.feature.growth.domain.model.PartnerManufacturingOffer
import com.jaroapps.automotivetycoon.feature.growth.domain.model.TechnologyLicenseOffer

/**
 * Initial commercial examples for the player-growth slice.
 * Amounts are explicit design inputs, not reference-model coefficients.
 */
object PlayerGrowthCatalog {
    fun technologyLicenses(currency: CurrencyCode): List<TechnologyLicenseOffer> = listOf(
        TechnologyLicenseOffer(
            id = "license-regional-ev-platform",
            licensorName = "Mercury Engineering",
            technologyName = "Regional EV platform",
            kind = LicensedTechnologyKind.VEHICLE_PLATFORM,
            upfrontFee = Money.zero(currency),
            royaltyBasisPoints = 450,
            durationQuarters = 8,
            eligibleSegments = setOf(MarketSegment.FAMILY, MarketSegment.SUV),
            maximumLicensedModels = 1,
            territory = "Named regional markets",
            sublicensingAllowed = false
        ),
        TechnologyLicenseOffer(
            id = "license-compact-platform",
            licensorName = "Orion Mobility",
            technologyName = "Compact modular vehicle platform",
            kind = LicensedTechnologyKind.VEHICLE_PLATFORM,
            upfrontFee = Money.fromMajorUnits(12_000_000L, currency),
            royaltyBasisPoints = 350,
            durationQuarters = 12,
            eligibleSegments = setOf(MarketSegment.ECONOMY, MarketSegment.FAMILY),
            maximumLicensedModels = 1,
            territory = "Home region",
            sublicensingAllowed = false
        ),
        TechnologyLicenseOffer(
            id = "license-sport-powertrain",
            licensorName = "Vela Engineering",
            technologyName = "Performance powertrain package",
            kind = LicensedTechnologyKind.POWERTRAIN,
            upfrontFee = Money.fromMajorUnits(6_000_000L, currency),
            royaltyBasisPoints = 250,
            durationQuarters = 8,
            eligibleSegments = setOf(MarketSegment.SUV, MarketSegment.SPORT),
            maximumLicensedModels = 1,
            territory = "Named domestic markets",
            sublicensingAllowed = false
        )
    )

    fun coDevelopmentProposals(currency: CurrencyCode): List<CoDevelopmentProposal> = listOf(
        CoDevelopmentProposal(
            id = "joint-compact-platform",
            partnerName = "Orion Mobility",
            programmeName = "Joint compact platform",
            totalBudget = Money.fromMajorUnits(40_000_000L, currency),
            playerBudgetShareBasisPoints = 6_000,
            partnerBudgetShareBasisPoints = 4_000,
            playerIpOwnershipBasisPoints = 6_000,
            durationQuarters = 8,
            rightsSummary = "Совместная собственность на IP; использование и лицензирование третьим лицам ограничиваются отдельным соглашением."
        ),
        CoDevelopmentProposal(
            id = "joint-performance-powertrain",
            partnerName = "Vela Engineering",
            programmeName = "Shared performance powertrain",
            totalBudget = Money.fromMajorUnits(24_000_000L, currency),
            playerBudgetShareBasisPoints = 5_000,
            partnerBudgetShareBasisPoints = 5_000,
            playerIpOwnershipBasisPoints = 5_000,
            durationQuarters = 6,
            rightsSummary = "Равные доли бюджета и IP; выпуск и права на конкретные модели требуют отдельного утверждения."
        )
    )

    fun partnerManufacturingOffers(currency: CurrencyCode): List<PartnerManufacturingOffer> = listOf(
        PartnerManufacturingOffer(
            id = "atlas-bridge-capacity",
            manufacturerName = "Atlas Contract Assembly",
            capacityUnitsPerQuarter = 3_000L,
            unitCostMultiplierBasisPoints = 12_500L,
            signingFee = Money.fromMajorUnits(1_500_000L, currency),
            quarterlyFee = Money.fromMajorUnits(200_000L, currency),
            durationQuarters = 2
        ),
        PartnerManufacturingOffer(
            id = "regional-specialist-assembly",
            manufacturerName = "Regional Specialist Works",
            capacityUnitsPerQuarter = 1_200L,
            unitCostMultiplierBasisPoints = 11_500L,
            signingFee = Money.fromMajorUnits(750_000L, currency),
            quarterlyFee = Money.fromMajorUnits(120_000L, currency),
            durationQuarters = 4
        )
    )
}
