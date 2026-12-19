package com.example.walley.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Nilai tetap mode terang (dipakai untuk membangun LightColorScheme di Theme.kt).
val LightBackgroundFixed = Color(0xFFF8FAFC)
val LightCardFixed = Color(0xFFFFFFFF)
val LightBorderFixed = Color(0xFFE2E8F0)
val LightBadgeFixed = Color(0xFFF1F5F9)

// Nilai tetap mode gelap (dipakai untuk membangun DarkColorScheme di Theme.kt).
val DarkBackgroundFixed = Color(0xFF070E17)
val DarkCardFixed = Color(0xFF162A45)
val DarkBorderFixed = Color(0xFF2B476E)
val DarkBadgeFixed = Color(0xFF1F3657)
val DarkTextSecondaryFixed = Color(0xFFB4C2D6)
val DarkTextMutedFixed = Color(0xFF8395AE)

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
val WalleyDarkNavy = Color(0xFF091731)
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
val ExpenseRed = Color(0xFFDC2626)

/** Latar tile ikon bernuansa cyan: pastel di mode terang, cyan transparan di mode gelap. */
val IconTileCyan: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) WalleyCyan.copy(alpha = 0.16f) else Color(0xFFE0F7FA)

/** Latar pilihan yang sedang aktif (tombol jenis, chip kategori): navy di mode terang, cyan di mode gelap. */
val SelectedFill: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) WalleyCyan else WalleyDarkNavy

/** Teks di atas [SelectedFill]. */
val OnSelectedFill: Color
    @Composable @ReadOnlyComposable
    get() = if (isWalleyDark) InkFixed else Color.White
