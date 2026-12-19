package com.example.walley.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.walley.R
import com.example.walley.model.CustomCategory
import com.example.walley.model.CustomCategoryRules
import com.example.walley.ui.theme.BadgeManualBg
import com.example.walley.ui.theme.ExpenseRed
import com.example.walley.ui.theme.ExpenseRedFixed
import com.example.walley.ui.theme.IconTileCyan
import com.example.walley.ui.theme.IconTileTint
import com.example.walley.ui.theme.OnSelectedFill
import com.example.walley.ui.theme.SelectedFill
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyCyan
import com.example.walley.ui.theme.WalleyDarkNavy
import com.example.walley.ui.theme.isWalleyDark

/** Ikon SVG untuk kunci ikon kategori kustom (lihat [CustomCategoryRules.ICON_KEYS]). */
@DrawableRes
fun customCategoryIconRes(iconKey: String): Int = when (iconKey) {
    "home" -> R.drawable.ic_home
    "smartphone" -> R.drawable.ic_smartphone
    "book" -> R.drawable.ic_book
    "heart" -> R.drawable.ic_heart
    "zap" -> R.drawable.ic_zap
    "gift" -> R.drawable.ic_gift
    "wallet" -> R.drawable.ic_wallet
    else -> R.drawable.ic_grid
}

/**
 * Ikon kategori apa pun: kategori kustom memakai ikon pilihannya, kategori bawaan memakai ikon tetapnya,
 * dan nama yang tidak dikenal memakai ikon "Lainnya".
 */
@DrawableRes
fun categoryIconRes(categoryName: String, custom: List<CustomCategory>): Int {
    custom.firstOrNull { it.name.equals(categoryName.trim(), ignoreCase = true) }
        ?.let { return customCategoryIconRes(it.iconKey) }
    return when {
        categoryName.contains("Makan", ignoreCase = true) || categoryName.contains("Minum", ignoreCase = true) -> R.drawable.ic_soup
        categoryName.contains("Transport", ignoreCase = true) -> R.drawable.ic_car_front
        categoryName.contains("Belanja", ignoreCase = true) -> R.drawable.ic_handbag
        categoryName.contains("Hiburan", ignoreCase = true) -> R.drawable.ic_gamepad
        categoryName.contains("Pemasukan", ignoreCase = true) -> R.drawable.ic_wallet
        else -> R.drawable.ic_more_horizontal
    }
}

/**
 * Pilihan kategori di Tambah dan Tinjau transaksi: kategori bawaan, kategori kustom (dengan tombol hapus),
 * dan tombol "Kategori baru" di akhir.
 */
@Composable
fun CategoryPicker(
    selectedCategory: String,
    onSelect: (String) -> Unit,
    customCategories: List<CustomCategory>,
    onAddCategory: (name: String, iconKey: String) -> Result<CustomCategory>,
    onDeleteCategory: (CustomCategory) -> Unit
) {
    // rememberSaveable: dialog dan isiannya tetap ada saat layar dibuat ulang (ganti tema atau putar layar).
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CustomCategory?>(null) }

    val categories = CustomCategoryRules.allCategories(customCategories)
    // null = tombol "Kategori baru" di posisi terakhir.
    val items: List<String?> = categories.map { it.name } + listOf(null)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(3).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { name ->
                    if (name == null) {
                        AddCategoryChip(onClick = { showAddDialog = true }, modifier = Modifier.weight(1f))
                    } else {
                        val custom = customCategories.firstOrNull { it.name == name }
                        val isSelected = selectedCategory.equals(name, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelect(name) },
                            label = { Text(name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingIcon = custom?.let {
                                {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = "Hapus kategori ${it.name}",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(role = Role.Button) { pendingDelete = it }
                                    )
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SelectedFill,
                                selectedLabelColor = OnSelectedFill,
                                selectedTrailingIconColor = OnSelectedFill,
                                containerColor = WalleyCardWhite,
                                labelColor = TextDarkPrimary,
                                iconColor = TextDarkSecondary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                // Isi sisa kolom supaya lebar chip tetap sama di baris terakhir.
                repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }

    if (showAddDialog) {
        AddCategoryDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, icon ->
                val result = onAddCategory(name, icon)
                result.onSuccess {
                    onSelect(it.name)
                    showAddDialog = false
                }
                result.exceptionOrNull()?.message
            }
        )
    }

    pendingDelete?.let { category ->
        DeleteCategoryDialog(
            categoryName = category.name,
            onConfirm = {
                if (selectedCategory.equals(category.name, ignoreCase = true)) onSelect(CustomCategoryRules.OTHER)
                onDeleteCategory(category)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun AddCategoryChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .padding(top = 8.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(WalleyCyan.copy(alpha = 0.08f))
            .border(1.dp, WalleyCyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = "Buat kategori baru", onClick = onClick)
            .padding(horizontal = 8.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_plus),
            contentDescription = null,
            tint = WalleyCyan,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("Kategori baru", color = TextDarkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Nama singkat ikon kategori kustom, ditampilkan di bawah tiap pilihan ikon. */
fun customCategoryIconLabel(iconKey: String): String = when (iconKey) {
    "home" -> "Rumah"
    "smartphone" -> "Pulsa"
    "book" -> "Kuliah"
    "heart" -> "Kesehatan"
    "zap" -> "Listrik"
    "gift" -> "Hadiah"
    "wallet" -> "Tagihan"
    else -> "Umum"
}

/**
 * Dialog membuat kategori: nama, pilihan ikon, dan pratinjau tampilan di daftar transaksi.
 * Gaya kartu, header, dan tombol mengikuti dialog Atur Batas Anggaran.
 * [onSave] mengembalikan pesan kesalahan (misalnya nama sudah ada) atau null jika berhasil.
 */
@Composable
private fun AddCategoryDialog(onDismiss: () -> Unit, onSave: (name: String, iconKey: String) -> String?) {
    var name by rememberSaveable { mutableStateOf("") }
    var iconKey by rememberSaveable { mutableStateOf(CustomCategoryRules.ICON_KEYS.first()) }
    var error by remember { mutableStateOf<String?>(null) }
    val canSave = name.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Ketuk di luar kartu = tutup.
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            // Mengikuti status bar dan keyboard, jadi kartu selalu terangkat di atas keyboard.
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
                        AddCategoryHeader(iconKey = iconKey)

                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp)
                        ) {
                            CategoryPreview(name = CustomCategoryRules.normalizeName(name), iconKey = iconKey)

                            Spacer(modifier = Modifier.height(18.dp))
                            SectionTitle("Nama kategori")
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = name,
                                onValueChange = {
                                    if (it.length <= CustomCategoryRules.MAX_NAME_LENGTH) name = it
                                    error = null
                                },
                                singleLine = true,
                                placeholder = { Text("Contoh: Kos, Kuliah, Pulsa", color = TextDarkMuted, fontSize = 15.sp) },
                                isError = error != null,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Done
                                ),
                                supportingText = {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = error ?: "Muncul di Tambah, Tinjau, filter, dan Ringkasan",
                                            color = if (error != null) ExpenseRed else TextDarkMuted,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${name.length}/${CustomCategoryRules.MAX_NAME_LENGTH}",
                                            color = TextDarkMuted,
                                            fontSize = 12.sp
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = TextDarkPrimary,
                                    unfocusedTextColor = TextDarkPrimary,
                                    focusedContainerColor = WalleyCardWhite,
                                    unfocusedContainerColor = WalleyCardWhite,
                                    focusedBorderColor = WalleyCyan,
                                    unfocusedBorderColor = WalleyCardBorder,
                                    errorBorderColor = ExpenseRed,
                                    errorContainerColor = WalleyCardWhite,
                                    errorTextColor = TextDarkPrimary
                                ),
                                shape = RoundedCornerShape(14.dp)
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                            SectionTitle("Pilih ikon")
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CustomCategoryRules.ICON_KEYS.chunked(4).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        row.forEach { key ->
                                            IconOption(
                                                iconKey = key,
                                                selected = key == iconKey,
                                                onClick = { iconKey = key },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        }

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
                                border = BorderStroke(1.dp, WalleyCardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextDarkSecondary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Text("Batal", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = { error = onSave(name, iconKey) },
                                enabled = canSave,
                                shape = RoundedCornerShape(14.dp),
                                border = if (isWalleyDark) BorderStroke(1.dp, WalleyCardBorder) else null,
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
                                    painter = painterResource(R.drawable.ic_plus),
                                    contentDescription = null,
                                    tint = if (canSave) WalleyCyan else Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Buat kategori", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCategoryHeader(iconKey: String) {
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
                painter = painterResource(R.drawable.ic_plus),
                contentDescription = null,
                tint = TextDarkPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text("Kategori Baru", color = TextDarkPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Kelompokkan pengeluaran sesuai kebutuhanmu", color = TextDarkMuted, fontSize = 12.sp)
        }
    }
}

/** Pratinjau baris transaksi dengan kategori ini, berubah langsung saat nama dan ikon diganti. */
@Composable
private fun CategoryPreview(name: String, iconKey: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BadgeManualBg)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text("Pratinjau", color = TextDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(IconTileCyan)
            ) {
                Icon(
                    painter = painterResource(customCategoryIconRes(iconKey)),
                    contentDescription = null,
                    tint = IconTileTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name.ifEmpty { "Nama kategori" },
                    color = if (name.isEmpty()) TextDarkMuted else TextDarkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("Kategori buatanmu", color = TextDarkMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
}

/** Satu pilihan ikon: kotak ikon dengan nama singkat di bawahnya. Terpilih = latar cyan dan garis cyan. */
@Composable
private fun IconOption(iconKey: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = customCategoryIconLabel(iconKey)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClickLabel = "Pilih ikon $label", onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) IconTileCyan else BadgeManualBg)
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) WalleyCyan else WalleyCardBorder,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Icon(
                painter = painterResource(customCategoryIconRes(iconKey)),
                contentDescription = label,
                tint = if (selected) WalleyCyan else TextDarkSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            color = if (selected) TextDarkPrimary else TextDarkMuted,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun DeleteCategoryDialog(categoryName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalleyCardWhite,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Icon(
                painter = painterResource(R.drawable.ic_trash),
                contentDescription = null,
                tint = ExpenseRed,
                modifier = Modifier.size(24.dp)
            )
        },
        title = { Text("Hapus kategori $categoryName?", color = TextDarkPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "Transaksi dengan kategori $categoryName akan dipindah ke Lainnya. Transaksinya tidak ikut terhapus.",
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
                Text("Hapus", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextDarkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
