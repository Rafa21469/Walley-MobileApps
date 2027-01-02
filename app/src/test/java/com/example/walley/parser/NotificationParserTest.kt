package com.example.walley.parser

import com.example.walley.model.TransactionType
import org.junit.Assert.*
import org.junit.Test

class NotificationParserTest {

    // ===== GoPay =====
    @Test
    fun testGopayIncomeAndExpenseFormats() {
        // 1. GoPay Rp 1 masuk
        val r1 = NotificationParserEngine.parseNotification(
            "com.gojek.gopay",
            "Saldo GoPay masuk!",
            "Kamu menerima Rp1 dari Budi."
        )
        assertNotNull(r1)
        assertEquals(1.0, r1!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, r1.type)
        assertEquals("Transfer dari Budi", r1.merchant)
        assertEquals("Pemasukan", r1.suggestedCategoryName)

        // 2. GoPay saldo bertambah + sisa saldo tidak ikut terambil
        val r2 = NotificationParserEngine.parseNotification(
            "com.gojek.gopay",
            "GoPay",
            "Yeay! Saldo GoPay bertambah Rp50.000 dari transfer sesama GoPay oleh Budi Santoso. Cek riwayat untuk detailnya."
        )
        assertNotNull(r2)
        assertEquals(50000.0, r2!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, r2.type)
        assertEquals("Transfer dari Budi Santoso", r2.merchant)

        // 3. GoPay pengirim di awal
        val r3 = NotificationParserEngine.parseNotification(
            "com.gojek.gopay",
            "GoPay",
            "Rafa baru saja mengirim Rp1 ke GoPay kamu"
        )
        assertNotNull(r3)
        assertEquals(1.0, r3!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, r3.type)
        assertEquals("Transfer dari Rafa", r3.merchant)

        // 4. GoPay pengeluaran + sisa saldo
        val r4 = NotificationParserEngine.parseNotification(
            "com.gojek.app",
            "Transaksi Berhasil!",
            "Pembayaran GoRide sebesar Rp18.500 ke Driver berhasil. Sisa saldo GoPay kamu Rp125.000."
        )
        assertNotNull(r4)
        assertEquals(18500.0, r4!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, r4.type)
        assertEquals("Transport", r4.suggestedCategoryName)

        // 5. GoPay format lama
        val r5 = GopayParser().parse("GoPay", "GoPay Rp 15.000 terpakai untuk GoRide")
        assertNotNull(r5)
        assertEquals(15000.0, r5!!.amount, 0.01)
        assertEquals("GoRide", r5.merchant)
        assertEquals(TransactionType.EXPENSE, r5.type)
    }

    // ===== DANA =====
    @Test
    fun testDanaIncomeAndExpenseFormats() {
        val inc = NotificationParserEngine.parseNotification(
            "id.dana",
            "DANA",
            "Berhasil! Kamu menerima uang Rp150.000 dari Arief Rahman. Saldo DANA kamu sekarang Rp320.000."
        )
        assertNotNull(inc)
        assertEquals(150000.0, inc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, inc.type)
        assertEquals("Transfer dari Arief Rahman", inc.merchant)

        val exp = NotificationParserEngine.parseNotification(
            "id.dana",
            "DANA",
            "Pembayaran berhasil sebesar Rp45.000 ke merchant Indomaret via DANA QRIS. Sisa saldo: Rp275.000."
        )
        assertNotNull(exp)
        assertEquals(45000.0, exp!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, exp.type)
        assertEquals("Indomaret", exp.merchant)
        assertEquals("Belanja", exp.suggestedCategoryName)

        val expClassic = DanaParser().parse("DANA", "Pembayaran Rp 24.000 ke Kopi Janji Jiwa berhasil")
        assertNotNull(expClassic)
        assertEquals(24000.0, expClassic!!.amount, 0.01)
        assertEquals("Kopi Janji Jiwa", expClassic.merchant)
        assertEquals("Makan & Minum", expClassic.suggestedCategoryName)
    }

    @Test
    fun testDanaPackagesStillRecognized() {
        listOf("id.dana", "com.dana", "ID.DANA", "id.dana.business").forEach { pkg ->
            assertEquals("Paket $pkg harus dikenali sebagai DANA", "dana", NotificationParserEngine.findAppRule(pkg)?.id)
        }
    }

    @Test
    fun testDanamonNotRecognizedAsDana() {
        listOf("id.co.danamon.dbankpro", "com.danamon.mobile", "id.co.danamon").forEach { pkg ->
            assertNotEquals("Paket $pkg tidak boleh dikenali sebagai DANA", "dana", NotificationParserEngine.findAppRule(pkg)?.id)
        }

        // Notifikasi bergaya DANA dari paket Danamon tidak boleh menjadi transaksi.
        val fromDanamon = NotificationParserEngine.parseNotification(
            "id.co.danamon.dbankpro",
            "Danamon",
            "Pembayaran berhasil sebesar Rp45.000 ke merchant Indomaret. Sisa saldo: Rp275.000."
        )
        assertNull(fromDanamon)
    }

    // ===== OVO =====
    @Test
    fun testOvoIncomeAndExpenseFormats() {
        val inc = NotificationParserEngine.parseNotification(
            "ovo.id",
            "OVO",
            "Top Up OVO Cash sebesar Rp100.000 melalui BCA Mobile berhasil. Saldo OVO Cash kamu saat ini Rp450.000."
        )
        assertNotNull(inc)
        assertEquals(100000.0, inc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, inc.type)
        assertEquals("Top Up dari BCA Mobile", inc.merchant)

        val exp = NotificationParserEngine.parseNotification(
            "ovo.id",
            "OVO",
            "Transaksi Berhasil! Pembayaran GrabFood senilai Rp65.000 menggunakan OVO Cash telah diproses."
        )
        assertNotNull(exp)
        assertEquals(65000.0, exp!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, exp.type)
        assertEquals("GrabFood", exp.merchant)
        assertEquals("Makan & Minum", exp.suggestedCategoryName)
    }

    // ===== ShopeePay =====
    @Test
    fun testShopeePayIncomeAndExpenseFormats() {
        val inc = NotificationParserEngine.parseNotification(
            "com.shopeepay.id",
            "ShopeePay",
            "Pengembalian Dana (Refund) sebesar Rp75.000 untuk pesanan #240310ABC telah masuk ke ShopeePay kamu."
        )
        assertNotNull(inc)
        assertEquals(75000.0, inc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, inc.type)
        assertEquals("Refund ShopeePay", inc.merchant)

        val exp = NotificationParserEngine.parseNotification(
            "com.shopee.id",
            "ShopeePay",
            "Kamu telah membayar pesanan Shopee sebesar Rp112.500 menggunakan ShopeePay. Saldo tersisa: Rp88.000."
        )
        assertNotNull(exp)
        assertEquals(112500.0, exp!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, exp.type)
        assertEquals("Belanja", exp.suggestedCategoryName)
    }

    // ===== BCA mobile & myBCA =====
    @Test
    fun testBcaMobileAndMyBcaFormats() {
        val mutasiCr = NotificationParserEngine.parseNotification(
            "com.bca",
            "m-BCA",
            "Mutasi CR 06/12 14:20:05 TRSF E-BANKING /BY. SITI NURHALIZA Rp500.000,00 Saldo Rp4.250.000,00"
        )
        assertNotNull(mutasiCr)
        assertEquals(500000.0, mutasiCr!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, mutasiCr.type)
        assertEquals("Transfer dari SITI NURHALIZA", mutasiCr.merchant)

        val mutasiDb = NotificationParserEngine.parseNotification(
            "com.bca.mybca.omni.android",
            "myBCA",
            "Mutasi DB 06/12 15:00:12 TRANSFER M-BCA KE 1234567890 ANDI Rp150.000,00 Saldo Rp4.100.000,00"
        )
        assertNotNull(mutasiDb)
        assertEquals(150000.0, mutasiDb!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, mutasiDb.type)
        assertEquals("Transfer ke ANDI", mutasiDb.merchant)

        val qris = BcaParser().parse("BCA Mobile", "QRIS Rp 45.500 ke INDOMARET DEMANGAN")
        assertNotNull(qris)
        assertEquals(45500.0, qris!!.amount, 0.01)
        assertEquals("INDOMARET DEMANGAN", qris.merchant)
        assertEquals(TransactionType.EXPENSE, qris.type)
    }

    // ===== Livin' by Mandiri =====
    @Test
    fun testMandiriLivinFormats() {
        val inc = NotificationParserEngine.parseNotification(
            "id.bmri.livin",
            "Livin' by Mandiri",
            "Trx Berhasil: Diterima transfer via BI-FAST dari PT MAKMUR JAYA sebesar Rp2.500.000,00 pada 06/12/2026 10:15:20. Saldo: Rp10.500.000,00."
        )
        assertNotNull(inc)
        assertEquals(2500000.0, inc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, inc.type)
        assertEquals("Transfer dari PT MAKMUR JAYA", inc.merchant)

        val exp = NotificationParserEngine.parseNotification(
            "id.bmri.livin",
            "Livin' by Mandiri",
            "Trx Berhasil: QRIS Payment ke KOPI KENANGAN sebesar Rp24.000,00 pada 06/12/2026 12:30:10. Ref: MTI12345678."
        )
        assertNotNull(exp)
        assertEquals(24000.0, exp!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, exp.type)
        assertEquals("KOPI KENANGAN", exp.merchant)
        assertEquals("Makan & Minum", exp.suggestedCategoryName)

        // Format push notification asli Livin' by Mandiri (didebit / dikredit)
        val livinDebit = NotificationParserEngine.parseNotification(
            "id.bmri.livin",
            "Ini Dia Transaksi Terbaru Anda",
            "Dana Rp 20.000,00 didebit dari rek. ****1234. Login ke Livin' by Mandiri untuk cek Mutasi Transaksi."
        )
        assertNotNull(livinDebit)
        assertEquals(20000.0, livinDebit!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, livinDebit.type)
        assertEquals("Transaksi Livin' by Mandiri", livinDebit.merchant)

        val livinCredit = NotificationParserEngine.parseNotification(
            "id.bmri.livin",
            "Ini Dia Transaksi Terbaru Anda",
            "Dana Rp 10.000,00 masuk ke rek. ****1234. Login ke Livin' by Mandiri untuk cek Mutasi Transaksi."
        )
        assertNotNull(livinCredit)
        assertEquals(10000.0, livinCredit!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, livinCredit.type)
        assertEquals("Transfer Masuk Livin' by Mandiri", livinCredit.merchant)

        val livinCredited = NotificationParserEngine.parseNotification(
            "id.bmri.livin",
            "Ini Dia Transaksi Terbaru Anda",
            "Dana Rp 10.000,00 dikreditkan ke rek. ****1234. Login ke Livin' by Mandiri untuk cek Mutasi Transaksi."
        )
        assertNotNull(livinCredited)
        assertEquals(10000.0, livinCredited!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, livinCredited.type)
        assertEquals("Transfer Masuk Livin' by Mandiri", livinCredited.merchant)
    }

    // ===== BNI Mobile & wondr by BNI =====
    @Test
    fun testBniAndWondrFormats() {
        val bniInc = NotificationParserEngine.parseNotification(
            "src.com.bni",
            "BNI Notification",
            "Rekening 987654321 bertambah Rp1.000.000,00 pada 06-12-2026 09:00:15 oleh Transfer Pihak Lain. Saldo akhir Rp7.500.000,00"
        )
        assertNotNull(bniInc)
        assertEquals(1000000.0, bniInc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, bniInc.type)

        val bniExp = NotificationParserEngine.parseNotification(
            "src.com.bni",
            "BNI Notification",
            "Rekening 987654321 terdebit Rp250.000,00 pada 06-12-2026 16:45:22 untuk Pembayaran PLN Pascabayar. Saldo akhir Rp7.250.000,00"
        )
        assertNotNull(bniExp)
        assertEquals(250000.0, bniExp!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, bniExp.type)
        assertEquals("Pembayaran PLN Pascabayar", bniExp.merchant)

        val wondrInc = NotificationParserEngine.parseNotification(
            "id.bni.wondr",
            "Yeay, uang masuk!",
            "Kamu baru saja menerima Rp1.500.000 dari Dewi Lestari melalui BI-FAST. Cek dompet finansialmu sekarang."
        )
        assertNotNull(wondrInc)
        assertEquals(1500000.0, wondrInc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, wondrInc.type)
        assertEquals("Transfer dari Dewi Lestari", wondrInc.merchant)

        val wondrExp = NotificationParserEngine.parseNotification(
            "id.bni.wondr",
            "Transaksi Berhasil!",
            "Kamu telah membayar belanjaan senilai Rp340.000 di Supermarket menggunakan wondr by BNI."
        )
        assertNotNull(wondrExp)
        assertEquals(340000.0, wondrExp!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, wondrExp.type)
        assertEquals("Supermarket", wondrExp.merchant)
        assertEquals("Belanja", wondrExp.suggestedCategoryName)
    }

    // ===== SeaBank =====
    @Test
    fun testSeaBankFormats() {
        val inc = NotificationParserEngine.parseNotification(
            "id.co.bankbkemobile.digitalbank",
            "SeaBank",
            "Berhasil! Kamu menerima transfer Rp250.000 dari Shopee Seller Balance ke rekening SeaBank kamu."
        )
        assertNotNull(inc)
        assertEquals(250000.0, inc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, inc.type)
        assertEquals("Transfer dari Shopee Seller Balance", inc.merchant)

        val exp = NotificationParserEngine.parseNotification(
            "id.co.bankbkemobile.digitalbank",
            "SeaBank",
            "Transfer berhasil! Kamu telah mengirim Rp100.000 ke BCA (No. Rek: 123xxxx) dengan biaya admin Rp0."
        )
        assertNotNull(exp)
        assertEquals(100000.0, exp!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, exp.type)
    }

    // ===== BRImo & Bank Lainnya =====
    @Test
    fun testBrimoAndOtherBanksFormats() {
        val brimoInc = NotificationParserEngine.parseNotification(
            "id.co.bri.brimo",
            "BRImo",
            "Berhasil! Mutasi Masuk Transfer Brimo dari RAHMAT HIDAYAT Rp750.000,00 pada 06/12/2026 08:30:45. Saldo Rp3.100.000,00"
        )
        assertNotNull(brimoInc)
        assertEquals(750000.0, brimoInc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, brimoInc.type)
        assertEquals("Transfer dari RAHMAT HIDAYAT", brimoInc.merchant)

        val brimoExp = NotificationParserEngine.parseNotification(
            "id.co.bri.brimo",
            "BRImo",
            "Transaksi Berhasil Pembelian Pulsa Telkomsel Rp50.000,00 ke nomor 0812XXXXXXXX pada 06/12/2026 19:10:00. Saldo Rp3.050.000,00"
        )
        assertNotNull(brimoExp)
        assertEquals(50000.0, brimoExp!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, brimoExp.type)
        assertEquals("Pulsa Telkomsel", brimoExp.merchant)

        val jagoInc = NotificationParserEngine.parseNotification(
            "com.jago.digitalBanking",
            "Bank Jago",
            "Uang masuk Rp 200.000 dari Dinda"
        )
        assertNotNull(jagoInc)
        assertEquals(200000.0, jagoInc!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, jagoInc.type)
        assertEquals("Transfer dari Dinda", jagoInc.merchant)
    }

    // ===== Noise & Security Filtering =====
    @Test
    fun testPromoOtpAndNonPaymentAppsIgnored() {
        assertNull(NotificationParserEngine.parseNotification("id.dana", "DANA", "Promo Diskon 50% untuk pembelian Pulsa!"))
        assertNull(NotificationParserEngine.parseNotification("com.gojek.gopay", "GoPay", "Promo Cashback 50% s/d Rp 20.000 khusus hari ini!"))
        assertNull(NotificationParserEngine.parseNotification("id.bmri.livin", "Livin'", "Kode OTP Anda 123456. Jangan bagikan ke siapapun."))

        // Non-payment apps (termasuk yang mengandung substring 'ovo' seperti lenovo) HARUS ditolak
        assertFalse(NotificationParserEngine.isSupportedPaymentApp("com.whatsapp"))
        assertFalse(NotificationParserEngine.isSupportedPaymentApp("com.lenovo.anyshare.gps"))
        assertTrue(NotificationParserEngine.isSupportedPaymentApp("ovo.id"))
        assertTrue(NotificationParserEngine.isSupportedPaymentApp("id.co.bankbkemobile.digitalbank"))
        assertTrue(NotificationParserEngine.isSupportedPaymentApp("id.bni.wondr"))
        assertTrue(NotificationParserEngine.isSupportedPaymentApp("src.com.bni"))
        assertTrue(NotificationParserEngine.isSupportedPaymentApp("id.co.cimbniaga.mobile.android"))
        assertTrue(NotificationParserEngine.isSupportedPaymentApp("com.google.android.gm"))
        assertFalse(NotificationParserEngine.isSupportedPaymentApp("com.example.gm"))
    }

    // ===== Gmail: Transfer Masuk Bank Mandiri & Bank Lain =====
    @Test
    fun testGmailMandiriIncomingTransfers() {
        // 1. Format kalimat natural Mandiri / Livin'
        val m1 = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "Bank Mandiri",
            "Notifikasi Transaksi Dana Masuk\nYth. Nasabah, Anda telah menerima transfer dana sebesar Rp500.000,00 dari BUDI SANTOSO ke rekening Mandiri Anda pada 02/12/2026. Terima kasih telah menggunakan Bank Mandiri."
        )
        assertNotNull(m1)
        assertEquals(500000.0, m1!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, m1.type)
        assertEquals("Transfer dari BUDI SANTOSO", m1.merchant)
        assertEquals("Pemasukan", m1.suggestedCategoryName)
        assertEquals("Gmail • Bank Mandiri", m1.sourceLabelOverride)

        // 2. Format terstruktur (key-value) BI-FAST Livin' by Mandiri
        val m2 = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "Livin' by Mandiri",
            "Transfer Masuk BI-FAST\nPengirim: SITI RAHMA\nNominal: Rp 1.250.000,00\nTujuan: Rekening Mandiri ****1234"
        )
        assertNotNull(m2)
        assertEquals(1250000.0, m2!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, m2.type)
        assertEquals("Transfer dari SITI RAHMA", m2.merchant)
        assertEquals("Gmail • Bank Mandiri", m2.sourceLabelOverride)

        // 3. Format Bahasa Inggris / Mandiri Cash Management dengan koma ribuan (IDR 2,500,000.00)
        val m3 = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "Mandiri Cash Management",
            "Credit Notification\nTransaction Type: Credit\nFrom Account: 123000456789 - PT MAKMUR JAYA\nAmount: IDR 2,500,000.00"
        )
        assertNotNull(m3)
        assertEquals(2500000.0, m3!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, m3.type)
        assertEquals("Transfer dari PT MAKMUR JAYA", m3.merchant)
        assertEquals("Gmail • Bank Mandiri", m3.sourceLabelOverride)
    }

    @Test
    fun testGmailOtherBanksIncomingTransfers() {
        val bca = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "BCA",
            "Notifikasi Transaksi Kredit\nDana masuk Rp750.000,00 ke rekening BCA Anda dari RAKA PRATAMA."
        )
        assertNotNull(bca)
        assertEquals(750000.0, bca!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, bca.type)
        assertEquals("Transfer dari RAKA PRATAMA", bca.merchant)
        assertEquals("Gmail • BCA", bca.sourceLabelOverride)

        val bni = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "BNI",
            "Transfer Masuk\nRekening Anda bertambah Rp300.000 oleh DEWI LESTARI melalui BI-FAST."
        )
        assertNotNull(bni)
        assertEquals(300000.0, bni!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, bni.type)
        assertEquals("Transfer dari DEWI LESTARI", bni.merchant)
        assertEquals("Gmail • BNI", bni.sourceLabelOverride)

        val jago = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "Bank Jago",
            "Uang masuk ke Kantong Utama\nKamu menerima transfer Rp 200.000 dari Dinda"
        )
        assertNotNull(jago)
        assertEquals(200000.0, jago!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, jago.type)
        assertEquals("Transfer dari Dinda", jago.merchant)
        assertEquals("Gmail • Bank Jago", jago.sourceLabelOverride)
    }

    @Test
    fun testGmailOutgoingTransfersAndPayments() {
        // 1. Bukti transfer KELUAR Mandiri (ada "Terima kasih" — harus terdeteksi EXPENSE, bukan INCOME!)
        val out1 = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "Livin' by Mandiri",
            "Bukti Transaksi Transfer\nTransfer sebesar Rp200.000 ke BUDI SANTOSO berhasil. Terima kasih telah menggunakan Livin' by Mandiri."
        )
        assertNotNull(out1)
        assertEquals(200000.0, out1!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, out1.type)
        assertEquals("Transfer ke BUDI SANTOSO", out1.merchant)
        assertEquals("Gmail • Bank Mandiri", out1.sourceLabelOverride)

        // 2. Pembayaran QRIS / Debit Mandiri via Gmail
        val out2 = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "Bank Mandiri",
            "Notifikasi Transaksi Debit\nPembayaran QRIS sebesar Rp45.000 di KOPI KENANGAN berhasil."
        )
        assertNotNull(out2)
        assertEquals(45000.0, out2!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, out2.type)
        assertEquals("KOPI KENANGAN", out2.merchant)
        assertEquals("Makan & Minum", out2.suggestedCategoryName)
        assertEquals("Gmail • Bank Mandiri", out2.sourceLabelOverride)

        // 3. Format key-value transfer keluar BCA via Gmail
        val out3 = NotificationParserEngine.parseNotification(
            "com.google.android.gm",
            "BCA",
            "Bukti Transaksi\nTransfer Berhasil\nPenerima: ANDI WIJAYA\nNominal: Rp 350.000,00"
        )
        assertNotNull(out3)
        assertEquals(350000.0, out3!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, out3.type)
        assertEquals("Transfer ke ANDI WIJAYA", out3.merchant)
        assertEquals("Gmail • BCA", out3.sourceLabelOverride)
    }

    @Test
    fun testGmailTruncatedBankReceiptNeedsReviewHint() {
        val parser = GmailBankTransferParser()

        // Cuplikan email bukti transaksi bank yang terpotong sebelum nominal muncul
        val truncatedTitle = "Livin' by Mandiri"
        val truncatedText = "Bukti Transaksi\nYth. Nasabah Bank Mandiri, transaksi Anda telah berhasil diproses."
        assertNull(parser.parse(truncatedTitle, truncatedText))
        val hint = parser.detectUnparsedBankTransaction(truncatedTitle, truncatedText)
        assertNotNull(hint)
        assertEquals("Bank Mandiri", hint!!.bankName)
        assertEquals(TransactionType.EXPENSE, hint.likelyType)

        // Format notifikasi Gmail Livin' asli di status bar Android (tanpa nominal di cuplikan)
        val livinBiFastHint = parser.detectUnparsedBankTransaction("Livin'", "Transfer dengan BI Fast Berhasil")
        assertNotNull(livinBiFastHint)
        assertEquals("Bank Mandiri", livinBiFastHint!!.bankName)
        assertEquals(TransactionType.EXPENSE, livinBiFastHint.likelyType)

        val livinPayHint = parser.detectUnparsedBankTransaction("Livin'", "Pembayaran Berhasil!")
        assertNotNull(livinPayHint)
        assertEquals("Bank Mandiri", livinPayHint!!.bankName)
        assertEquals(TransactionType.EXPENSE, livinPayHint.likelyType)

        // Cuplikan email dana masuk yang terpotong sebelum nominal muncul
        val incHint = parser.detectUnparsedBankTransaction(
            "BCA",
            "Notifikasi Transaksi\nAnda telah menerima dana masuk ke rekening BCA Anda. Buka email untuk detail."
        )
        assertNotNull(incHint)
        assertEquals("BCA", incHint!!.bankName)
        assertEquals(TransactionType.INCOME, incHint.likelyType)

        // Promo / OTP / e-statement TIDAK boleh memicu needsReview
        assertNull(parser.detectUnparsedBankTransaction("Bank Mandiri", "Promo Cashback Rp50.000 untuk transaksi hari ini!"))
        assertNull(parser.detectUnparsedBankTransaction("Bank Mandiri", "e-Statement Tabungan Mandiri Bulan Desember"))
        assertNull(parser.detectUnparsedBankTransaction("Budi Santoso", "Bukti Transaksi transfer kemarin ya"))
    }

    @Test
    fun testGmailRejectsPromoPersonalAndNoiseEmails() {
        // 1. E-Statement / Rekening Koran Mandiri
        assertNull(
            NotificationParserEngine.parseNotification(
                "com.google.android.gm",
                "Bank Mandiri",
                "e-Statement Tabungan Mandiri Bulan November\nLaporan transaksi bulanan Anda sudah tersedia. Dana masuk Rp5.000.000."
            )
        )

        // 2. Promo / Cashback / Bunga Tabungan
        assertNull(
            NotificationParserEngine.parseNotification(
                "com.google.android.gm",
                "Bank Mandiri",
                "Promo Cashback Rp50.000 untuk pengguna Livin' by Mandiri! Terima transfer makin hemat."
            )
        )
        assertNull(
            NotificationParserEngine.parseNotification(
                "com.google.android.gm",
                "Bank Mandiri",
                "Bunga Tabungan Rp12.500 telah dikreditkan ke rekening Anda."
            )
        )

        // 3. Email pribadi / bukan bank
        assertNull(
            NotificationParserEngine.parseNotification(
                "com.google.android.gm",
                "Budi Santoso",
                "Tolong transfer Rp500.000 ke rekening Bank Mandiri aku ya"
            )
        )
        assertNull(
            NotificationParserEngine.parseNotification(
                "com.google.android.gm",
                "Bank Mandiri",
                "Fwd: Transfer masuk Rp500.000 dari Andi"
            )
        )
        assertNull(
            NotificationParserEngine.parseNotification(
                "com.google.android.gm",
                "Tokopedia",
                "Pengembalian dana sebesar Rp100.000 telah diterima."
            )
        )
    }

    @Test
    fun testSourceRoutingRules() {
        val gmailRule = NotificationParserEngine.findAppRule("com.google.android.gm")!!
        val mandiriRule = NotificationParserEngine.findAppRule("id.bmri.livin")!!
        val gopayRule = NotificationParserEngine.findAppRule("com.gojek.gopay")!!

        val sampleIncome = ParsedTransaction("Transfer dari Budi", 100000.0, TransactionType.INCOME, "Pemasukan")
        val sampleExpense = ParsedTransaction("Kopi Kenangan", 25000.0, TransactionType.EXPENSE, "Makan & Minum")

        // Gmail: INCOME & EXPENSE bank resmi dicatat
        assertTrue(NotificationParserEngine.shouldRecordTransaction(gmailRule, sampleIncome))
        assertTrue(NotificationParserEngine.shouldRecordTransaction(gmailRule, sampleExpense))

        // M-Banking (Mandiri): INCOME & EXPENSE dicatat (deduplikasi lintas sumber di service)
        assertTrue(NotificationParserEngine.shouldRecordTransaction(mandiriRule, sampleIncome))
        assertTrue(NotificationParserEngine.shouldRecordTransaction(mandiriRule, sampleExpense))

        // E-Wallet (GoPay): INCOME & EXPENSE tetap dicatat
        assertTrue(NotificationParserEngine.shouldRecordTransaction(gopayRule, sampleIncome))
        assertTrue(NotificationParserEngine.shouldRecordTransaction(gopayRule, sampleExpense))
    }

    @Test
    fun testNonBreakingSpaceAmountsAndLeadingSaldoTitle() {
        // Android / ICU Locale("id", "ID") sering memakai spasi non-breaking (\u00A0 / \u202F) setelah "Rp"
        val qrisWarung = NotificationParserEngine.parseNotification(
            "id.dana",
            "DANA",
            "Pembayaran Rp\u00A018.500 ke Warung Makan Bu Siti berhasil. Sisa saldo: Rp\u00A0250.000"
        )
        assertNotNull(qrisWarung)
        assertEquals(18500.0, qrisWarung!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, qrisWarung.type)
        assertEquals("Warung Makan Bu Siti", qrisWarung.merchant)
        assertEquals("Makan & Minum", qrisWarung.suggestedCategoryName)

        val transferFriend = NotificationParserEngine.parseNotification(
            "com.bca.mybca.omni.android",
            "myBCA",
            "Transfer Rp\u202F50.000 ke RIZKY PRATAMA berhasil"
        )
        assertNotNull(transferFriend)
        assertEquals(50000.0, transferFriend!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, transferFriend.type)
        assertEquals("Transfer ke RIZKY PRATAMA", transferFriend.merchant)

        // Judul notifikasi yang diawali "Saldo GoPay" tidak boleh menghapus nominal utama transaksi
        val leadingSaldoTitle = NotificationParserEngine.parseNotification(
            "com.gojek.gopay",
            "Saldo GoPay",
            "Rp 12.000 terpakai untuk Warung Sembako. Saldo sekarang Rp 88.000."
        )
        assertNotNull(leadingSaldoTitle)
        assertEquals(12000.0, leadingSaldoTitle!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, leadingSaldoTitle.type)
        assertEquals("Warung Sembako", leadingSaldoTitle.merchant)
    }
}
