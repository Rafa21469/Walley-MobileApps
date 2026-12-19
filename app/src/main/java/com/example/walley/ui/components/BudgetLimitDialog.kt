package com.example.walley.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.walley.R
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.*

/**
 * Dialog untuk mengatur batas anggaran bulanan dan per kategori.
 * [onSave] hanya menerima nilai yang benar-benar diubah pengguna
 * (null / tidak ada di map = tidak diubah).
 *
 * Tata letak: header (judul) - kartu navy total bulanan - daftar kategori ringkas -
 * tombol aksi yang menempel di bawah. Bagian tengah dapat digulir dan seluruh kartu
 * terangkat di atas keyboard, sehingga tetap nyaman di layar kecil.
 */
@Composable
fun BudgetLimitDialog(
    monthlyLimit: Double,
    categoryLimits: List<Pair<String, Double>>,
    onDismiss: () -> Unit,
    onSave: (monthlyLimit: Double?, categoryLimits: Map<String, Double>) -> Unit,
    // True jika sebagian batas belum pernah disimpan: tombol Simpan aktif tanpa perubahan
    // dan semua nilai (termasuk isian bawaan) ikut disimpan.
    saveAll: Boolean = false,
    // True jika pengguna belum pernah menyimpan batas: angka di dialog masih saran bawaan.
    isFirstSetup: Boolean = false
) {
    var monthlyText by remember { mutableStateOf(monthlyLimit.toLong().toString()) }
    val categoryTexts = remember {
        mutableStateMapOf<String, String>().apply {
            categoryLimits.forEach { (name, limit) -> put(name, limit.toLong().toString()) }
        }
    }

    val parsedMonthly = monthlyText.toPositiveAmountOrNull()
    val parsedCategories = categoryLimits.associate { (name, _) ->
        name to categoryTexts[name].orEmpty().toPositiveAmountOrNull()
    }
    val isValid = parsedMonthly != null && parsedCategories.values.all { it != null }
    val hasChanges = parsedMonthly != monthlyLimit.toLong() ||
        categoryLimits.any { (name, original) -> parsedCategories[name] != original.toLong() }
    val allocated = parsedCategories.values.sumOf { it ?: 0L }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        // Lapisan latar terpisah: ketuk di luar kartu = tutup (ketukan di dalam kartu tidak ikut menutup).
        Box(modifier = Modifier.fillMaxSize()) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            // Padding mengikuti status bar & keyboard, jadi kartu selalu terangkat di atas keyboard.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = WalleyCardWhite,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                ) {
                    Column {
                        DialogHeader()

                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp)
                        ) {
                            if (isFirstSetup) {
                                SuggestionHint()
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            MonthlyLimitCard(
                                value = monthlyText,
                                onValueChange = { monthlyText = it },
                                isError = parsedMonthly == null,
                                total = parsedMonthly ?: 0L,
                                allocated = allocated
                            )

                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = "Batas per kategori",
                                color = TextDarkSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
                            ) {
                                categoryLimits.forEachIndexed { index, (name, _) ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = WalleyCardBorder,
                                            modifier = Modifier.padding(start = 64.dp)
                                        )
                                    }
                                    CategoryLimitRow(
                                        name = name,
                                        iconRes = categoryIconFor(name),
                                        value = categoryTexts[name].orEmpty(),
                                        onValueChange = { categoryTexts[name] = it },
                                        isError = parsedCategories[name] == null,
                                        share = parsedCategories[name]?.let { amount ->
                                            parsedMonthly?.let { total -> amount.toDouble() / total }
                                        },
                                        isLast = index == categoryLimits.lastIndex
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        }

                        DialogActions(
                            canSave = isValid && (hasChanges || saveAll),
                            onDismiss = onDismiss,
                            onSave = {
                                val monthly = parsedMonthly ?: return@DialogActions
                                val changedMonthly = monthly
                                    .takeIf { saveAll || it != monthlyLimit.toLong() }
                                    ?.toDouble()
                                val changedCategories = categoryLimits
                                    .mapNotNull { (name, original) ->
                                        val amount = parsedCategories[name] ?: return@mapNotNull null
                                        if (saveAll || amount != original.toLong()) name to amount.toDouble() else null
                                    }
                                    .toMap()
                                onSave(changedMonthly, changedCategories)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogHeader() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(WalleyCyan.copy(alpha = 0.12f))
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = null,
                tint = TextDarkPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = "Atur Batas Anggaran",
                color = TextDarkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Berlaku untuk setiap bulan",
                color = TextDarkMuted,
                fontSize = 12.sp
            )
        }
    }
}

/** Kartu navy utama: input total bulanan yang besar + ringkasan alokasi kategori. */
@Composable
private fun MonthlyLimitCard(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    total: Long,
    allocated: Long
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isOverAllocated = total > 0L && allocated > total
    val progress = if (total > 0L) (allocated.toFloat() / total).coerceIn(0f, 1f) else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WalleyHeroBrush)
            .padding(20.dp)
    ) {
        Text(
            text = "Total anggaran bulanan",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Rp",
                color = WalleyCyan,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            BasicTextField(
                value = value,
                onValueChange = { onValueChange(it.onlyDigits()) },
                singleLine = true,
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                ),
                cursorBrush = SolidColor(WalleyCyan),
                visualTransformation = ThousandsSeparatorTransformation,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                interactionSource = interactionSource,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text("0", color = Color.White.copy(alpha = 0.3f), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        }
                        inner()
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isFocused || isError) 2.dp else 1.dp)
                .background(
                    when {
                        isError -> OverLimitOnNavy
                        isFocused -> WalleyCyan
                        else -> Color.White.copy(alpha = 0.18f)
                    }
                )
        )
        if (isError) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Masukkan nominal lebih dari 0", color = OverLimitOnNavy, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Dialokasikan ke kategori",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatRupiah(allocated.toDouble()),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isOverAllocated) OverLimitOnNavy else WalleyCyan)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                total <= 0L -> "Isi total anggaran untuk melihat alokasi"
                isOverAllocated -> "Melebihi total ${formatRupiah((allocated - total).toDouble())}"
                else -> "Belum dialokasikan ${formatRupiah((total - allocated).toDouble())}"
            },
            color = if (isOverAllocated) OverLimitOnNavy else Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
    }
}

/** Satu baris kategori ringkas: ikon + nama + porsi di kiri, input nominal di kanan. */
@Composable
private fun CategoryLimitRow(
    name: String,
    @DrawableRes iconRes: Int,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    share: Double?,
    isLast: Boolean
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val fieldShape = RoundedCornerShape(12.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(WalleyCardWhite)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(BadgeManualBg)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = name,
                tint = TextDarkPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = TextDarkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    isError -> "Wajib lebih dari 0"
                    share != null -> "${(share * 100).toInt()}% dari total"
                    else -> "-"
                },
                color = if (isError) ExpenseRed else TextDarkMuted,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.onlyDigits()) },
            singleLine = true,
            textStyle = TextStyle(
                color = TextDarkPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End
            ),
            cursorBrush = SolidColor(WalleyCyan),
            visualTransformation = ThousandsSeparatorTransformation,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = if (isLast) ImeAction.Done else ImeAction.Next
            ),
            interactionSource = interactionSource,
            modifier = Modifier.width(136.dp),
            decorationBox = { inner ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(44.dp)
                        .clip(fieldShape)
                        .background(if (isFocused) WalleyCardWhite else WalleyLightBackground)
                        .border(
                            width = if (isFocused || isError) 1.5.dp else 1.dp,
                            color = when {
                                isError -> ExpenseRed
                                isFocused -> WalleyCyan
                                else -> WalleyCardBorder
                            },
                            shape = fieldShape
                        )
                        .padding(horizontal = 12.dp)
                ) {
                    Text("Rp", color = TextDarkMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (value.isEmpty()) {
                            Text("0", color = TextDarkMuted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        inner()
                    }
                }
            }
        )
    }
}

/** Tombol aksi yang selalu terlihat di bagian bawah kartu. */
@Composable
private fun DialogActions(
    canSave: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    HorizontalDivider(color = WalleyCardBorder)
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, WalleyCardBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextDarkSecondary),
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
        ) {
            Text("Batal", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onSave,
            enabled = canSave,
            shape = RoundedCornerShape(14.dp),
            border = if (isWalleyDark) androidx.compose.foundation.BorderStroke(1.dp, WalleyCardBorder) else null,
            colors = ButtonDefaults.buttonColors(
                containerColor = WalleyDarkNavy,
                contentColor = Color.White,
                disabledContainerColor = WalleyDarkNavy.copy(alpha = 0.25f),
                disabledContentColor = Color.White
            ),
            modifier = Modifier
                .weight(1.4f)
                .height(52.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check_circle),
                contentDescription = null,
                tint = if (canSave) WalleyCyan else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Simpan", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Ikon kategori yang sama dengan kartu kategori di halaman Ringkasan. */
@DrawableRes
private fun categoryIconFor(categoryName: String): Int = when (categoryName) {
    "Makan & Minum" -> R.drawable.ic_soup
    "Transport" -> R.drawable.ic_car_front
    "Belanja" -> R.drawable.ic_handbag
    "Hiburan" -> R.drawable.ic_gamepad
    else -> R.drawable.ic_more_horizontal
}

private fun String.onlyDigits(): String = filter { it.isDigit() }.trimStart('0').take(MAX_DIGITS)

private fun String.toPositiveAmountOrNull(): Long? = toLongOrNull()?.takeIf { it > 0L }

/** Menampilkan angka mentah "3000000" sebagai "3.000.000" saat diketik, tanpa mengubah nilai aslinya. */
private object ThousandsSeparatorTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val out = StringBuilder()
        val originalToTransformed = IntArray(digits.length + 1)
        digits.forEachIndexed { i, ch ->
            if (i > 0 && (digits.length - i) % 3 == 0) out.append('.')
            originalToTransformed[i] = out.length
            out.append(ch)
        }
        originalToTransformed[digits.length] = out.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                originalToTransformed[offset.coerceIn(0, digits.length)]

            override fun transformedToOriginal(offset: Int): Int =
                originalToTransformed.count { it < offset.coerceIn(0, out.length) }
                    .coerceAtMost(digits.length)
        }
        return TransformedText(AnnotatedString(out.toString()), mapping)
    }
}

/** Warna merah lembut untuk teks/indikator di atas latar navy (sama dengan "Selisih bersih" negatif di Ringkasan). */
private val OverLimitOnNavy = Color(0xFFFCA5A5)

private const val MAX_DIGITS = 13

/**
 * Keterangan untuk pengguna yang belum pernah menyimpan batas: angka di dialog hanya saran,
 * dan batas baru berlaku setelah Simpan ditekan.
 */
@Composable
private fun SuggestionHint() {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(WalleyCyan.copy(alpha = 0.08f))
            .border(1.dp, WalleyCyan.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_info),
            contentDescription = null,
            tint = WalleyCyan,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Angka di bawah masih saran. Ubah sesuai kebutuhanmu, lalu tekan Simpan supaya batas mulai berlaku.",
            color = TextDarkPrimary,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}
