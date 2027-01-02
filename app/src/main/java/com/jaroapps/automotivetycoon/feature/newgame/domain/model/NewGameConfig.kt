package com.jaroapps.automotivetycoon.feature.newgame.domain.model

import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile

/**
 * Player-controlled inputs for creating a fresh single-player game world.
 *
 * The initial economy calibration is expressed in USD major units, matching
 * the reference simulation prototype.
 */
data class NewGameConfig(
    val companyName: String,
    val brandName: String,
    val strategicProfile: StrategicProfile,
    val targetSegment: MarketSegment,
    val initialCapitalMajorUnits: Long = DEFAULT_INITIAL_CAPITAL,
    val currency: CurrencyCode = CurrencyCode.USD,
    val directorArchetype: DirectorArchetype? = null,
    val startingYear: Int = DEFAULT_STARTING_YEAR,
    val worldSeed: Long,
    val startScenario: PlayerStartScenario = PlayerStartScenario.REGIONAL_MANUFACTURER
) {
    init {
        require(companyName.isNotBlank()) { "Company name must not be blank." }
        require(brandName.isNotBlank()) { "Brand name must not be blank." }
        require(initialCapitalMajorUnits > startScenario.initialSigningFeeMajorUnits) {
            "Initial capital must cover the selected start scenario signing fee."
        }
        require(startingYear >= 1) { "Starting year must be a positive calendar year." }
        // Validate that the amount fits the exact minor-unit Money representation.
        Math.multiplyExact(initialCapitalMajorUnits, currency.minorUnitsPerMajorUnit)
    }

    companion object {
        const val DEFAULT_INITIAL_CAPITAL = 250_000_000L
        const val DEFAULT_STARTING_YEAR = 2027
    }
}
