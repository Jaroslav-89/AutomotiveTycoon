package com.jaroapps.automotivetycoon.feature.finance.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.jaroapps.automotivetycoon.core.ui.components.FeaturePlaceholderScreen
import com.jaroapps.automotivetycoon.navigation.GameSection

@Composable
fun FinanceScreen(modifier: Modifier = Modifier) {
    FeaturePlaceholderScreen(
        title = GameSection.FINANCE.title,
        description = GameSection.FINANCE.description,
        modifier = modifier
    )
}
