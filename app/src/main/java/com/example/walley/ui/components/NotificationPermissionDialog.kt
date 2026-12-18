package com.example.walley.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.ui.theme.*
import com.example.walley.util.NotificationPermissionHelper

@Composable
fun NotificationPermissionDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalleyCardWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text(
                    text = "Aktifkan Izin Akses Notifikasi",
                    color = TextDarkPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Text(
                text = "Sesuai aturan keamanan Android, akses notifikasi adalah izin khusus yang diaktifkan di Pengaturan HP.\n\nWalley hanya akan membaca notifikasi transaksi dari aplikasi pembayaran yang Anda izinkan.",
                color = TextDarkSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    NotificationPermissionHelper.openNotificationAccessSettings(context)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
                border = if (isWalleyDark) androidx.compose.foundation.BorderStroke(1.dp, WalleyCardBorder) else null,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Buka Pengaturan HP", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_external_link),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Nanti Saja", color = TextDarkMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    )
}
