package com.jaroapps.automotivetycoon.feature.newgame.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.PlayerStartScenario
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameSaveSummary
import kotlinx.coroutines.flow.collect
import org.koin.androidx.compose.koinViewModel

@Composable
fun NewGameScreen(
    onGameCreated: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: NewGameViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var savePendingDelete by remember { mutableStateOf<GameSaveSummary?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                NewGameEvent.Created, NewGameEvent.Loaded -> onGameCreated()
            }
        }
    }

    savePendingDelete?.let { save ->
        AlertDialog(
            onDismissRequest = { savePendingDelete = null },
            title = { Text("Удалить сохранение?") },
            text = { Text("Сохранение «${save.companyName}» и вся его история кварталов будут удалены без возможности восстановления.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSavedGame(save.saveId)
                        savePendingDelete = null
                    }
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { savePendingDelete = null }) { Text("Отмена") }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Новая игра",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Продолжите сохранённую компанию или создайте новую.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (uiState.savedGames.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Сохранённые игры", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        uiState.savedGames.forEach { save ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(save.companyName, fontWeight = FontWeight.SemiBold)
                                    if (save.isActive) {
                                        Text(
                                            "Активная",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    "Год ${save.year} · Q${save.quarter}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { viewModel.loadSavedGame(save.saveId) },
                                        enabled = uiState.loadingSaveId == null && uiState.deletingSaveId == null,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (uiState.loadingSaveId == save.saveId) "Загрузка…" else "Продолжить")
                                    }
                                    OutlinedButton(
                                        onClick = { savePendingDelete = save },
                                        enabled = uiState.loadingSaveId == null && uiState.deletingSaveId == null,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Удалить") }
                                }
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Компания", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = uiState.companyName,
                        onValueChange = viewModel::onCompanyNameChanged,
                        label = { Text("Название компании") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = uiState.brandName,
                        onValueChange = viewModel::onBrandNameChanged,
                        label = { Text("Название бренда") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    DropdownSelector(
                        title = "Стартовый сценарий",
                        selected = uiState.startScenario.displayName,
                        options = PlayerStartScenario.entries,
                        optionLabel = { it.displayName },
                        onSelected = viewModel::onStartScenarioChanged
                    )
                    Text(
                        text = uiState.startScenario.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = uiState.initialCapitalMillions,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit)) viewModel.onInitialCapitalChanged(value)
                        },
                        label = { Text("Начальный капитал, млн USD") },
                        supportingText = {
                            Text(
                                "Рекомендация сценария: " +
                                    (uiState.startScenario.recommendedCapitalMajorUnits / 1_000_000L) +
                                    " млн USD. Значение можно изменить."
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Позиционирование", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    DropdownSelector(
                        title = "Стратегический профиль",
                        selected = uiState.strategicProfile.label(),
                        options = StrategicProfile.entries,
                        optionLabel = { it.label() },
                        onSelected = viewModel::onStrategicProfileChanged
                    )
                    DropdownSelector(
                        title = "Целевой сегмент",
                        selected = uiState.targetSegment.label(),
                        options = MarketSegment.entries,
                        optionLabel = { it.label() },
                        onSelected = viewModel::onTargetSegmentChanged
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Руководство", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Директор будет предлагать годовые и квартальные решения. Вы сможете принять их, изменить или отклонить. Без директора все решения принимаются вручную.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DropdownSelector(
                        title = "Директор",
                        selected = uiState.directorArchetype?.displayName ?: "Без директора — ручное управление",
                        options = listOf(null) + DirectorArchetype.entries,
                        optionLabel = { it?.displayName ?: "Без директора — ручное управление" },
                        onSelected = viewModel::onDirectorChanged
                    )
                }
            }

            if (uiState.errorMessage != null) {
                Text(
                    text = uiState.errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = viewModel::createGame,
                    enabled = !uiState.isCreating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (uiState.isCreating) "Создаём компанию…" else "Создать компанию")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun <T> DropdownSelector(
    title: String,
    selected: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(selected, modifier = Modifier.weight(1f))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option)) },
                        onClick = {
                            onSelected(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

private fun StrategicProfile.label(): String = when (this) {
    StrategicProfile.MASS_MARKET -> "Массовый рынок"
    StrategicProfile.FAMILY -> "Семейные автомобили"
    StrategicProfile.SUV -> "Внедорожники и кроссоверы"
    StrategicProfile.SPORT -> "Спортивные автомобили"
    StrategicProfile.PREMIUM -> "Премиум"
    StrategicProfile.NICHE -> "Нишевая специализация"
}

private fun MarketSegment.label(): String = when (this) {
    MarketSegment.ECONOMY -> "Эконом"
    MarketSegment.FAMILY -> "Семейный"
    MarketSegment.SUV -> "SUV"
    MarketSegment.SPORT -> "Спорт"
    MarketSegment.PREMIUM -> "Премиум"
}
