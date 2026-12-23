package com.example.walley.ui.screens.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.model.StorageMode
import com.example.walley.ui.auth.AuthUiState
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.theme.*
import com.example.walley.util.NotificationPermissionHelper

@Composable
fun OnboardingScreen(
    authState: AuthUiState,
    onSignInWithGoogle: (onSuccess: () -> Unit) -> Unit,
    onSelectLocalMode: (onSelected: () -> Unit) -> Unit,
    onClearError: () -> Unit,
    onFinishOnboarding: (skippedNotification: Boolean) -> Unit
) {
    val context = LocalContext.current
    var currentStep by remember { mutableIntStateOf(1) }

    val proceedAfterAccountSelection = {
        if (NotificationPermissionHelper.isNotificationAccessGranted(context)) {
            NotificationPermissionHelper.requestNotificationListenerRebind(context)
            onFinishOnboarding(false)
        } else {
            currentStep = 2
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WalleyLightBackground)
    ) {
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 3 } + fadeOut())
                }
            },
            label = "onboarding_step_transition"
        ) { step ->
            when (step) {
                1 -> AccountSelectionStep(
                    authState = authState,
                    onSignInWithGoogle = {
                        onSignInWithGoogle {
                            proceedAfterAccountSelection()
                        }
                    },
                    onSelectLocalMode = {
                        onSelectLocalMode {
                            proceedAfterAccountSelection()
                        }
                    },
                    onClearError = onClearError
                )

                else -> NotificationIntroStep(
                    authState = authState,
                    onBackToAccountStep = { currentStep = 1 },
                    onFinishOnboarding = onFinishOnboarding
                )
            }
        }
    }
}

@Composable
private fun StepIndicatorHeader(
    currentStep: Int,
    totalSteps: Int = 2,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (step in 1..totalSteps) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (step <= currentStep) TextDarkPrimary else WalleyCardBorder)
                )
                if (step < totalSteps) {
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "$currentStep dari $totalSteps",
                color = TextDarkMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
private fun WalleyBrandHeader() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_walley_logo_img),
            contentDescription = "Walley Logo",
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
        )
        Column {
            Text(
                text = "Walley",
                color = TextDarkPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Small spends, all accounted for.",
                color = TextDarkMuted,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun FeatureBulletRow(
    iconResId: Int,
    text: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(id = iconResId),
            contentDescription = null,
            tint = WalleyCyan,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = text,
            color = TextDarkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AccountSelectionStep(
    authState: AuthUiState,
    onSignInWithGoogle: () -> Unit,
    onSelectLocalMode: () -> Unit,
    onClearError: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.Start
    ) {
        StepIndicatorHeader(currentStep = 1, totalSteps = 2)

        Spacer(modifier = Modifier.height(24.dp))

        WalleyBrandHeader()

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Simpan riwayat di semua perangkat",
            color = TextDarkPrimary,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 36.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Masuk dengan Google agar riwayat transaksimu otomatis ikut pindah saat ganti HP, atau gunakan secara lokal tanpa akun.",
            color = TextDarkSecondary,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )

        Spacer(modifier = Modifier.height(26.dp))

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FeatureBulletRow(
                iconResId = R.drawable.ic_cloud_sync,
                text = "Riwayat transaksi ikut pindah saat ganti HP"
            )
            FeatureBulletRow(
                iconResId = R.drawable.ic_shield_check,
                text = "Sinkronisasi privat ke akun Google-mu"
            )
            FeatureBulletRow(
                iconResId = R.drawable.ic_smartphone,
                text = "Mode lokal tetap tersedia tanpa login"
            )
        }

        Spacer(modifier = Modifier.height(26.dp))

        // Mode comparison card matching Walley card aesthetic
        Card(
            colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IconTileCyan,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_cloud_sync),
                                contentDescription = null,
                                tint = IconTileTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Sinkronisasi Google",
                                color = TextDarkPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(BadgeAutoBg, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "cloud",
                                    color = BadgeAutoText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Backup otomatis ke cloud & pulihkan saat ganti perangkat",
                            color = TextDarkSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                HorizontalDivider(color = WalleyCardBorder, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BadgeManualBg,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_smartphone),
                                contentDescription = null,
                                tint = TextDarkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Mode Lokal",
                                color = TextDarkPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(BadgeManualBg, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "offline",
                                    color = BadgeManualText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tanpa akun, semua riwayat tersimpan di HP ini saja",
                            color = TextDarkSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        if (!authState.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = BadgeReviewBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_alert_triangle),
                        contentDescription = "Peringatan",
                        tint = BadgeReviewText,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = authState.errorMessage,
                        color = BadgeReviewText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = "Tutup pesan",
                        tint = BadgeReviewText,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onClearError() }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(28.dp))

        // Primary CTA: Sign in with Google
        Button(
            onClick = onSignInWithGoogle,
            enabled = !authState.isSigningIn,
            colors = ButtonDefaults.buttonColors(
                containerColor = WalleyDarkNavy,
                contentColor = Color.White,
                disabledContainerColor = WalleyDarkNavy.copy(alpha = 0.7f),
                disabledContentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            border = if (isWalleyDark) androidx.compose.foundation.BorderStroke(1.dp, WalleyCardBorder) else null,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            if (authState.isSigningIn) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Menghubungkan ke Google...",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_google),
                            contentDescription = "Logo Google",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Masuk dengan Google",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Secondary CTA: Local mode without login
        TextButton(
            onClick = onSelectLocalMode,
            enabled = !authState.isSigningIn,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_smartphone),
                contentDescription = null,
                tint = TextDarkPrimary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Lanjutkan tanpa login (Mode Lokal)",
                color = TextDarkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun NotificationIntroStep(
    authState: AuthUiState,
    onBackToAccountStep: () -> Unit,
    onFinishOnboarding: (skippedNotification: Boolean) -> Unit
) {
    val context = LocalContext.current
    val isGoogleConnected = authState.storageMode == StorageMode.GOOGLE_CLOUD && authState.user != null

    // Izin menampilkan notifikasi (Android 13+) untuk peringatan anggaran. Diminta sekali saat
    // pengguna menekan salah satu tombol; diizinkan atau ditolak, onboarding tetap berlanjut.
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val postNotificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        pendingAction?.invoke()
        pendingAction = null
    }
    fun askPermissionThen(action: () -> Unit) {
        if (NotificationPermissionHelper.needsPostNotificationPermission(context)) {
            pendingAction = action
            val launched = runCatching {
                postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }.isSuccess
            if (!launched) {
                pendingAction = null
                action()
            }
        } else {
            action()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.Start
    ) {
        StepIndicatorHeader(
            currentStep = 2,
            totalSteps = 2,
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onBackToAccountStep() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = WalleyIcons.ChevronLeft,
                        contentDescription = "Kembali ke pilihan akun",
                        tint = TextDarkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = if (isGoogleConnected) "Akun Google" else "Mode Lokal",
                        color = TextDarkSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        WalleyBrandHeader()

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Catat pengeluaran tanpa mengetik",
            color = TextDarkPrimary,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 36.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Walley membaca notifikasi pembayaran dari aplikasi yang kamu pilih, lalu mencatatnya otomatis.",
            color = TextDarkSecondary,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )

        Spacer(modifier = Modifier.height(26.dp))

        // 3 Bullet Points with crisp cyan SVG icons matching the design
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FeatureBulletRow(
                iconResId = R.drawable.ic_grid,
                text = "Hanya aplikasi pilihanmu yang dibaca"
            )
            FeatureBulletRow(
                iconResId = R.drawable.ic_shield_check,
                text = "Teks notifikasi hanya disimpan di HP-mu"
            )
            FeatureBulletRow(
                iconResId = if (isGoogleConnected) R.drawable.ic_cloud_sync else R.drawable.ic_smartphone,
                text = if (isGoogleConnected) {
                    "Riwayat tersinkronisasi ke akun Google-mu"
                } else {
                    "Data tersimpan di HP-mu"
                }
            )
            FeatureBulletRow(
                iconResId = R.drawable.ic_bell,
                text = "Peringatan saat anggaran hampir habis"
            )
        }

        Spacer(modifier = Modifier.height(26.dp))

        // Mock Notification Flow Card (DANA -> down arrow -> Kopi Kenangan)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            // Notification Input Card
            Card(
                colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = BadgeManualBg,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "DA",
                                color = TextDarkPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "DANA",
                                color = TextDarkPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = " • sekarang",
                                color = TextDarkMuted,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Pembayaran Rp 18.500 ke Kopi Kenangan berhasil",
                            color = TextDarkPrimary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            // Down arrow SVG aligned under the left icon
            Icon(
                painter = painterResource(id = R.drawable.ic_arrow_down),
                contentDescription = null,
                tint = WalleyCyan,
                modifier = Modifier
                    .padding(start = 24.dp, top = 8.dp, bottom = 8.dp)
                    .size(18.dp)
            )

            // Auto Parsed Transaction Result Card
            Card(
                colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = IconTileCyan,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_utensils),
                                    contentDescription = null,
                                    tint = IconTileTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Kopi Kenangan",
                                color = TextDarkPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Makan & Minum",
                                    color = TextDarkMuted,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .background(BadgeAutoBg, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "otomatis",
                                        color = BadgeAutoText,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "-Rp 18.500",
                            color = TextDarkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "11.17",
                            color = TextDarkMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(28.dp))

        // Main Dark Navy Action Button
        Button(
            onClick = {
                askPermissionThen {
                    NotificationPermissionHelper.openNotificationAccessSettings(context)
                    onFinishOnboarding(false)
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = WalleyDarkNavy,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            border = if (isWalleyDark) androidx.compose.foundation.BorderStroke(1.dp, WalleyCardBorder) else null,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Buka Pengaturan Notifikasi",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    painter = painterResource(id = R.drawable.ic_external_link),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(
            onClick = { askPermissionThen { onFinishOnboarding(true) } },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(
                text = "Nanti saja, catat manual dulu",
                color = TextDarkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
fun OnboardingStep1Preview() {
    WalleyTheme {
        AccountSelectionStep(
            authState = AuthUiState(),
            onSignInWithGoogle = {},
            onSelectLocalMode = {},
            onClearError = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun OnboardingStep2Preview() {
    WalleyTheme {
        NotificationIntroStep(
            authState = AuthUiState(),
            onBackToAccountStep = {},
            onFinishOnboarding = {}
        )
    }
}
