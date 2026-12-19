package com.example.walley.ui.navigation

import android.app.Activity
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.core.view.WindowCompat
import com.example.walley.data.local.AppPreferences
import com.example.walley.R
import com.example.walley.ui.auth.AuthViewModel
import com.example.walley.ui.screens.add.AddTransactionScreen
import com.example.walley.ui.screens.budget.BudgetScreen
import com.example.walley.ui.screens.budget.BudgetHistoryScreen
import com.example.walley.ui.screens.onboarding.OnboardingScreen
import com.example.walley.ui.screens.review.ReviewTransactionScreen
import com.example.walley.ui.screens.sources.AppSourcesScreen
import com.example.walley.ui.screens.summary.SummaryScreen
import com.example.walley.ui.screens.transactions.TransactionsScreen
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.theme.*
import kotlinx.coroutines.launch

private fun tabEnter(): EnterTransition =
    fadeIn(animationSpec = tween(durationMillis = 210, delayMillis = 90, easing = LinearOutSlowInEasing)) +
        scaleIn(initialScale = 0.97f, animationSpec = tween(durationMillis = 210, delayMillis = 90, easing = LinearOutSlowInEasing))

private fun tabExit(): ExitTransition =
    fadeOut(animationSpec = tween(durationMillis = 90, easing = FastOutLinearInEasing))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalleyMainApp() {
    val context = LocalContext.current
    val navController: NavHostController = rememberNavController()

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
    // Mode gelap: ikut setelan HP sampai pengguna memilih sendiri lewat sakelar; pilihan itu disimpan.
    val appPreferences = remember { AppPreferences(context) }
    val systemDarkTheme = isSystemInDarkTheme()
    var savedDarkMode by remember { mutableStateOf(appPreferences.getDarkModePreference()) }
    val isDarkMode = savedDarkMode ?: systemDarkTheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !isDarkMode
            insets.isAppearanceLightNavigationBars = !isDarkMode
        }
    }
    var showHelpDialog by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isBottomBarVisible = bottomNavScreens.any { it.route == currentRoute }

    WalleyTheme(darkTheme = isDarkMode) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = isBottomBarVisible,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.width(300.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        // Header Profile Section
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(WalleyDarkNavy),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val nameFirstChar = authState.user?.displayName?.firstOrNull()?.uppercase() ?: "W"
                                    Text(
                                        text = nameFirstChar,
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = authState.user?.displayName ?: "Pengguna Walley",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = authState.user?.email ?: "Mode Lokal (Offline)",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            IconButton(
                                onClick = { scope.launch { drawerState.close() } },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = "Tutup Sidebar",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(16.dp))

                        // Menu Items
                        // 1. Dark Mode Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(if (isDarkMode) R.drawable.ic_moon else R.drawable.ic_sun),
                                    contentDescription = "Mode Layar",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = if (isDarkMode) "Mode Gelap" else "Mode Terang",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Switch(
                                checked = isDarkMode,
                                onCheckedChange = {
                                    savedDarkMode = it
                                    appPreferences.setDarkModePreference(it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = SelectedFill
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // 2. Settings (Pengaturan)
                        NavigationDrawerItem(
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_settings),
                                    contentDescription = "Pengaturan",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            label = {
                                Column {
                                    Text("Pengaturan", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("Akun & Sumber Transaksi", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navController.navigate(Screen.AppSources.route)
                            },
                            colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // 3. Help & Service (Bantuan & Layanan)
                        NavigationDrawerItem(
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_headphones),
                                    contentDescription = "Bantuan & Layanan",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            label = {
                                Column {
                                    Text("Bantuan & Layanan", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("Pusat Bantuan & Kontak CS", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                showHelpDialog = true
                            },
                            colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent)
                        )

                        Spacer(modifier = Modifier.weight(1f))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(12.dp))

                        // 4. Logout (Keluar)
                        NavigationDrawerItem(
                            icon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_logout),
                                    contentDescription = "Keluar",
                                    tint = ExpenseRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            label = {
                                Column {
                                    Text("Keluar", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ExpenseRed)
                                    Text("Keluar dari akun Walley", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                authViewModel.logout()
                                navController.navigate(Screen.Onboarding.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent)
                        )
                    }
                }
            }
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (isBottomBarVisible) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                bottomNavScreens.forEach { screen ->
                                    val isSelected = currentRoute == screen.route
                                    val iconRes = screen.iconRes ?: R.drawable.ic_receipt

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
                                                painter = painterResource(iconRes),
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
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            indicatorColor = WalleyDarkNavy,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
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
                            },
                            onOpenDrawer = {
                                scope.launch { drawerState.open() }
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
                        SummaryScreen(
                            viewModel = transactionsViewModel,
                            onNavigateToBudget = {
                                navController.navigate(Screen.Budget.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenDrawer = {
                                scope.launch { drawerState.open() }
                            }
                        )
                    }

                    composable(
                        route = Screen.Budget.route,
                        enterTransition = { tabEnter() },
                        exitTransition = { tabExit() },
                        popEnterTransition = { tabEnter() },
                        popExitTransition = { tabExit() }
                    ) {
                        BudgetScreen(
                            viewModel = transactionsViewModel,
                            onOpenHistory = { navController.navigate(Screen.BudgetHistory.route) }
                        )
                    }

                    composable(
                        route = Screen.BudgetHistory.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) + fadeIn() },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut() },
                        popEnterTransition = { fadeIn(animationSpec = tween(300)) },
                        popExitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut() }
                    ) {
                        BudgetHistoryScreen(
                            viewModel = transactionsViewModel,
                            onBack = { navController.popBackStack() }
                        )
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
    }

    // Help & Service Dialog
    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = {
                Text(
                    text = "Bantuan & Layanan Walley",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Butuh bantuan terkait aplikasi Walley?", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text("Hubungi Customer Support kami melalui:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Email Support", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("support@walley.app", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = WalleyCyan)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Jam Operasional", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("08.00 - 17.00 WIB", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showHelpDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Tutup", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(20.dp)
        )
    }
}
