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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.ui.components.AmountHeroCard
import com.example.walley.ui.components.FormCard
import com.example.walley.ui.components.FormTextField
import com.example.walley.ui.components.CategoryPicker
import com.example.walley.model.CustomCategoryRules
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.TransactionDateTimeField
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.*
import com.example.walley.util.AmountInput
import com.example.walley.util.TransactionDateTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewTransactionScreen(
    transactionId: String,
    viewModel: TransactionsViewModel = viewModel(),
    onBack: () -> Unit,
    onSaveCorrection: () -> Unit
) {
    val transactions by viewModel.transactionsState.collectAsState()
    val tx = remember(transactions, transactionId) {
        transactions.firstOrNull { it.id == transactionId }
    }

    var merchant by remember(tx?.id) { mutableStateOf(tx?.merchant ?: "") }
    var amountText by remember(tx?.id) {
        mutableStateOf(AmountInput.fromAmount(tx?.amount ?: 0.0))
    }
    var selectedCategory by remember(tx?.id) { mutableStateOf(tx?.categoryName ?: "Lainnya") }
    var selectedType by remember(tx?.id) { mutableStateOf(tx?.type ?: TransactionType.EXPENSE) }
    var note by remember(tx?.id) { mutableStateOf(tx?.note ?: "") }
    // Dipakai untuk mendahulukan kategori yang sering dicatat.
    val categoryUsage = remember(transactions, selectedType) {
        transactions.filter { it.type == selectedType && !it.needsReview }.groupingBy { it.categoryName }.eachCount()
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    // Tanggal & jam yang bisa diubah; jika tidak disentuh, timestamp lama disimpan apa adanya.
    var selectedTimestamp by remember(tx?.id) {
        mutableStateOf(tx?.timestamp?.takeIf { it > 0L } ?: System.currentTimeMillis())
    }
    var dateTimeError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm && tx != null) {
        DeleteTransactionDialog(
            merchant = tx.merchant,
            amount = tx.amount,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteTransaction(tx.id)
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    val localeId = remember { Locale("id", "ID") }
    val timeLabel = remember(tx?.timestamp) {
        val ts = tx?.timestamp?.takeIf { it > 0L } ?: System.currentTimeMillis()
        SimpleDateFormat("HH.mm", localeId).format(Date(ts))
    }
    val sourceName = tx?.sourceAppName ?: "Manual"
    val sourceInitials = sourceName.take(2).uppercase()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tinjau transaksi", color = TextDarkPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Tutup",
                            tint = TextDarkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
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
                    TextButton(
                        onClick = {
                            if (tx != null) showDeleteConfirm = true else onBack()
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painter = painterResource(R.drawable.ic_trash), contentDescription = "Hapus", modifier = Modifier.size(18.dp), tint = ExpenseRed)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hapus", color = ExpenseRed, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            // Nominal yang tidak diubah disimpan apa adanya.
                            val parsedAmount = tx?.amount
                                ?.takeIf { it > 0.0 && AmountInput.fromAmount(it) == amountText }
                                ?: AmountInput.parse(amountText)
                            if (parsedAmount == null) {
                                amountError = "Masukkan nominal yang valid"
                                return@Button
                            }
                            if (TransactionDateTime.isInFuture(selectedTimestamp, System.currentTimeMillis())) {
                                dateTimeError = TransactionDateTime.FUTURE_ERROR
                                return@Button
                            }
                            if (tx != null) {
                                viewModel.updateTransaction(
                                    id = tx.id,
                                    merchant = merchant,
                                    amount = parsedAmount,
                                    type = selectedType,
                                    categoryName = selectedCategory,
                                    note = note,
                                    timestamp = selectedTimestamp
                                )
                            }
                            onSaveCorrection()
                        },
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
                    color = BadgeManualBg,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(sourceInitials, color = TextDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (tx?.isAutoParsed == true) "Terbaca dari notifikasi $sourceName, $timeLabel" else "Dicatat manual, $timeLabel",
                    color = TextDarkMuted,
                    fontSize = 13.sp
                )
            }

            if (!tx?.rawText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, WalleyCardBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Isi notifikasi asli", color = TextDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(tx?.rawText ?: "", color = TextDarkSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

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
                        if (wasIncome) selectedCategory = "Lainnya"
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
                    label = "Merchant / pengirim",
                    value = merchant,
                    onValueChange = { merchant = it },
                    placeholder = "Nama toko atau pengirim"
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

/** Konfirmasi sebelum transaksi dihapus, supaya tidak terhapus karena salah tekan. */
@Composable
private fun DeleteTransactionDialog(
    merchant: String,
    amount: Double,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val name = merchant.ifBlank { "ini" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalleyCardWhite,
        icon = {
            Icon(
                painter = painterResource(R.drawable.ic_trash),
                contentDescription = null,
                tint = ExpenseRed,
                modifier = Modifier.size(24.dp)
            )
        },
        title = {
            Text(
                "Yakin hapus transaksi?",
                color = TextDarkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                "Transaksi $name sebesar ${formatRupiah(amount)} akan dihapus dan tidak bisa dikembalikan.",
                color = TextDarkSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ExpenseRedFixed, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Hapus", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextDarkSecondary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
