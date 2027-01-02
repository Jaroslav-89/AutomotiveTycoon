package com.jaroapps.automotivetycoon.feature.growth.domain

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.ManufacturingContractId
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.feature.growth.domain.catalog.PlayerGrowthCatalog
import com.jaroapps.automotivetycoon.feature.growth.domain.usecase.CalculateTechnologyRoyaltyUseCase
import com.jaroapps.automotivetycoon.feature.growth.domain.usecase.CheckTechnologyLicenseAffordabilityUseCase
import com.jaroapps.automotivetycoon.feature.growth.domain.usecase.PreparePartnerManufacturingAgreementUseCase
import com.jaroapps.automotivetycoon.feature.growth.domain.usecase.QuoteCoDevelopmentUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerGrowthUseCasesTest {

    @Test
    fun licenseOfferEnforcesSegmentAndModelCountRestrictions() {
        val offer = PlayerGrowthCatalog.technologyLicenses(CurrencyCode.USD).first { it.id == "license-compact-platform" }

        assertTrue(offer.permits(MarketSegment.ECONOMY, currentlyLicensedModels = 0))
        assertTrue(offer.permits(MarketSegment.FAMILY, currentlyLicensedModels = 0))
        assertFalse(offer.permits(MarketSegment.SPORT, currentlyLicensedModels = 0))
        assertFalse(offer.permits(MarketSegment.ECONOMY, currentlyLicensedModels = 1))
        assertFalse(offer.permits(MarketSegment.ECONOMY, currentlyLicensedModels = -1))
        assertFalse(offer.sublicensingAllowed)
        assertEquals(12, offer.durationQuarters)
        assertEquals("Home region", offer.territory)
    }

    @Test
    fun freeAtSigningPlatformStillHasRoyaltyAndTermRestrictions() {
        val offer = PlayerGrowthCatalog.technologyLicenses(CurrencyCode.USD).first { it.id == "license-regional-ev-platform" }
        assertTrue(offer.upfrontFee.isZero())
        assertEquals(450, offer.royaltyBasisPoints)
        assertEquals(8, offer.durationQuarters)
        assertTrue(offer.permits(MarketSegment.FAMILY, currentlyLicensedModels = 0))
        assertFalse(offer.permits(MarketSegment.ECONOMY, currentlyLicensedModels = 0))
    }

    @Test
    fun licenseAffordabilityChecksOnlyTheUpfrontFee() {
        val offer = PlayerGrowthCatalog.technologyLicenses(CurrencyCode.USD).first { it.id == "license-compact-platform" }
        val useCase = CheckTechnologyLicenseAffordabilityUseCase()

        val affordable = useCase(offer, Money.fromMajorUnits(20_000_000L, CurrencyCode.USD))
        val unaffordable = useCase(offer, Money.fromMajorUnits(5_000_000L, CurrencyCode.USD))

        assertTrue(affordable.affordableAtSigning)
        assertEquals(Money.fromMajorUnits(8_000_000L, CurrencyCode.USD), affordable.cashAfterSigning)
        assertFalse(unaffordable.affordableAtSigning)
        assertNull(unaffordable.cashAfterSigning)
    }

    @Test
    fun licenseAffordabilityRejectsCrossCurrencyComparison() {
        val offer = PlayerGrowthCatalog.technologyLicenses(CurrencyCode.USD).first { it.id == "license-compact-platform" }

        val result = runCatching {
            CheckTechnologyLicenseAffordabilityUseCase()(
                offer,
                Money.fromMajorUnits(20_000_000L, CurrencyCode.EUR)
            )
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun royaltyIsCalculatedFromRecognizedRevenueAndRoundedToMinorUnits() {
        val offer = PlayerGrowthCatalog.technologyLicenses(CurrencyCode.USD).first { it.id == "license-compact-platform" }
        val royalty = CalculateTechnologyRoyaltyUseCase()(
            offer,
            Money.fromMajorUnits(10_000_000L, CurrencyCode.USD)
        )

        assertEquals(Money.fromMajorUnits(350_000L, CurrencyCode.USD), royalty)
        assertEquals(
            Money.zero(CurrencyCode.USD),
            CalculateTechnologyRoyaltyUseCase()(offer, Money.zero(CurrencyCode.USD))
        )
    }

    @Test
    fun coDevelopmentBudgetAndQuarterlyTranchesReconcileExactly() {
        val proposal = PlayerGrowthCatalog.coDevelopmentProposals(CurrencyCode.USD).first()
        val quote = QuoteCoDevelopmentUseCase()(proposal)

        assertEquals(Money.fromMajorUnits(40_000_000L, CurrencyCode.USD), quote.totalBudget)
        assertEquals(Money.fromMajorUnits(24_000_000L, CurrencyCode.USD), quote.playerContribution)
        assertEquals(Money.fromMajorUnits(16_000_000L, CurrencyCode.USD), quote.partnerContribution)
        assertEquals(8, quote.playerQuarterlyContributions.size)
        assertEquals(
            quote.playerContribution,
            quote.playerQuarterlyContributions.fold(Money.zero(CurrencyCode.USD)) { total, tranche ->
                total + tranche
            }
        )
        assertEquals(6_000, proposal.playerIpOwnershipBasisPoints)
    }

    @Test
    fun partnerManufacturingOfferConvertsToExistingAgreementTypeAndTerm() {
        val offer = PlayerGrowthCatalog.partnerManufacturingOffers(CurrencyCode.USD).first()
        val agreement = PreparePartnerManufacturingAgreementUseCase()(
            offer = offer,
            companyId = CompanyId("player-company-test"),
            agreementId = ManufacturingContractId("partner-contract-test"),
            effectiveFrom = GameCalendar(2027, 4)
        )

        assertTrue(agreement is ContractManufacturingAgreement)
        assertEquals(3_000L, agreement.capacityUnitsPerQuarter)
        assertEquals(12_500L, agreement.unitCostMultiplierBasisPoints)
        assertEquals(Money.fromMajorUnits(200_000L, CurrencyCode.USD), agreement.quarterlyFee)
        assertEquals(GameCalendar(2027, 4), agreement.effectiveFrom)
        assertEquals(GameCalendar(2028, 1), agreement.effectiveUntil)
        assertTrue(agreement.isActiveFor(GameCalendar(2028, 1)))
        assertFalse(agreement.isActiveFor(GameCalendar(2028, 2)))
        assertEquals(Money.fromMajorUnits(1_500_000L, CurrencyCode.USD), offer.signingFee)
    }
}
