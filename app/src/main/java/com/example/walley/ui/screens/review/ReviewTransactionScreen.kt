package com.example.walley.ui.screens.review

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import com.example.walley.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewTransactionScreen(
    transactionId: String,
    onBack: () -> Unit,
    onSaveCorrection: () -> Unit
) {
    var merchant by remember { mutableStateOf("QRIS - Warung Pak Dedi") }
    var amountText by remember { mutableStateOf("9.000") }
    var selectedCategory by remember { mutableStateOf("Makan & Minum") }
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var note by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tinjau transaksi", color = TextDarkPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("✕", color = TextDarkPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painter = painterResource(R.drawable.ic_trash), contentDescription = "Hapus", modifier = Modifier.size(18.dp), tint = ExpenseRed)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hapus", color = ExpenseRed, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = onSaveCorrection,
                        colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.width(180.dp).height(50.dp)
                    ) {
                        Text("Simpan", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(WalleyLightBackground)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Source Info
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFE2E8F0),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("DA", color = TextDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Terbaca dari notifikasi DANA, 14.32", color = TextDarkMuted, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Big Amount Rp 9.000
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rp $amountText",
                    color = WalleyDarkNavy,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Merchant Field
            Text("Merchant", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextDarkPrimary,
                    unfocusedTextColor = TextDarkPrimary,
                    focusedContainerColor = WalleyCardWhite,
                    unfocusedContainerColor = WalleyCardWhite,
                    focusedBorderColor = WalleyCyan,
                    unfocusedBorderColor = WalleyCardBorder
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Jenis Segmented Control
            Text("Jenis", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, WalleyCardBorder, RoundedCornerShape(12.dp))
                    .padding(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selectedType == TransactionType.EXPENSE) WalleyDarkNavy else Color.Transparent)
                            .clickable { selectedType = TransactionType.EXPENSE },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedType == TransactionType.EXPENSE) "✓ Keluar" else "Keluar",
                            color = if (selectedType == TransactionType.EXPENSE) Color.White else TextDarkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selectedType == TransactionType.INCOME) WalleyDarkNavy else Color.Transparent)
                            .clickable { selectedType = TransactionType.INCOME },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedType == TransactionType.INCOME) "✓ Masuk" else "Masuk",
                            color = if (selectedType == TransactionType.INCOME) Color.White else TextDarkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Kategori Field
            Text("Kategori", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, WalleyCardBorder, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(selectedCategory, color = TextDarkPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Icon(painter = painterResource(R.drawable.ic_chevron_down), contentDescription = null, modifier = Modifier.size(16.dp), tint = TextDarkMuted)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Saran Lain Chips
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Saran lain", color = TextDarkMuted, fontSize = 12.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = WalleyCardWhite,
                        modifier = Modifier.border(1.dp, WalleyCardBorder, RoundedCornerShape(20.dp)).clickable { selectedCategory = "Belanja" }
                    ) {
                        Text("Belanja", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 12.sp, color = TextDarkPrimary)
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = WalleyCardWhite,
                        modifier = Modifier.border(1.dp, WalleyCardBorder, RoundedCornerShape(20.dp)).clickable { selectedCategory = "Lainnya" }
                    ) {
                        Text("Lainnya", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 12.sp, color = TextDarkPrimary)
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = WalleyCardWhite,
                        modifier = Modifier.border(1.dp, WalleyCardBorder, RoundedCornerShape(20.dp)).clickable { selectedCategory = "Hiburan" }
                    ) {
                        Text("Hiburan", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontSize = 12.sp, color = TextDarkPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .background(BadgeAutoBg, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("otomatis", color = BadgeAutoText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Kategori '$selectedCategory' ditebak otomatis. Ubah kalau kurang tepat.",
                    color = TextDarkMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Tanggal & jam
            Text("Tanggal & jam", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).border(1.dp, WalleyCardBorder, RoundedCornerShape(12.dp))
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painter = painterResource(R.drawable.ic_calendar), contentDescription = null, modifier = Modifier.size(16.dp), tint = TextDarkPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rab, 18 Nov 2026", color = TextDarkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).border(1.dp, WalleyCardBorder, RoundedCornerShape(12.dp))
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painter = painterResource(R.drawable.ic_clock), contentDescription = null, modifier = Modifier.size(16.dp), tint = TextDarkPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("14.32", color = TextDarkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Catatan
            Text("Catatan (opsional)", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("Contoh: nasi rames + es teh", color = TextDarkMuted) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextDarkPrimary,
                    unfocusedTextColor = TextDarkPrimary,
                    focusedContainerColor = WalleyCardWhite,
                    unfocusedContainerColor = WalleyCardWhite,
                    focusedBorderColor = WalleyCyan,
                    unfocusedBorderColor = WalleyCardBorder
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
