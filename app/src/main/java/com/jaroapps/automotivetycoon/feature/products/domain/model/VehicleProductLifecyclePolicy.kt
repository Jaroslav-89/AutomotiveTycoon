package com.jaroapps.automotivetycoon.feature.products.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.ProductStatus
import com.jaroapps.automotivetycoon.core.domain.model.VehicleModel

enum class VehicleLifecycleBand(val title: String) {
    INTRODUCTION("Новая модель"),
    ESTABLISHED("Зрелая модель"),
    AGING("Стареющая модель"),
    REPLACEMENT_WINDOW("Окно планирования замены"),
    DISCONTINUED("Снята с производства")
}

data class VehicleLifecycleAssessment(
    val band: VehicleLifecycleBand,
    val ageQuarters: Int,
    val generationNumber: Int,
    val refreshCount: Int,
    val replacementPlanningRecommended: Boolean
)

/**
 * Read-only lifecycle assessment over fields already stored on VehicleModel.
 *
 * Age bands are initial product-management heuristics. They do not change price,
 * demand, quality, inventory or the product's persisted status.
 */
object VehicleProductLifecyclePolicy {
    const val INTRODUCTION_END_QUARTER = 7
    const val ESTABLISHED_END_QUARTER = 15
    const val AGING_END_QUARTER = 27

    fun assess(product: VehicleModel): VehicleLifecycleAssessment {
        val band = when {
            product.status == ProductStatus.DISCONTINUED -> VehicleLifecycleBand.DISCONTINUED
            product.modelAgeQuarters <= INTRODUCTION_END_QUARTER -> VehicleLifecycleBand.INTRODUCTION
            product.modelAgeQuarters <= ESTABLISHED_END_QUARTER -> VehicleLifecycleBand.ESTABLISHED
            product.modelAgeQuarters <= AGING_END_QUARTER -> VehicleLifecycleBand.AGING
            else -> VehicleLifecycleBand.REPLACEMENT_WINDOW
        }
        return VehicleLifecycleAssessment(
            band = band,
            ageQuarters = product.modelAgeQuarters,
            generationNumber = product.generationNumber,
            refreshCount = product.refreshCount,
            replacementPlanningRecommended = band == VehicleLifecycleBand.REPLACEMENT_WINDOW
        )
    }
}
