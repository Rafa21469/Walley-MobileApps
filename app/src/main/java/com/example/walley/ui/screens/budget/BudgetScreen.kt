package com.example.walley.ui.screens.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.model.CategoryBudget
import com.example.walley.model.TransactionType
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.*

fun formatPercentage(pct: Float): String {
    if (pct <= 0f) return "0%"
    val pctVal = pct * 100
    return if (pctVal > 0f && pctVal < 1f) "< 1%" else "${pctVal.toInt()}%"
}

private fun normalizeBudgetCategory(categoryName: String): String {
    val trimmed = categoryName.trim()
    return if (trimmed.equals("Makan & Minum", ignoreCase = true)) "Belanja" else trimmed
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    viewModel: TransactionsViewModel = viewModel()
) {
    val transactions by viewModel.transactionsState.collectAsState()
    val savedCategoryBudgets by viewModel.categoryBudgetsState.collectAsState()

    val filteredSavedBudgets = remember(savedCategoryBudgets) {
        savedCategoryBudgets.filterNot { it.categoryName.trim().equals("Makan & Minum", ignoreCase = true) }
    }

    val expenseByCategory = remember(transactions) {
        transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { normalizeBudgetCategory(it.categoryName) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    val categoryBudgets = remember(filteredSavedBudgets, expenseByCategory) {
        val budgetMap = filteredSavedBudgets.associate { it.categoryName.trim().lowercase() to it.limitAmount }
        val expenseMap = expenseByCategory.mapKeys { it.key.trim().lowercase() }
        val allCategoryNames = (filteredSavedBudgets.map { it.categoryName.trim() } + expenseByCategory.keys.map { it.trim() })
            .distinctBy { it.lowercase() }

        allCategoryNames.map { catName ->
            val key = catName.lowercase()
            CategoryBudget(
                categoryName = catName,
                spent = expenseMap[key] ?: 0.0,
                limit = budgetMap[key] ?: 0.0
            )
        }
    }

    val totalLimit = remember(categoryBudgets) { categoryBudgets.sumOf { it.limit } }
    val totalSpent = remember(expenseByCategory) { expenseByCategory.values.sum() }
    val totalPct = if (totalLimit > 0) (totalSpent / totalLimit).toFloat() else 0f

    var showAddEditSheet by remember { mutableStateOf(false) }
    var targetCategoryName by remember { mutableStateOf("Belanja") }
    var isCustomCategory by remember { mutableStateOf(false) }
    var customCategoryName by remember { mutableStateOf("") }
    var limitInputText by remember { mutableStateOf("") }
    var limitInputError by remember { mutableStateOf<String?>(null) }

    fun openAddEditSheet(categoryName: String? = null, currentLimit: Double? = null) {
        if (categoryName != null) {
            val standardCategories = listOf("Belanja", "Transport", "Hiburan", "Lainnya")
            if (standardCategories.any { it.equals(categoryName, ignoreCase = true) }) {
                targetCategoryName = standardCategories.first { it.equals(categoryName, ignoreCase = true) }
                isCustomCategory = false
                customCategoryName = ""
            } else {
                targetCategoryName = "+ Kategori Baru"
                isCustomCategory = true
                customCategoryName = categoryName
            }
            limitInputText = currentLimit?.takeIf { it > 0 }?.toLong()?.toString() ?: ""
        } else {
            targetCategoryName = "Belanja"
            isCustomCategory = false
            customCategoryName = ""
            limitInputText = ""
        }
        limitInputError = null
        showAddEditSheet = true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Anggaran Bulanan", color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { openAddEditSheet() },
                containerColor = WalleyDarkNavy,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                icon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_plus),
                        contentDescription = "Tambah/Set Anggaran",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                },
                text = {
                    Text(
                        text = "Set Anggaran",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Overall Budget Header Card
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
                            if (totalLimit > 0 && totalPct >= 0.8f) {
                                Box(
                                    modifier = Modifier
                                        .background(BadgeReviewBg, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (totalPct >= 1.0f) "Melebihi Batas" else "Hampir Habis",
                                        color = BadgeReviewText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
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
                            progress = { if (totalLimit > 0) totalPct.coerceIn(0f, 1f) else 0f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (totalPct >= 0.8f) ExpenseRed else WalleyCyan,
                            trackColor = Color(0xFF1E2D42)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (totalLimit > 0) {
                                "Terpakai ${formatPercentage(totalPct)} dari batas bulanan Anda."
                            } else {
                                "Belum ada batas anggaran yang diatur."
                            },
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Category Budgets Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Batas Anggaran Per Kategori",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ketuk untuk edit",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }

            if (categoryBudgets.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Belum Ada Anggaran Kategori",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Klik tombol 'Set Anggaran' untuk menambah anggaran kategori pertama Anda.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else {
                items(categoryBudgets) { item ->
                    val pct = item.percentage
                    val isWarning = item.isWarning

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openAddEditSheet(item.categoryName, item.limit) }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.categoryName, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                if (item.limit > 0) {
                                    if (isWarning) {
                                        Text(
                                            text = "${formatPercentage(pct)} (${if (pct >= 1.0f) "Melebihi Batas" else "Hampir Habis"})",
                                            color = ExpenseRed,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Text(formatPercentage(pct), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                    }
                                } else {
                                    Text("Belum diset", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Terpakai: ${formatRupiah(item.spent)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                Text("Batas: ${if (item.limit > 0) formatRupiah(item.limit) else "-"}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { if (item.limit > 0) pct.coerceIn(0f, 1f) else 0f },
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

        // Modal Bottom Sheet for Input / Edit Budget
        if (showAddEditSheet) {
            ModalBottomSheet(
                onDismissRequest = { showAddEditSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.colorScheme.surface,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 32.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Set Batas Anggaran",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Kelola batas pengeluaran bulanan per kategori",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { showAddEditSheet = false }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_close),
                                contentDescription = "Tutup",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Category Selection
                    Text("Pilih Kategori", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))

                    val defaultCategoryOptions = listOf(
                        "Belanja",
                        "Transport",
                        "Hiburan",
                        "Lainnya",
                        "+ Kategori Baru"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        defaultCategoryOptions.chunked(3).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { option ->
                                    val isSelected = if (option == "+ Kategori Baru") isCustomCategory else (!isCustomCategory && targetCategoryName == option)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            if (option == "+ Kategori Baru") {
                                                isCustomCategory = true
                                            } else {
                                                isCustomCategory = false
                                                targetCategoryName = option
                                            }
                                            limitInputError = null
                                        },
                                        label = { Text(option, fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = WalleyDarkNavy,
                                            selectedLabelColor = Color.White,
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            labelColor = MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (isCustomCategory) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = customCategoryName,
                            onValueChange = {
                                customCategoryName = it
                                limitInputError = null
                            },
                            placeholder = { Text("Nama Kategori Baru (misal: Kesehatan)", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = WalleyCyan,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Nominal Limit Input
                    Text("Batas Anggaran Bulanan (Rp)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val parsedLimit = limitInputText.toDoubleOrNull()
                    OutlinedTextField(
                        value = limitInputText,
                        onValueChange = { newValue ->
                            val digitsOnly = newValue.filter { it.isDigit() }
                            limitInputText = digitsOnly
                            limitInputError = null
                        },
                        isError = limitInputError != null,
                        supportingText = {
                            if (limitInputError != null) {
                                Text(limitInputError!!, color = ExpenseRed, fontSize = 12.sp)
                            } else if (parsedLimit != null && parsedLimit > 0.0) {
                                Text("Nominal terformat: ${formatRupiah(parsedLimit)}", color = WalleyCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = { Text("800000", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = WalleyCyan,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val finalCategoryName = if (isCustomCategory) customCategoryName.trim() else targetCategoryName.trim()
                        val existingBudget = filteredSavedBudgets.firstOrNull { it.categoryName.equals(finalCategoryName, ignoreCase = true) }

                        if (existingBudget != null) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.deleteCategoryBudget(finalCategoryName)
                                    showAddEditSheet = false
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Hapus", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Button(
                            onClick = {
                                val limitValue = limitInputText.toDoubleOrNull()
                                val cleanCatName = if (isCustomCategory) customCategoryName.trim() else targetCategoryName.trim()
                                if (cleanCatName.isBlank()) {
                                    limitInputError = "Nama kategori tidak boleh kosong"
                                    return@Button
                                }
                                if (limitValue == null || limitValue <= 0.0) {
                                    limitInputError = "Masukkan nominal batas anggaran yang valid (lebih dari 0)"
                                    return@Button
                                }

                                viewModel.saveCategoryBudget(cleanCatName, limitValue)
                                showAddEditSheet = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Simpan Anggaran", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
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
