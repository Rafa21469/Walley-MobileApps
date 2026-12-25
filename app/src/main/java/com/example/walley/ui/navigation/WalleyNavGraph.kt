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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.navigationBarsPadding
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

private fun tabEnter(): EnterTransition =
    fadeIn(animationSpec = tween(durationMillis = 200, delayMillis = 60, easing = LinearOutSlowInEasing))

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
    var pendingLogoutNavigateToOnboarding by remember { mutableStateOf<Boolean?>(null) }

    val scope = rememberCoroutineScope()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isBottomBarVisible = bottomNavScreens.any { it.route == currentRoute }

    WalleyTheme(darkTheme = isDarkMode) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (isBottomBarVisible) {
                    // Tab bar melayang: kapsul bulat dengan jarak dari tepi layar. Konten berhenti di atasnya
                    // (tidak menembus ke belakang), jadi tulisan transaksi tidak bertabrakan dengan ikon.
                    // Di atasnya ada pudar halus, supaya transaksi paling bawah menghilang pelan, tidak terpotong lurus.
                    val fadeColor = MaterialTheme.colorScheme.background
                    // HP layar sempit: jarak dan tombol tambah sedikit diperkecil supaya label tab tetap muat.
                    val compactBar = LocalConfiguration.current.screenWidthDp < 360
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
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
                        shape = RoundedCornerShape(32.dp),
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
                            modifier = Modifier.padding(5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(if (compactBar) 8.dp else 10.dp))
                    // Tombol tambah transaksi: bulatan terpisah di samping kapsul, jadi tidak pernah
                    // menutupi nominal di daftar. Tampil di semua tab supaya lebar kapsul tidak berubah
                    // saat pindah tab (kapsul penanda tetap meluncur mulus).
                    Surface(
                        onClick = { navController.navigate(Screen.AddTransaction.route) },
                        shape = CircleShape,
                        color = FabFill,
                        shadowElevation = if (isWalleyDark) 0.dp else 6.dp,
                        modifier = Modifier
                            .size(if (compactBar) 56.dp else 64.dp)
                            .semantics { contentDescription = "Tambah Transaksi" }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_plus),
                                contentDescription = null,
                                tint = InkFixed,
                                modifier = Modifier.size(26.dp)
                            )
                        }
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
                    route = Screen.More.route,
                    enterTransition = { tabEnter() },
                    exitTransition = { tabExit() },
                    popEnterTransition = { tabEnter() },
                    popExitTransition = { tabExit() }
                ) {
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

                    route = Screen.Export.route,

                    enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) + fadeIn() },

                    exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut() },

                    popEnterTransition = { fadeIn(animationSpec = tween(300)) },

                    popExitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut() }

                ) {

                    ExportScreen(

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
                        onSignOut = { pendingLogoutNavigateToOnboarding = false },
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
