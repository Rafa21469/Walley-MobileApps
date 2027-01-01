package com.example.walley.ui.screens.add

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.model.CustomCategoryRules
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.AmountHeroCard
import com.example.walley.ui.components.FormCard
import com.example.walley.ui.components.FormTextField
import com.example.walley.ui.components.TransactionDateTimeField
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.components.CategoryPicker
import com.example.walley.ui.theme.*
import com.example.walley.util.AmountInput
import com.example.walley.util.TransactionDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    onBack: () -> Unit,
    onSaveTransaction: (
        merchant: String,
        amount: Double,
        type: TransactionType,
        categoryName: String,
        note: String,
        timestamp: Long
    ) -> Unit,
    viewModel: TransactionsViewModel = viewModel()
) {
    var merchant by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Makan & Minum") }
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var note by remember { mutableStateOf("") }
    val transactions by viewModel.transactionsState.collectAsState()
    // Dipakai untuk mendahulukan kategori yang sering dicatat.
    val categoryUsage = remember(transactions, selectedType) {
        transactions.filter { it.type == selectedType && !it.needsReview }.groupingBy { it.categoryName }.eachCount()
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    // Bawaan: waktu saat form dibuka (perilaku lama); bisa diganti lewat pemilih tanggal & jam.
    var selectedTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
    var dateTimeError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tambah Transaksi", color = TextDarkPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Button(
                    onClick = {
                        val parsedAmount = AmountInput.parse(amountText)
                        if (parsedAmount == null) {
                            amountError = "Masukkan nominal yang valid (lebih dari 0)"
                            return@Button
                        }
                        if (TransactionDateTime.isInFuture(selectedTimestamp, System.currentTimeMillis())) {
                            dateTimeError = TransactionDateTime.FUTURE_ERROR
                            return@Button
                        }
                        val finalMerchant = merchant.trim().ifBlank {
                            if (selectedType == TransactionType.INCOME) "Pemasukan Manual" else selectedCategory
                        }
                        onSaveTransaction(finalMerchant, parsedAmount, selectedType, selectedCategory, note, selectedTimestamp)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text("Simpan Transaksi", fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
            AmountHeroCard(
                typeOptions = listOf("Pengeluaran", "Pemasukan"),
                selectedType = if (selectedType == TransactionType.INCOME) 1 else 0,
                onTypeSelect = { index ->
                    val wasIncome = CustomCategoryRules.isIncomeCategory(selectedCategory, viewModel.customCategories.value)
                    if (index == 1) {
                        selectedType = TransactionType.INCOME
                        if (!wasIncome) selectedCategory = CustomCategoryRules.INCOME
                    } else {
                        selectedType = TransactionType.EXPENSE
                        if (wasIncome) selectedCategory = "Makan & Minum"
                    }
                },
                amountText = amountText,
                onAmountChange = {
                    amountText = it
                    amountError = null
                },
                errorText = amountError
            )

            Spacer(modifier = Modifier.height(16.dp))

            val customCategories by viewModel.customCategories.collectAsState()
            FormCard {
                Text("Kategori", color = TextDarkPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                CategoryPicker(
                    selectedCategory = selectedCategory,
                    onSelect = { selectedCategory = it },
                    isIncome = selectedType == TransactionType.INCOME,
                    usage = categoryUsage,
                    customCategories = customCategories,
                    onAddCategory = { name, icon -> viewModel.addCustomCategory(name, icon) },
                    onDeleteCategory = { viewModel.deleteCustomCategory(it) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tanggal & jam
            TransactionDateTimeField(
                timestamp = selectedTimestamp,
                onTimestampChange = {
                    selectedTimestamp = it
                    dateTimeError = null
                },
                errorText = dateTimeError
            )

            Spacer(modifier = Modifier.height(16.dp))

            FormCard {
                FormTextField(
                    label = "Merchant / deskripsi",
                    value = merchant,
                    onValueChange = { merchant = it },
                    placeholder = "misal: Warkop Pak Ndut"
                )
                HorizontalDivider(color = WalleyCardBorder, modifier = Modifier.padding(vertical = 12.dp))
                FormTextField(
                    label = "Catatan (opsional)",
                    value = note,
                    onValueChange = { note = it },
                    placeholder = "Tambahkan catatan"
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AddTransactionScreenPreview() {
    WalleyTheme {
        AddTransactionScreen(onBack = {}, onSaveTransaction = { _, _, _, _, _, _ -> })
    }
}
