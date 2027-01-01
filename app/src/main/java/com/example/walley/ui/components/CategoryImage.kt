package com.example.walley.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.walley.R
import com.example.walley.model.CustomCategory
import com.example.walley.ui.theme.IconTileCyan

// Ilustrasi kategori (res/drawable-nodpi/cat_*.webp) diolah dari Microsoft Fluent Emoji (lisensi MIT)
// dan diwarnai ulang ke palet Walley. Gambar ini berwarna sendiri, jadi tampilkan tanpa tint.

/** Ilustrasi untuk kunci ikon kategori buatan pengguna. */
@DrawableRes
fun customCategoryIconRes(iconKey: String): Int = when (iconKey) {
    "home" -> R.drawable.cat_kos
    "smartphone" -> R.drawable.cat_pulsa
    "book" -> R.drawable.cat_kuliah
    "heart" -> R.drawable.cat_kesehatan
    "zap" -> R.drawable.cat_listrik
    "gift" -> R.drawable.cat_hadiah
    "wallet" -> R.drawable.cat_tagihan
    else -> R.drawable.cat_lainnya
}

/** Ilustrasi kategori apa pun; nama yang tidak dikenal memakai gambar "Lainnya". */
@DrawableRes
fun categoryIconRes(categoryName: String, custom: List<CustomCategory>): Int {
    val name = categoryName.trim()
    custom.firstOrNull { it.name.equals(name, ignoreCase = true) }
        ?.let { return customCategoryIconRes(it.iconKey) }
    return when (name.lowercase()) {
        "kos" -> R.drawable.cat_kos
        "listrik" -> R.drawable.cat_listrik
        "internet" -> R.drawable.cat_internet
        "pulsa" -> R.drawable.cat_pulsa
        "kuliah" -> R.drawable.cat_kuliah
        "kesehatan" -> R.drawable.cat_kesehatan
        "pakaian" -> R.drawable.cat_pakaian
        "perawatan" -> R.drawable.cat_perawatan
        "nongkrong" -> R.drawable.cat_nongkrong
        "liburan" -> R.drawable.cat_liburan
        "donasi" -> R.drawable.cat_donasi
        "gaji" -> R.drawable.cat_gaji
        "uang saku" -> R.drawable.cat_uang_saku
        "hadiah" -> R.drawable.cat_hadiah
        else -> when {
            name.contains("Makan", ignoreCase = true) || name.contains("Minum", ignoreCase = true) -> R.drawable.cat_makan
            name.contains("Transport", ignoreCase = true) -> R.drawable.cat_transport
            name.contains("Belanja", ignoreCase = true) -> R.drawable.cat_belanja
            name.contains("Hiburan", ignoreCase = true) -> R.drawable.cat_hiburan
            name.contains("Pemasukan", ignoreCase = true) -> R.drawable.cat_pemasukan
            else -> R.drawable.cat_lainnya
        }
    }
}

/** Ilustrasi kategori tanpa kotak. [contentDescription] null jika namanya sudah tertulis di sebelahnya. */
@Composable
fun CategoryImage(@DrawableRes iconRes: Int, contentDescription: String?, size: Dp, modifier: Modifier = Modifier) {
    Image(
        bitmap = ImageBitmap.imageResource(iconRes),
        contentDescription = contentDescription,
        // Gambar 192px ditampilkan kecil; Medium menjaga tepinya tetap halus.
        filterQuality = FilterQuality.Medium,
        modifier = modifier.size(size)
    )
}

/** Ilustrasi kategori di dalam kotak pucat, dipakai di daftar transaksi dan anggaran. */
@Composable
fun CategoryTile(
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    cornerRadius: Dp = 12.dp,
    imageSize: Dp = 28.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .background(IconTileCyan, RoundedCornerShape(cornerRadius))
    ) {
        CategoryImage(iconRes, contentDescription, imageSize)
    }
}
