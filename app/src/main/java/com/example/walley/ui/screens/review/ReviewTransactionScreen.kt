package com.example.walley.ui.screens.review

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.model.Category
import com.example.walley.model.TransactionType
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.theme.*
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
        val amt = tx?.amount ?: 0.0
        val formatted = if (amt % 1.0 == 0.0) amt.toLong().toString() else amt.toString()
        mutableStateOf(if (amt > 0.0) formatted else "")
    }
    var selectedCategory by remember(tx?.id) { mutableStateOf(tx?.categoryName ?: "Lainnya") }
    var selectedType by remember(tx?.id) { mutableStateOf(tx?.type ?: TransactionType.EXPENSE) }
    var note by remember(tx?.id) { mutableStateOf(tx?.note ?: "") }
    var amountError by remember { mutableStateOf<String?>(null) }

    val localeId = remember { Locale("id", "ID") }
    val dateLabel = remember(tx?.timestamp) {
        val ts = tx?.timestamp?.takeIf { it > 0L } ?: System.currentTimeMillis()
        SimpleDateFormat("EEE, dd MMM yyyy", localeId).format(Date(ts))
    }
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
                            if (tx != null) {
                                viewModel.deleteTransaction(tx.id)
                            }
                            onBack()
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
                            val parsedAmount = amountText
                                .replace(".", "")
                                .replace(",", ".")
                                .replace(" ", "")
                                .trim()
                                .toDoubleOrNull()
                            if (parsedAmount == null || parsedAmount <= 0.0) {
                                amountError = "Masukkan nominal yang valid"
                                return@Button
                            }
                            if (tx != null) {
                                viewModel.updateTransaction(
                                    id = tx.id,
                                    merchant = merchant,
                                    amount = parsedAmount,
                                    type = selectedType,
                                    categoryName = selectedCategory,
                                    note = note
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
                    color = Color(0xFFE2E8F0),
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

            // Nominal Field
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

            // Merchant Field
            Text("Merchant / Pengirim", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                            .clickable {
                                selectedType = TransactionType.EXPENSE
                                if (selectedCategory == "Pemasukan") {
                                    selectedCategory = "Lainnya"
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Keluar",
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
                            text = "Masuk",
                            color = if (selectedType == TransactionType.INCOME) Color.White else TextDarkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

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
                        Text(dateLabel, color = TextDarkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
                        Text(timeLabel, color = TextDarkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
                placeholder = { Text("Tambahkan catatan...", color = TextDarkMuted) },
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
