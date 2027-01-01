package com.example.walley.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance

// Nilai tetap mode terang (dipakai untuk membangun LightColorScheme di Theme.kt).
val LightBackgroundFixed = Color(0xFFF8FAFC)
val LightCardFixed = Color(0xFFFFFFFF)
val LightBorderFixed = Color(0xFFE2E8F0)
val LightBadgeFixed = Color(0xFFF1F5F9)

// Nilai tetap mode gelap (dipakai untuk membangun DarkColorScheme di Theme.kt).
// Palet monokrom "premium": latar hampir hitam, kartu abu arang, teks putih ke abu-abu.
val DarkBackgroundFixed = Color(0xFF0A0A0B)
val DarkCardFixed = Color(0xFF17171A)
val DarkBorderFixed = Color(0xFF2A2A2F)
val DarkBadgeFixed = Color(0xFF232327)
val DarkTextSecondaryFixed = Color(0xFFA1A1AA)
val DarkTextMutedFixed = Color(0xFF71717A)

/** Kartu utama (hero) di mode gelap: gradasi diagonal abu terang ke hitam. */
private val DarkHeroGradient = listOf(Color(0xFF3A3A40), Color(0xFF1C1C20), Color(0xFF0E0E10))

/**
 * Teks gelap yang TIDAK ikut tema. Pakai ini untuk teks/ikon di atas latar yang selalu terang
 * (misalnya tombol kuning lime atau tile pastel), supaya tetap terbaca di mode gelap.
 */
val InkFixed = Color(0xFF0F172A)

/** True bila tema yang sedang aktif adalah tema gelap (dibaca dari warna latar tema). */
val isWalleyDark: Boolean
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

// Warna kartu, latar, dan teks yang mengikuti tema terang/gelap.
// Namanya dipertahankan agar semua layar lama otomatis ikut tema tanpa diubah satu per satu.
val WalleyLightBackground: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.background

val WalleyCardWhite: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.surface

val WalleyCardBorder: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.outlineVariant

// Dark Navy Header & Main Buttons
/** Navy asli, tidak ikut tema (untuk tempat yang memang harus navy di kedua tema). */
val WalleyNavyFixed = Color(0xFF091731)

/** Tombol utama dan aksen gelap: navy di mode terang, abu arang di mode gelap. */
val WalleyDarkNavy: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color(0xFF2A2A2F) else WalleyNavyFixed

/** Latar kartu utama (hero): navy polos di mode terang, gradasi hitam-abu di mode gelap. */
val WalleyHeroBrush: Brush
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Brush.linearGradient(DarkHeroGradient) else SolidColor(WalleyNavyFixed)

/** Garis tepi tipis kartu hero; hanya terlihat di mode gelap supaya kartu tidak tenggelam. */
val WalleyHeroBorder: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color.White.copy(alpha = 0.10f) else Color.Transparent

/** Jalur progress dan garis pemisah di dalam kartu hero. */
val WalleyHeroTrack: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color.White.copy(alpha = 0.12f) else Color(0xFF1E2D42)
val WalleyHeaderCard = Color(0xFF0D1F36)

// Accents
val WalleyCyan = Color(0xFF00BCD4)
val WalleyLimeYellow = Color(0xFFC9FB02)
val WalleyLimeText = Color(0xFF1E3A00)

// Tags & Badges
val BadgeAutoBg = Color(0xFFD4E157)
val BadgeAutoText = Color(0xFF1E3A00)

val BadgeManualBg: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) DarkBadgeFixed else LightBadgeFixed
val BadgeManualText = Color(0xFF475569)

val BadgeReviewBg = Color(0xFFFFFBEB)
val BadgeReviewText = Color(0xFFB45309)

// Text Colors (mengikuti tema)
val TextDarkPrimary: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onSurface

val TextDarkSecondary: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onSurfaceVariant

val TextDarkMuted: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) DarkTextMutedFixed else Color(0xFF94A3B8)

val TextLightPrimary = Color(0xFFFFFFFF)
val TextLightSecondary = Color(0xFF94A3B8)

// Income & Expense
val IncomeCyan = Color(0xFF00BCD4)
/** Merah asli untuk latar tombol berteks putih (kontras tetap cukup di kedua tema). */
val ExpenseRedFixed = Color(0xFFDC2626)

/** Merah untuk teks, ikon, dan bar: lebih lembut (salmon) di mode gelap supaya tidak terasa keras di latar hitam. */
val ExpenseRed: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color(0xFFF87171) else ExpenseRedFixed

/** Tombol kapsul sekunder (Ubah batas, Atur batas anggaran): cyan lembut di mode terang, abu netral di mode gelap. */
val SoftButtonBg: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color.White.copy(alpha = 0.06f) else WalleyCyan.copy(alpha = 0.08f)

val SoftButtonBorder: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) DarkBorderFixed else WalleyCyan.copy(alpha = 0.25f)

val SoftButtonIcon: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color(0xFFE4E4E7) else WalleyCyan

/** Latar tile ikon bernuansa cyan: pastel di mode terang, cyan transparan di mode gelap. */
val IconTileCyan: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color(0xFF26262B) else Color(0xFFE0F7FA)

/** Warna ikon di atas [IconTileCyan]: cyan di mode terang, putih lembut di mode gelap (monokrom). */
val IconTileTint: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color(0xFFE4E4E7) else WalleyCyan

/** Latar halaman "Pilih Kategori" dan kotak kelompok di dalamnya. */
val CategoryPageBg: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) DarkBackgroundFixed else LightCardFixed

val CategoryGroupBg: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) DarkCardFixed else LightBackgroundFixed

/** Kotak tombol "Semua" di pemilih kategori: navy di mode terang, cyan gelap di mode gelap. */
val MoreTileFill: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color(0xFF0E3A44) else WalleyNavyFixed

val OnMoreTileFill: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) WalleyCyan else Color.White

/** Pesan kesalahan di atas kartu hero yang selalu gelap. */
val ErrorOnHero = Color(0xFFFCA5A5)

/** Tombol tambah (FAB): lime di mode terang, putih di mode gelap supaya tidak bersaing dengan aksen cyan. */
val FabFill: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color(0xFFF4F4F5) else WalleyLimeYellow

/** Latar pilihan yang sedang aktif (tombol jenis, chip kategori): navy di mode terang, putih di mode gelap. */
val SelectedFill: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) Color(0xFFF4F4F5) else WalleyNavyFixed

/** Teks di atas [SelectedFill]. */
val OnSelectedFill: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) InkFixed else Color.White
