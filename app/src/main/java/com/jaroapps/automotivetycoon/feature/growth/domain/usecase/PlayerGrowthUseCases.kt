package com.jaroapps.automotivetycoon.feature.growth.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.ManufacturingContractId
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.feature.growth.domain.model.CoDevelopmentProposal
import com.jaroapps.automotivetycoon.feature.growth.domain.model.CoDevelopmentQuote
import com.jaroapps.automotivetycoon.feature.growth.domain.model.CoDevelopmentQuoteCalculator
import com.jaroapps.automotivetycoon.feature.growth.domain.model.PartnerManufacturingOffer
import com.jaroapps.automotivetycoon.feature.growth.domain.model.TechnologyLicenseOffer
import com.jaroapps.automotivetycoon.feature.growth.domain.model.TechnologyRoyaltyCalculator

data class TechnologyLicenseAffordabilityQuote(
    val upfrontFee: Money,
    val affordableAtSigning: Boolean,
    val cashAfterSigning: Money?
)

class CheckTechnologyLicenseAffordabilityUseCase {
    operator fun invoke(
        offer: TechnologyLicenseOffer,
        availableCash: Money
    ): TechnologyLicenseAffordabilityQuote {
        require(availableCash.currency == offer.upfrontFee.currency) {
            "License fee and available cash must use the same currency."
        }
        require(!availableCash.isNegative()) { "Available cash cannot be negative." }
        val affordable = availableCash >= offer.upfrontFee
        return TechnologyLicenseAffordabilityQuote(
            upfrontFee = offer.upfrontFee,
            affordableAtSigning = affordable,
            cashAfterSigning = if (affordable) availableCash - offer.upfrontFee else null
        )
    }
}

/** Calculates royalties from actual recognized revenue, never from an uncertain forecast. */
class CalculateTechnologyRoyaltyUseCase {
    operator fun invoke(
        offer: TechnologyLicenseOffer,
        recognizedRevenue: Money
    ): Money {
        require(recognizedRevenue.currency == offer.upfrontFee.currency) {
            "Revenue and license terms must use the same currency."
        }
        return TechnologyRoyaltyCalculator.calculate(
            recognizedRevenue,
            offer.royaltyBasisPoints
        )
    }
}

class QuoteCoDevelopmentUseCase {
    operator fun invoke(proposal: CoDevelopmentProposal): CoDevelopmentQuote =
        CoDevelopmentQuoteCalculator.calculate(proposal)
}

/** Prepares the existing production contract type; signing is delegated to production. */
class PreparePartnerManufacturingAgreementUseCase {
    operator fun invoke(
        offer: PartnerManufacturingOffer,
        companyId: CompanyId,
        agreementId: ManufacturingContractId,
        effectiveFrom: GameCalendar
    ): ContractManufacturingAgreement = offer.toExistingAgreement(
        companyId = companyId,
        agreementId = agreementId,
        effectiveFrom = effectiveFrom
    )
}
