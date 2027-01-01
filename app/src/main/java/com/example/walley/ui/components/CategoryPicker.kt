package com.example.walley.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.walley.R
import com.example.walley.model.CustomCategory
import com.example.walley.model.CustomCategoryRules
import com.example.walley.ui.theme.BadgeManualBg
import com.example.walley.ui.theme.CategoryGroupBg
import com.example.walley.ui.theme.CategoryPageBg
import com.example.walley.ui.theme.MoreTileFill
import com.example.walley.ui.theme.OnMoreTileFill
import com.example.walley.ui.theme.ExpenseRed
import com.example.walley.ui.theme.ExpenseRedFixed
import com.example.walley.ui.theme.IconTileCyan
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyCyan
import com.example.walley.ui.theme.WalleyDarkNavy
import com.example.walley.ui.theme.WalleyHeroBrush
import com.example.walley.util.CategoryPicks
import com.example.walley.ui.theme.isWalleyDark

/** Jumlah kolom pemilih kategori. */
private const val PICKER_COLUMNS = 4

/**
 * Pilihan kategori di Tambah dan Tinjau transaksi: beberapa kategori cepat sesuai jenis transaksi
 * dan tombol "Semua" yang membuka halaman [CategoryPickerDialog].
 * [usage] = jumlah transaksi per nama kategori, dipakai untuk mendahulukan yang sering dicatat.
 */
@Composable
fun CategoryPicker(
    selectedCategory: String,
    onSelect: (String) -> Unit,
    isIncome: Boolean,
    usage: Map<String, Int>,
    customCategories: List<CustomCategory>,
    onAddCategory: (name: String, iconKey: String) -> Result<CustomCategory>,
    onDeleteCategory: (CustomCategory) -> Unit
) {
    // rememberSaveable: halaman dan dialog tetap ada saat layar dibuat ulang (ganti tema atau putar layar).
    var showAll by rememberSaveable { mutableStateOf(false) }

    val quick = remember(selectedCategory, isIncome, usage, customCategories) {
        CategoryPicks.quick(
            selected = selectedCategory,
            isIncome = isIncome,
            usage = usage,
            custom = customCategories,
            slots = if (isIncome) PICKER_COLUMNS - 1 else PICKER_COLUMNS * 2 - 1
        )
    }

    // null = tombol "Semua" di posisi terakhir.
    CategoryGrid(items = quick + listOf<String?>(null)) { name ->
        if (name == null) {
            CategoryCell(
                label = "Semua",
                iconRes = R.drawable.ic_layout_grid,
                isIllustration = false,
                selected = null,
                onClick = { showAll = true }
            )
        } else {
            CategoryCell(
                label = name,
                iconRes = categoryIconRes(name, customCategories),
                selected = selectedCategory.equals(name, ignoreCase = true),
                onClick = { onSelect(name) }
            )
        }
    }

    if (showAll) {
        CategoryPickerDialog(
            selectedCategory = selectedCategory,
            isIncome = isIncome,
            usage = usage,
            customCategories = customCategories,
            onSelect = {
                onSelect(it)
                showAll = false
            },
            onDismiss = { showAll = false },
            onAddCategory = onAddCategory,
            onDeleteCategory = { category ->
                if (selectedCategory.equals(category.name, ignoreCase = true)) {
                    onSelect(if (isIncome) CustomCategoryRules.INCOME else CustomCategoryRules.OTHER)
                }
                onDeleteCategory(category)
            }
        )
    }
}

/** Halaman penuh "Pilih Kategori": sering dipakai, kategori bawaan sesuai jenis, lalu buatan pengguna. */
@Composable
private fun CategoryPickerDialog(
    selectedCategory: String,
    isIncome: Boolean,
    usage: Map<String, Int>,
    customCategories: List<CustomCategory>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    onAddCategory: (name: String, iconKey: String) -> Result<CustomCategory>,
    onDeleteCategory: (CustomCategory) -> Unit
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CustomCategory?>(null) }
    val frequent = CategoryPicks.frequent(isIncome, usage, customCategories, PICKER_COLUMNS)
    val builtIn = CustomCategoryRules.builtInFor(isIncome, customCategories).map { it.name }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        // Header selalu gelap, jadi ikon status bar dibuat terang.
        val view = LocalView.current
        LaunchedEffect(view) {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CategoryPageBg)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WalleyHeroBrush)
                    .statusBarsPadding()
                    .height(56.dp)
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(WalleyIcons.ChevronLeft, contentDescription = "Kembali", tint = Color.White)
                }
                Text("Pilih Kategori", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                if (frequent.isNotEmpty()) {
                    CategoryGroup("Sering dipakai", frequent, selectedCategory, customCategories, onSelect)
                }
                CategoryGroup(
                    if (isIncome) "Pemasukan" else "Pengeluaran",
                    builtIn,
                    selectedCategory,
                    customCategories,
                    onSelect
                )
                if (customCategories.isNotEmpty()) {
                    CategoryGroup(
                        "Buatanmu",
                        customCategories.map { it.name },
                        selectedCategory,
                        customCategories,
                        onSelect,
                        onDelete = { name -> pendingDelete = customCategories.firstOrNull { it.name == name } }
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            Button(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(52.dp)
            ) {
                Text("Buat kategori sendiri", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddDialog) {
        AddCategoryDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, icon ->
                val result = onAddCategory(name, icon)
                result.onSuccess {
                    showAddDialog = false
                    onSelect(it.name)
                }
                result.exceptionOrNull()?.message
            }
        )
    }

    pendingDelete?.let { category ->
        DeleteCategoryDialog(
            categoryName = category.name,
            onConfirm = {
                onDeleteCategory(category)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

/** Satu kelompok: judul, lalu kotak besar berisi kategori. */
@Composable
private fun CategoryGroup(
    title: String,
    names: List<String>,
    selectedCategory: String,
    customCategories: List<CustomCategory>,
    onSelect: (String) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    Spacer(modifier = Modifier.height(20.dp))
    Text(title, color = TextDarkPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(10.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(CategoryGroupBg, RoundedCornerShape(22.dp))
            .border(1.dp, WalleyCardBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 6.dp, vertical = 14.dp)
    ) {
        CategoryGrid(items = names) { name ->
            CategoryCell(
                label = name,
                iconRes = categoryIconRes(name, customCategories),
                selected = selectedCategory.equals(name, ignoreCase = true),
                onClick = { onSelect(name) },
                onDelete = onDelete?.let { { it(name) } }
            )
        }
    }
}

/** Susunan [PICKER_COLUMNS] kolom; baris terakhir yang tidak penuh tetap rata dengan kolom di atasnya. */
@Composable
private fun <T> CategoryGrid(items: List<T>, cell: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.chunked(PICKER_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { item -> Box(modifier = Modifier.weight(1f)) { cell(item) } }
                repeat(PICKER_COLUMNS - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

/** Kotak ikon dengan nama di bawahnya. [selected] null = tombol biasa, bukan pilihan. */
@Composable
private fun CategoryCell(
    label: String,
    @DrawableRes iconRes: Int,
    selected: Boolean?,
    onClick: () -> Unit,
    isIllustration: Boolean = true,
    onDelete: (() -> Unit)? = null
) {
    val isSelected = selected == true
    Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                // Sudut kecil: sudut besar memotong ujung nama yang selebar kolom.
                .clip(RoundedCornerShape(6.dp))
                .then(
                    if (selected == null) Modifier.clickable(role = Role.Button, onClick = onClick)
                    else Modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
                )
                .padding(horizontal = 1.dp, vertical = 3.dp)
        ) {
            // Tempat garis pilihan selalu disediakan supaya ikon tidak bergeser saat dipilih.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(62.dp)
                    .border(2.dp, if (isSelected) WalleyCyan else Color.Transparent, RoundedCornerShape(21.dp))
            ) {
                if (isIllustration) {
                    CategoryTile(iconRes, contentDescription = null, size = 54.dp, cornerRadius = 17.dp, imageSize = 36.dp)
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .background(MoreTileFill, RoundedCornerShape(17.dp))
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = OnMoreTileFill,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            // Nama satu kata mengecil jika tidak muat, jadi tidak terpotong di tengah kata.
            BasicText(
                text = label,
                style = TextStyle(
                    color = TextDarkPrimary,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 15.sp
                ),
                softWrap = label.contains(' '),
                maxLines = if (label.contains(' ')) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 12.sp, stepSize = 0.5.sp)
            )
        }
        if (onDelete != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onDelete)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .background(WalleyCardWhite, CircleShape)
                        .border(1.dp, WalleyCardBorder, CircleShape)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Hapus kategori $label",
                        tint = TextDarkSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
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
                                placeholder = { Text("Contoh: Arisan, Parkir, Bayi", color = TextDarkMuted, fontSize = 15.sp) },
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
            CategoryTile(customCategoryIconRes(iconKey), contentDescription = null)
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
            CategoryImage(customCategoryIconRes(iconKey), contentDescription = null, size = 32.dp)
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
