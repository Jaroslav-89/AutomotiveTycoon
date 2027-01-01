package com.jaroapps.automotivetycoon.feature.operations.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import java.text.NumberFormat

@Composable
fun ProductionAssetsScreen(
    modifier: Modifier = Modifier
) {
    val viewModel: ProductionAssetsViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val canInvest = state.hasActiveGame && state.isPlanningPhase && !state.isWorking

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "Производство",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = state.companyName ?: "Производственные активы компании",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.periodLabel?.let {
                Text(it, style = MaterialTheme.typography.labelLarge)
            }
        }

        if (!state.hasActiveGame) {
            InfoCard(
                title = "Нет активной компании",
                message = "Создайте новую игру или загрузите сохранение, чтобы управлять заводами, линиями и контрактным производством."
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CapacityMetric(
                    title = "Собственная",
                    value = state.ownedCapacityUnits,
                    modifier = Modifier.weight(1f)
                )
                CapacityMetric(
                    title = "Контрактная",
                    value = state.contractedCapacityUnits,
                    modifier = Modifier.weight(1f)
                )
                CapacityMetric(
                    title = "Всего",
                    value = state.totalCapacityUnits,
                    modifier = Modifier.weight(1f)
                )
            }

            InfoCard(
                title = "Ликвидность",
                message = "Доступно средств: ${state.cashText}. Постоянные расходы линий и плата по активным контрактам учитываются при завершении квартала."
            )

            SectionTitle("Собственные заводы")
            if (state.facilities.isEmpty()) {
                InfoCard(
                    title = "Физические активы отсутствуют",
                    message = "Для старых сохранений без заводов пока действует прежняя общая производственная квота."
                )
            } else {
                state.facilities.forEach { facility ->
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
                                Text(facility.name, fontWeight = FontWeight.SemiBold)
                                StatusPill(facility.status)
                            }
                            Text(
                                facility.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Линий: ${facility.lineCount} · Номинальная мощность: ${formatUnits(facility.ratedCapacityUnits)} авто/квартал"
                            )
                            Text(
                                "Доступно сейчас: ${formatUnits(facility.activeCapacityUnits)} авто/квартал",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Постоянные расходы линий: ${facility.quarterlyFixedCostText} / квартал",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (facility.constructionQuartersRemaining > 0) {
                                Text(
                                    "До ввода в эксплуатацию: ${facility.constructionQuartersRemaining} кв.",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            SectionTitle("Внешнее контрактное производство")
            if (state.contracts.isEmpty()) {
                InfoCard(
                    title = "Нет действующих или будущих контрактов",
                    message = "Контрактная мощность позволяет быстро увеличить выпуск без ожидания строительства собственного завода. За это придётся платить более высокую переменную себестоимость."
                )
            } else {
                state.contracts.forEach { contract ->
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
                                Text(contract.manufacturerName, fontWeight = FontWeight.SemiBold)
                                StatusPill(if (contract.isActive) "Активен" else "Не активен")
                            }
                            Text(
                                "${formatUnits(contract.capacityUnits)} авто/квартал · +${contract.unitCostPremiumPercent}% к переменной себестоимости"
                            )
                            Text(
                                "Плата: ${contract.quarterlyFeeText} за квартал",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                contract.periodLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            SectionTitle("Расширение мощностей")
            ActionCard(
                title = "Построить завод",
                description = "Инвестиция 35 млн · строительство 2 квартала · мощность 2 500 авто/квартал · обслуживание 600 тыс./квартал после запуска.",
                buttonLabel = "Начать строительство",
                enabled = canInvest,
                isWorking = state.isWorking,
                onClick = viewModel::constructFactory
            )
            ActionCard(
                title = "Добавить производственную линию",
                description = "Инвестиция 12 млн · мощность +1 200 авто/квартал · обслуживание 250 тыс./квартал. Добавляется на действующий завод.",
                buttonLabel = "Добавить линию",
                enabled = canInvest && state.facilities.any { it.status == "Работает" },
                isWorking = state.isWorking,
                onClick = viewModel::expandOperationalFactory
            )
            ActionCard(
                title = "Контрактная сборка",
                description = "Сборка до 3 000 авто/квартал в течение 2 кварталов · наценка 25% к себестоимости · подписание 1,5 млн и плата 200 тыс./квартал.",
                buttonLabel = "Заключить контракт",
                enabled = canInvest,
                isWorking = state.isWorking,
                onClick = viewModel::signShortTermManufacturingContract
            )

            if (!state.isPlanningPhase) {
                Text(
                    "Изменять производственные активы можно только на этапе планирования.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (state.isWorking) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("Сохраняем изменения…", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CapacityMetric(
    title: String,
    value: Long,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                formatUnits(value),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "авто/квартал",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionTitle(value: String) {
    Text(
        value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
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

@Composable
private fun ActionCard(
    title: String,
    description: String,
    buttonLabel: String,
    enabled: Boolean,
    isWorking: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isWorking) "Обработка…" else buttonLabel)
            }
        }
    }
}

@Composable
private fun StatusPill(value: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            value,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

private fun formatUnits(value: Long): String =
    NumberFormat.getIntegerInstance().format(value)
