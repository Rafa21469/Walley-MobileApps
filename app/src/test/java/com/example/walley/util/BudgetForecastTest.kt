package com.example.walley.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class BudgetForecastTest {

    private val tz = TimeZone.getTimeZone("Asia/Jakarta")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(tz).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    private fun dec(day: Int, hour: Int = 12) = at(2026, 12, day, hour)
    private fun e(amount: Double, ts: Long) = ExpenseEntry(amount, ts)
    private val olderUser = at(2026, 11, 1)

    private fun compute(
        entries: List<ExpenseEntry>,
        limit: Double = 3_000_000.0,
        now: Long = dec(6, 15),
        first: Long? = olderUser
    ) = BudgetForecast.compute(entries, limit, now, first, tz)

    private val decemberSample = listOf(
        e(530_000.0, dec(2)), e(500_000.0, dec(3)), e(1_000.0, dec(5))
    )

    @Test
    fun decemberSample_projectionAndAllowance() {
        val r = compute(decemberSample)
        assertEquals(ForecastOutlook.PROJECTED_OVER, r.outlook)
        // 1.031.000 + (1.031.000 / 6) x 25
        assertEquals(1_031_000.0 + 1_031_000.0 / 6 * 25, r.projected!!, 0.01)
        assertEquals(1, r.startDay)
        assertEquals(6, r.trackedDays)
        assertEquals(26, r.daysLeft)
        // (3.000.000 - 1.031.000) / 26 = 75.730,7 -> dibulatkan ke bawah ke Rp 100
        assertEquals(75_700.0, r.dailyAllowance!!, 0.0)
        assertEquals(0.0, r.spentToday, 0.0)
        assertEquals(75_700.0, r.remainingToday!!, 0.0)
    }

    @Test
    fun todayAllowanceExceeded_showsAllowanceFromTomorrow() {
        // Contoh dari teman: batas 5 jt, belanja 2,5 jt hari ini (18 Des, 14 hari tersisa).
        val r = compute(listOf(e(2_500_000.0, dec(18, 10))), limit = 5_000_000.0, now = dec(18, 23))
        assertEquals(14, r.daysLeft)
        assertEquals(357_100.0, r.dailyAllowance!!, 0.0)
        assertEquals(-2_142_900.0, r.remainingToday!!, 0.0)
        // Sisa 2,5 jt dibagi 13 hari mulai besok = 192.307 -> 192.300
        assertEquals(192_300.0, r.tomorrowAllowance!!, 0.0)
    }

    @Test
    fun todayAllowanceNotExceeded_noTomorrowAllowance() {
        val r = compute(listOf(e(100_000.0, dec(18, 10))), limit = 5_000_000.0, now = dec(18, 23))
        assertNull(r.tomorrowAllowance)
    }

    @Test
    fun lastDayOfMonth_noTomorrowAllowance() {
        val r = compute(listOf(e(500_000.0, dec(31, 10))), limit = 5_000_000.0, now = dec(31, 23))
        assertEquals(1, r.daysLeft)
        assertNull(r.tomorrowAllowance)
    }

    @Test
    fun categoryUsesItsOwnLimit() {
        val entries = listOf(e(50_000.0, dec(1)), e(50_000.0, dec(3)), e(50_000.0, dec(5)))
        assertEquals(ForecastOutlook.PROJECTED_OVER, compute(entries, limit = 300_000.0).outlook)
        assertEquals(ForecastOutlook.ON_TRACK, compute(entries, limit = 3_000_000.0).outlook)
    }

    @Test
    fun fewerThanFiveDays_noProjection_butAllowanceShown() {
        val r = compute(decemberSample.take(2) + e(1_000.0, dec(3)), now = dec(4))
        assertEquals(ForecastOutlook.INSUFFICIENT_DATA, r.outlook)
        assertNull(r.projected)
        assertNotNull(r.dailyAllowance)
    }

    @Test
    fun fewerThanThreeTransactions_noProjection() {
        val r = compute(listOf(e(100_000.0, dec(1)), e(50_000.0, dec(2))), now = dec(10))
        assertEquals(ForecastOutlook.INSUFFICIENT_DATA, r.outlook)
        assertNull(r.projected)
    }

    @Test
    fun clearOneOff_countedOnce_notMultiplied() {
        // Bayar kos 1,5 juta + jajan rutin 4 x 50 ribu, hari ke-10
        val entries = listOf(
            e(1_500_000.0, dec(1)),
            e(50_000.0, dec(2)), e(50_000.0, dec(4)), e(50_000.0, dec(6)), e(50_000.0, dec(8))
        )
        val r = compute(entries, now = dec(10))
        assertEquals(1, r.oneOffCount)
        assertEquals(1_500_000.0, r.oneOffTotal, 0.0)
        // 1.700.000 + (200.000 / 10) x 21
        assertEquals(2_120_000.0, r.projected!!, 0.01)
        assertEquals(ForecastOutlook.ON_TRACK, r.outlook)
    }

    @Test
    fun largeButNotOutlier_staysRegular_soProjectionIsNotTooLow() {
        // Batas 1 juta: 200 ribu >= 20% batas tetapi < 3 x median (70 ribu) -> tetap dianggap rutin
        val entries = listOf(
            e(60_000.0, dec(1)), e(70_000.0, dec(2)), e(80_000.0, dec(3)), e(200_000.0, dec(4))
        )
        val r = compute(entries, limit = 1_000_000.0, now = dec(10))
        assertEquals(0, r.oneOffCount)
        assertEquals(410_000.0 + 410_000.0 / 10 * 21, r.projected!!, 0.01)
    }

    @Test
    fun tooFewRegularTransactions_noOneOffExclusion() {
        // Hanya 2 transaksi kecil sebagai pola: transaksi besar tidak dikecualikan
        val entries = listOf(
            e(700_000.0, dec(1)), e(800_000.0, dec(2)), e(50_000.0, dec(3)), e(40_000.0, dec(4))
        )
        val r = compute(entries, now = dec(10))
        assertEquals(0, r.oneOffCount)
        assertEquals(ForecastOutlook.PROJECTED_OVER, r.outlook)
    }

    @Test
    fun oneOffs_neverMakeProjectionBelowSpent() {
        val entries = listOf(
            e(2_000_000.0, dec(1)), e(10_000.0, dec(2)), e(10_000.0, dec(3)), e(10_000.0, dec(4))
        )
        val r = compute(entries, now = dec(30))
        assertTrue(r.projected!! >= r.spent)
    }

    @Test
    fun newUserMidMonth_patternStartsAtFirstTransaction() {
        val entries = listOf(e(70_000.0, dec(4)), e(70_000.0, dec(5)), e(70_000.0, dec(6)), e(70_000.0, dec(7)))
        val r = compute(entries, now = dec(10), first = dec(4))
        assertEquals(4, r.startDay)
        assertEquals(7, r.trackedDays)
        // 280.000 + (280.000 / 7) x 21
        assertEquals(1_120_000.0, r.projected!!, 0.01)
    }

    @Test
    fun lastDayOfMonth_allowanceIsWholeRemaining() {
        val entries = listOf(e(400_000.0, dec(5)), e(300_000.0, dec(10)), e(300_000.0, dec(20)))
        val r = compute(entries, now = dec(31))
        assertEquals(1, r.daysLeft)
        assertEquals(2_000_000.0, r.dailyAllowance!!, 0.0)
        assertEquals(1_000_000.0, r.projected!!, 0.01)
    }

    @Test
    fun february_daysInMonthHandled() {
        val feb2027 = BudgetForecast.compute(emptyList(), 3_000_000.0, at(2027, 2, 10), null, tz)
        assertEquals(19, feb2027.daysLeft)
        val feb2028 = BudgetForecast.compute(emptyList(), 3_000_000.0, at(2028, 2, 10), null, tz)
        assertEquals(20, feb2028.daysLeft)
    }

    @Test
    fun allowance_staysTheSame_afterSpendingToday() {
        val before = compute(decemberSample, now = dec(6, 15))
        val after = compute(decemberSample + e(50_000.0, dec(6, 14)), now = dec(6, 15))
        assertEquals(before.dailyAllowance!!, after.dailyAllowance!!, 0.0)
        assertEquals(50_000.0, after.spentToday, 0.0)
        assertEquals(before.remainingToday!! - 50_000.0, after.remainingToday!!, 0.0)
    }

    @Test
    fun overspendingToday_remainingTodayNegative() {
        val r = compute(decemberSample + e(100_000.0, dec(6, 9)))
        assertEquals(75_700.0, r.dailyAllowance!!, 0.0)
        assertEquals(-24_300.0, r.remainingToday!!, 0.0)
    }

    @Test
    fun alreadyOver_noProjection_noAllowance() {
        val r = compute(listOf(e(200_000.0, dec(1)), e(150_000.0, dec(2)), e(10_000.0, dec(3))), limit = 300_000.0)
        assertEquals(ForecastOutlook.ALREADY_OVER, r.outlook)
        assertNull(r.projected)
        assertNull(r.dailyAllowance)
        assertNull(r.remainingToday)
    }

    @Test
    fun undatedEntries_countInSpent_notToday() {
        val r = compute(decemberSample + e(10_000.0, 0L))
        assertEquals(1_041_000.0, r.spent, 0.0)
        assertEquals(0.0, r.spentToday, 0.0)
    }

    @Test
    fun noLimit_returnsNoLimit() {
        val r = compute(decemberSample, limit = 0.0)
        assertEquals(ForecastOutlook.NO_LIMIT, r.outlook)
        assertNull(r.dailyAllowance)
    }

    @Test
    fun outlookThresholds_onTrackAndTight() {
        // Hari ke-10 dari 31, tanpa transaksi besar. Proyeksi = spent x 31/10.
        val onTrack = compute(List(3) { e(250_000.0, dec(it + 1)) }, now = dec(10)) // 2.325.000 = 77,5%
        assertEquals(ForecastOutlook.ON_TRACK, onTrack.outlook)
        val tight = compute(List(3) { e(300_000.0, dec(it + 1)) }, now = dec(10))   // 2.790.000 = 93%
        assertEquals(ForecastOutlook.TIGHT, tight.outlook)
    }

    @Test
    fun displayRounding_toNearestThousand() {
        assertEquals(5_327_000.0, BudgetForecast.roundForDisplay(5_326_833.33), 0.0)
        assertEquals(2_327_000.0, BudgetForecast.roundForDisplay(2_326_833.33), 0.0)
        assertEquals(1_000.0, BudgetForecast.roundForDisplay(500.0), 0.0)
    }
}
