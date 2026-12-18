package com.example.walley.model

/**
 * Kategori pengeluaran yang dibuat pengguna sendiri (misalnya "Kos" atau "Kuliah").
 * [iconKey] menunjuk salah satu ikon di [CustomCategoryRules.ICON_KEYS]; ikon digambar oleh UI.
 * Kategori kustom tidak punya batas anggaran (batas hanya untuk kategori bawaan).
 */
data class CustomCategory(
    val id: String,
    val name: String,
    val iconKey: String
) {
    fun toCategory(): Category = Category(id = id, name = name, iconName = iconKey, colorHex = "#64748B")
}

/** Aturan kategori kustom. Fungsi murni supaya bisa diuji tanpa Android. */
object CustomCategoryRules {
    const val ID_PREFIX = "custom_"
    const val MAX_NAME_LENGTH = 20
    const val MAX_CUSTOM_CATEGORIES = 12
    const val OTHER = "Lainnya"
    const val OTHER_ID = "cat_6"
    const val INCOME = "Pemasukan"

    /** Kunci ikon yang bisa dipilih, urutan = urutan tampilan di dialog. */
    val ICON_KEYS = listOf("home", "smartphone", "book", "heart", "zap", "gift", "wallet", "grid")
    const val DEFAULT_ICON = "grid"

    /** Merapikan nama: spasi di awal/akhir dibuang dan spasi ganda dijadikan satu. */
    fun normalizeName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    /**
     * Mengembalikan pesan kesalahan untuk nama [raw], atau null jika nama boleh dipakai.
     * Nama tidak boleh kosong, terlalu panjang, atau sama (tanpa membedakan huruf besar/kecil)
     * dengan kategori bawaan maupun kategori kustom lain.
     */
    fun validateName(raw: String, existing: List<CustomCategory>): String? {
        val name = normalizeName(raw)
        return when {
            name.isEmpty() -> "Nama kategori belum diisi"
            name.length > MAX_NAME_LENGTH -> "Nama maksimal $MAX_NAME_LENGTH karakter"
            Category.DEFAULT_CATEGORIES.any { it.name.equals(name, ignoreCase = true) } ->
                "Kategori \"$name\" sudah ada"
            existing.any { it.name.equals(name, ignoreCase = true) } -> "Kategori \"$name\" sudah ada"
            existing.size >= MAX_CUSTOM_CATEGORIES -> "Maksimal $MAX_CUSTOM_CATEGORIES kategori buatan sendiri"
            else -> null
        }
    }

    /**
     * Daftar kategori untuk pilihan di layar: kategori pengeluaran bawaan, lalu kategori kustom,
     * lalu "Pemasukan" dan "Lainnya" di akhir (sama seperti urutan sebelumnya).
     */
    fun allCategories(custom: List<CustomCategory>): List<Category> {
        val defaults = Category.DEFAULT_CATEGORIES
        val tail = defaults.filter { it.name == OTHER || it.isIncome }
        val head = defaults - tail.toSet()
        return head + custom.map { it.toCategory() } + tail
    }

    /** Id kategori untuk [name] (bawaan atau kustom); tidak dikenal = "Lainnya". */
    fun resolveId(name: String, custom: List<CustomCategory>): String =
        allCategories(custom).firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.id ?: OTHER_ID
}

/** Tindakan untuk kategori kustom saat akun Google mulai sinkron (sama seperti batas anggaran). */
sealed interface CategorySyncAction {
    data class UseCloud(val categories: List<CustomCategory>) : CategorySyncAction
    data class PushLocal(val categories: List<CustomCategory>) : CategorySyncAction
    data object KeepEmpty : CategorySyncAction
}

/**
 * Cloud ada = cloud dipakai. Cloud belum ada dan HP punya kategori milik akun yang sama = kirim ke cloud.
 * Selain itu tetap kosong (kategori mode lokal atau akun lain tidak dibawa).
 */
fun decideCategorySync(
    uid: String,
    cloud: List<CustomCategory>?,
    local: List<CustomCategory>,
    localOwner: String?
): CategorySyncAction = when {
    cloud != null -> CategorySyncAction.UseCloud(cloud)
    localOwner == uid && local.isNotEmpty() -> CategorySyncAction.PushLocal(local)
    else -> CategorySyncAction.KeepEmpty
}
