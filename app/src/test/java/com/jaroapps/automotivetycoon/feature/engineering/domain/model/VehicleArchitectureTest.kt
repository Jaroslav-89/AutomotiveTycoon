package com.jaroapps.automotivetycoon.feature.engineering.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleArchitectureTest {

    @Test
    fun acceptsVehicleWithinPlatformPowertrainAndTransmissionLimits() {
        val issues = VehicleArchitectureCompatibility.check(architecture(), compatibleRequest())

        assertTrue(issues.toString(), issues.isEmpty())
    }

    @Test
    fun rejectsUnsupportedSegmentDimensionsAndMechanicalLimits() {
        val request = compatibleRequest().copy(
            segment = MarketSegment.SPORT,
            bodyStyle = VehicleBodyStyle.COUPE,
            wheelbaseMm = 3_100,
            vehicleMassKg = 2_500,
            requestedPowerKw = 250,
            requestedTorqueNm = 500
        )

        val codes = VehicleArchitectureCompatibility.check(architecture(), request).map { it.code }

        assertTrue(ArchitectureCompatibilityCode.SEGMENT_NOT_SUPPORTED in codes)
        assertTrue(ArchitectureCompatibilityCode.BODY_STYLE_NOT_SUPPORTED in codes)
        assertTrue(ArchitectureCompatibilityCode.WHEELBASE_OUT_OF_RANGE in codes)
        assertTrue(ArchitectureCompatibilityCode.VEHICLE_MASS_EXCEEDS_PLATFORM in codes)
        assertTrue(ArchitectureCompatibilityCode.POWER_EXCEEDS_POWERTRAIN in codes)
        assertTrue(ArchitectureCompatibilityCode.TORQUE_EXCEEDS_POWERTRAIN in codes)
        assertTrue(ArchitectureCompatibilityCode.TORQUE_EXCEEDS_TRANSMISSION in codes)
    }

    @Test
    fun sharedPlatformPowertrainTransmissionAndComponentsReduceThreeModelEngineeringCost() {
        val quote = VehicleArchitectureReuseEstimator.estimate(architecture(), modelCount = 3)

        assertEquals(Money.fromMajorUnits(540_000_000L, CurrencyCode.USD),
            quote.independentProgrammeCost)
        assertEquals(Money.fromMajorUnits(269_600_000L, CurrencyCode.USD),
            quote.sharedArchitectureCost)
        assertEquals(Money.fromMajorUnits(270_400_000L, CurrencyCode.USD),
            quote.estimatedSavings)
        assertEquals(Money(8_986_666_667L, CurrencyCode.USD),
            quote.averageSharedCostPerModel)
    }

    @Test
    fun rejectsPowertrainFamilyNotSupportedByTheSelectedPlatform() {
        val base = architecture()
        val incompatible = base.copy(
            platform = base.platform.copy(
                supportedPowertrains = setOf(PowertrainType.INTERNAL_COMBUSTION)
            )
        )

        val codes = VehicleArchitectureCompatibility.check(incompatible, compatibleRequest())
            .map { it.code }

        assertTrue(ArchitectureCompatibilityCode.POWERTRAIN_NOT_SUPPORTED_BY_PLATFORM in codes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsArchitectureAssetsWithDifferentCurrencies() {
        val base = architecture()
        base.copy(
            powertrain = base.powertrain.copy(
                engineeringCost = EngineeringReuseCost(
                    Money.fromMajorUnits(30_000_000L, CurrencyCode.EUR),
                    Money.fromMajorUnits(6_000_000L, CurrencyCode.EUR)
                )
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroModelReuseQuote() {
        VehicleArchitectureReuseEstimator.estimate(architecture(), modelCount = 0)
    }

    private fun compatibleRequest() = VehicleArchitectureRequest(
        segment = MarketSegment.FAMILY,
        bodyStyle = VehicleBodyStyle.SEDAN,
        wheelbaseMm = 2_750,
        vehicleMassKg = 1_800,
        requestedPowerKw = 180,
        requestedTorqueNm = 350
    )

    private fun architecture(): VehicleArchitectureDefinition {
        fun cost(first: Long, derivative: Long) = EngineeringReuseCost(
            Money.fromMajorUnits(first, CurrencyCode.USD),
            Money.fromMajorUnits(derivative, CurrencyCode.USD)
        )
        return VehicleArchitectureDefinition(
            id = "modular-family-platform",
            name = "Modular family platform",
            platform = VehiclePlatformDefinition(
                id = "platform-a",
                name = "P1",
                supportedSegments = setOf(MarketSegment.FAMILY, MarketSegment.SUV),
                supportedBodyStyles = setOf(VehicleBodyStyle.SEDAN, VehicleBodyStyle.SUV),
                supportedPowertrains = setOf(PowertrainType.HYBRID),
                minimumWheelbaseMm = 2_600,
                maximumWheelbaseMm = 3_000,
                maximumVehicleMassKg = 2_400,
                engineeringCost = cost(60_000_000L, 15_000_000L)
            ),
            powertrain = PowertrainFamilyDefinition(
                id = "hybrid-a",
                name = "H2",
                type = PowertrainType.HYBRID,
                maximumPowerKw = 220,
                maximumTorqueNm = 400,
                supportedTransmissions = setOf(TransmissionType.AUTOMATIC),
                engineeringCost = cost(80_000_000L, 20_000_000L)
            ),
            transmission = TransmissionFamilyDefinition(
                id = "automatic-a",
                name = "AT8",
                type = TransmissionType.AUTOMATIC,
                maximumInputTorqueNm = 450,
                supportedPowertrains = setOf(PowertrainType.HYBRID),
                engineeringCost = cost(25_000_000L, 5_000_000L)
            ),
            sharedComponents = listOf(
                SharedComponentDefinition(
                    id = "electronics-a",
                    name = "Shared electronics",
                    compatiblePowertrains = setOf(PowertrainType.HYBRID),
                    maximumSupportedPowerKw = 250,
                    engineeringCost = cost(15_000_000L, 4_800_000L)
                )
            )
        )
    }
}
