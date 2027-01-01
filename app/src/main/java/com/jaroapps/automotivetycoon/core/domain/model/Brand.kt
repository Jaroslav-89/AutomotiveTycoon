package com.jaroapps.automotivetycoon.core.domain.model

@JvmInline
value class BrandId(val value: String) {
    init {
        require(value.isNotBlank()) { "Brand ID must not be blank." }
    }
}

/**
 * Customer-facing brand state. Reputation and loyalty belong to the brand,
 * not directly to the legal owner of the brand.
 *
 * All indices are normalized to the 0.0..1.0 range.
 */
data class Brand(
    val id: BrandId,
    val companyId: CompanyId,
    val name: String,
    val awareness: Double,
    val reputation: Double,
    val satisfaction: Double,
    val loyaltyBySegment: Map<MarketSegment, Double>
) {
    init {
        require(name.isNotBlank()) { "Brand name must not be blank." }
        requireNormalized(awareness, "awareness")
        requireNormalized(reputation, "reputation")
        requireNormalized(satisfaction, "satisfaction")
        require(loyaltyBySegment.keys == MarketSegment.entries.toSet()) {
            "Brand loyalty must contain exactly one value for every market segment."
        }
        loyaltyBySegment.forEach { (segment, loyalty) ->
            requireNormalized(loyalty, "loyalty for $segment")
        }
    }
}

private fun requireNormalized(value: Double, field: String) {
    require(value.isFinite() && value in 0.0..1.0) {
        "$field must be a finite value between 0.0 and 1.0."
    }
}
