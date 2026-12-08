package com.example.walley.ui.screens.add

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.model.Category
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.TransactionDateTimeField
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.theme.*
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
    ) -> Unit
) {
    var merchant by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Makan & Minum") }
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var note by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    // Bawaan: waktu saat form dibuka (perilaku lama); bisa diganti lewat pemilih tanggal & jam.
    var selectedTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
    var dateTimeError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tambah Transaksi Manual", color = TextDarkPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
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
                        val cleanedAmount = amountText
                            .replace(".", "")
                            .replace(",", ".")
                            .replace(" ", "")
                            .trim()
                        val parsedAmount = cleanedAmount.toDoubleOrNull()
                        if (parsedAmount == null || parsedAmount <= 0.0) {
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
            // Jenis Transaksi Segmented Control
            Text("Jenis Transaksi", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                            .clickable {
                                selectedType = TransactionType.EXPENSE
                                if (selectedCategory == "Pemasukan") {
                                    selectedCategory = "Makan & Minum"
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Pengeluaran",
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
                            .clickable {
                                selectedType = TransactionType.INCOME
                                selectedCategory = "Pemasukan"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Pemasukan",
                            color = if (selectedType == TransactionType.INCOME) Color.White else TextDarkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Nominal
            Text("Nominal (Rp)", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    amountError = null
                },
                isError = amountError != null,
                supportingText = amountError?.let { err -> { Text(err, color = ExpenseRed, fontSize = 12.sp) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                placeholder = { Text("0", color = TextDarkMuted) },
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

            // Merchant / Keterangan
            Text("Merchant / Deskripsi", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                placeholder = { Text("misal: Warkop Pak Ndut / Honor Freelance", color = TextDarkMuted) },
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

            // Kategori Grid
            Text("Kategori", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
            
            val categories = Category.DEFAULT_CATEGORIES
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { cat ->
                            val isSelected = selectedCategory == cat.name
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = cat.name },
                                label = { Text(cat.name, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WalleyDarkNavy,
                                    selectedLabelColor = Color.White,
                                    containerColor = WalleyCardWhite,
                                    labelColor = TextDarkPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tanggal & jam (bawaan: sekarang)
            TransactionDateTimeField(
                timestamp = selectedTimestamp,
                onTimestampChange = {
                    selectedTimestamp = it
                    dateTimeError = null
                },
                errorText = dateTimeError
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Catatan
            Text("Catatan (Opsional)", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("Tambahkan catatan opsional...", color = TextDarkMuted) },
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

@Preview(showBackground = true)
@Composable
fun AddTransactionScreenPreview() {
    WalleyTheme {
        AddTransactionScreen(onBack = {}, onSaveTransaction = { _, _, _, _, _, _ -> })
    }
}
