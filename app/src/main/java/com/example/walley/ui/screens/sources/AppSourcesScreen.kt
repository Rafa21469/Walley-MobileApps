package com.example.walley.ui.screens.sources

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.model.AppSource
import com.example.walley.model.SourceCategory
import com.example.walley.service.WalleyNotificationListenerService
import com.example.walley.model.StorageMode
import com.example.walley.model.SyncState
import com.example.walley.ui.auth.AuthUiState
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.theme.*
import com.example.walley.util.NotificationPermissionHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSourcesScreen(
    authState: AuthUiState = AuthUiState(),
    onSignInWithGoogle: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onClearAuthError: () -> Unit = {},
    onBack: () -> Unit,
    viewModel: AppSourcesViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasNotificationAccess by remember {
        mutableStateOf(NotificationPermissionHelper.isNotificationAccessGranted(context))
    }
    var isBatteryUnrestricted by remember {
        mutableStateOf(NotificationPermissionHelper.isIgnoringBatteryOptimizations(context))
    }
    var isBackgroundRestricted by remember {
        mutableStateOf(NotificationPermissionHelper.isBackgroundStrictlyRestricted(context))
    }
    val batteryOptimizationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isBatteryUnrestricted = NotificationPermissionHelper.isIgnoringBatteryOptimizations(context)
        isBackgroundRestricted = NotificationPermissionHelper.isBackgroundStrictlyRestricted(context)
    }
    val isListenerConnected by WalleyNotificationListenerService.isListenerConnected.collectAsState()
    val isHealing by NotificationPermissionHelper.isHealing.collectAsState()
    val hasRedactedWarning by WalleyNotificationListenerService.hasDetectedRedactedNotification.collectAsState()
    val scope = rememberCoroutineScope()
    var showDisconnectedBanner by remember { mutableStateOf(false) }
    var manualHealFailed by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(hasNotificationAccess, isListenerConnected, isHealing, resumeTick) {
        if (!hasNotificationAccess || isListenerConnected) {
            showDisconnectedBanner = false
            if (isListenerConnected) {
                manualHealFailed = false
            }
        } else if (isHealing) {
            // Sembunyikan banner selama pemulihan otomatis sedang berjalan agar tidak berkedip.
            showDisconnectedBanner = false
        } else {
            // Jeda singkat setelah proses pemulihan selesai sebelum menampilkan banner peringatan.
            delay(1_200L)
            if (!WalleyNotificationListenerService.verifyLiveConnection()) {
                showDisconnectedBanner = true
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationAccess = NotificationPermissionHelper.isNotificationAccessGranted(context)
                isBatteryUnrestricted = NotificationPermissionHelper.isIgnoringBatteryOptimizations(context)
                isBackgroundRestricted = NotificationPermissionHelper.isBackgroundStrictlyRestricted(context)
                WalleyNotificationListenerService.verifyLiveConnection()
                resumeTick++
                if (hasNotificationAccess) {
                    NotificationPermissionHelper.launchBackgroundHealIfNeeded(
                        context = context,
                        reason = "AppSourcesScreen.onResume"
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val sources by viewModel.sources.collectAsState()

    val emailSources = sources.filter { it.category == SourceCategory.EMAIL }
    val eWallets = sources.filter { it.category == SourceCategory.E_WALLET }
    val mBankings = sources.filter { it.category == SourceCategory.M_BANKING }
    val selectedCount = sources.count { it.isEnabled }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Pengaturan & Sumber", color = TextDarkPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(WalleyIcons.ChevronLeft, contentDescription = "Kembali", tint = TextDarkPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WalleyLightBackground)
            )
        },
        bottomBar = {
            Surface(
                color = WalleyLightBackground,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("Selesai", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(WalleyLightBackground)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Akun & Sinkronisasi",
                    color = TextDarkSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                AccountSyncCard(
                    authState = authState,
                    onSignInWithGoogle = onSignInWithGoogle,
                    onSyncNow = onSyncNow,
                    onSignOut = onSignOut,
                    onClearError = onClearAuthError
                )
            }

            item {
                Text(
                    text = "Keandalan Latar Belakang",
                    color = TextDarkSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                BackgroundReliabilityCard(
                    hasNotificationAccess = hasNotificationAccess,
                    isListenerConnected = isListenerConnected,
                    isHealing = isHealing,
                    showDisconnectedBanner = showDisconnectedBanner,
                    manualHealFailed = manualHealFailed,
                    hasRedactedWarning = hasRedactedWarning,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    isBackgroundRestricted = isBackgroundRestricted,
                    onOpenNotificationSettings = {
                        NotificationPermissionHelper.openNotificationAccessSettings(context)
                    },
                    onRepairConnection = {
                        if (!isHealing) {
                            scope.launch {
                                manualHealFailed = false
                                val connected = NotificationPermissionHelper.healNotificationListenerConnection(
                                    context = context,
                                    forceUserAction = true,
                                    reason = "AppSourcesScreen.Perbaiki"
                                )
                                manualHealFailed = !connected
                                if (connected) {
                                    WalleyNotificationListenerService.scanActiveNotificationsIfConnected(
                                        reason = "AppSourcesScreen.Perbaiki",
                                        force = true
                                    )
                                }
                            }
                        }
                    },
                    onDismissRedactedWarning = {
                        WalleyNotificationListenerService.clearRedactedNotificationWarning()
                    },
                    onOpenBatterySettings = {
                        NotificationPermissionHelper.toggleBatteryOptimization(
                            context = context,
                            launcher = batteryOptimizationLauncher
                        )
                    }
                )
            }

            item {
                Text(
                    text = "Walley membaca transaksi masuk dan keluar dari notifikasi Gmail bank resmi, e-wallet, dan mobile banking yang Anda aktifkan di bawah ini.",
                    color = TextDarkSecondary,
                    fontSize = 14.sp
                )
            }

            // Email Section (Gmail Transfer Bank)
            if (emailSources.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Email (Notifikasi Bank via Gmail)", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("$selectedCount sumber aktif", color = TextDarkMuted, fontSize = 12.sp)
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            emailSources.forEachIndexed { index, app ->
                                AppSourceItemRow(
                                    appSource = app,
                                    subtitleOverride = if (app.isEnabled && app.lastReadNotificationTime == null) {
                                        "Transfer masuk & keluar bank resmi via Gmail"
                                    } else null,
                                    onToggle = { isEnabled -> viewModel.setSourceEnabled(app.packageName, isEnabled) }
                                )
                                if (index < emailSources.size - 1) {
                                    HorizontalDivider(color = WalleyCardBorder, thickness = 1.dp)
                                }
                            }
                        }
                    }
                }
            }

            // E-Wallet Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("E-wallet (Pemasukan & Pengeluaran)", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (emailSources.isEmpty()) {
                        Text("$selectedCount sumber aktif", color = TextDarkMuted, fontSize = 12.sp)
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        eWallets.forEachIndexed { index, app ->
                            AppSourceItemRow(
                                appSource = app,
                                onToggle = { isEnabled -> viewModel.setSourceEnabled(app.packageName, isEnabled) }
                            )
                            if (index < eWallets.size - 1) {
                                HorizontalDivider(color = WalleyCardBorder, thickness = 1.dp)
                            }
                        }
                    }
                }
            }

            // Mobile Banking Section
            item {
                Text("Mobile banking & bank digital (Pemasukan & Pengeluaran)", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        mBankings.forEachIndexed { index, app ->
                            AppSourceItemRow(
                                appSource = app,
                                onToggle = { isEnabled -> viewModel.setSourceEnabled(app.packageName, isEnabled) }
                            )
                            if (index < mBankings.size - 1) {
                                HorizontalDivider(color = WalleyCardBorder, thickness = 1.dp)
                            }
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        "Email pribadi, promo, e-statement, kode OTP, dan notifikasi acak dari aplikasi tidak pernah dicatat.",
                        color = TextDarkMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

private fun getSourceIconResId(appName: String, packageName: String): Int? {
    val name = appName.lowercase()
    val pkg = packageName.lowercase()
    return when {
        name.contains("gmail") || pkg.contains("gmail") -> R.drawable.logo_gmail
        name.contains("gopay") || pkg.contains("gopay") || pkg.contains("gojek") -> R.drawable.logo_gopay
        name.contains("dana") || pkg.contains("dana") -> R.drawable.logo_dana
        name.contains("shopeepay") || name.contains("shopee") || pkg.contains("shopee") -> R.drawable.logo_shopeepay
        name.contains("ovo") || pkg.contains("ovo") -> R.drawable.logo_ovo
        name.contains("linkaja") || pkg.contains("linkaja") || pkg.contains("telkom.mwallet") -> R.drawable.logo_linkaja
        name.contains("bca") || pkg.contains("bca") -> R.drawable.logo_bca
        name.contains("mandiri") || name.contains("livin") || pkg.contains("mandiri") -> R.drawable.logo_mandiri
        name.contains("bni") || name.contains("wondr") || pkg.contains("bni") -> R.drawable.logo_bni
        name.contains("seabank") || pkg.contains("seabank") -> R.drawable.logo_seabank
        name.contains("bri") || name.contains("brimo") || pkg.contains("bri") -> R.drawable.logo_bri
        name.contains("jago") || pkg.contains("jago") -> R.drawable.logo_jago
        name.contains("bsi") || name.contains("byond") || pkg.contains("bsi") -> R.drawable.logo_bsi
        name.contains("octo") || pkg.contains("cimb") -> R.drawable.logo_cimb
        name.contains("permata") || pkg.contains("permata") -> R.drawable.logo_permata
        name.contains("jenius") || pkg.contains("jenius") -> R.drawable.logo_jenius
        name.contains("neobank") || pkg.contains("neobank") -> R.drawable.logo_neobank
        name.contains("allo") || pkg.contains("allo") -> R.drawable.logo_allo
        name.contains("superbank") || pkg.contains("superbank") -> R.drawable.logo_superbank
        name.contains("krom") || pkg.contains("krom") -> R.drawable.logo_krom
        else -> null
    }
}

@Composable
fun AppSourceItemRow(
    appSource: AppSource,
    subtitleOverride: String? = null,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            val iconResId = getSourceIconResId(appSource.appName, appSource.packageName)

            if (iconResId != null) {
                Image(
                    painter = painterResource(id = iconResId),
                    contentDescription = appSource.appName,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                )
            } else if (appSource.category == SourceCategory.EMAIL) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFEE2E2),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mail),
                            contentDescription = appSource.appName,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = BadgeManualBg,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val initial = appSource.appName
                            .split(" ")
                            .take(2)
                            .joinToString("") { it.take(1) }
                            .uppercase()
                        Text(initial, color = TextDarkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(appSource.appName, color = TextDarkPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleOverride ?: if (appSource.isEnabled) {
                        if (appSource.lastReadNotificationTime != null) {
                            "Terakhir terbaca ${appSource.lastReadNotificationTime}"
                        } else {
                            "Aktif • menunggu notifikasi"
                        }
                    } else {
                        "Tidak dibaca"
                    },
                    color = TextDarkMuted,
                    fontSize = 12.sp
                )
            }
        }

        Switch(
            checked = appSource.isEnabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = WalleyCyan,
                uncheckedThumbColor = Color(0xFF64748B),
                uncheckedTrackColor = Color(0xFFCBD5E1)
            )
        )
    }
}

@Composable
private fun AccountSyncCard(
    authState: AuthUiState,
    onSignInWithGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onClearError: () -> Unit
) {
    val isGoogleConnected = authState.storageMode == StorageMode.GOOGLE_CLOUD && authState.user != null

    Card(
        colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isGoogleConnected) {
                val user = authState.user!!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = IconTileCyan,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_google),
                                contentDescription = "Akun Google",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName ?: "Akun Google",
                            color = TextDarkPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!user.email.isNullOrBlank()) {
                            Text(
                                text = user.email,
                                color = TextDarkSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(BadgeAutoBg, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "cloud aktif",
                            color = BadgeAutoText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Sync status row
                val syncStatusText = when (val s = authState.syncState) {
                    is SyncState.Syncing -> "Menyinkronkan riwayat transaksi..."
                    is SyncState.Synced -> {
                        val formatted = SimpleDateFormat("dd MMM, HH.mm", Locale("id", "ID")).format(Date(s.lastSyncTimestamp))
                        "Terakhir sinkronisasi: $formatted"
                    }
                    is SyncState.Error -> s.message
                    else -> "Siap menyinkronkan antar perangkat"
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(
                            id = if (authState.syncState is SyncState.Error) {
                                R.drawable.ic_alert_triangle
                            } else {
                                R.drawable.ic_check_circle
                            }
                        ),
                        contentDescription = null,
                        tint = if (authState.syncState is SyncState.Error) BadgeReviewText else WalleyCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = syncStatusText,
                        color = TextDarkSecondary,
                        fontSize = 12.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = authState.syncState !is SyncState.Syncing,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh),
                            contentDescription = null,
                            tint = TextDarkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sinkronkan",
                            color = TextDarkPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_logout),
                            contentDescription = null,
                            tint = ExpenseRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Keluar",
                            color = ExpenseRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = BadgeManualBg,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_smartphone),
                                contentDescription = "Mode Lokal",
                                tint = TextDarkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mode Lokal (Tanpa Login)",
                            color = TextDarkPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Hubungkan Google agar riwayat transaksimu aman dan ikut pindah saat ganti HP.",
                            color = TextDarkSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                if (!authState.errorMessage.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BadgeReviewBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_alert_triangle),
                                contentDescription = "Peringatan",
                                tint = BadgeReviewText,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = authState.errorMessage,
                                color = BadgeReviewText,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                painter = painterResource(id = R.drawable.ic_close),
                                contentDescription = "Tutup pesan",
                                tint = BadgeReviewText,
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { onClearError() }
                            )
                        }
                    }
                }

                Button(
                    onClick = onSignInWithGoogle,
                    enabled = !authState.isSigningIn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WalleyDarkNavy,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    if (authState.isSigningIn) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menghubungkan...", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_google),
                                    contentDescription = "Logo Google",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Hubungkan Akun Google", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundReliabilityCard(
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    isHealing: Boolean,
    showDisconnectedBanner: Boolean,
    manualHealFailed: Boolean,
    hasRedactedWarning: Boolean,
    isBatteryUnrestricted: Boolean,
    isBackgroundRestricted: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onRepairConnection: () -> Unit,
    onDismissRedactedWarning: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val isActuallyConnected = hasNotificationAccess && isListenerConnected
    val warningBg = if (isWalleyDark) BadgeReviewText.copy(alpha = 0.14f) else BadgeReviewBg
    Card(
        colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Baris 1: Toggle Akses Notifikasi
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenNotificationSettings() }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isActuallyConnected -> WalleyCyan.copy(alpha = 0.12f)
                                    hasNotificationAccess && isHealing -> BadgeManualBg
                                    else -> warningBg
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasNotificationAccess && isHealing) {
                            CircularProgressIndicator(
                                color = WalleyCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(
                                    id = if (isActuallyConnected) R.drawable.ic_check_circle else R.drawable.ic_alert_triangle
                                ),
                                contentDescription = "Status akses notifikasi",
                                tint = if (isActuallyConnected) WalleyCyan else BadgeReviewText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akses Notifikasi",
                            color = TextDarkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                isActuallyConnected -> "Aktif dan tersambung. Mencatat notifikasi transaksi otomatis."
                                hasNotificationAccess && isHealing -> "Menyambungkan layanan pembaca notifikasi..."
                                hasNotificationAccess -> "Izin aktif, tetapi layanan pembaca belum tersambung."
                                else -> "Nonaktif. Aktifkan agar transaksi tercatat otomatis."
                            },
                            color = TextDarkSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Switch(
                        checked = hasNotificationAccess,
                        onCheckedChange = { onOpenNotificationSettings() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = WalleyCyan,
                            uncheckedThumbColor = Color(0xFF64748B),
                            uncheckedTrackColor = Color(0xFFCBD5E1)
                        )
                    )
                }

                AnimatedVisibility(visible = hasNotificationAccess && (showDisconnectedBanner || isHealing)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (manualHealFailed) warningBg else BadgeManualBg)
                            .border(1.dp, WalleyCardBorder, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (manualHealFailed) R.drawable.ic_alert_triangle else R.drawable.ic_info
                                ),
                                contentDescription = "Layanan belum tersambung",
                                tint = if (manualHealFailed) BadgeReviewText else TextDarkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isHealing) {
                                    "Menyambungkan ulang layanan..."
                                } else {
                                    "Layanan belum tersambung"
                                },
                                color = if (manualHealFailed) BadgeReviewText else TextDarkPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SoftButtonBg)
                                    .border(1.dp, SoftButtonBorder, RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isHealing, onClick = onRepairConnection)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_refresh),
                                        contentDescription = null,
                                        tint = SoftButtonIcon,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isHealing) "Memulihkan" else "Perbaiki",
                                        color = SoftButtonIcon,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (manualHealFailed && !isHealing) {
                            Text(
                                text = if (!isBatteryUnrestricted) {
                                    "Sistem HP masih membekukan ikatan layanan. Aktifkan Baterai Tidak Dibatasi di bawah terlebih dahulu, lalu buka Pengaturan Notifikasi: matikan izin Walley, tunggu 3 detik penuh, kemudian nyalakan kembali."
                                } else {
                                    "Cache sistem HP menahan ikatan lama. Buka Pengaturan Notifikasi, matikan izin Walley, tunggu 3 detik penuh sebelum menyalakannya kembali."
                                },
                                color = TextDarkSecondary,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = onOpenNotificationSettings,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Buka Pengaturan Notifikasi",
                                        color = TextDarkPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_external_link),
                                        contentDescription = null,
                                        tint = TextDarkPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = hasNotificationAccess && hasRedactedWarning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(warningBg)
                            .border(1.dp, WalleyCardBorder, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_alert_triangle),
                            contentDescription = "Peringatan konten sensitif",
                            tint = BadgeReviewText,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = "Sistem Android menyembunyikan isi teks notifikasi pembayaran sensitif. Matikan fitur Notifikasi yang Disempurnakan (Enhanced Notifications) atau izinkan tampilan konten notifikasi di Pengaturan HP.",
                            color = TextDarkPrimary,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = "Tutup peringatan",
                            tint = TextDarkSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onDismissRedactedWarning() }
                        )
                    }
                }
            }

            HorizontalDivider(color = WalleyCardBorder, thickness = 1.dp)

            // Baris 2: Toggle Baterai Tidak Dibatasi (tetap opsional & netral pada mode Dioptimalkan;
            // hanya diberi aksen peringatan bila pengguna/OEM menaruh Walley ke mode Dibatasi/Tidur Pulas)
            val warnStrictRestriction = hasNotificationAccess && !isBatteryUnrestricted &&
                (isBackgroundRestricted || manualHealFailed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenBatterySettings() }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isBatteryUnrestricted -> WalleyCyan.copy(alpha = 0.12f)
                                warnStrictRestriction -> warningBg
                                else -> BadgeManualBg
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_shield_check),
                        contentDescription = "Status penghemat baterai",
                        tint = when {
                            isBatteryUnrestricted -> WalleyCyan
                            warnStrictRestriction -> BadgeReviewText
                            else -> TextDarkSecondary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Baterai Tidak Dibatasi",
                        color = TextDarkPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            isBatteryUnrestricted ->
                                "Aktif. Ketuk untuk kembali ke mode Dioptimalkan di Pengaturan Android."
                            isBackgroundRestricted ->
                                "Baterai Walley sedang disetel Dibatasi (Tidur Pulas) oleh HP sehingga layanan latar belakang diblokir. Ketuk untuk mengizinkan."
                            else ->
                                "Opsional (1 ketuk). Tanpa ini pun Walley sudah menyambung ulang otomatis; aktifkan hanya jika HP sering menutup aplikasi latar belakang."
                        },
                        color = TextDarkSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
                Switch(
                    checked = isBatteryUnrestricted,
                    onCheckedChange = { onOpenBatterySettings() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = WalleyCyan,
                        uncheckedThumbColor = Color(0xFF64748B),
                        uncheckedTrackColor = Color(0xFFCBD5E1)
                    )
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AppSourcesScreenPreview() {
    WalleyTheme {
        AppSourcesScreen(onBack = {})
    }
}
