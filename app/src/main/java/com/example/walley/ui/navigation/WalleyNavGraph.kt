package com.example.walley.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.ui.auth.AuthViewModel
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.screens.add.AddTransactionScreen
import com.example.walley.ui.screens.budget.BudgetScreen
import com.example.walley.ui.screens.onboarding.OnboardingScreen
import com.example.walley.ui.screens.review.ReviewTransactionScreen
import com.example.walley.ui.screens.sources.AppSourcesScreen
import com.example.walley.ui.screens.summary.SummaryScreen
import com.example.walley.ui.screens.transactions.TransactionsScreen
import com.example.walley.ui.theme.*

/**
 * Transisi "fade through" ala Material untuk perpindahan antar tab bottom nav:
 * halaman lama memudar cepat, halaman baru muncul sedikit setelahnya dengan
 * skala halus. Tidak ada slide, jadi dua halaman tidak saling tabrakan.
 */
private fun tabEnter(): EnterTransition =
    fadeIn(animationSpec = tween(durationMillis = 210, delayMillis = 90, easing = LinearOutSlowInEasing)) +
        scaleIn(initialScale = 0.97f, animationSpec = tween(durationMillis = 210, delayMillis = 90, easing = LinearOutSlowInEasing))

private fun tabExit(): ExitTransition =
    fadeOut(animationSpec = tween(durationMillis = 90, easing = FastOutLinearInEasing))

@Composable
fun WalleyMainApp() {
    val context = LocalContext.current
    val navController: NavHostController = rememberNavController()
    // Dibuat di luar NavHost -> scope-nya Activity, jadi SATU instance dipakai
    // bersama oleh semua layar (tidak dibuat ulang tiap pindah tab).
    val transactionsViewModel: TransactionsViewModel = viewModel()
    val authViewModel: AuthViewModel = viewModel()
    val authState by authViewModel.uiState.collectAsState()

    val startDestination = remember {
        if (authViewModel.hasCompletedOnboarding()) {
            Screen.Transactions.route
        } else {
            Screen.Onboarding.route
        }
    }
    var justCompletedOnboarding by remember { mutableStateOf(false) }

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
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(
                route = Screen.Transactions.route,
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() }
            ) {
                TransactionsScreen(
                    viewModel = transactionsViewModel,
                    skipInitialPermissionDialog = justCompletedOnboarding,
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
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() }
            ) {
                SummaryScreen(viewModel = transactionsViewModel)
            }

            composable(
                route = Screen.Budget.route,
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() }
            ) {
                BudgetScreen(viewModel = transactionsViewModel)
            }

            composable(
                route = Screen.ReviewTransaction.route,
                enterTransition = { slideInVertically(initialOffsetY = { it }, animationSpec = tween(350)) + fadeIn() },
                exitTransition = { slideOutVertically(targetOffsetY = { it }, animationSpec = tween(350)) + fadeOut() },
                popEnterTransition = { fadeIn(animationSpec = tween(300)) },
                popExitTransition = { slideOutVertically(targetOffsetY = { it }, animationSpec = tween(350)) + fadeOut() }
            ) { backStackEntry: NavBackStackEntry ->
                val txId = backStackEntry.arguments?.getString("transactionId") ?: ""
                ReviewTransactionScreen(
                    transactionId = txId,
                    viewModel = transactionsViewModel,
                    onBack = { navController.popBackStack() },
                    onSaveCorrection = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.AddTransaction.route,
                enterTransition = { slideInVertically(initialOffsetY = { it }, animationSpec = tween(350)) + scaleIn(initialScale = 0.9f) },
                exitTransition = { slideOutVertically(targetOffsetY = { it }, animationSpec = tween(350)) + scaleOut(targetScale = 0.9f) },
                popEnterTransition = { fadeIn(animationSpec = tween(300)) },
                popExitTransition = { slideOutVertically(targetOffsetY = { it }, animationSpec = tween(350)) + scaleOut(targetScale = 0.9f) }
            ) {
                AddTransactionScreen(
                    onBack = { navController.popBackStack() },
                    onSaveTransaction = { merchant, amount, type, categoryName, note, timestamp ->
                        transactionsViewModel.addManualTransaction(
                            merchant = merchant,
                            amount = amount,
                            type = type,
                            categoryName = categoryName,
                            note = note,
                            timestamp = timestamp
                        )
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = Screen.AppSources.route,
                enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) + fadeIn() },
                exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut() },
                popEnterTransition = { fadeIn(animationSpec = tween(300)) },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut() }
            ) {
                AppSourcesScreen(
                    authState = authState,
                    onSignInWithGoogle = { authViewModel.signInWithGoogle(context) },
                    onSyncNow = { authViewModel.syncNow() },
                    onSignOut = { authViewModel.signOut() },
                    onClearAuthError = { authViewModel.clearError() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.Onboarding.route,
                enterTransition = { fadeIn(animationSpec = tween(400)) },
                exitTransition = { fadeOut(animationSpec = tween(400)) },
                popEnterTransition = { fadeIn(animationSpec = tween(400)) },
                popExitTransition = { fadeOut(animationSpec = tween(400)) }
            ) {
                OnboardingScreen(
                    authState = authState,
                    onSignInWithGoogle = { onSuccess ->
                        authViewModel.signInWithGoogle(context, onSuccess = onSuccess)
                    },
                    onSelectLocalMode = { onSelected ->
                        authViewModel.selectLocalMode(onSelected = onSelected)
                    },
                    onClearError = { authViewModel.clearError() },
                    onFinishOnboarding = { _ ->
                        justCompletedOnboarding = true
                        authViewModel.completeOnboarding()
                        navController.navigate(Screen.Transactions.route) {
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }
        }
    }
}
