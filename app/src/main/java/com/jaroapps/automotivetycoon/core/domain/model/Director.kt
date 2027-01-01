package com.jaroapps.automotivetycoon.core.domain.model

@JvmInline
value class DirectorId(val value: String) {
    init {
        require(value.isNotBlank()) { "Director ID must not be blank." }
    }
}

/**
 * Normalized management skills. Values are descriptive inputs for management
 * decision quality; they are not direct cash or profit multipliers.
 */
data class DirectorTraits(
    val marketInsight: Double,
    val operationalDiscipline: Double,
    val financialDiscipline: Double,
    val adaptability: Double,
    val productVision: Double,
    val riskTolerance: Double,
    val commercialSkill: Double
) {
    init {
        val values = listOf(
            marketInsight,
            operationalDiscipline,
            financialDiscipline,
            adaptability,
            productVision,
            riskTolerance,
            commercialSkill
        )
        require(values.all { it.isFinite() && it in 0.0..1.0 }) {
            "Director traits must be finite values between 0 and 1."
        }
    }
}

/**
 * Starting archetypes mirror the seven management profiles in the
 * AutomotiveTycoonMathematicalModel reference prototype.
 */
enum class DirectorArchetype(
    val displayName: String,
    val defaultTraits: DirectorTraits
) {
    BALANCED(
        "Сбалансированный руководитель",
        DirectorTraits(0.55, 0.55, 0.55, 0.55, 0.55, 0.45, 0.55)
    ),
    FINANCIAL_STEWARD(
        "Финансовый управляющий",
        DirectorTraits(0.62, 0.82, 0.94, 0.38, 0.42, 0.18, 0.48)
    ),
    MARKET_ADAPTER(
        "Рыночный стратег",
        DirectorTraits(0.92, 0.58, 0.60, 0.94, 0.55, 0.46, 0.76)
    ),
    PRODUCT_VISIONARY(
        "Инженерный визионер",
        DirectorTraits(0.68, 0.48, 0.50, 0.60, 0.96, 0.62, 0.68)
    ),
    AGGRESSIVE_EXPANSIONIST(
        "Агрессивный экспансионист",
        DirectorTraits(0.44, 0.43, 0.28, 0.64, 0.70, 0.94, 0.74)
    ),
    RECKLESS_PROMOTER(
        "Безрассудный промоутер",
        DirectorTraits(0.18, 0.16, 0.10, 0.20, 0.28, 0.98, 0.92)
    ),
    TURNAROUND_SPECIALIST(
        "Антикризисный управляющий",
        DirectorTraits(0.86, 0.88, 0.92, 0.96, 0.62, 0.22, 0.70)
    )
}

/**
 * A director belongs to the game world and may be assigned to one company.
 * Archetype traits can later be varied deterministically when the world is created.
 */
data class Director(
    val id: DirectorId,
    val name: String,
    val archetype: DirectorArchetype,
    val traits: DirectorTraits = archetype.defaultTraits
) {
    init {
        require(name.isNotBlank()) { "Director name must not be blank." }
    }
}
