package com.jaroapps.automotivetycoon.feature.newgame.domain.model

/**
 * Starting positions change real capital and production obligations only.
 * They do not grant hidden brand, product, demand or growth bonuses.
 */
enum class PlayerStartScenario(
    val displayName: String,
    val recommendedCapitalMajorUnits: Long,
    val initialSigningFeeMajorUnits: Long = 0L,
    val description: String
) {
    CONTRACT_STARTUP(
        displayName = "Стартап без собственного завода",
        recommendedCapitalMajorUnits = 80_000_000L,
        initialSigningFeeMajorUnits = 1_500_000L,
        description = "80 млн USD стартового капитала до подписания контракта. Собственного завода и линий нет: доступна контрактная сборка 3 000 авто за квартал на два квартала. Подписание стоит $1,5 млн, переменная себестоимость выше на 25%, фиксированный платёж — $200 тыс. за квартал."
    ),
    SMALL_MANUFACTURER(
        displayName = "Небольшой производитель",
        recommendedCapitalMajorUnits = 140_000_000L,
        description = "140 млн USD стартового капитала, один собственный завод и линия на 2 500 авто за квартал. Фиксированные расходы линии — $412 500 за квартал; начального долга и контрактов нет."
    ),
    REGIONAL_MANUFACTURER(
        displayName = "Региональный производитель",
        recommendedCapitalMajorUnits = 250_000_000L,
        description = "250 млн USD стартового капитала и один собственный завод. Базовая мощность — 6 500 авто за квартал до применения параметра выбранной стратегии; фиксированные расходы — $165 на единицу мощности за квартал."
    )
}
