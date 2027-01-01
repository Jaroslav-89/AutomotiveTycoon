package com.jaroapps.automotivetycoon.feature.products.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.jaroapps.automotivetycoon.core.ui.components.FeaturePlaceholderScreen
import com.jaroapps.automotivetycoon.navigation.GameSection

@Composable
fun ProductsScreen(modifier: Modifier = Modifier) {
    FeaturePlaceholderScreen(
        title = GameSection.PRODUCTS.title,
        description = GameSection.PRODUCTS.description,
        modifier = modifier
    )
}
