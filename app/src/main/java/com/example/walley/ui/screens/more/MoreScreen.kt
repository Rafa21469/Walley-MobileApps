package com.example.walley.ui.screens.more

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.theme.ExpenseRed
import com.example.walley.ui.theme.IconTileCyan
import com.example.walley.ui.theme.IconTileTint
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyCyan
import com.example.walley.ui.theme.WalleyHeroBorder
import com.example.walley.ui.theme.WalleyHeroBrush

/**
 * Tab "Lainnya": pengganti menu samping. Berisi profil, mode gelap, pengaturan, ekspor data,
 * bantuan, dan tombol keluar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    displayName: String?,
    email: String?,
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenHelp: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Lainnya", color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Akun, tampilan, dan bantuan", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            ProfileCard(displayName = displayName, email = email)

            Section("Tampilan") {
                MenuRow(
                    icon = if (isDarkMode) R.drawable.ic_moon else R.drawable.ic_sun,
                    title = if (isDarkMode) "Mode Gelap" else "Mode Terang",
                    subtitle = "Ubah warna tampilan aplikasi",
                    onClick = { onDarkModeChange(!isDarkMode) },
                    role = Role.Switch,
                    trailing = {
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = onDarkModeChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = WalleyCyan,
                                uncheckedThumbColor = Color(0xFF64748B),
                                uncheckedTrackColor = Color(0xFFCBD5E1),
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    }
                )
            }

            Section("Umum") {
                MenuRow(
                    icon = R.drawable.ic_settings,
                    title = "Pengaturan",
                    subtitle = "Akun dan sumber transaksi",
                    onClick = onOpenSettings
                )
                RowDivider()
                MenuRow(
                    icon = R.drawable.ic_download,
                    title = "Ekspor Data",
                    subtitle = "Simpan transaksi ke CSV atau PDF",
                    onClick = onOpenExport
                )
                RowDivider()
                MenuRow(
                    icon = R.drawable.ic_headphones,
                    title = "Bantuan & Layanan",
                    subtitle = "Pusat bantuan dan kontak CS",
                    onClick = onOpenHelp
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WalleyCardWhite)
                    .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
            ) {
                MenuRow(
                    icon = R.drawable.ic_logout,
                    title = "Keluar",
                    subtitle = "Keluar dari akun Walley",
                    onClick = onLogout,
                    accent = ExpenseRed,
                    showChevron = false
                )
            }

            Text(
                text = if (versionName != null) "Walley versi $versionName" else "Walley",
                color = TextDarkMuted,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun ProfileCard(displayName: String?, email: String?) {
    val name = displayName?.takeIf { it.isNotBlank() } ?: "Pengguna Walley"
    val isLocal = email.isNullOrBlank()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WalleyHeroBrush)
            .border(1.dp, WalleyHeroBorder, RoundedCornerShape(20.dp))
            .padding(20.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Text(
                text = name.first().uppercase(),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isLocal) "Mode Lokal (Offline)" else email.orEmpty(),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (isLocal) "Lokal" else "Google",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = TextDarkSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(WalleyCardWhite)
                .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        color = WalleyCardBorder,
        modifier = Modifier.padding(start = 68.dp)
    )
}

@Composable
private fun MenuRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    role: Role = Role.Button,
    accent: Color? = null,
    showChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = role, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent?.copy(alpha = 0.12f) ?: IconTileCyan)
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = accent ?: IconTileTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = accent ?: TextDarkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(1.dp))
            Text(subtitle, color = TextDarkSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        when {
            trailing != null -> trailing()
            showChevron -> Icon(
                imageVector = WalleyIcons.ChevronRight,
                contentDescription = null,
                tint = TextDarkMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
