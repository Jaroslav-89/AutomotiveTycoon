package com.jaroapps.automotivetycoon.feature.operations.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import java.text.NumberFormat

private data class MoneyActionDialogSpec(
    val title: String,
    val description: String,
    val fieldLabel: String,
    val confirmLabel: String,
    val onConfirm: (Long) -> Unit
)

@Composable
fun ProductionAssetsScreen(
    modifier: Modifier = Modifier
) {
    val viewModel: ProductionAssetsViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val canManage = state.hasActiveGame && state.isPlanningPhase && !state.isWorking
    var moneyDialog by remember { mutableStateOf<MoneyActionDialogSpec?>(null) }
    var upgradeDialogLine by remember { mutableStateOf<ProductionLineUiItem?>(null) }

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
                title = "Ликвидность и содержание мощностей",
                message = "Доступно средств: ${state.cashText}. Текущие фиксированные расходы собственных линий и контрактов: ${state.currentFixedOperatingCostsText} за квартал. Переменная себестоимость начисляется по фактическому выпуску в общем квартальном расчёте."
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                "Фиксированные расходы действующих линий: ${facility.quarterlyFixedCostText} / квартал",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (facility.constructionQuartersRemaining > 0) {
                                Text(
                                    "До ввода в эксплуатацию: ${facility.constructionQuartersRemaining} кв. · мощность пока недоступна.",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            if (facility.lines.isNotEmpty()) {
                                Text(
                                    "Производственные линии",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                facility.lines.forEach { line ->
                                    ProductionLineCard(
                                        line = line,
                                        facilityOperational = facility.isOperational,
                                        enabled = canManage,
                                        onPause = { viewModel.setLineOperatingState(line.id, active = false) },
                                        onResume = {
                                            moneyDialog = MoneyActionDialogSpec(
                                                title = "Возобновить линию",
                                                description = "Единовременные расходы на запуск будут списаны сейчас. После запуска вернутся мощность ${formatUnits(line.capacityUnits)} авто/квартал и фиксированные расходы ${line.quarterlyFixedCostText} за квартал.",
                                                fieldLabel = "Расходы на запуск, ${currencyLabel(state.cashText)}",
                                                confirmLabel = "Запустить линию",
                                                onConfirm = { cost ->
                                                    viewModel.setLineOperatingState(
                                                        line.id,
                                                        active = true,
                                                        recommissioningCostMajorUnits = cost
                                                    )
                                                }
                                            )
                                        },
                                        onSell = {
                                            moneyDialog = MoneyActionDialogSpec(
                                                title = "Продать линию",
                                                description = "Линия будет окончательно удалена из активов. Укажите согласованную цену продажи. Автоматическая оценка рыночной стоимости пока не моделируется.",
                                                fieldLabel = "Поступление от продажи, ${currencyLabel(state.cashText)}",
                                                confirmLabel = "Продать линию",
                                                onConfirm = { proceeds -> viewModel.sellLine(line.id, proceeds) }
                                            )
                                        },
                                        onUpgrade = { upgradeDialogLine = line }
                                    )
                                }
                            }

                            if (facility.isOperational) {
                                Text(
                                    "Консервация остановит все линии площадки: мощность и их фиксированные расходы не будут учитываться при ближайшем квартальном расчёте. Возобновление потребует указанной разовой суммы.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        viewModel.setFacilityOperatingState(facility.id, operational = false)
                                    },
                                    enabled = canManage,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Законсервировать площадку")
                                }
                            } else if (facility.status == "Законсервирован") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            moneyDialog = MoneyActionDialogSpec(
                                                title = "Возобновить завод",
                                                description = "После списания разовых расходов все активные линии вернут свою мощность и квартальные фиксированные расходы.",
                                                fieldLabel = "Расходы на расконсервацию, ${currencyLabel(state.cashText)}",
                                                confirmLabel = "Возобновить",
                                                onConfirm = { cost ->
                                                    viewModel.setFacilityOperatingState(
                                                        facility.id,
                                                        operational = true,
                                                        recommissioningCostMajorUnits = cost
                                                    )
                                                }
                                            )
                                        },
                                        enabled = canManage,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Возобновить")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            moneyDialog = MoneyActionDialogSpec(
                                                title = "Продать завод",
                                                description = "Завод и все принадлежащие ему линии будут удалены из активов. Укажите согласованную цену пакета. Автоматическая оценка и будущие обязательства после продажи пока не моделируются.",
                                                fieldLabel = "Поступление от продажи, ${currencyLabel(state.cashText)}",
                                                confirmLabel = "Продать завод",
                                                onConfirm = { proceeds -> viewModel.sellFacility(facility.id, proceeds) }
                                            )
                                        },
                                        enabled = canManage,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Продать")
                                    }
                                }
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
                description = "Инвестиция 35 млн · строительство 2 квартала · мощность 2 500 авто/квартал · обслуживание 600 тыс./квартал после запуска. Риск: капитал связан до ввода мощности.",
                buttonLabel = "Начать строительство",
                enabled = canManage,
                isWorking = state.isWorking,
                onClick = viewModel::constructFactory
            )
            ActionCard(
                title = "Добавить производственную линию",
                description = "Инвестиция 12 млн · мощность +1 200 авто/квартал · обслуживание 250 тыс./квартал. Добавляется на действующий завод.",
                buttonLabel = "Добавить линию",
                enabled = canManage && state.facilities.any { it.isOperational },
                isWorking = state.isWorking,
                onClick = viewModel::expandOperationalFactory
            )
            ActionCard(
                title = "Контрактная сборка",
                description = "Сборка до 3 000 авто/квартал в течение 2 кварталов · наценка 25% к себестоимости · подписание 1,5 млн и плата 200 тыс./квартал.",
                buttonLabel = "Заключить контракт",
                enabled = canManage,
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

    moneyDialog?.let { spec ->
        MoneyEntryDialog(
            spec = spec,
            onDismiss = { moneyDialog = null },
            onConfirm = { amount ->
                moneyDialog = null
                spec.onConfirm(amount)
            }
        )
    }
    upgradeDialogLine?.let { line ->
        UpgradeProductionLineDialog(
            line = line,
            onDismiss = { upgradeDialogLine = null },
            onConfirm = { addedCapacity, efficiencyGain, capex, fixedCost ->
                upgradeDialogLine = null
                viewModel.modernizeLine(
                    lineId = line.id,
                    addedCapacityUnits = addedCapacity,
                    unitCostReductionBasisPoints = efficiencyGain,
                    investmentMajorUnits = capex,
                    additionalFixedCostMajorUnits = fixedCost
                )
            }
        )
    }
}

@Composable
private fun ProductionLineCard(
    line: ProductionLineUiItem,
    facilityOperational: Boolean,
    enabled: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSell: () -> Unit,
    onUpgrade: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(line.name, fontWeight = FontWeight.Medium)
                StatusPill(line.status)
            }
            Text(
                "Мощность: ${formatUnits(line.capacityUnits)} авто/квартал · коэффициент переменных затрат: ${line.unitCostMultiplierPercent}%",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Текущие фиксированные расходы: ${line.quarterlyFixedCostText} / квартал",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (facilityOperational && line.isActive) {
                    OutlinedButton(
                        onClick = onPause,
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Остановить")
                    }
                    OutlinedButton(
                        onClick = onUpgrade,
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Модернизировать")
                    }
                } else if (facilityOperational && line.status == "Остановлена") {
                    OutlinedButton(
                        onClick = onResume,
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Возобновить")
                    }
                    OutlinedButton(
                        onClick = onSell,
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Продать")
                    }
                } else {
                    Text(
                        "Линия не работает, пока площадка законсервирована.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MoneyEntryDialog(
    spec: MoneyActionDialogSpec,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var amountText by remember(spec.title) { mutableStateOf("0") }
    val amount = amountText.toLongOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(spec.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(spec.description, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text(spec.fieldLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { amount?.let(onConfirm) },
                enabled = amount != null && amount >= 0L
            ) {
                Text(spec.confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun UpgradeProductionLineDialog(
    line: ProductionLineUiItem,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, Long, Long) -> Unit
) {
    var addedCapacity by remember(line.id) { mutableStateOf("300") }
    var efficiencyGain by remember(line.id) { mutableStateOf("0") }
    var investment by remember(line.id) { mutableStateOf("4000000") }
    var fixedCost by remember(line.id) { mutableStateOf("50000") }
    val capacityValue = addedCapacity.toLongOrNull()
    val efficiencyValue = efficiencyGain.toLongOrNull()
    val investmentValue = investment.toLongOrNull()
    val fixedValue = fixedCost.toLongOrNull()
    val canConfirm = capacityValue != null && capacityValue >= 0L &&
        efficiencyValue != null && efficiencyValue >= 0L &&
        (capacityValue > 0L || efficiencyValue > 0L) &&
        investmentValue != null && investmentValue > 0L &&
        fixedValue != null && fixedValue >= 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Модернизация: ${line.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Инвестиция списывается сразу. Изменённая мощность и расходы будут действовать при ближайшем квартальном расчёте. Проектного срока строительства в текущей модели нет; риск — рост постоянных затрат без гарантии продаж.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NumberField("Добавить мощность, авто/квартал", addedCapacity) { addedCapacity = it }
                NumberField("Снижение коэффициента затрат, basis points", efficiencyGain) { efficiencyGain = it }
                NumberField("Инвестиция, целые единицы валюты", investment) { investment = it }
                NumberField("Дополнительные расходы, целые единицы/квартал", fixedCost) { fixedCost = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        capacityValue!!,
                        efficiencyValue!!,
                        investmentValue!!,
                        fixedValue!!
                    )
                },
                enabled = canConfirm
            ) {
                Text("Применить модернизацию")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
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

private fun currencyLabel(cashText: String): String =
    cashText.filter { it.isLetter() }.takeLast(3).ifBlank { "валюта мира" }
