package com.jaroapps.automotivetycoon.feature.headquarters.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun HeadquartersScreen(
    onCreateNewGame: () -> Unit,
    onOpenManagementPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: HeadquartersViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Штаб-квартира",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Главная панель управления автомобильной компанией.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        WelcomeCard(
            hasActiveGame = uiState.hasActiveGame,
            companyName = uiState.companyName,
            directorLabel = uiState.directorLabel,
            calendarLabel = uiState.calendarLabel
        )

        if (!uiState.hasActiveGame) {
            Button(
                onClick = onCreateNewGame,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Создать новую игру")
            }
        } else {
            Button(
                onClick = onOpenManagementPlan,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Перейти к плану управления")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                "ДЕНЕЖНЫЕ СРЕДСТВА",
                uiState.cashText,
                if (uiState.hasActiveGame) "Доступно компании" else "Нет активной игры",
                Modifier.weight(1f)
            )
            MetricCard(
                "ВЫРУЧКА",
                "—",
                if (uiState.hasActiveGame) "Отчёты ещё не формируются" else "Нет активной игры",
                Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                "ОПЕРАЦИОННАЯ ПРИБЫЛЬ",
                "—",
                if (uiState.hasActiveGame) "Отчёты ещё не формируются" else "Нет активной игры",
                Modifier.weight(1f)
            )
            MetricCard(
                "ДОЛГ",
                uiState.debtText,
                if (uiState.hasActiveGame) "Обязательства компании" else "Нет активной игры",
                Modifier.weight(1f)
            )
        }

        DashboardInfoCard(
            title = "ПЛАН НА КВАРТАЛ",
            message = "После создания игрового мира здесь появятся решения по ценам, производству, маркетингу, исследованиям и инвестициям."
        )

        DashboardInfoCard(
            title = "РЫНОК И КОНКУРЕНТЫ",
            message = "Здесь будут отображаться состояние экономики, покупательский спрос, действия конкурентов и доступные рыночные исследования."
        )
    }
}

@Composable
private fun WelcomeCard(
    hasActiveGame: Boolean,
    companyName: String?,
    directorLabel: String?,
    calendarLabel: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "СТРАТЕГИЯ. ПРОИЗВОДСТВО. РОСТ.",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                letterSpacing = 1.sp
            )
            Text(
                text = if (hasActiveGame) companyName ?: "Ваша компания" else "Постройте автомобильную компанию",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Принимайте решения о продуктах, технологиях, заводах и финансах. Результат каждого решения проявится в следующих кварталах.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (hasActiveGame && calendarLabel != null) {
                Text(
                    text = calendarLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (hasActiveGame && directorLabel != null) {
                Text(
                    text = directorLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = if (hasActiveGame) "АКТИВНАЯ ИГРА" else "НОВАЯ ИГРА ЕЩЁ НЕ СОЗДАНА",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    note: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.heightIn(min = 118.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DashboardInfoCard(
    title: String,
    message: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
