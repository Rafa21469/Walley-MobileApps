package com.example.walley.util

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.floor

/** Satu transaksi pengeluaran bulan berjalan untuk perhitungan proyeksi. */
data class ExpenseEntry(val amount: Double, val timestamp: Long)

/** Kesimpulan proyeksi akhir bulan. */
enum class ForecastOutlook {
    /** Batas 0 / tidak diatur. */
    NO_LIMIT,

    /** Kurang dari [BudgetForecast.MIN_TRACKED_DAYS] hari atau [BudgetForecast.MIN_TRANSACTIONS] transaksi. */
    INSUFFICIENT_DATA,

    /** Proyeksi <= 90% batas. */
    ON_TRACK,

    /** Proyeksi di atas 90% sampai 100% batas. */
    TIGHT,

    /** Proyeksi di atas batas. */
    PROJECTED_OVER,

    /** Pengeluaran sudah mencapai / melebihi batas. */
    ALREADY_OVER
}

data class ForecastResult(
    val spent: Double,
    val limit: Double,
    val outlook: ForecastOutlook,
    /** Perkiraan total di akhir bulan; null jika data belum cukup, sudah melebihi, atau tanpa batas. */
    val projected: Double?,
    /** Transaksi besar tidak rutin yang dihitung sekali (tidak dikalikan ke sisa hari). */
    val oneOffTotal: Double,
    val oneOffCount: Int,
    /** Tanggal mulai pola dihitung (1, atau tanggal transaksi pertama untuk pengguna baru). */
    val startDay: Int,
    /** Jumlah hari pola pengeluaran dihitung (startDay..hari ini). */
    val trackedDays: Int,
    /** Sisa hari termasuk hari ini. */
    val daysLeft: Int,
    /** Jatah harian aman, dihitung dari sisa di awal hari ini; null jika anggaran sudah habis. */
    val dailyAllowance: Double?,
    /** Pengeluaran hari ini. */
    val spentToday: Double,
    /** Sisa jatah hari ini (boleh negatif = terlewati); null jika tanpa jatah. */
    val remainingToday: Double?,
    /**
     * Jatah harian mulai besok, hanya jika jatah hari ini sudah terlewati dan bulan belum habis:
     * sisa anggaran sekarang dibagi sisa hari setelah hari ini. Null jika jatah hari ini belum terlewati.
     */
    val tomorrowAllowance: Double? = null
)

/**
 * Proyeksi pengeluaran akhir bulan dan jatah harian aman. Fungsi murni: tidak membaca atau
 * mengubah data tersimpan. Dipakai untuk total bulanan (acuan batas bulanan) maupun per kategori
 * (acuan batas kategori itu sendiri).
 */
object BudgetForecast {

    const val MIN_TRACKED_DAYS = 5
    const val MIN_TRANSACTIONS = 3

    /** Transaksi >= 20% batas acuan bisa dianggap tidak rutin... */
    const val ONE_OFF_LIMIT_SHARE = 0.20

    /** ...hanya jika juga >= 3x median transaksi rutin... */
    const val ONE_OFF_MEDIAN_MULTIPLIER = 3.0

    /** ...dan masih tersisa minimal sekian transaksi rutin sebagai dasar pola. */
    const val MIN_REGULAR_FOR_ONE_OFF = 3

    private const val ON_TRACK_SHARE = 0.90
    private const val ROUND_TO = 100.0

    /**
     * @param entries pengeluaran bulan berjalan untuk cakupan ini (timestamp <= 0 = tanpa tanggal).
     * @param limit batas acuan (bulanan untuk total, batas kategori untuk kategori).
     * @param firstDataMillis timestamp transaksi pertama pengguna (semua jenis), atau null.
     */
    fun compute(
        entries: List<ExpenseEntry>,
        limit: Double,
        nowMillis: Long,
        firstDataMillis: Long?,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ForecastResult {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)

        val startOfToday = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOfTomorrow = (Calendar.getInstance(timeZone).apply { timeInMillis = startOfToday }
            .also { it.add(Calendar.DAY_OF_MONTH, 1) }).timeInMillis

        val positive = entries.filter { it.amount > 0.0 }
        val spent = positive.sumOf { it.amount }
        val spentToday = positive
            .filter { it.timestamp in startOfToday until startOfTomorrow }
            .sumOf { it.amount }

        // Pengguna baru: pola dihitung sejak transaksi pertamanya jika itu terjadi di bulan ini.
        val startDay = firstDataMillis
            ?.takeIf { it > 0L && it <= nowMillis }
            ?.let { first ->
                val f = Calendar.getInstance(timeZone).apply { timeInMillis = first }
                if (f.get(Calendar.YEAR) == year && f.get(Calendar.MONTH) == month) f.get(Calendar.DAY_OF_MONTH) else 1
            } ?: 1
        val trackedDays = today - startDay + 1
        val daysLeft = daysInMonth - today + 1

        if (limit <= 0.0) {
            return ForecastResult(
                spent, limit, ForecastOutlook.NO_LIMIT, null, 0.0, 0, startDay, trackedDays,
                daysLeft, null, spentToday, null
            )
        }

        // Jatah harian dari sisa di AWAL hari ini: tetap sama sepanjang hari,
        // belanja hari ini hanya mengurangi "sisa jatah hari ini".
        val isOver = (spent / limit).toFloat() >= 1f
        val remainingAtStartOfDay = limit - (spent - spentToday)
        val dailyAllowance = if (isOver || remainingAtStartOfDay <= 0.0) {
            null
        } else {
            floor(remainingAtStartOfDay / daysLeft / ROUND_TO) * ROUND_TO
        }
        val remainingToday = dailyAllowance?.let { it - spentToday }
        // Jatah hari ini sudah terlewati: tampilkan jatah baru untuk hari-hari setelah hari ini.
        val remainingNow = limit - spent
        val tomorrowAllowance = if (remainingToday != null && remainingToday < 0.0 && daysLeft > 1 && remainingNow > 0.0) {
            floor(remainingNow / (daysLeft - 1) / ROUND_TO) * ROUND_TO
        } else {
            null
        }

        val oneOffs = detectOneOffs(positive.map { it.amount }, limit)
        val oneOffTotal = oneOffs.sum()

        val (outlook, projected) = when {
            isOver -> ForecastOutlook.ALREADY_OVER to null
            trackedDays < MIN_TRACKED_DAYS || positive.size < MIN_TRANSACTIONS ->
                ForecastOutlook.INSUFFICIENT_DATA to null
            else -> {
                val dailyRate = (spent - oneOffTotal) / trackedDays
                val p = (spent + dailyRate * (daysInMonth - today)).coerceAtLeast(spent)
                val o = when {
                    p <= limit * ON_TRACK_SHARE -> ForecastOutlook.ON_TRACK
                    p <= limit -> ForecastOutlook.TIGHT
                    else -> ForecastOutlook.PROJECTED_OVER
                }
                o to p
            }
        }

        return ForecastResult(
            spent = spent,
            limit = limit,
            outlook = outlook,
            projected = projected,
            oneOffTotal = if (projected != null) oneOffTotal else 0.0,
            oneOffCount = if (projected != null) oneOffs.size else 0,
            startDay = startDay,
            trackedDays = trackedDays,
            daysLeft = daysLeft,
            dailyAllowance = dailyAllowance,
            spentToday = spentToday,
            remainingToday = remainingToday,
            tomorrowAllowance = tomorrowAllowance
        )
    }

    /**
     * Transaksi besar tidak rutin: >= 20% batas acuan DAN >= 3x median transaksi rutin,
     * dengan syarat masih ada minimal 3 transaksi rutin. Jika syarat tidak terpenuhi,
     * semua transaksi dianggap rutin (proyeksi tidak dibuat terlalu rendah).
     */
    internal fun detectOneOffs(amounts: List<Double>, limit: Double): List<Double> {
        val threshold = limit * ONE_OFF_LIMIT_SHARE
        val regular = amounts.filter { it < threshold }
        if (regular.size < MIN_REGULAR_FOR_ONE_OFF) return emptyList()
        val median = median(regular)
        return amounts.filter { it >= threshold && it >= median * ONE_OFF_MEDIAN_MULTIPLIER }
    }

    /** Angka perkiraan ditampilkan dibulatkan ke Rp 1.000 agar tidak terkesan pasti sampai rupiah. */
    fun roundForDisplay(value: Double): Double = Math.round(value / 1_000.0) * 1_000.0

    private fun median(values: List<Double>): Double {
        val s = values.sorted()
        val mid = s.size / 2
        return if (s.size % 2 == 1) s[mid] else (s[mid - 1] + s[mid]) / 2.0
    }
}
