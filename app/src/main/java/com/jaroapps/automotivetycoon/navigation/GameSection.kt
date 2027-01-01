package com.jaroapps.automotivetycoon.navigation

enum class GameSection(
    val route: String,
    val title: String,
    val navigationLabel: String,
    val navigationCode: String,
    val description: String
) {
    HEADQUARTERS(
        route = "headquarters",
        title = "Штаб-квартира",
        navigationLabel = "Обзор",
        navigationCode = "HQ",
        description = "Главная панель управления автомобильной компанией."
    ),
    MARKET(
        route = "market",
        title = "Рынок",
        navigationLabel = "Рынок",
        navigationCode = "MR",
        description = "Спрос, покупатели, конкуренты и экономические циклы."
    ),
    PRODUCTS(
        route = "products",
        title = "Продукты",
        navigationLabel = "Продукты",
        navigationCode = "PR",
        description = "Бренды, модельный ряд, разработка и жизненный цикл автомобилей."
    ),
    MANAGEMENT(
        route = "management",
        title = "План управления",
        navigationLabel = "План",
        navigationCode = "PL",
        description = "Годовая стратегия, рекомендации директора и квартальные решения."
    ),
    OPERATIONS(
        route = "operations",
        title = "Операции",
        navigationLabel = "Операции",
        navigationCode = "OP",
        description = "Производственные мощности, поставщики, запасы и выпуск."
    ),
    FINANCE(
        route = "finance",
        title = "Финансы",
        navigationLabel = "Финансы",
        navigationCode = "FN",
        description = "Денежные потоки, прибыльность, обязательства и капитал."
    );

    companion object {
        const val NEW_GAME_ROUTE = "new-game"
        val startDestination: String = HEADQUARTERS.route

        fun fromRoute(route: String?): GameSection =
            entries.firstOrNull { it.route == route } ?: HEADQUARTERS
    }
}
