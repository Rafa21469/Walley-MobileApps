package com.example.walley.ui.screens.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.model.TransactionType
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.*

data class CategoryBudget(
    val categoryName: String,
    val spent: Double,
    val limit: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    viewModel: TransactionsViewModel = viewModel()
) {
    val transactions by viewModel.transactionsState.collectAsState()

    val expenseByCategory = remember(transactions) {
        transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryName }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    val totalLimit = 3000000.0
    val totalSpent = remember(expenseByCategory) { expenseByCategory.values.sum() }
    val totalPct = if (totalLimit > 0) (totalSpent / totalLimit).toFloat() else 0f

    val categoryBudgets = remember(expenseByCategory) {
        listOf(
            CategoryBudget("Makan & Minum", expenseByCategory["Makan & Minum"] ?: 0.0, 1400000.0),
            CategoryBudget("Belanja", expenseByCategory["Belanja"] ?: 0.0, 800000.0),
            CategoryBudget("Transport", expenseByCategory["Transport"] ?: 0.0, 500000.0),
            CategoryBudget("Hiburan", expenseByCategory["Hiburan"] ?: 0.0, 300000.0)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Anggaran Bulanan", color = TextDarkPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WalleyLightBackground)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(WalleyLightBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Overall Budget Header
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyDarkNavy),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total Anggaran Bulanan", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                            if (totalPct >= 0.8f) {
                                Box(
                                    modifier = Modifier
                                        .background(BadgeReviewBg, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("Hampir Habis", color = BadgeReviewText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "${formatRupiah(totalSpent)} / ${formatRupiah(totalLimit)}",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        LinearProgressIndicator(
                            progress = { totalPct.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (totalPct >= 0.8f) ExpenseRed else WalleyCyan,
                            trackColor = Color(0xFF1E2D42)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Terpakai ${(totalPct * 100).toInt()}% dari batas bulanan Anda.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Category Budgets Header
            item {
                Text(
                    text = "Batas Anggaran Per Kategori",
                    color = TextDarkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            items(categoryBudgets) { item ->
                val pct = (item.spent / item.limit).toFloat()
                val isWarning = pct >= 0.8f

                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.categoryName, color = TextDarkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (isWarning) {
                                Text("${(pct * 100).toInt()}% (Hampir Habis)", color = ExpenseRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Text("${(pct * 100).toInt()}%", color = TextDarkSecondary, fontSize = 12.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Terpakai: ${formatRupiah(item.spent)}", color = TextDarkSecondary, fontSize = 12.sp)
                            Text("Batas: ${formatRupiah(item.limit)}", color = TextDarkMuted, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LinearProgressIndicator(
                            progress = { pct.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (isWarning) ExpenseRed else WalleyCyan,
                            trackColor = Color(0xFFE2E8F0)
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun BudgetScreenPreview() {
    WalleyTheme {
        BudgetScreen()
    }
}
