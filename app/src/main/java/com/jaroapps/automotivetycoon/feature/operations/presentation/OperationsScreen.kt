package com.jaroapps.automotivetycoon.feature.operations.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.jaroapps.automotivetycoon.core.ui.components.FeaturePlaceholderScreen
import com.jaroapps.automotivetycoon.navigation.GameSection

@Composable
fun OperationsScreen(modifier: Modifier = Modifier) {
    FeaturePlaceholderScreen(
        title = GameSection.OPERATIONS.title,
        description = GameSection.OPERATIONS.description,
        modifier = modifier
    )
}
