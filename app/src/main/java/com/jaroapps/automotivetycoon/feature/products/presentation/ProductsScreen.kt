package com.jaroapps.automotivetycoon.feature.products.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentDuration
import com.jaroapps.automotivetycoon.core.domain.model.VehicleDevelopmentRisk
import com.jaroapps.automotivetycoon.feature.products.domain.model.VehicleDevelopmentProjectFactory
import com.jaroapps.automotivetycoon.core.domain.model.Money
import java.text.NumberFormat
import java.util.Currency
import org.koin.androidx.compose.koinViewModel

@Composable
fun ProductsScreen(modifier: Modifier = Modifier) {
    val viewModel: ProductsViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var modelName by rememberSaveable { mutableStateOf("Nova") }
    var selectedBrand by rememberSaveable { mutableStateOf("") }
    var selectedSegmentName by rememberSaveable { mutableStateOf(MarketSegment.FAMILY.name) }
    var selectedDurationName by rememberSaveable {
        mutableStateOf(VehicleDevelopmentDuration.STANDARD.name)
    }
    var selectedRiskName by rememberSaveable {
        mutableStateOf(VehicleDevelopmentRisk.BALANCED.name)
    }
    var selectedPricePosition by rememberSaveable { mutableFloatStateOf(10_000f) }
    var targetQuality by rememberSaveable { mutableFloatStateOf(0.74f) }

    val segment = MarketSegment.valueOf(selectedSegmentName)
    val duration = VehicleDevelopmentDuration.valueOf(selectedDurationName)
    val risk = VehicleDevelopmentRisk.valueOf(selectedRiskName)
    val estimatedBudget = state.currency?.let { currencyCode ->
        VehicleDevelopmentProjectFactory.estimatedBudget(
            segment = segment,
            duration = duration,
            risk = risk,
            currency = currencyCode
        )
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Продукты", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                state.companyName ?: "Модельный ряд и разработка автомобилей",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.periodLabel?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
        }

        if (!state.hasActiveGame) {
            InfoCard(
                title = "Нет активной компании",
                message = "Создайте новую игру или загрузите сохранение, чтобы управлять модельным рядом и запускать проекты разработки."
            )
        } else {
            SectionTitle("Портфель моделей")
            InfoCard(
                title = "Доступная мощность",
                message = "${state.availableProductionCapacity} автомобилей за квартал. После запуска новая модель станет доступна для квартальных заказов и будет использовать общую мощность компании."
            )
            if (state.products.isEmpty()) {
                InfoCard(
                    title = "Модельный ряд пока пуст",
                    message = "Завершите первый проект разработки и запустите новую модель."
                )
            } else {
                state.products.forEach { product ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(product.name, fontWeight = FontWeight.SemiBold)
                                StatusPill(product.status)
                            }
                            Text(
                                "${product.brandName} · ${product.segment}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Цена: ${product.listPriceText} · Себестоимость: ${product.unitCostText}")
                            Text(
                                "Качество: ${product.qualityPercent}% · Запасы: ${product.inventoryUnits} · Возраст модели: ${product.ageQuarters} кв.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Жизненный цикл: ${product.lifecycleBand} · Поколение ${product.generationNumber} · Рестайлинги ${product.refreshCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            SectionTitle("Проекты разработки")
            if (state.projects.isEmpty()) {
                InfoCard(
                    title = "Нет активных проектов",
                    message = "Создайте проект новой модели. Стоимость списывается равными квартальными траншами из утверждённого R&D-бюджета."
                )
            } else {
                state.projects.forEach { project ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(project.modelName, fontWeight = FontWeight.SemiBold)
                                StatusPill(project.statusLabel)
                            }
                            Text(
                                "${project.brandName} · ${project.segment} · ${project.durationLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Риск: ${project.riskLabel} · Бюджет: ${project.totalBudgetText}")
                            Text("Оплачено: ${project.paidBudgetText} · ${project.progressLabel}")
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = project.progressFraction,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "Инженерный этап: ${project.currentStageLabel} · завершено ${project.completedEngineeringStages}/${project.totalEngineeringStages}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                project.stageTimelineLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            project.stageBudgetEstimateText?.let { estimate ->
                                Text(
                                    "Сметная доля этапа: $estimate. Это распределение общего бюджета, не отдельное списание.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            project.nextInstallmentText?.let {
                                Text("Следующий R&D-транш: $it", style = MaterialTheme.typography.bodySmall)
                            }
                            project.qualityLabel?.let {
                                Text("Итоговое качество: $it", style = MaterialTheme.typography.bodySmall)
                            }
                            if (project.canLaunch) {
                                Button(
                                    onClick = { viewModel.launchCompletedProject(project.id) },
                                    enabled = state.canLaunchProject,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Запустить модель в производство")
                                }
                            } else if (project.statusLabel == "Готов к запуску" &&
                                state.hasApprovedQuarterlyOrders
                            ) {
                                Text(
                                    "Квартальные заказы уже утверждены. Запуск станет доступен после перехода к следующему кварталу.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            SectionTitle("Новый проект")
            InfoCard(
                title = "Финансирование R&D",
                message = "Годовой лимит: ${state.annualRAndDBudgetText} · потрачено: ${state.rAndDSpentYtdText} · доступно с учётом ближайших траншей: ${state.rAndDAvailableText}. Деньги списываются по завершении каждого квартала."
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Название модели") },
                        singleLine = true
                    )

                    SectionTitle("Бренд")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.brands.forEach { brand ->
                            FilterChip(
                                selected = selectedBrand == brand.id.value ||
                                    (selectedBrand.isBlank() && brand == state.brands.firstOrNull()),
                                onClick = { selectedBrand = brand.id.value },
                                label = { Text(brand.name) }
                            )
                        }
                    }

                    SectionTitle("Сегмент")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MarketSegment.entries.chunked(3).forEach { segments ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                segments.forEach { item ->
                                    FilterChip(
                                        selected = selectedSegmentName == item.name,
                                        onClick = { selectedSegmentName = item.name },
                                        label = { Text(item.name) }
                                    )
                                }
                            }
                        }
                    }

                    SectionTitle("Позиционирование цены")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(9_000f to "−10%", 10_000f to "Рынок", 11_000f to "+10%", 12_000f to "+20%")
                            .forEach { (value, label) ->
                                FilterChip(
                                    selected = selectedPricePosition == value,
                                    onClick = { selectedPricePosition = value },
                                    label = { Text(label) }
                                )
                            }
                    }
                    Text("Целевое качество: ${(targetQuality * 100).toInt()}%")
                    Slider(
                        value = targetQuality,
                        onValueChange = { targetQuality = it },
                        valueRange = 0.60f..0.92f
                    )

                    SectionTitle("Срок разработки")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        VehicleDevelopmentDuration.entries.forEach { option ->
                            FilterChip(
                                selected = selectedDurationName == option.name,
                                onClick = { selectedDurationName = option.name },
                                label = { Text(option.displayName) }
                            )
                        }
                    }

                    estimatedBudget?.let { budget ->
                        Text(
                            "Оценочный бюджет: ${budget.formatForProductsScreen()}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    SectionTitle("Профиль риска")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        VehicleDevelopmentRisk.entries.forEach { option ->
                            FilterChip(
                                selected = selectedRiskName == option.name,
                                onClick = { selectedRiskName = option.name },
                                label = { Text(option.displayName) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val brandId = state.brands.firstOrNull {
                                it.id.value == selectedBrand
                            }?.id ?: state.brands.firstOrNull()?.id
                            if (brandId != null) {
                                viewModel.startNewProject(
                                    modelName = modelName,
                                    brandId = brandId,
                                    segment = segment,
                                    duration = duration,
                                    risk = risk,
                                    pricePositionBasisPoints = selectedPricePosition.toLong(),
                                    targetQualityIndex = targetQuality.toDouble()
                                )
                                modelName = ""
                            }
                        },
                        enabled = state.canStartProject && modelName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (state.isBusy) "Обработка…" else "Начать разработку")
                    }
                    if (!state.hasApprovedAnnualPlan) {
                        Text(
                            "Сначала утвердите годовой план с бюджетом R&D в разделе «План управления».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (!state.isPlanningPhase) {
                        Text(
                            "Проекты можно начинать и запускать только на этапе планирования.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        state.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (state.isBusy) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator()
                Text("Сохраняем изменения…")
            }
        }
    }
}

@Composable
private fun SectionTitle(value: String) {
    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun InfoCard(title: String, message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun Money.formatForProductsScreen(): String {
    val formatter = NumberFormat.getCurrencyInstance()
    formatter.currency = Currency.getInstance(currency.name)
    return formatter.format(minorUnits.toDouble() / currency.minorUnitsPerMajorUnit)
}

@Composable
private fun StatusPill(value: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Text(value, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall)
    }
}
