package com.jaroapps.automotivetycoon.core.domain.model

@JvmInline
value class CompanyId(val value: String) {
    init {
        require(value.isNotBlank()) { "Company ID must not be blank." }
    }
}

data class Company(
    val id: CompanyId,
    val name: String,
    val foundingYear: Int,
    val strategicProfile: StrategicProfile,
    val cash: Money,
    val debt: Money,
    val brandIds: Set<BrandId>,
    val productIds: Set<ProductId> = emptySet(),
    val status: CompanyStatus = CompanyStatus.ACTIVE,
    /** Null means the owner manages the company manually without director proposals. */
    val directorId: DirectorId? = null,
    /** Abstract initial quarterly production allocation; factory assets are modelled separately later. */
    val productionCapacityUnitsPerQuarter: Long = 0L
) {
    init {
        require(name.isNotBlank()) { "Company name must not be blank." }
        require(foundingYear >= 1) { "Founding year must be a positive calendar year." }
        require(!cash.isNegative()) { "Company cash cannot be negative." }
        require(!debt.isNegative()) { "Company debt cannot be negative." }
        require(brandIds.none { it.value.isBlank() }) { "Company brand IDs must not be blank." }
        require(productIds.none { it.value.isBlank() }) { "Company product IDs must not be blank." }
        require(productionCapacityUnitsPerQuarter >= 0L) { "Quarterly production capacity cannot be negative." }
    }
}


enum class ManagementMode {
    MANUAL,
    DIRECTOR_ASSISTED
}

/** A missing director is an explicit manual-management mode, not a hidden AI policy. */
val Company.managementMode: ManagementMode
    get() = if (directorId == null) ManagementMode.MANUAL else ManagementMode.DIRECTOR_ASSISTED
