package com.jaroapps.automotivetycoon.feature.finance.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun FinanceScreen(modifier: Modifier = Modifier) {
    val viewModel: LoansViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var repaymentToConfirm by remember { mutableStateOf<com.jaroapps.automotivetycoon.core.domain.model.LoanId?>(null) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Финансы", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                state.companyName ?: "Ликвидность, кредитоспособность и долговые обязательства",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.periodLabel?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
        }

        if (!state.hasActiveGame) {
            FinanceInfoCard(
                title = "Нет активной компании",
                message = "Создайте новую игру или загрузите сохранение, чтобы просматривать финансовое положение и обращаться за кредитами."
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FinanceMetric("Денежные средства", state.cashText, Modifier.weight(1f))
                FinanceMetric("Общий долг", state.debtText, Modifier.weight(1f))
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Кредитный профиль", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Column {
                            Text(state.creditScore?.toString() ?: "—", style = MaterialTheme.typography.headlineSmall)
                            Text("Credit score", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column {
                            Text(state.creditRating ?: "—", style = MaterialTheme.typography.headlineSmall)
                            Text("Рейтинг", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column {
                            Text(state.debtRatioText ?: "—", style = MaterialTheme.typography.headlineSmall)
                            Text("Долговая нагрузка", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        "Рейтинг и доступный лимит пересчитываются по ликвидности, запасам, производственным активам, текущему долгу и волатильности рынка.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SectionHeading("Кредитные предложения")
            if (!state.isPlanningPhase) {
                FinanceInfoCard(
                    title = "Кредитные операции временно недоступны",
                    message = "Вернитесь к этапу планирования, чтобы получить кредит или досрочно погасить договор."
                )
            } else if (state.offers.isEmpty()) {
                FinanceInfoCard(
                    title = "Банки пока не готовы кредитовать компанию",
                    message = "Улучшайте ликвидность, снижайте долговую нагрузку и дождитесь более благоприятной фазы рынка."
                )
            } else {
                state.offers.forEach { item ->
                    var percentage by rememberSaveable(item.offer.id) { mutableIntStateOf(50) }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(item.offer.bankName, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Ставка ${item.interestRateText} годовых · срок ${item.termLabel}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "Доступно до ${item.maximumAmountText} · комиссия за досрочное погашение ${item.earlyRepaymentFeeText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Размер кредита", fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(25, 50, 75, 100).forEach { value ->
                                    FilterChip(
                                        selected = percentage == value,
                                        onClick = { percentage = value },
                                        label = { Text("$value%") }
                                    )
                                }
                            }
                            Button(
                                onClick = { viewModel.borrow(item.offer.id, percentage) },
                                enabled = state.canBorrow && !state.isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Получить кредит")
                            }
                        }
                    }
                }
            }

            SectionHeading("Текущие кредитные договоры")
            if (state.activeLoans.isEmpty()) {
                FinanceInfoCard(
                    title = "Активных кредитов нет",
                    message = "При оформлении нового кредита ставка и срок фиксируются в договоре. Первый платёж списывается в следующем квартале."
                )
            } else {
                state.activeLoans.forEach { loan ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(loan.bankName, fontWeight = FontWeight.SemiBold)
                            Text("Остаток долга: ${loan.outstandingPrincipalText}")
                            Text(
                                "Первоначально: ${loan.originalPrincipalText} · ставка: ${loan.rateText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("${loan.remainingPaymentsLabel} · следующий платёж: ${loan.nextPaymentText}")
                            Text(
                                "Полное досрочное погашение: ${loan.earlyRepaymentTotalText}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(
                                onClick = { repaymentToConfirm = loan.id },
                                enabled = state.canRepay && !state.isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Погасить досрочно")
                            }
                        }
                    }
                }
            }

            state.errorMessage?.let {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        it,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            if (state.isBusy) {
                CircularProgressIndicator()
            }
        }
    }
    repaymentToConfirm?.let { loanId ->
        val loan = state.activeLoans.firstOrNull { it.id == loanId }
        AlertDialog(
            onDismissRequest = { repaymentToConfirm = null },
            title = { Text("Досрочное погашение") },
            text = {
                Text(
                    loan?.let { "Будет списано ${it.earlyRepaymentTotalText}, включая комиссию банка. Операция закроет весь кредит." }
                        ?: "Кредитный договор больше недоступен."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        repaymentToConfirm = null
                        viewModel.repay(loanId)
                    },
                    enabled = state.canRepay && loan != null
                ) { Text("Погасить") }
            },
            dismissButton = {
                OutlinedButton(onClick = { repaymentToConfirm = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun FinanceMetric(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FinanceInfoCard(title: String, message: String) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}
