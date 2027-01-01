package com.jaroapps.automotivetycoon.core.domain.model

@JvmInline
value class ProductId(val value: String) {
    init {
        require(value.isNotBlank()) { "Product ID must not be blank." }
    }
}

enum class ProductStatus {
    ACTIVE,
    DISCONTINUED
}

/**
 * A vehicle model sold under a customer-facing brand.
 *
 * The model stores product-specific commercial and lifecycle data. Factory
 * capacity and engineering projects are separate aggregates and are not
 * represented here.
 */
data class VehicleModel(
    val id: ProductId,
    val brandId: BrandId,
    val name: String,
    val targetSegment: MarketSegment,
    val listPrice: Money,
    val unitProductionCost: Money,
    val qualityIndex: Double,
    val status: ProductStatus = ProductStatus.ACTIVE,
    val inventoryUnits: Long = 0L,
    /** Book value of on-hand inventory using a weighted-average cost basis. */
    val inventoryBookValue: Money = unitProductionCost * inventoryUnits,
    val modelAgeQuarters: Int = 0,
    val generationNumber: Int = 1,
    val refreshCount: Int = 0
) {
    init {
        require(name.isNotBlank()) { "Product name must not be blank." }
        require(listPrice.minorUnits > 0L) { "Product list price must be greater than zero." }
        require(unitProductionCost.minorUnits >= 0L) {
            "Unit production cost cannot be negative."
        }
        require(qualityIndex.isFinite() && qualityIndex in 0.0..1.0) {
            "Product quality must be a finite value between 0.0 and 1.0."
        }
        require(inventoryUnits >= 0L) { "Product inventory cannot be negative." }
        require(inventoryBookValue.currency == unitProductionCost.currency) {
            "Inventory book value must use the product cost currency."
        }
        require(!inventoryBookValue.isNegative()) { "Inventory book value cannot be negative." }
        require(modelAgeQuarters >= 0) { "Model age cannot be negative." }
        require(generationNumber >= 1) { "Generation number must be positive." }
        require(refreshCount >= 0) { "Refresh count cannot be negative." }
    }
}
