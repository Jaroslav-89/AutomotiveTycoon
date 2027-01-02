package com.jaroapps.automotivetycoon.feature.engineering.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import java.math.BigInteger

enum class VehicleBodyStyle {
    HATCHBACK,
    SEDAN,
    WAGON,
    SUV,
    COUPE,
    VAN,
    PICKUP
}

enum class PowertrainType {
    INTERNAL_COMBUSTION,
    HYBRID,
    PLUG_IN_HYBRID,
    BATTERY_ELECTRIC
}

enum class TransmissionType {
    MANUAL,
    AUTOMATIC,
    DUAL_CLUTCH,
    CONTINUOUSLY_VARIABLE,
    SINGLE_SPEED
}

/**
 * One-time engineering investment for the first model and the incremental
 * integration cost for each later derivative using this same asset.
 */
data class EngineeringReuseCost(
    val independentProgrammeCost: Money,
    val followOnModelIntegrationCost: Money
) {
    init {
        require(independentProgrammeCost.minorUnits >= 0L)
        require(followOnModelIntegrationCost.minorUnits >= 0L)
        require(independentProgrammeCost.currency == followOnModelIntegrationCost.currency) {
            "Reuse costs must use one currency."
        }
    }
}

data class VehiclePlatformDefinition(
    val id: String,
    val name: String,
    val supportedSegments: Set<MarketSegment>,
    val supportedBodyStyles: Set<VehicleBodyStyle>,
    val supportedPowertrains: Set<PowertrainType>,
    val minimumWheelbaseMm: Int,
    val maximumWheelbaseMm: Int,
    val maximumVehicleMassKg: Int,
    val engineeringCost: EngineeringReuseCost
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(supportedSegments.isNotEmpty() && supportedBodyStyles.isNotEmpty())
        require(supportedPowertrains.isNotEmpty())
        require(minimumWheelbaseMm > 0 && maximumWheelbaseMm >= minimumWheelbaseMm)
        require(maximumVehicleMassKg > 0)
    }
}

data class PowertrainFamilyDefinition(
    val id: String,
    val name: String,
    val type: PowertrainType,
    val maximumPowerKw: Int,
    val maximumTorqueNm: Int,
    val supportedTransmissions: Set<TransmissionType>,
    val engineeringCost: EngineeringReuseCost
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(maximumPowerKw > 0 && maximumTorqueNm > 0)
        require(supportedTransmissions.isNotEmpty())
    }
}

data class TransmissionFamilyDefinition(
    val id: String,
    val name: String,
    val type: TransmissionType,
    val maximumInputTorqueNm: Int,
    val supportedPowertrains: Set<PowertrainType>,
    val engineeringCost: EngineeringReuseCost
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(maximumInputTorqueNm > 0 && supportedPowertrains.isNotEmpty())
    }
}

data class SharedComponentDefinition(
    val id: String,
    val name: String,
    val compatiblePowertrains: Set<PowertrainType>,
    val maximumSupportedPowerKw: Int?,
    val engineeringCost: EngineeringReuseCost
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(compatiblePowertrains.isNotEmpty())
        require(maximumSupportedPowerKw == null || maximumSupportedPowerKw > 0)
    }
}

/** A reusable architecture definition, not a second persisted vehicle/product entity. */
data class VehicleArchitectureDefinition(
    val id: String,
    val name: String,
    val platform: VehiclePlatformDefinition,
    val powertrain: PowertrainFamilyDefinition,
    val transmission: TransmissionFamilyDefinition,
    val sharedComponents: List<SharedComponentDefinition>
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(sharedComponents.map { it.id }.distinct().size == sharedComponents.size) {
            "Shared component IDs must be unique within an architecture."
        }
        val currency = platform.engineeringCost.independentProgrammeCost.currency
        val allCosts = listOf(
            platform.engineeringCost,
            powertrain.engineeringCost,
            transmission.engineeringCost
        ) + sharedComponents.map { it.engineeringCost }
        require(allCosts.all {
            it.independentProgrammeCost.currency == currency &&
                it.followOnModelIntegrationCost.currency == currency
        }) { "All architecture engineering costs must use one currency." }
    }
}

data class VehicleArchitectureRequest(
    val segment: MarketSegment,
    val bodyStyle: VehicleBodyStyle,
    val wheelbaseMm: Int,
    val vehicleMassKg: Int,
    val requestedPowerKw: Int,
    val requestedTorqueNm: Int
) {
    init {
        require(wheelbaseMm > 0 && vehicleMassKg > 0)
        require(requestedPowerKw > 0 && requestedTorqueNm > 0)
    }
}

enum class ArchitectureCompatibilityCode {
    SEGMENT_NOT_SUPPORTED,
    BODY_STYLE_NOT_SUPPORTED,
    WHEELBASE_OUT_OF_RANGE,
    VEHICLE_MASS_EXCEEDS_PLATFORM,
    POWERTRAIN_NOT_SUPPORTED_BY_PLATFORM,
    POWER_EXCEEDS_POWERTRAIN,
    TORQUE_EXCEEDS_POWERTRAIN,
    TRANSMISSION_NOT_SUPPORTED_BY_POWERTRAIN,
    POWERTRAIN_NOT_SUPPORTED_BY_TRANSMISSION,
    TORQUE_EXCEEDS_TRANSMISSION,
    COMPONENT_INCOMPATIBLE_WITH_POWERTRAIN,
    COMPONENT_POWER_LIMIT_EXCEEDED
}

data class ArchitectureCompatibilityIssue(
    val code: ArchitectureCompatibilityCode,
    val explanation: String
)

object VehicleArchitectureCompatibility {
    fun check(
        architecture: VehicleArchitectureDefinition,
        request: VehicleArchitectureRequest
    ): List<ArchitectureCompatibilityIssue> = buildList {
        val platform = architecture.platform
        val powertrain = architecture.powertrain
        val transmission = architecture.transmission

        if (request.segment !in platform.supportedSegments) {
            add(issue(ArchitectureCompatibilityCode.SEGMENT_NOT_SUPPORTED,
                "The platform does not support the selected market segment."))
        }
        if (request.bodyStyle !in platform.supportedBodyStyles) {
            add(issue(ArchitectureCompatibilityCode.BODY_STYLE_NOT_SUPPORTED,
                "The platform does not support the selected body style."))
        }
        if (request.wheelbaseMm !in platform.minimumWheelbaseMm..platform.maximumWheelbaseMm) {
            add(issue(ArchitectureCompatibilityCode.WHEELBASE_OUT_OF_RANGE,
                "The requested wheelbase is outside the platform's engineering limits."))
        }
        if (request.vehicleMassKg > platform.maximumVehicleMassKg) {
            add(issue(ArchitectureCompatibilityCode.VEHICLE_MASS_EXCEEDS_PLATFORM,
                "The requested vehicle mass exceeds the platform limit."))
        }
        if (powertrain.type !in platform.supportedPowertrains) {
            add(issue(ArchitectureCompatibilityCode.POWERTRAIN_NOT_SUPPORTED_BY_PLATFORM,
                "The platform does not support the selected powertrain family."))
        }
        if (request.requestedPowerKw > powertrain.maximumPowerKw) {
            add(issue(ArchitectureCompatibilityCode.POWER_EXCEEDS_POWERTRAIN,
                "The requested power exceeds the selected powertrain limit."))
        }
        if (request.requestedTorqueNm > powertrain.maximumTorqueNm) {
            add(issue(ArchitectureCompatibilityCode.TORQUE_EXCEEDS_POWERTRAIN,
                "The requested torque exceeds the selected powertrain limit."))
        }
        if (transmission.type !in powertrain.supportedTransmissions) {
            add(issue(ArchitectureCompatibilityCode.TRANSMISSION_NOT_SUPPORTED_BY_POWERTRAIN,
                "The selected powertrain is not compatible with this transmission."))
        }
        if (powertrain.type !in transmission.supportedPowertrains) {
            add(issue(ArchitectureCompatibilityCode.POWERTRAIN_NOT_SUPPORTED_BY_TRANSMISSION,
                "The transmission does not accept this powertrain type."))
        }
        if (request.requestedTorqueNm > transmission.maximumInputTorqueNm) {
            add(issue(ArchitectureCompatibilityCode.TORQUE_EXCEEDS_TRANSMISSION,
                "The requested torque exceeds the transmission input limit."))
        }
        architecture.sharedComponents.forEach { component ->
            if (powertrain.type !in component.compatiblePowertrains) {
                add(issue(ArchitectureCompatibilityCode.COMPONENT_INCOMPATIBLE_WITH_POWERTRAIN,
                    "Shared component '" + component.name + "' is not compatible with this powertrain."))
            }
            if (component.maximumSupportedPowerKw != null &&
                request.requestedPowerKw > component.maximumSupportedPowerKw
            ) {
                add(issue(ArchitectureCompatibilityCode.COMPONENT_POWER_LIMIT_EXCEEDED,
                    "Shared component '" + component.name + "' is below the requested power rating."))
            }
        }
    }

    private fun issue(
        code: ArchitectureCompatibilityCode,
        explanation: String
    ) = ArchitectureCompatibilityIssue(code, explanation)
}

data class ArchitectureReuseCostQuote(
    val modelCount: Int,
    val independentProgrammeCost: Money,
    val sharedArchitectureCost: Money,
    /** Positive means sharing saves engineering investment; negative means it costs more. */
    val estimatedSavings: Money,
    val averageSharedCostPerModel: Money
)

object VehicleArchitectureReuseEstimator {
    fun estimate(
        architecture: VehicleArchitectureDefinition,
        modelCount: Int
    ): ArchitectureReuseCostQuote {
        require(modelCount > 0) { "At least one model is required." }
        val assets = listOf(
            architecture.platform.engineeringCost,
            architecture.powertrain.engineeringCost,
            architecture.transmission.engineeringCost
        ) + architecture.sharedComponents.map { it.engineeringCost }
        val currency = architecture.platform.engineeringCost.independentProgrammeCost.currency
        val count = BigInteger.valueOf(modelCount.toLong())

        val independent = assets.fold(BigInteger.ZERO) { total, asset ->
            total.add(
                BigInteger.valueOf(asset.independentProgrammeCost.minorUnits).multiply(count)
            )
        }
        val shared = assets.fold(BigInteger.ZERO) { total, asset ->
            total.add(BigInteger.valueOf(asset.independentProgrammeCost.minorUnits))
                .add(
                    BigInteger.valueOf(asset.followOnModelIntegrationCost.minorUnits)
                        .multiply(count.subtract(BigInteger.ONE))
                )
        }
        val average = shared.add(count.divide(BigInteger.valueOf(2L))).divide(count)

        val independentMoney = Money(independent.longValueExact(), currency)
        val sharedMoney = Money(shared.longValueExact(), currency)
        return ArchitectureReuseCostQuote(
            modelCount = modelCount,
            independentProgrammeCost = independentMoney,
            sharedArchitectureCost = sharedMoney,
            estimatedSavings = independentMoney - sharedMoney,
            averageSharedCostPerModel = Money(average.longValueExact(), currency)
        )
    }
}
