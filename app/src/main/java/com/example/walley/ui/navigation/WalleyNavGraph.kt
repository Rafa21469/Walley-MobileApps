package com.example.walley.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.screens.add.AddTransactionScreen
import com.example.walley.ui.screens.budget.BudgetScreen
import com.example.walley.ui.screens.onboarding.OnboardingScreen
import com.example.walley.ui.screens.review.ReviewTransactionScreen
import com.example.walley.ui.screens.sources.AppSourcesScreen
import com.example.walley.ui.screens.summary.SummaryScreen
import com.example.walley.ui.screens.transactions.TransactionsScreen
import com.example.walley.ui.theme.*

@Composable
fun WalleyMainApp() {
    val navController: NavHostController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isBottomBarVisible = bottomNavScreens.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (isBottomBarVisible) {
                Surface(
                    color = WalleyCardWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, WalleyCardBorder)
                ) {
                    NavigationBar(
                        containerColor = WalleyCardWhite,
                        contentColor = TextDarkPrimary
                    ) {
                        bottomNavScreens.forEach { screen ->
                            val isSelected = currentRoute == screen.route
                            val iconVector = when (screen) {
                                Screen.Transactions -> WalleyIcons.Transactions
                                Screen.Summary -> WalleyIcons.Summary
                                Screen.Budget -> WalleyIcons.Budget
                                else -> WalleyIcons.Transactions
                            }

                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = iconVector,
                                        contentDescription = screen.title
                                    )
                                },
                                label = {
                                    Text(
                                        text = screen.title ?: "",
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = WalleyCyan,
                                    selectedTextColor = TextDarkPrimary,
                                    indicatorColor = WalleyDarkNavy,
                                    unselectedIconColor = TextDarkMuted,
                                    unselectedTextColor = TextDarkMuted
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Transactions.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(
                route = Screen.Transactions.route,
                enterTransition = { fadeIn(animationSpec = tween(300)) },
                exitTransition = { fadeOut(animationSpec = tween(300)) }
            ) {
                TransactionsScreen(
                    onNavigateToAddTransaction = {
                        navController.navigate(Screen.AddTransaction.route)
                    },
                    onNavigateToReviewTransaction = { txId ->
                        navController.navigate(Screen.ReviewTransaction.createRoute(txId))
                    },
                    onNavigateToAppSources = {
                        navController.navigate(Screen.AppSources.route)
                    }
                )
            }

            composable(
                route = Screen.Summary.route,
                enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300)) + fadeOut() }
            ) {
                SummaryScreen()
            }

            composable(
                route = Screen.Budget.route,
                enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300)) + fadeOut() }
            ) {
                BudgetScreen()
            }

            composable(
                route = Screen.ReviewTransaction.route,
                enterTransition = { slideInVertically(initialOffsetY = { it }, animationSpec = tween(350)) + fadeIn() },
                exitTransition = { slideOutVertically(targetOffsetY = { it }, animationSpec = tween(350)) + fadeOut() }
            ) { backStackEntry: NavBackStackEntry ->
                val txId = backStackEntry.arguments?.getString("transactionId") ?: "tx_1"
                ReviewTransactionScreen(
                    transactionId = txId,
                    onBack = { navController.popBackStack() },
                    onSaveCorrection = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.AddTransaction.route,
                enterTransition = { slideInVertically(initialOffsetY = { it }, animationSpec = tween(350)) + scaleIn(initialScale = 0.9f) },
                exitTransition = { slideOutVertically(targetOffsetY = { it }, animationSpec = tween(350)) + scaleOut(targetScale = 0.9f) }
            ) {
                AddTransactionScreen(
                    onBack = { navController.popBackStack() },
                    onSaveTransaction = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.AppSources.route,
                enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut() }
            ) {
                AppSourcesScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.Onboarding.route,
                enterTransition = { fadeIn(animationSpec = tween(400)) },
                exitTransition = { fadeOut(animationSpec = tween(400)) }
            ) {
                OnboardingScreen(
                    onPermissionGrantedOrSkip = {
                        navController.navigate(Screen.Transactions.route) {
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }
        }
    }
}
