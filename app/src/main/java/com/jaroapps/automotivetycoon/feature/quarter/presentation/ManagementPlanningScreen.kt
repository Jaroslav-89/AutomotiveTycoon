package com.jaroapps.automotivetycoon.feature.quarter.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GamePhase
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.AnnualManagementPlan
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanSource
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementSpending
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.MarketResearchLevel
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterOrders
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.ProductQuarterOrder
import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import org.koin.androidx.compose.koinViewModel

@Composable
fun ManagementPlanningScreen(modifier: Modifier = Modifier) {
    val viewModel: ManagementPlanningViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var editingAnnual by remember { mutableStateOf(false) }
    var editingQuarterly by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("План управления", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                text = listOfNotNull(uiState.companyName, uiState.periodLabel).joinToString(" · ")
                    .ifBlank { "Годовые и квартальные решения компании" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!uiState.hasActiveGame) {
            InformationCard(
                title = "Нет активной игры",
                message = "Сначала создайте компанию в разделе «Штаб-квартира». После этого здесь появятся годовой и квартальный планы."
            )
        } else if (uiState.gamePhase == GamePhase.REPORT) {
            InformationCard(
                title = "Квартал рассчитан",
                message = (uiState.companyName ?: "Компания") + " · " +
                    (uiState.periodLabel ?: "") + ". Деньги на счету: " + uiState.cashLabel
            )
            uiState.latestReport?.let { report ->
                QuarterReportCard(report)
            } ?: InformationCard(
                title = "Отчёт не найден",
                message = "Квартал рассчитан, но запись отчёта отсутствует в текущей истории."
            )
            if (uiState.playerCompanyActive) {
                Button(
                    onClick = viewModel::continueToNextQuarter,
                    enabled = !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (uiState.isBusy) "Открываем следующий квартал…" else "Перейти к следующему кварталу")
                }
            } else {
                InformationCard(
                    title = "Деятельность компании остановлена",
                    message = "Компания больше не может продолжать обычный игровой цикл. Этот отчёт остаётся последним доступным результатом."
                )
            }
        } else {
            InformationCard(
                title = "Режим управления",
                message = uiState.directorLabel + ". Деньги: " + uiState.cashLabel + ". " +
                    "Рекомендации директора — это проекты решений: они не применяются, пока вы их не утвердите."
            )

            val session = uiState.session
            if (session == null) {
                InformationCard("Подготовка плана", "Загружаем состояние текущего периода…")
            } else {
                val annualInitial = session.annual.proposal?.proposedDecisions
                    ?: session.annual.approvedDecisions
                    ?: defaultAnnualPlan(
                        year = session.period.year,
                        currency = uiState.currency ?: CurrencyCode.USD,
                        focus = uiState.defaultStrategicFocus
                    )

                if (editingAnnual) {
                    AnnualPlanEditor(
                        initial = annualInitial,
                        currency = uiState.currency ?: CurrencyCode.USD,
                        enabled = !uiState.isBusy,
                        onCancel = { editingAnnual = false },
                        onSave = { plan ->
                            if (session.annual.isPending) viewModel.editAnnual(plan)
                            else viewModel.saveManualAnnual(plan)
                            editingAnnual = false
                        }
                    )
                } else {
                    AnnualPlanCard(
                        session = session,
                        busy = uiState.isBusy,
                        onAccept = viewModel::acceptAnnual,
                        onEdit = { editingAnnual = true },
                        onDecline = viewModel::declineAnnual,
                        onManual = { editingAnnual = true }
                    )
                }

                val annualApproved = session.annual.approvedDecisions
                if (annualApproved != null) {
                    val quarterInitial = session.quarterly.proposal?.proposedDecisions
                        ?: session.quarterly.approvedDecisions
                        ?: QuarterOrders(
                            productOrders = uiState.productOptions.associate { product ->
                                product.id to ProductQuarterOrder(
                                    plannedListPrice = product.listPrice,
                                    targetProductionUnits = product.defaultTargetUnits
                                )
                            },
                            marketingBudgetsByBrand = uiState.brandOptions.associate {
                                it.id to Money.zero(uiState.currency ?: CurrencyCode.USD)
                            },
                            marketResearchLevel = MarketResearchLevel.NONE
                        )
                    if (editingQuarterly) {
                        QuarterlyOrdersEditor(
                            initial = quarterInitial,
                            brands = uiState.brandOptions,
                            products = uiState.productOptions,
                            currency = uiState.currency ?: CurrencyCode.USD,
                            enabled = !uiState.isBusy,
                            onCancel = { editingQuarterly = false },
                            onSave = { orders ->
                                if (session.quarterly.isPending) viewModel.editQuarterly(orders)
                                else viewModel.saveManualQuarterly(orders)
                                editingQuarterly = false
                            }
                        )
                    } else {
                        QuarterlyPlanCard(
                            session = session,
                            currency = uiState.currency ?: CurrencyCode.USD,
                            products = uiState.productOptions,
                            busy = uiState.isBusy,
                            onAccept = viewModel::acceptQuarterly,
                            onEdit = { editingQuarterly = true },
                            onDecline = viewModel::declineQuarterly,
                            onManual = { editingQuarterly = true }
                        )
                    }
                } else {
                    InformationCard(
                        title = "Квартальные решения",
                        message = "Сначала утвердите годовой план. После этого директор сможет подготовить рекомендации на текущий квартал."
                    )
                }

                uiState.validation?.let { validation ->
                    InformationCard(
                        title = if (uiState.isPlanReady) "План готов" else "Проверка плана",
                        message = buildString {
                            if (validation.errors.isEmpty() && validation.warnings.isEmpty()) {
                                append("Годовой и квартальный план прошли общую проверку и готовы к расчёту квартала.")
                            } else {
                                validation.errors.forEach { append("Ошибка: ").append(it.message).append("\n") }
                                validation.warnings.forEach { append("Предупреждение: ").append(it.message).append("\n") }
                            }
                            append("\nПосле расчёта будут применены выпуск и продажи, списаны производственные и операционные расходы, обновятся запасы, бренд и рыночные показатели.")
                        }
                    )
                }
                if (uiState.isPlanReady &&
                    uiState.hasApprovedAnnualPlan &&
                    uiState.hasApprovedQuarterlyOrders
                ) {
                    Button(
                        onClick = viewModel::resolveCurrentQuarter,
                        enabled = !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (uiState.isBusy) "Рассчитываем квартал…" else "Завершить квартал")
                    }
                }
            }
        }

        uiState.errorMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AnnualPlanCard(
    session: com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession,
    busy: Boolean,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onDecline: () -> Unit,
    onManual: () -> Unit
) {
    val review = session.annual
    val plan = review.approvedDecisions
    val proposal = review.proposal

    when {
        plan != null -> InformationCard(
            title = "Годовой план · " + session.period.year,
            message = annualSummary(plan) + "\nИсточник: " + sourceLabel(review.source)
        )
        review.isPending && proposal != null -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InformationCard(
                title = "Предложение директора · год",
                message = annualSummary(proposal.proposedDecisions) +
                    "\n\nПроверьте бюджетные лимиты и стратегический фокус. Решение остаётся проектом до вашего подтверждения."
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAccept, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text("Принять")
                }
                OutlinedButton(onClick = onEdit, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text("Изменить")
                }
            }
            OutlinedButton(onClick = onDecline, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Отклонить")
            }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InformationCard(
                title = "Годовой план не утверждён",
                message = if (review.isDeclined) {
                    "Рекомендация директора отклонена. Составьте собственный план, чтобы перейти к квартальным решениям."
                } else {
                    "Укажите стратегический фокус, лимиты расходов и минимальный денежный резерв вручную."
                }
            )
            Button(onClick = onManual, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Составить годовой план")
            }
        }
    }
}

@Composable
private fun QuarterlyPlanCard(
    session: com.jaroapps.automotivetycoon.feature.quarter.domain.model.ManagementPlanningSession,
    currency: CurrencyCode,
    products: List<ManagementProductOption>,
    busy: Boolean,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onDecline: () -> Unit,
    onManual: () -> Unit
) {
    val review = session.quarterly
    val orders = review.approvedDecisions
    val proposal = review.proposal

    when {
        orders != null -> InformationCard(
            title = "Квартальные решения · Q" + session.period.quarter,
            message = quarterlySummary(orders, currency, products) + "\nИсточник: " + sourceLabel(review.source)
        )
        review.isPending && proposal != null -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InformationCard(
                title = "Предложение директора · Q" + session.period.quarter,
                message = quarterlySummary(proposal.proposedDecisions, currency, products) +
                    "\n\nЦены и целевой выпуск утверждаются здесь, а фактический выпуск будет ограничен доступной производственной квотой и денежными средствами."
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAccept, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text("Принять")
                }
                OutlinedButton(onClick = onEdit, enabled = !busy, modifier = Modifier.weight(1f)) {
                    Text("Изменить")
                }
            }
            OutlinedButton(onClick = onDecline, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Отклонить")
            }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InformationCard(
                title = "Квартальные решения не утверждены",
                message = if (review.isDeclined) {
                    "Рекомендация директора отклонена. Вы можете задать маркетинговый бюджет и исследование рынка вручную."
                } else {
                    "Составьте квартальные заказы вручную. Маркетинг указывается отдельно для каждого бренда."
                }
            )
            Button(onClick = onManual, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Составить квартальные решения")
            }
        }
    }
}

@Composable
private fun AnnualPlanEditor(
    initial: AnnualManagementPlan,
    currency: CurrencyCode,
    enabled: Boolean,
    onCancel: () -> Unit,
    onSave: (AnnualManagementPlan) -> Unit
) {
    var focus by remember(initial) { mutableStateOf(initial.strategicFocus) }
    var researchLevel by remember(initial) { mutableStateOf(initial.marketResearchLevel) }
    var marketing by remember(initial) { mutableStateOf(initial.annualSpendingLimits.marketing.majorUnitsText()) }
    var research by remember(initial) { mutableStateOf(initial.annualSpendingLimits.marketResearch.majorUnitsText()) }
    var researchAndDevelopment by remember(initial) { mutableStateOf(initial.annualSpendingLimits.researchAndDevelopment.majorUnitsText()) }
    var capitalInvestment by remember(initial) { mutableStateOf(initial.annualSpendingLimits.capitalInvestment.majorUnitsText()) }
    var reserve by remember(initial) { mutableStateOf(initial.minimumCashReserve.majorUnitsText()) }
    var error by remember(initial) { mutableStateOf<String?>(null) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Редактирование годового плана", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OptionSelector("Стратегический фокус", focus, MarketSegment.entries, { it.segmentLabel() }) { focus = it }
            OptionSelector("Исследование рынка", researchLevel, MarketResearchLevel.entries, { it.researchLabel() }) { researchLevel = it }
            AmountField("Маркетинг за год", marketing, { marketing = it }, currency, enabled)
            AmountField("Исследование рынка за год", research, { research = it }, currency, enabled)
            AmountField("R&D за год", researchAndDevelopment, { researchAndDevelopment = it }, currency, enabled)
            AmountField("Капитальные вложения за год", capitalInvestment, { capitalInvestment = it }, currency, enabled)
            AmountField("Минимальный денежный резерв", reserve, { reserve = it }, currency, enabled)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCancel, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Отмена") }
                Button(
                    onClick = {
                        val values = listOf(marketing, research, researchAndDevelopment, capitalInvestment, reserve)
                            .map(String::toLongOrNull)
                        if (values.any { it == null || it < 0L }) {
                            error = "Введите неотрицательные целые суммы."
                        } else {
                            val amounts = values.filterNotNull()
                            try {
                                onSave(
                                    AnnualManagementPlan(
                                        year = initial.year,
                                        strategicFocus = focus,
                                        marketResearchLevel = researchLevel,
                                        annualSpendingLimits = ManagementSpending(
                                            marketing = Money.fromMajorUnits(amounts[0], currency),
                                            marketResearch = Money.fromMajorUnits(amounts[1], currency),
                                            researchAndDevelopment = Money.fromMajorUnits(amounts[2], currency),
                                            capitalInvestment = Money.fromMajorUnits(amounts[3], currency)
                                        ),
                                        minimumCashReserve = Money.fromMajorUnits(amounts[4], currency)
                                    )
                                )
                                error = null
                            } catch (exception: Exception) {
                                error = exception.message ?: "Сумма превышает допустимый диапазон."
                            }

                        }
                    },
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                ) { Text("Сохранить") }
            }
        }
    }
}

@Composable
private fun QuarterlyOrdersEditor(
    initial: QuarterOrders,
    brands: List<ManagementBrandOption>,
    products: List<ManagementProductOption>,
    currency: CurrencyCode,
    enabled: Boolean,
    onCancel: () -> Unit,
    onSave: (QuarterOrders) -> Unit
) {
    var researchLevel by remember(initial) { mutableStateOf(initial.marketResearchLevel) }
    var budgets by remember(initial, brands) {
        mutableStateOf(
            brands.associate { brand ->
                brand.id to (initial.marketingBudgetsByBrand[brand.id] ?: Money.zero(currency)).majorUnitsText()
            }
        )
    }
    var productPrices by remember(initial, products) {
        mutableStateOf(products.associate { product ->
            product.id to (initial.productOrders[product.id]?.plannedListPrice ?: product.listPrice).majorUnitsText()
        })
    }
    var productionTargets by remember(initial, products) {
        mutableStateOf(products.associate { product ->
            product.id to (initial.productOrders[product.id]?.targetProductionUnits ?: product.defaultTargetUnits).toString()
        })
    }
    var error by remember(initial, brands) { mutableStateOf<String?>(null) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Редактирование квартальных решений", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OptionSelector("Исследование рынка", researchLevel, MarketResearchLevel.entries, { it.researchLabel() }) { researchLevel = it }
            Text("Продуктовый план", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (products.isEmpty()) {
                Text("Нет активных моделей для производства.")
            } else {
                products.forEach { product ->
                    Text(
                        product.name + " · " + product.segment.segmentLabel() +
                            " · на складе: " + product.inventoryUnits,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AmountField(
                        "Цена · " + product.name,
                        productPrices[product.id].orEmpty(),
                        { value -> productPrices = productPrices + (product.id to value) },
                        currency,
                        enabled
                    )
                    IntegerField(
                        "План выпуска · " + product.name,
                        productionTargets[product.id].orEmpty(),
                        { value -> productionTargets = productionTargets + (product.id to value) },
                        enabled
                    )
                }
            }
            if (brands.isEmpty()) {
                Text("У компании пока нет брендов для маркетингового бюджета.")
            } else {
                brands.forEach { brand ->
                    AmountField(
                        "Маркетинг · " + brand.name,
                        budgets[brand.id].orEmpty(),
                        { value -> budgets = budgets + (brand.id to value) },
                        currency,
                        enabled
                    )
                }
            }
            Text(
                "Общий лимит компании: " + products.sumOf { it.defaultTargetUnits } +
                    " шт. Резолюция ограничит суммарный выпуск фактической мощностью и доступными средствами; спрос заранее неизвестен.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCancel, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Отмена") }
                Button(
                    onClick = {
                        val parsedBudgets = budgets.mapValues { it.value.toLongOrNull() }
                        val parsedPrices = productPrices.mapValues { it.value.toLongOrNull() }
                        val parsedTargets = productionTargets.mapValues { it.value.toLongOrNull() }
                        if (parsedBudgets.values.any { it == null || it < 0L } ||
                            parsedPrices.values.any { it == null || it <= 0L } ||
                            parsedTargets.values.any { it == null || it < 0L }
                        ) {
                            error = "Введите неотрицательные суммы, положительные цены и целые объёмы выпуска."
                        } else {
                            try {
                                onSave(
                                    initial.copy(
                                        productOrders = products.associate { product ->
                                            product.id to ProductQuarterOrder(
                                                plannedListPrice = Money.fromMajorUnits(
                                                    requireNotNull(parsedPrices[product.id]), currency
                                                ),
                                                targetProductionUnits = requireNotNull(parsedTargets[product.id])
                                            )
                                        },
                                        marketingBudgetsByBrand = parsedBudgets.mapValues { (_, value) ->
                                            Money.fromMajorUnits(requireNotNull(value), currency)
                                        },
                                        marketResearchLevel = researchLevel
                                    )
                                )
                                error = null
                            } catch (exception: Exception) {
                                error = exception.message ?: "Сумма превышает допустимый диапазон."
                            }
                        }
                    },
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                ) { Text("Сохранить") }
            }
        }
    }
}

@Composable
private fun AmountField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    currency: CurrencyCode,
    enabled: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> if (input.all(Char::isDigit)) onValueChange(input) },
        label = { Text(label) },
        supportingText = { Text("Целые суммы в " + currency.name) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
private fun IntegerField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> if (input.all(Char::isDigit)) onValueChange(input) },
        label = { Text(label) },
        supportingText = { Text("Целое количество автомобилей за квартал") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
private fun <T> OptionSelector(
    title: String,
    selected: T,
    options: List<T>,
    label: (T) -> String,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(label(selected), modifier = Modifier.weight(1f))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun QuarterReportCard(report: QuarterReport) {
    InformationCard(
        title = "Финансовый результат · " + report.period.year + " Q" + report.period.quarter,
        message = buildString {
            append("Выручка: ").append(report.revenue.displayAmount()).append("\n")
            append("Операционная прибыль: ").append(report.operatingProfit.displayAmount()).append("\n")
            append("Движение денег: ").append(report.netCashFlow.displayAmount()).append("\n")
            append("Деньги на конец квартала: ").append(report.closingCash.displayAmount())
        }
    )
    InformationCard(
        title = "Расходы и выпуск",
        message = buildString {
            append("Выпуск / план: ").append(report.unitsProduced).append(" / ")
                .append(report.requestedProductionUnits).append(" шт.\n")
            append("Продано: ").append(report.unitsSold).append(" шт.\n")
            append("Запасы: ").append(report.endingInventoryUnits).append(" шт.\n")
            append("Оплачено производства: ").append(report.productionCashSpend.displayAmount()).append("\n")
            append("Себестоимость проданного: ").append(report.costOfGoodsSold.displayAmount()).append("\n")
            append("Постоянные расходы: ").append(report.fixedOperatingCosts.displayAmount()).append("\n")
            append("Маркетинг: ").append(report.marketingSpend.displayAmount()).append("\n")
            append("Исследование рынка: ").append(report.marketResearchSpend.displayAmount()).append("\n")
            append("Разработка моделей (R&D): ").append(report.researchAndDevelopmentSpend.displayAmount()).append("\n")
            append("Проценты: ").append(report.interestExpense.displayAmount()).append("\n")
            append("Погашение основного долга: ").append(report.loanPrincipalRepaid.displayAmount()).append("\n")
            append("Обесценение запасов (неденежное): ").append(report.obsolescenceCosts.displayAmount())
        }
    )
    InformationCard(
        title = "Конкуренция и доля рынка",
        message = buildString {
            append("Всего продано на рынке: ").append(report.totalIndustryUnitsSold).append(" шт.\n")
            append("Доля нашей компании: ").append("%.1f".format(report.playerMarketShare * 100.0)).append("%")
            report.segments.forEach { segment ->
                append("\n").append(segment.segment.segmentLabel()).append(": ")
                    .append("%.1f".format(segment.playerMarketShare * 100.0)).append("%")
            }
        }
    )
    report.competitors.sortedByDescending { it.marketShare }.forEach { competitor ->
        InformationCard(
            title = competitor.companyName,
            message = buildString {
                append("Продано: ").append(competitor.unitsSold).append(" шт.\n")
                append("Доля рынка: ").append("%.1f".format(competitor.marketShare * 100.0)).append("%\n")
                append("Выручка: ").append(competitor.revenue.displayAmount()).append("\n")
                append("Денежные средства: ").append(competitor.closingCash.displayAmount()).append("\n")
                append("Статус: ").append(competitor.status.name)
            }
        )
    }
    report.products.forEach { product ->
        InformationCard(
            title = product.productName,
            message = buildString {
                append("Цена: ").append(product.listPrice.displayAmount()).append("\n")
                append("Выпущено / продано: ").append(product.producedUnits).append(" / ")
                    .append(product.unitsSold).append(" шт.\n")
                append("Спрос: ").append(product.demandUnits).append(" шт.\n")
                append("Запасы: ").append(product.closingInventoryUnits).append(" шт.\n")
                append("Выручка: ").append(product.revenue.displayAmount())
            }
        )
    }
    if (report.warnings.isNotEmpty()) {
        InformationCard(
            title = "Ограничения текущей модели",
            message = report.warnings.joinToString(separator = "\n") { "• " + it }
        )
    }
}

@Composable
private fun InformationCard(title: String, message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun defaultAnnualPlan(year: Int, currency: CurrencyCode, focus: MarketSegment) =
    AnnualManagementPlan(
        year = year,
        strategicFocus = focus,
        marketResearchLevel = MarketResearchLevel.NONE,
        annualSpendingLimits = ManagementSpending.zero(currency),
        minimumCashReserve = Money.zero(currency)
    )

private fun Money.majorUnitsText(): String =
    (minorUnits / currency.minorUnitsPerMajorUnit).toString()

private fun annualSummary(plan: AnnualManagementPlan): String =
    "Фокус: " + plan.strategicFocus.segmentLabel() + "\n" +
        "Исследования: " + plan.marketResearchLevel.researchLabel() + "\n" +
        "Маркетинг: " + plan.annualSpendingLimits.marketing.displayAmount() + "\n" +
        "Исследования рынка: " + plan.annualSpendingLimits.marketResearch.displayAmount() + "\n" +
        "R&D: " + plan.annualSpendingLimits.researchAndDevelopment.displayAmount() + "\n" +
        "Капитальные вложения: " + plan.annualSpendingLimits.capitalInvestment.displayAmount() + "\n" +
        "Минимальный резерв: " + plan.minimumCashReserve.displayAmount()

private fun quarterlySummary(
    orders: QuarterOrders,
    currency: CurrencyCode,
    products: List<ManagementProductOption>
): String {
    val totalMarketing = runCatching {
        orders.marketingBudgetsByBrand.values.fold(Money.zero(currency)) { total, value -> total + value }
    }.getOrNull()
    val productLines = products.mapNotNull { product ->
        orders.productOrders[product.id]?.let { order ->
            product.name + ": цена " + order.plannedListPrice.displayAmount() +
                ", выпуск " + order.targetProductionUnits + " шт."
        }
    }
    return buildString {
        append("Маркетинг: ").append(totalMarketing?.displayAmount() ?: "— (переполнение)").append("\n")
        append("Исследование рынка: ").append(orders.marketResearchLevel.researchLabel())
            .append(" · ").append(orders.marketResearchLevel.quarterlyCost(currency).displayAmount())
        if (productLines.isNotEmpty()) {
            append("\nМодели:\n")
            productLines.forEach { append("• ").append(it).append("\n") }
        }
    }
}

private fun Money.displayAmount(): String =
    "%,d %s".format(minorUnits / currency.minorUnitsPerMajorUnit, currency.name)

private fun sourceLabel(source: ManagementPlanSource?): String = when (source) {
    ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL -> "предложение директора"
    ManagementPlanSource.PLAYER_MANUAL -> "решение игрока"
    ManagementPlanSource.AI_POLICY -> "политика AI"
    null -> "не утверждён"
}

private fun MarketSegment.segmentLabel(): String = when (this) {
    MarketSegment.ECONOMY -> "Эконом"
    MarketSegment.FAMILY -> "Семейный"
    MarketSegment.SUV -> "SUV"
    MarketSegment.SPORT -> "Спорт"
    MarketSegment.PREMIUM -> "Премиум"
}

private fun MarketResearchLevel.researchLabel(): String = when (this) {
    MarketResearchLevel.NONE -> "Не проводить"
    MarketResearchLevel.BASIC -> "Базовое"
    MarketResearchLevel.ADVANCED -> "Расширенное"
    MarketResearchLevel.PREMIUM -> "Премиальное"
}
