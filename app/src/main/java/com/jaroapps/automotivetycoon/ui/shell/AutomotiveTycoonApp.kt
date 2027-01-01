package com.jaroapps.automotivetycoon.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class GameSection(
    val title: String,
    val navigationLabel: String,
    val navigationCode: String,
    val description: String
) {
    HEADQUARTERS(
        title = "Штаб-квартира",
        navigationLabel = "Обзор",
        navigationCode = "HQ",
        description = "Главная панель управления автомобильной компанией."
    ),
    MARKET(
        title = "Рынок",
        navigationLabel = "Рынок",
        navigationCode = "MR",
        description = "Спрос, покупатели, конкуренты и экономические циклы."
    ),
    PRODUCTS(
        title = "Продукты",
        navigationLabel = "Продукты",
        navigationCode = "PR",
        description = "Бренды, модельный ряд, разработка и жизненный цикл автомобилей."
    ),
    OPERATIONS(
        title = "Операции",
        navigationLabel = "Операции",
        navigationCode = "OP",
        description = "Производственные мощности, поставщики, запасы и выпуск."
    ),
    FINANCE(
        title = "Финансы",
        navigationLabel = "Финансы",
        navigationCode = "FN",
        description = "Денежные потоки, прибыльность, обязательства и капитал."
    )
}

@Composable
fun AutomotiveTycoonApp() {
    var selectedSection by rememberSaveable { mutableStateOf(GameSection.HEADQUARTERS) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // A navigation rail uses the available horizontal space on landscape phones
        // and tablets. Compact portrait layouts keep navigation at the bottom.
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { GameTopBar() },
            bottomBar = {
                if (!useNavigationRail) {
                    GameBottomNavigation(
                        selectedSection = selectedSection,
                        onSectionSelected = { selectedSection = it }
                    )
                }
            }
        ) { contentPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
            ) {
                if (useNavigationRail) {
                    GameNavigationRail(
                        selectedSection = selectedSection,
                        onSectionSelected = { selectedSection = it }
                    )
                }

                GameSectionContent(
                    section = selectedSection,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameTopBar() {
    CenterAlignedTopAppBar(
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "AUTOMOTIVE TYCOON",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )
                Text(
                    text = "УПРАВЛЕНИЕ АВТОМОБИЛЬНОЙ КОМПАНИЕЙ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.6.sp
                )
            }
        },
        actions = {
            Surface(
                modifier = Modifier.padding(end = 12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "BETA",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
private fun GameBottomNavigation(
    selectedSection: GameSection,
    onSectionSelected: (GameSection) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        GameSection.entries.forEach { section ->
            NavigationBarItem(
                selected = selectedSection == section,
                onClick = { onSectionSelected(section) },
                icon = {
                    Text(
                        text = section.navigationCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                label = {
                    Text(
                        text = section.navigationLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                alwaysShowLabel = true
            )
        }
    }
}

@Composable
private fun GameNavigationRail(
    selectedSection: GameSection,
    onSectionSelected: (GameSection) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Text(
                text = "AT",
                modifier = Modifier.padding(vertical = 16.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    ) {
        GameSection.entries.forEach { section ->
            NavigationRailItem(
                selected = selectedSection == section,
                onClick = { onSectionSelected(section) },
                icon = {
                    Text(
                        text = section.navigationCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                label = { Text(section.navigationLabel) },
                alwaysShowLabel = true
            )
        }
    }
}

@Composable
private fun GameSectionContent(
    section: GameSection,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1_180.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = section.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (section) {
                GameSection.HEADQUARTERS -> HeadquartersDashboard()
                else -> EmptyGameSection(section = section)
            }
        }
    }
}

@Composable
private fun HeadquartersDashboard() {
    WelcomeCard()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MetricCard(
            title = "ДЕНЕЖНЫЕ СРЕДСТВА",
            value = "—",
            note = "Нет активной игры",
            modifier = Modifier.weight(1f)
        )
        MetricCard(
            title = "ВЫРУЧКА",
            value = "—",
            note = "Нет активной игры",
            modifier = Modifier.weight(1f)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MetricCard(
            title = "ОПЕРАЦИОННАЯ ПРИБЫЛЬ",
            value = "—",
            note = "Нет активной игры",
            modifier = Modifier.weight(1f)
        )
        MetricCard(
            title = "ДОЛГ",
            value = "—",
            note = "Нет активной игры",
            modifier = Modifier.weight(1f)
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

@Composable
private fun WelcomeCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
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
                text = "Постройте автомобильную компанию",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Принимайте решения о продуктах, технологиях, заводах и финансах. Результат каждого решения проявится в следующих кварталах.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "НОВАЯ ИГРА ЕЩЁ НЕ СОЗДАНА",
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
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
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
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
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

@Composable
private fun EmptyGameSection(section: GameSection) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "РАЗДЕЛ ГОТОВИТСЯ",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Когда появится активная игра, здесь будут доступны данные и решения раздела «${section.title.lowercase()}». Экономические показатели будут поступать из игрового движка, а не рассчитываться в интерфейсе.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
