package com.example.walley.ui.screens.sources

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.data.repository.AppSourceRepository
import com.example.walley.model.AppSource
import com.example.walley.model.SourceCategory
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSourcesScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember(context) { AppSourceRepository(context) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(repository) {
        repository.ensureLoaded()
    }

    val entities by repository.allAppSources.collectAsState()
    val sources = remember(entities) {
        entities.map { entity ->
            AppSource(
                packageName = entity.packageName,
                appName = entity.appName,
                category = if (entity.category == "E_WALLET") SourceCategory.E_WALLET else SourceCategory.M_BANKING,
                isEnabled = entity.isEnabled,
                lastReadNotificationTime = entity.lastReadNotificationTime?.let { ts ->
                    SimpleDateFormat("dd MMM, HH.mm", Locale("id", "ID")).format(Date(ts))
                }
            )
        }
    }

    val eWallets = sources.filter { it.category == SourceCategory.E_WALLET }
    val mBankings = sources.filter { it.category == SourceCategory.M_BANKING }
    val selectedCount = sources.count { it.isEnabled }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Sumber transaksi", color = TextDarkPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
                    text = "Pilih e-wallet dan mobile banking yang notifikasinya boleh dicatat otomatis oleh Walley.",
                    color = TextDarkSecondary,
                    fontSize = 14.sp
                )
            }

            // E-Wallet Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("E-wallet", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("$selectedCount aplikasi aktif", color = TextDarkMuted, fontSize = 12.sp)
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
                                onToggle = { isEnabled ->
                                    scope.launch {
                                        repository.updateSourceStatus(app.packageName, isEnabled)
                                    }
                                }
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
                Text("Mobile banking & bank digital", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                                onToggle = { isEnabled ->
                                    scope.launch {
                                        repository.updateSourceStatus(app.packageName, isEnabled)
                                    }
                                }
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
                        "Notifikasi dari aplikasi lain (seperti chat, promo murni, dan kode OTP) tidak pernah dicatat.",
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

@Composable
fun AppSourceItemRow(
    appSource: AppSource,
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
            val iconResId = when (appSource.appName) {
                "DANA" -> R.drawable.ic_dana
                "GoPay" -> R.drawable.ic_gopay
                "OVO" -> R.drawable.ic_ovo
                else -> null
            }

            if (iconResId != null) {
                Image(
                    painter = painterResource(id = iconResId),
                    contentDescription = appSource.appName,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFE2E8F0),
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
                    text = if (appSource.isEnabled) {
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

@Preview(showBackground = true)
@Composable
fun AppSourcesScreenPreview() {
    WalleyTheme {
        AppSourcesScreen(onBack = {})
    }
}
