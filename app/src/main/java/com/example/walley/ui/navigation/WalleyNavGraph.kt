package com.example.walley.ui.navigation

import android.app.Activity
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.navigationBarsPadding
import com.example.walley.ui.components.AmountVisibility
import com.example.walley.ui.components.LocalAmountVisibility
import com.example.walley.ui.components.SlidingTab
import com.example.walley.ui.components.SlidingTabBar
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.example.walley.ui.screens.export.ExportScreen
import com.example.walley.ui.screens.more.MoreScreen
import com.example.walley.ui.screens.onboarding.OnboardingScreen
import com.example.walley.ui.screens.review.ReviewTransactionScreen
import com.example.walley.ui.screens.sources.AppSourcesScreen
import com.example.walley.ui.screens.summary.SummaryScreen
import com.example.walley.ui.screens.transactions.TransactionsScreen
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.theme.*
import kotlinx.coroutines.launch

private fun tabIndexOf(route: String?): Int =
    bottomNavScreens.indexOfFirst { it.route == route }

private fun isVerticalSheetRoute(route: String?): Boolean =
    route == Screen.AddTransaction.route || route == Screen.ReviewTransaction.route

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabEnter(): EnterTransition {
    val fromRoute = initialState.destination.route
    val fromIdx = tabIndexOf(fromRoute)
    val toIdx = tabIndexOf(targetState.destination.route)
    return when {
        fromIdx >= 0 && toIdx >= 0 -> {
            val dir = if (toIdx >= fromIdx) 1 else -1
            fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { (it * 0.06f * dir).toInt() }
        }
        isVerticalSheetRoute(fromRoute) -> {
            fadeIn(tween(260, easing = FastOutSlowInEasing), initialAlpha = 0.88f)
        }
        else -> {
            slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -(it * 0.18f).toInt() } +
                fadeIn(tween(260, easing = FastOutSlowInEasing), initialAlpha = 0.75f)
        }
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabExit(): ExitTransition {
    val toRoute = targetState.destination.route
    val fromIdx = tabIndexOf(initialState.destination.route)
    val toIdx = tabIndexOf(toRoute)
    return when {
        fromIdx >= 0 && toIdx >= 0 -> {
            val dir = if (toIdx >= fromIdx) -1 else 1
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { (it * 0.06f * dir).toInt() }
        }
        isVerticalSheetRoute(toRoute) -> {
            fadeOut(tween(280, easing = FastOutSlowInEasing), targetAlpha = 0.88f)
        }
        else -> {
            slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -(it * 0.18f).toInt() } +
                fadeOut(tween(280, easing = FastOutSlowInEasing), targetAlpha = 0.75f)
        }
    }
}

private fun pushEnter(): EnterTransition =
    slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it } +
        fadeIn(tween(220, easing = FastOutSlowInEasing))

private fun pushExit(): ExitTransition =
    slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -(it * 0.18f).toInt() } +
        fadeOut(tween(280, easing = FastOutSlowInEasing), targetAlpha = 0.75f)

private fun pushPopEnter(): EnterTransition =
    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -(it * 0.18f).toInt() } +
        fadeIn(tween(260, easing = FastOutSlowInEasing), initialAlpha = 0.75f)

private fun pushPopExit(): ExitTransition =
    slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it } +
        fadeOut(tween(220, easing = FastOutSlowInEasing))

private fun sheetEnter(): EnterTransition =
    slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it } +
        fadeIn(tween(220, easing = FastOutSlowInEasing))

private fun sheetPopExit(): ExitTransition =
    slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it } +
        fadeOut(tween(200, easing = FastOutSlowInEasing))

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
    // Tombol mata: berlaku untuk semua halaman dan tetap diingat setelah aplikasi ditutup.
    var amountsHidden by remember { mutableStateOf(appPreferences.areAmountsHidden()) }
    val amountVisibility = AmountVisibility(amountsHidden) {
        amountsHidden = !amountsHidden
        appPreferences.setAmountsHidden(amountsHidden)
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, isDarkMode) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !isDarkMode
            insets.isAppearanceLightNavigationBars = !isDarkMode
        }
    }
    var showHelpDialog by remember { mutableStateOf(false) }
    var pendingLogoutNavigateToOnboarding by remember { mutableStateOf<Boolean?>(null) }

    val scope = rememberCoroutineScope()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isBottomBarVisible = bottomNavScreens.any { it.route == currentRoute }

    val compactBar = LocalConfiguration.current.screenWidthDp < 360
    val capsulePadding = if (compactBar) 4.dp else 5.dp
    val tabBarHeight = if (compactBar) 48.dp else 54.dp
    val fabSize = tabBarHeight + capsulePadding * 2
    // Ruang bawah khusus 4 halaman tab (6dp atas + tinggi kapsul + 12dp bawah) agar konten tetap berhenti
    // di atas bottom bar, sementara halaman detail tidak ikut relayout saat bottom bar keluar/masuk.
    val tabBottomClearance = fabSize + 18.dp

    WalleyTheme(darkTheme = isDarkMode) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalAmountVisibility provides amountVisibility) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    // Jarak status bar (atas) dan tombol navigasi HP (bawah) sudah diberikan di sini; tandai
                    // terpakai supaya Scaffold di tiap halaman tidak menambahkannya lagi (ruang kosong ganda).
                    .consumeWindowInsets(innerPadding)
            ) {
                composable(
                    route = Screen.Transactions.route,
                    enterTransition = { tabEnter() },
                    exitTransition = { tabExit() },
                    popEnterTransition = { tabEnter() },
                    popExitTransition = { tabExit() }
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(bottom = tabBottomClearance)) {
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
                }

                composable(
                    route = Screen.Summary.route,
                    enterTransition = { tabEnter() },
                    exitTransition = { tabExit() },
                    popEnterTransition = { tabEnter() },
                    popExitTransition = { tabExit() }
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(bottom = tabBottomClearance)) {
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
                            }
                        )
                    }
                }

                composable(
                    route = Screen.Budget.route,
                    enterTransition = { tabEnter() },
                    exitTransition = { tabExit() },
                    popEnterTransition = { tabEnter() },
                    popExitTransition = { tabExit() }
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(bottom = tabBottomClearance)) {
                        BudgetScreen(
                            viewModel = transactionsViewModel,
                            onOpenHistory = { navController.navigate(Screen.BudgetHistory.route) }
                        )
                    }
                }

                composable(
                    route = Screen.More.route,
                    enterTransition = { tabEnter() },
                    exitTransition = { tabExit() },
                    popEnterTransition = { tabEnter() },
                    popExitTransition = { tabExit() }
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(bottom = tabBottomClearance)) {
                        MoreScreen(
                            displayName = authState.user?.displayName,
                            email = authState.user?.email,
                            isDarkMode = isDarkMode,
                            onDarkModeChange = {
                                savedDarkMode = it
                                appPreferences.setDarkModePreference(it)
                            },
                            onOpenSettings = { navController.navigate(Screen.AppSources.route) },
                            onOpenExport = { navController.navigate(Screen.Export.route) },
                            onOpenHelp = { showHelpDialog = true },
                            onLogout = { pendingLogoutNavigateToOnboarding = true }
                        )
                    }
                }

                composable(
                    route = Screen.BudgetHistory.route,
                    enterTransition = { pushEnter() },
                    exitTransition = { pushExit() },
                    popEnterTransition = { pushPopEnter() },
                    popExitTransition = { pushPopExit() }
                ) {
                    BudgetHistoryScreen(
                        viewModel = transactionsViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.Export.route,
                    enterTransition = { pushEnter() },
                    exitTransition = { pushExit() },
                    popEnterTransition = { pushPopEnter() },
                    popExitTransition = { pushPopExit() }
                ) {
                    ExportScreen(
                        viewModel = transactionsViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.ReviewTransaction.route,
                    enterTransition = { sheetEnter() },
                    exitTransition = { fadeOut(tween(240, easing = FastOutSlowInEasing)) },
                    popEnterTransition = { fadeIn(tween(240, easing = FastOutSlowInEasing)) },
                    popExitTransition = { sheetPopExit() }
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
                    enterTransition = { sheetEnter() },
                    exitTransition = { fadeOut(tween(240, easing = FastOutSlowInEasing)) },
                    popEnterTransition = { fadeIn(tween(240, easing = FastOutSlowInEasing)) },
                    popExitTransition = { sheetPopExit() }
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
                    enterTransition = { pushEnter() },
                    exitTransition = { pushExit() },
                    popEnterTransition = { pushPopEnter() },
                    popExitTransition = { pushPopExit() }
                ) {
                    AppSourcesScreen(
                        authState = authState,
                        onSignInWithGoogle = { authViewModel.signInWithGoogle(context) },
                        onSyncNow = { authViewModel.syncNow() },
                        onSignOut = { pendingLogoutNavigateToOnboarding = false },
                        onClearAuthError = { authViewModel.clearError() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.Onboarding.route,
                    enterTransition = { fadeIn(animationSpec = tween(320, easing = FastOutSlowInEasing)) },
                    exitTransition = { fadeOut(animationSpec = tween(260, easing = FastOutSlowInEasing)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(320, easing = FastOutSlowInEasing)) },
                    popExitTransition = { fadeOut(animationSpec = tween(260, easing = FastOutSlowInEasing)) }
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

            // Tab bar melayang sebagai overlay dengan animasi sendiri, jadi NavHost tidak pernah
            // berubah tinggi / relayout di tengah transisi saat buka atau tutup halaman detail.
            val fadeColor = MaterialTheme.colorScheme.background
            AnimatedVisibility(
                visible = isBottomBarVisible,
                enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 },
                exit = fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                    slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(fadeColor)
                        .drawBehind {
                            val fadePx = 24.dp.toPx()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, fadeColor),
                                    startY = -fadePx,
                                    endY = 0f
                                ),
                                topLeft = Offset(0f, -fadePx),
                                size = Size(size.width, fadePx)
                            )
                        }
                        .navigationBarsPadding()
                        .padding(
                            start = if (compactBar) 12.dp else 16.dp,
                            end = if (compactBar) 12.dp else 16.dp,
                            top = 6.dp,
                            bottom = 12.dp
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = WalleyCardWhite,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, WalleyCardBorder),
                            shadowElevation = if (isWalleyDark) 0.dp else 6.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            SlidingTabBar(
                                tabs = bottomNavScreens.map { SlidingTab(it.title ?: "", it.iconRes ?: R.drawable.ic_receipt) },
                                selectedIndex = bottomNavScreens.indexOfFirst { it.route == currentRoute },
                                onSelect = { index ->
                                    navController.navigate(bottomNavScreens[index].route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                indicatorColor = if (isWalleyDark) Color.White.copy(alpha = 0.12f) else WalleyDarkNavy,
                                selectedIconColor = WalleyCyan,
                                selectedTextColor = if (isWalleyDark) MaterialTheme.colorScheme.onSurface else Color.White,
                                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(capsulePadding),
                                barHeight = tabBarHeight
                            )
                        }
                        Spacer(modifier = Modifier.width(if (compactBar) 8.dp else 12.dp))
                        // Tombol tambah transaksi: bulatan terpisah di samping kapsul, jadi tidak pernah
                        // menutupi nominal di daftar. Tampil di semua tab supaya lebar kapsul tidak berubah
                        // saat pindah tab (kapsul penanda tetap meluncur mulus).
                        Surface(
                            onClick = { navController.navigate(Screen.AddTransaction.route) },
                            shape = CircleShape,
                            color = FabFill,
                            shadowElevation = if (isWalleyDark) 0.dp else 6.dp,
                            modifier = Modifier
                                .size(fabSize)
                                .semantics { contentDescription = "Tambah Transaksi" }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_plus),
                                    contentDescription = null,
                                    tint = InkFixed,
                                    modifier = Modifier.size(if (compactBar) 24.dp else 26.dp)
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    // Logout Confirmation Dialog
    val shouldNavigateOnboarding = pendingLogoutNavigateToOnboarding
    if (shouldNavigateOnboarding != null) {
        val currentEmail = authState.user?.email
        val isGoogleLoggedIn = currentEmail != null
        WalleyTheme(darkTheme = isDarkMode) {
            AlertDialog(
                onDismissRequest = { pendingLogoutNavigateToOnboarding = null },
                icon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_logout),
                        contentDescription = "Keluar",
                        tint = ExpenseRed,
                        modifier = Modifier.size(24.dp)
                    )
                },
                title = {
                    Text(
                        text = if (isGoogleLoggedIn) "Yakin ingin keluar?" else "Keluar dari Mode Lokal?",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = if (isGoogleLoggedIn) {
                            "Kamu akan keluar dari akun $currentEmail. Data di perangkat ini akan dibersihkan, tetapi riwayatmu tetap tersimpan aman di akun Google."
                        } else {
                            "Seluruh data transaksi di perangkat ini akan terhapus permanen karena belum terhubung ke akun Google."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            pendingLogoutNavigateToOnboarding = null
                            if (shouldNavigateOnboarding) {
                                authViewModel.logout()
                                navController.navigate(Screen.Onboarding.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            } else {
                                authViewModel.signOut()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Keluar", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingLogoutNavigateToOnboarding = null }) {
                        Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp)
            )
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
