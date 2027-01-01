package com.jaroapps.automotivetycoon.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.jaroapps.automotivetycoon.feature.finance.presentation.FinanceScreen
import com.jaroapps.automotivetycoon.feature.headquarters.presentation.HeadquartersScreen
import com.jaroapps.automotivetycoon.feature.market.presentation.MarketScreen
import com.jaroapps.automotivetycoon.feature.newgame.presentation.NewGameScreen
import com.jaroapps.automotivetycoon.feature.operations.presentation.OperationsScreen
import com.jaroapps.automotivetycoon.feature.products.presentation.ProductsScreen
import com.jaroapps.automotivetycoon.feature.quarter.presentation.ManagementPlanningScreen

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
            HeadquartersScreen(
                onCreateNewGame = { navController.navigate(GameSection.NEW_GAME_ROUTE) },
                onOpenManagementPlan = { navController.navigate(GameSection.MANAGEMENT.route) }
            )
        }
        composable(GameSection.MARKET.route) {
            MarketScreen()
        }
        composable(GameSection.PRODUCTS.route) {
            ProductsScreen()
        }
        composable(GameSection.MANAGEMENT.route) {
            ManagementPlanningScreen()
        }
        composable(GameSection.OPERATIONS.route) {
            OperationsScreen()
        }
        composable(GameSection.FINANCE.route) {
            FinanceScreen()
        }
        composable(GameSection.NEW_GAME_ROUTE) {
            NewGameScreen(onGameCreated = { navController.popBackStack() })
        }
    }
}
