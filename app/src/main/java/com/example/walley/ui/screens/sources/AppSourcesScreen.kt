package com.example.walley.ui.screens.sources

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.tooling.preview.Preview
import com.example.walley.R
import com.example.walley.model.AppSource
import com.example.walley.model.SourceCategory
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSourcesScreen(
    onBack: () -> Unit
) {
    var sources by remember {
        mutableStateOf(
            listOf(
                AppSource("com.dana", "DANA", SourceCategory.E_WALLET, isEnabled = true, "2 jam lalu"),
                AppSource("com.gopay", "GoPay", SourceCategory.E_WALLET, isEnabled = true, "kemarin"),
                AppSource("com.ovo", "OVO", SourceCategory.E_WALLET, isEnabled = false, null),
                AppSource("com.shopeepay", "ShopeePay", SourceCategory.E_WALLET, isEnabled = false, null),
                AppSource("com.bca", "BCA mobile", SourceCategory.M_BANKING, isEnabled = true, "3 hari lalu"),
                AppSource("com.mandiri.livin", "Livin' by Mandiri", SourceCategory.M_BANKING, isEnabled = false, null),
                AppSource("com.seabank", "SeaBank", SourceCategory.M_BANKING, isEnabled = false, null)
            )
        )
    }

    val eWallets = sources.filter { it.category == SourceCategory.E_WALLET }
    val mBankings = sources.filter { it.category == SourceCategory.M_BANKING }
    val selectedCount = sources.count { it.isEnabled }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sumber transaksi", color = TextDarkPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.width(24.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(WalleyDarkNavy))
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(modifier = Modifier.width(24.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(WalleyDarkNavy))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("2 dari 2", color = TextDarkMuted, fontSize = 12.sp)
                        }
                    }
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
                    Text("Simpan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
                    text = "Pilih aplikasi yang notifikasinya boleh dibaca Walley.",
                    color = TextDarkSecondary,
                    fontSize = 14.sp
                )
            }

            // E-Wallet Section (Matching Image 2)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("E-wallet", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("$selectedCount aplikasi dipilih", color = TextDarkMuted, fontSize = 12.sp)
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
                                    sources = sources.map {
                                        if (it.packageName == app.packageName) it.copy(isEnabled = isEnabled) else it
                                    }
                                }
                            )
                            if (index < eWallets.size - 1) {
                                Divider(color = WalleyCardBorder, thickness = 1.dp)
                            }
                        }
                    }
                }
            }

            // Mobile Banking Section
            item {
                Text("Mobile banking", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                                    sources = sources.map {
                                        if (it.packageName == app.packageName) it.copy(isEnabled = isEnabled) else it
                                    }
                                }
                            )
                            if (index < mBankings.size - 1) {
                                Divider(color = WalleyCardBorder, thickness = 1.dp)
                            }
                        }
                    }
                }
            }

            // Footer Note (Matching Image 2)
            item {
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 8.dp)) {
                    Text("Notifikasi dari aplikasi lain, seperti chat dan OTP, tidak pernah dibaca.",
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
            // App Logo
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
                        val initial = when (appSource.appName) {
                            "ShopeePay" -> "SP"
                            "BCA mobile" -> "BC"
                            "Livin' by Mandiri" -> "LM"
                            "SeaBank" -> "SB"
                            else -> "AP"
                        }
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
                            "Terbaca baru saja"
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
