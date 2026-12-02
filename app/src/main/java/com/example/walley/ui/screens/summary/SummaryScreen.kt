package com.example.walley.ui.screens.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.*

@Composable
fun SummaryScreen(
    viewModel: TransactionsViewModel = viewModel()
) {
    val transactions by viewModel.transactionsState.collectAsState()

    // Hitung sekali per perubahan data, bukan setiap recomposition/frame animasi.
    val expenseByCategory = remember(transactions) {
        transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryName }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }
    val totalExpense = remember(expenseByCategory) { expenseByCategory.values.sum() }
    val totalIncome = remember(transactions) {
        transactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }
    }
    val netBalance = totalIncome - totalExpense

    val monthlyBudget = 3000000.0
    val budgetPct = if (monthlyBudget > 0) ((totalExpense / monthlyBudget) * 100).toInt() else 0

    val categoryList = remember {
        listOf(
            "Makan & Minum" to R.drawable.ic_soup,
            "Transport" to R.drawable.ic_car_front,
            "Belanja" to R.drawable.ic_handbag,
            "Hiburan" to R.drawable.ic_gamepad,
            "Lainnya" to R.drawable.ic_more_horizontal
        )
    }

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
                                Icon(
                                    imageVector = WalleyIcons.ChevronLeft,
                                    contentDescription = "Bulan sebelumnya",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { }
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Bulan Ini",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Icon(
                                    imageVector = WalleyIcons.ChevronRight,
                                    contentDescription = "Bulan berikutnya",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { }
                                )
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

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total pemasukan", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                Text(
                                    text = "+${formatRupiah(totalIncome)}",
                                    color = IncomeCyan,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Selisih bersih", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                Text(
                                    text = if (netBalance >= 0) "+${formatRupiah(netBalance)}" else "-${formatRupiah(-netBalance)}",
                                    color = if (netBalance >= 0) Color.White else Color(0xFFFCA5A5),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${transactions.size} Transaksi Tercatat", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            Text("$budgetPct% dari anggaran", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        }
                    }
                }
            }

            // Section "Per kategori"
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
                        if (totalExpense == 0.0) {
                            Text("Belum ada transaksi pengeluaran bulan ini.", color = TextDarkMuted, fontSize = 13.sp)
                        } else {
                            categoryList.forEach { (catName, iconRes) ->
                                val catTotal = expenseByCategory[catName] ?: 0.0
                                val pct = (catTotal / totalExpense).toFloat()
                                val pctStr = "${(pct * 100).toInt()}%"

                                if (catTotal > 0) {
                                    CategoryProgressRow(iconRes, catName, formatRupiah(catTotal), pctStr, pct)
                                }
                            }
                        }
                    }
                }
            }

            // Section "Batas anggaran"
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
                        val catLimits = listOf(
                            "Makan & Minum" to 1000000.0,
                            "Transport" to 500000.0,
                            "Belanja" to 800000.0,
                            "Hiburan" to 300000.0
                        )

                        catLimits.forEachIndexed { index, (catName, limit) ->
                            val spent = expenseByCategory[catName] ?: 0.0
                            val pct = (spent / limit).toFloat()
                            val isWarning = pct >= 0.8f
                            val statusStr = when {
                                pct >= 1f -> "${(pct * 100).toInt()}% • Melebihi batas"
                                isWarning -> "${(pct * 100).toInt()}% • Hampir habis"
                                else -> "Sisa ${formatRupiah(limit - spent)}"
                            }

                            BudgetLimitRow(catName, formatRupiah(spent), formatRupiah(limit), statusStr, isWarning, pct.coerceIn(0f, 1f))
                            if (index < catLimits.size - 1) {
                                HorizontalDivider(color = WalleyCardBorder)
                            }
                        }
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
                Icon(
                    painter = painterResource(iconResId ?: R.drawable.ic_more_horizontal),
                    contentDescription = title,
                    modifier = Modifier.size(16.dp),
                    tint = WalleyCyan
                )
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isWarning) {
                    Icon(
                        painter = painterResource(R.drawable.ic_alert_triangle),
                        contentDescription = "Peringatan batas anggaran",
                        tint = BadgeReviewText,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    statusStr,
                    color = if (isWarning) TextDarkPrimary else TextDarkMuted,
                    fontSize = 12.sp,
                    fontWeight = if (isWarning) FontWeight.Bold else FontWeight.Normal
                )
            }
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
