package com.jaroapps.automotivetycoon.feature.market.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import org.koin.androidx.compose.koinViewModel

@Composable
fun MarketScreen(modifier: Modifier = Modifier) {
    val viewModel: MarketViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedSegmentName by rememberSaveable { mutableStateOf("ALL") }
    val selectedProducts = if (selectedSegmentName == "ALL") {
        state.products
    } else {
        state.products.filter { it.segment.name == selectedSegmentName }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Рынок", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                state.companyName ?: "Сегменты покупателей, конкурентная среда и рыночные доли",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.periodLabel?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
        }

        if (!state.hasActiveGame) {
            MarketInfoCard(
                title = "Нет активной компании",
                message = "Создайте новую игру или загрузите сохранение, чтобы изучать сегменты рынка, конкурентов и динамику продаж."
            )
        } else {
            SectionTitle("Макроэкономическая обстановка")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Фаза экономического цикла", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(state.cyclePhaseLabel, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold)
                        }
                        MetricValue("Волатильность", state.volatility)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompactMetric("Покупательная способность", state.purchasingPower, Modifier.weight(1f))
                        CompactMetric("Стоимость ресурсов", state.inputCost, Modifier.weight(1f))
                        CompactMetric("Ставка рынка", state.annualInterestRate, Modifier.weight(1f))
                    }
                }
            }

            SectionTitle("Исследование рынка и прогноз")
            state.forecast?.let { forecast ->
                MarketForecastCard(forecast)
            } ?: MarketInfoCard(
                title = "Прогноз доступен на этапе планирования",
                message = "Перед завершением квартала здесь появится оценка спроса, ожидаемых продаж и риска дефицита или избыточных запасов по текущему плану."
            )

            SectionTitle("Сегменты покупателей")
            Text(
                "Потенциальные покупатели и средний бюджет отражают текущую модель рынка. Спрос, фактические продажи и доля игрока относятся к последнему завершённому кварталу.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.segments.forEach { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactMetric("Потенциальные покупатели", item.potentialBuyers, Modifier.weight(1f))
                            CompactMetric("Средний бюджет", item.averageBudget, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactMetric("Эластичность цены", item.priceSensitivity, Modifier.weight(1f))
                            CompactMetric("Предпочтение сегмента", item.preference, Modifier.weight(1f))
                            CompactMetric("Доступность предложения", item.affordability, Modifier.weight(1f))
                        }
                        if (state.lastCompletedPeriodLabel != null) {
                            Text(
                                "Последний квартал: спрос ${item.lastDemand}, продажи рынка ${item.lastSales}, продажи компании ${item.playerSales}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Доля компании в сегменте", style = MaterialTheme.typography.labelMedium)
                                Text(item.playerShare, fontWeight = FontWeight.SemiBold)
                            }
                            ShareBar(item.playerShareFraction, MaterialTheme.colorScheme.primary)
                        } else {
                            Text(
                                "Фактические продажи появятся после завершения первого квартала.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            SectionTitle("Конкуренты и рыночные доли")
            state.lastCompletedPeriodLabel?.let {
                Text(
                    "Фактические результаты за $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.lastCompletedPeriodLabel == null) {
                MarketInfoCard(
                    title = "Первый квартал ещё не завершён",
                    message = "Конкурентные продажи, выручка и рыночные доли станут фактическими показателями после первого расчёта квартала. Пока ниже показан состав компаний и их модельные предложения."
                )
            }
            state.companies.forEachIndexed { index, company ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(company.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (company.isPlayer) "Ваша компания" else company.status,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (company.isPlayer) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactMetric("Доля рынка", company.marketShare, Modifier.weight(1f))
                            CompactMetric("Продажи", company.unitsSold, Modifier.weight(1f))
                            CompactMetric("Выручка", company.revenue, Modifier.weight(1f))
                        }
                        ShareBar(
                            company.marketShareFraction,
                            if (company.isPlayer) MaterialTheme.colorScheme.primary else marketSeriesColor(index)
                        )
                        Text(
                            "Выпуск: ${company.unitsProduced} автомобилей",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Расходы на R&D в последнем квартале: ${company.researchAndDevelopmentSpend}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Капвложения в последнем квартале: ${company.capitalInvestmentSpend}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Мощность: ${company.ownedCapacity} собственная + ${company.contractedCapacity} контрактная авто/квартал",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Долг: ${company.debtOutstanding} · Кредитный профиль: ${company.creditProfile} · Активных кредитов: ${company.activeLoans}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (company.isPlayer) {
                            Text(
                                "Обслуживание долга в последнем отчёте: ${company.loanPrincipalRepaid} погашено, ${company.loanInterestExpense} проценты и комиссии",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                "Финансирование AI в последнем квартале: +${company.loanProceeds} заёмных средств, ${company.loanPrincipalRepaid} погашено, ${company.loanInterestExpense} проценты и комиссии",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (company.factoriesUnderConstruction > 0 || company.activeManufacturingContracts > 0) {
                            Text(
                                "Строится заводов: ${company.factoriesUnderConstruction} · Активных контрактов: ${company.activeManufacturingContracts}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            company.segmentShares.chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { (segment, share) ->
                                        Text(
                                            "$segment: $share",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SectionTitle("Разработка моделей конкурентами")
            if (state.competitorDevelopmentProjects.isEmpty()) {
                MarketInfoCard(
                    title = "Активных программ пока нет",
                    message = "Конкуренты будут запускать собственные проекты разработки моделей по мере роста портфеля и доступности денежных средств."
                )
            } else {
                state.competitorDevelopmentProjects.forEach { project ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(project.modelName, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${project.companyName} · ${project.brandName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    project.status,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                "Сегмент: ${project.segmentName}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            ShareBar(project.progressFraction, MaterialTheme.colorScheme.primary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(project.progressLabel, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "Оплачено: ${project.budgetLabel}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            SectionTitle("Строительство заводов конкурентами")
            if (state.competitorFactoryProjects.isEmpty()) {
                MarketInfoCard(
                    title = "Новых заводов пока не строят",
                    message = "При устойчивом дефиците мощности конкуренты смогут инвестировать в собственные производственные площадки. Строительство занимает два квартала."
                )
            } else {
                state.competitorFactoryProjects.forEach { factory ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(factory.factoryName, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${factory.companyName} · ${factory.location}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Плановая мощность: ${factory.plannedCapacity} авто/квартал · Осталось кварталов: ${factory.quartersRemaining}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            SectionTitle("История долей рынка")
            if (state.history.isEmpty()) {
                MarketInfoCard(
                    title = "История пока пуста",
                    message = "После завершения квартала здесь появится динамика долей игрока и конкурентов. Хранятся последние восемь завершённых кварталов."
                )
            } else {
                Text(
                    "Доля рынка по фактическим продажам. На графике каждая линия соответствует одной компании.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MarketHistoryChart(state.history)
                state.history.asReversed().forEach { point ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(point.period, fontWeight = FontWeight.SemiBold)
                                Text("Продажи рынка: ${point.industrySales}",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            point.companies.forEach { company ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        company.companyName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (company.isPlayer) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Text(company.shareLabel, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            SectionTitle("Модельные предложения рынка")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedSegmentName == "ALL",
                    onClick = { selectedSegmentName = "ALL" },
                    label = { Text("Все") }
                )
                MarketSegment.entries.forEach { segment ->
                    FilterChip(
                        selected = selectedSegmentName == segment.name,
                        onClick = { selectedSegmentName = segment.name },
                        label = { Text(segmentLabel(segment)) }
                    )
                }
            }
            if (selectedProducts.isEmpty()) {
                MarketInfoCard(
                    title = "Нет предложений",
                    message = "В выбранном сегменте нет моделей, доступных для анализа."
                )
            } else {
                selectedProducts.forEach { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (item.isPlayer) "Ваша модель" else item.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isPlayer) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "${item.brandAndCompany} · ${item.segmentName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CompactMetric("Цена", item.price, Modifier.weight(1f))
                                CompactMetric("Качество", item.quality, Modifier.weight(1f))
                                CompactMetric("Запасы", item.inventory, Modifier.weight(1f))
                            }
                            Text(
                                "Узнаваемость бренда: ${item.awareness} · Репутация: ${item.reputation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketHistoryChart(history: List<MarketHistoryUiPoint>) {
    val series = history.firstOrNull()?.companies.orEmpty()
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.error,
        MaterialTheme.colorScheme.onSurfaceVariant
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(8.dp)
    ) {
        if (history.isEmpty()) return@Canvas
        val left = 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = size.height - 8.dp.toPx()
        val plotHeight = bottom - top
        val plotWidth = right - left

        for (tick in 1..3) {
            val y = bottom - plotHeight * tick / 4f
            drawLine(
                color = Color.Gray.copy(alpha = 0.25f),
                start = androidx.compose.ui.geometry.Offset(left, y),
                end = androidx.compose.ui.geometry.Offset(right, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        series.forEachIndexed { seriesIndex, legend ->
            val points = history.mapIndexedNotNull { index, point ->
                point.companies.firstOrNull { it.companyId == legend.companyId }?.let { share ->
                    val x = if (history.size == 1) (left + right) / 2f
                        else left + plotWidth * index / (history.size - 1).toFloat()
                    val y = bottom - plotHeight * share.share
                    androidx.compose.ui.geometry.Offset(x, y)
                }
            }
            if (points.isEmpty()) return@forEachIndexed
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val color = palette[seriesIndex % palette.size]
            if (points.size > 1) {
                drawPath(path, color = color, style = Stroke(width = 3.dp.toPx()))
            }
            points.forEach { point ->
                drawCircle(color = color, radius = 4.dp.toPx(), center = point)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        series.forEachIndexed { index, item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(palette[index % palette.size])
                )
                Text(
                    item.companyName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    if (history.size >= 2) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(history.first().period, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(history.last().period, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MarketForecastCard(forecast: MarketForecastUi) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(forecast.researchLevel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(forecast.basis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactMetric("Оценка точности", forecast.accuracy, Modifier.weight(1f))
                CompactMetric("Диапазон", forecast.uncertainty, Modifier.weight(1f))
                CompactMetric("Стоимость", forecast.researchCost, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactMetric("Спрос рынка", forecast.estimatedMarketDemand, Modifier.weight(1f))
                CompactMetric("Спрос на модели компании", forecast.estimatedPlayerDemand, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactMetric("Ожидаемые продажи", forecast.estimatedPlayerSales, Modifier.weight(1f))
                CompactMetric("Прогноз выручки", forecast.estimatedRevenue, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactMetric("План выпуска", forecast.playerProduction, Modifier.weight(1f))
                CompactMetric("Запас на начало", forecast.openingInventory, Modifier.weight(1f))
                CompactMetric("Запас на конец", forecast.expectedClosingInventory, Modifier.weight(1f))
            }
            Text("Прогноз по сегментам", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            forecast.segments.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Спрос рынка: ${item.marketDemand}", style = MaterialTheme.typography.bodySmall)
                    Text("Спрос на модели компании: ${item.playerDemand}", style = MaterialTheme.typography.bodySmall)
                    Text("Ожидаемые продажи: ${item.estimatedSales}", style = MaterialTheme.typography.bodySmall)
                    Text("Предложение: ${item.plannedSupply} · ожидаемый остаток: ${item.expectedClosingInventory}", style = MaterialTheme.typography.bodySmall)
                    Text("Доля ожидаемого спроса: ${item.estimatedShare}", style = MaterialTheme.typography.bodySmall)
                    Text(item.alert, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(forecast.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ShareBar(fraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
private fun CompactMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MetricValue(label: String, value: String) {
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MarketInfoCard(title: String, message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

private fun segmentLabel(segment: MarketSegment): String = when (segment) {
    MarketSegment.ECONOMY -> "Эконом"
    MarketSegment.FAMILY -> "Семейные"
    MarketSegment.SUV -> "SUV"
    MarketSegment.SPORT -> "Спорт"
    MarketSegment.PREMIUM -> "Премиум"
}

@Composable
private fun marketSeriesColor(index: Int): Color = when (index % 4) {
    0 -> MaterialTheme.colorScheme.secondary
    1 -> MaterialTheme.colorScheme.tertiary
    2 -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
