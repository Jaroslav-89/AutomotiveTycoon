package com.jaroapps.automotivetycoon.core.domain.model

data class MacroEconomicState(
    val cyclePhase: EconomicCyclePhase,
    val purchasingPowerIndex: Double,
    val inputCostIndex: Double,
    val annualInterestRateBasisPoints: Int,
    val volatilityIndex: Double
) {
    init {
        require(purchasingPowerIndex.isFinite() && purchasingPowerIndex > 0.0) {
            "Purchasing power index must be finite and positive."
        }
        require(inputCostIndex.isFinite() && inputCostIndex > 0.0) {
            "Input cost index must be finite and positive."
        }
        require(annualInterestRateBasisPoints >= 0) {
            "Annual interest rate cannot be negative in the initial model."
        }
        require(volatilityIndex.isFinite() && volatilityIndex in 0.0..1.0) {
            "Volatility index must be between 0.0 and 1.0."
        }
    }
}

data class MarketSegmentState(
    val potentialBuyers: Long,
    val averageBuyerBudget: Money,
    val preferenceIndex: Double,
    val priceSensitivity: Double
) {
    init {
        require(potentialBuyers >= 0L) { "Potential buyer count cannot be negative." }
        require(!averageBuyerBudget.isNegative()) { "Average buyer budget cannot be negative." }
        require(preferenceIndex.isFinite() && preferenceIndex in 0.0..1.0) {
            "Preference index must be between 0.0 and 1.0."
        }
        require(priceSensitivity.isFinite() && priceSensitivity in 0.0..1.0) {
            "Price sensitivity must be between 0.0 and 1.0."
        }
    }
}

data class MarketState(
    val macroEconomy: MacroEconomicState,
    val segments: Map<MarketSegment, MarketSegmentState>
) {
    init {
        require(segments.keys == MarketSegment.entries.toSet()) {
            "Market state must contain exactly one state for every market segment."
        }
    }
}
