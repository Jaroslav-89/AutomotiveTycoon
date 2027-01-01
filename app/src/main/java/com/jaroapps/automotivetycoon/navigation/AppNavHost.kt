package com.jaroapps.automotivetycoon.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.jaroapps.automotivetycoon.core.ui.components.FeaturePlaceholderScreen
import com.jaroapps.automotivetycoon.feature.headquarters.presentation.HeadquartersScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = GameSection.startDestination,
        modifier = modifier
    ) {
        composable(GameSection.HEADQUARTERS.route) {
            HeadquartersScreen()
        }
        composable(GameSection.MARKET.route) {
            FeaturePlaceholderScreen(GameSection.MARKET.title, GameSection.MARKET.description)
        }
        composable(GameSection.PRODUCTS.route) {
            FeaturePlaceholderScreen(GameSection.PRODUCTS.title, GameSection.PRODUCTS.description)
        }
        composable(GameSection.OPERATIONS.route) {
            FeaturePlaceholderScreen(GameSection.OPERATIONS.title, GameSection.OPERATIONS.description)
        }
        composable(GameSection.FINANCE.route) {
            FeaturePlaceholderScreen(GameSection.FINANCE.title, GameSection.FINANCE.description)
        }
    }
}
