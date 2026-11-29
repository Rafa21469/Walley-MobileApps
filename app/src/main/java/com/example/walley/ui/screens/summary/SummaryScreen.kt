package com.example.walley.ui.screens.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.*

@Composable
fun SummaryScreen() {
    val totalExpense = 1284500.0

    Scaffold(
        containerColor = WalleyLightBackground
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(WalleyLightBackground)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Dark Navy Header Card (Image 5)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyDarkNavy),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("<", color = Color.White, fontSize = 16.sp, modifier = Modifier.clickable { })
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "November 2026",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(">", color = Color.White, fontSize = 16.sp, modifier = Modifier.clickable { })
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("Total pengeluaran", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatRupiah(totalExpense),
                            color = Color.White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Rata-rata Rp 71.361 / hari", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            Text("71% dari anggaran", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        }
                    }
                }
            }

            // Section "Per kategori" (Matching Image 5)
            item {
                Text("Per kategori", color = TextDarkPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CategoryProgressRow(R.drawable.ic_soup, "Makan & Minum", "Rp 612.000", "48%", 0.48f)
                        CategoryProgressRow(R.drawable.ic_car_front, "Transport", "Rp 248.500", "19%", 0.19f)
                        CategoryProgressRow(R.drawable.ic_handbag, "Belanja", "Rp 190.000", "15%", 0.15f)
                        CategoryProgressRow(R.drawable.ic_gamepad, "Hiburan", "Rp 134.000", "10%", 0.10f)
                        CategoryProgressRow(R.drawable.ic_more_horizontal, "Lainnya", "Rp 100.000", "8%", 0.08f)
                    }
                }
            }

            // Section "Batas anggaran" (Matching Image 5)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Batas anggaran", color = TextDarkPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { }) {
                        Icon(painter = painterResource(R.drawable.ic_settings), contentDescription = "Settings", modifier = Modifier.size(16.dp), tint = WalleyDarkNavy)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Atur batas anggaran", color = WalleyDarkNavy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        BudgetLimitRow("Makan & Minum", "Rp 612.000", "Rp 700.000", "⚠️ 87% • Hampir habis", isWarning = true, progress = 0.87f)
                        Divider(color = WalleyCardBorder)
                        BudgetLimitRow("Transport", "Rp 248.500", "Rp 400.000", "Sisa Rp 151.500", isWarning = false, progress = 0.62f)
                        Divider(color = WalleyCardBorder)
                        BudgetLimitRow("Hiburan", "Rp 134.000", "Rp 150.000", "⚠️ 89% • Hampir habis", isWarning = true, progress = 0.89f)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}

@Composable
fun CategoryProgressRow(
    iconResId: Int?,
    title: String,
    amountStr: String,
    pctStr: String,
    progress: Float
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (iconResId != null) {
                    Icon(
                        painter = painterResource(iconResId),
                        contentDescription = title,
                        modifier = Modifier.size(16.dp),
                        tint = WalleyCyan
                    )
                } else {
                    Text("...", fontSize = 15.sp, color = WalleyCyan)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, color = TextDarkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(amountStr, color = TextDarkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(12.dp))
                Text(pctStr, color = TextDarkMuted, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = WalleyCyan,
            trackColor = Color(0xFFE2E8F0)
        )
    }
}

@Composable
fun BudgetLimitRow(
    title: String,
    spentStr: String,
    limitStr: String,
    statusStr: String,
    isWarning: Boolean,
    progress: Float
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = TextDarkPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                statusStr,
                color = if (isWarning) TextDarkPrimary else TextDarkMuted,
                fontSize = 12.sp,
                fontWeight = if (isWarning) FontWeight.Bold else FontWeight.Normal
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "$spentStr dari $limitStr",
            color = TextDarkMuted,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (isWarning) WalleyDarkNavy else WalleyCyan,
            trackColor = Color(0xFFE2E8F0)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SummaryScreenPreview() {
    WalleyTheme {
        SummaryScreen()
    }
}
