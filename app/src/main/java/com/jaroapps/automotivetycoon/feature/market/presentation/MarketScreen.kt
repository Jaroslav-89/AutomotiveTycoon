package com.jaroapps.automotivetycoon.feature.market.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.jaroapps.automotivetycoon.core.ui.components.FeaturePlaceholderScreen
import com.jaroapps.automotivetycoon.navigation.GameSection

@Composable
fun MarketScreen(modifier: Modifier = Modifier) {
    FeaturePlaceholderScreen(
        title = GameSection.MARKET.title,
        description = GameSection.MARKET.description,
        modifier = modifier
    )
}
