package com.jaroapps.automotivetycoon.feature.growth.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CompanyId
import com.jaroapps.automotivetycoon.core.domain.model.ContractManufacturingAgreement
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.ManufacturingContractId
import com.jaroapps.automotivetycoon.core.domain.model.Money

/**
 * Commercial offer from a third-party manufacturer.
 *
 * This offer converts to the current ContractManufacturingAgreement aggregate.
 * The signing fee stays separate for the existing sign-contract use case.
 */
data class PartnerManufacturingOffer(
    val id: String,
    val manufacturerName: String,
    val capacityUnitsPerQuarter: Long,
    val unitCostMultiplierBasisPoints: Long,
    val signingFee: Money,
    val quarterlyFee: Money,
    val durationQuarters: Int
) {
    init {
        require(id.isNotBlank())
        require(manufacturerName.isNotBlank())
        require(capacityUnitsPerQuarter > 0L)
        require(unitCostMultiplierBasisPoints in 10_000L..100_000L)
        require(!signingFee.isNegative())
        require(!quarterlyFee.isNegative())
        require(signingFee.currency == quarterlyFee.currency)
        require(durationQuarters > 0)
    }

    fun toExistingAgreement(
        companyId: CompanyId,
        agreementId: ManufacturingContractId,
        effectiveFrom: GameCalendar
    ): ContractManufacturingAgreement {
        var effectiveUntil = effectiveFrom
        repeat(durationQuarters - 1) {
            effectiveUntil = effectiveUntil.nextQuarter()
        }
        return ContractManufacturingAgreement(
            id = agreementId,
            companyId = companyId,
            manufacturerName = manufacturerName,
            capacityUnitsPerQuarter = capacityUnitsPerQuarter,
            unitCostMultiplierBasisPoints = unitCostMultiplierBasisPoints,
            quarterlyFee = quarterlyFee,
            effectiveFrom = effectiveFrom,
            effectiveUntil = effectiveUntil
        )
    }
}
