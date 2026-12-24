package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

/**
 * Parser universal untuk notifikasi e-wallet dan mobile banking Indonesia
 * (GoPay, DANA, OVO, ShopeePay, BCA/myBCA/blu, Livin' by Mandiri, BNI/wondr,
 * SeaBank, BRImo, Bank Jago, BSI/BYOND, CIMB OCTO, PermataME, Jenius, neobank, LinkAja, dll.)
 * baik dalam format Bahasa Indonesia maupun Bahasa Inggris.
 */
class IndonesianBankParser(
    private val appDisplayName: String = "Bank"
) : AppNotificationParser {

    override fun parse(title: String, text: String): ParsedTransaction? {
        val rawFull = "$title $text".trim()
        if (rawFull.isBlank()) return null

        val lowerRaw = rawFull.lowercase()

        // 1. Abaikan OTP, kode verifikasi, dan notifikasi keamanan
        if (isOtpOrSecurityNoise(lowerRaw)) return null

        // 2. Abaikan promo murni tanpa konfirmasi transaksi
        if (isPurePromoNoise(lowerRaw)) return null

        // 3. Bersihkan bagian "Sisa saldo Rp...", "Saldo akhir Rp...", "biaya admin Rp0", dll.
        val cleanedText = stripBalanceAndTrailingInfo(rawFull)
        val lower = cleanedText.lowercase()

        // 4. Ambil nominal transaksi utama (bukan saldo akhir)
        val amount = extractFirstAmount(cleanedText).takeIf { it > 0.0 }
            ?: return null

        // 5. Deteksi arah transaksi: INCOME (masuk) vs EXPENSE (keluar)
        val type = detectTransactionType(lower, text)
            ?: return null

        // 6. Ekstrak nama merchant / pengirim
        val merchant = if (type == TransactionType.INCOME) {
            extractIncomeSource(cleanedText, text, lower)
        } else {
            extractExpenseMerchant(cleanedText, lower)
        }

        val category = if (type == TransactionType.INCOME) {
            "Pemasukan"
        } else {
            guessExpenseCategory(merchant, cleanedText)
        }

        return ParsedTransaction(
            merchant = merchant,
            amount = amount,
            type = type,
            suggestedCategoryName = category
        )
    }

    private fun isOtpOrSecurityNoise(lower: String): Boolean {
        return lower.contains("otp") ||
            lower.contains("kode verifikasi") ||
            lower.contains("verification code") ||
            lower.contains("jangan bagikan") ||
            lower.contains("do not share") ||
            lower.contains("kode rahasia") ||
            lower.contains("login baru") ||
            lower.contains("perangkat baru")
    }

    private fun isPurePromoNoise(lower: String): Boolean {
        val hasPromoWord = lower.contains("promo") ||
            lower.contains("diskon") ||
            lower.contains("voucher") ||
            lower.contains("kupon") ||
            lower.contains("undian") ||
            lower.contains("gratis ongkir") ||
            lower.contains("klaim sekarang") ||
            lower.contains("cashback")

        if (!hasPromoWord) return false

        val hasRealTxWord = lower.contains("berhasil") ||
            lower.contains("sukses") ||
            lower.contains("mutasi cr") ||
            lower.contains("mutasi db") ||
            lower.contains("terdebit") ||
            lower.contains("terpakai") ||
            lower.contains("telah membayar") ||
            lower.contains("telah mengirim") ||
            lower.contains("menerima") ||
            lower.contains("diterima") ||
            lower.contains("bertambah") ||
            lower.contains("refund") ||
            lower.contains("pengembalian dana")

        // Jika ada cashback/promo tapi tidak ada konfirmasi transaksi nyata (atau hanya iming-iming "s/d Rp..."), abaikan
        if (!hasRealTxWord) return true
        if (lower.contains("s/d") || lower.contains("hingga rp") || lower.contains("up to")) return true
        return false
    }

    private fun detectTransactionType(lower: String, rawBody: String): TransactionType? {
        // Hapus frasa "terima kasih" agar tidak salah memicu kata kunci "terima"
        val lowerNoThanks = lower.replace("terima kasih", "")

        // Sinyal sangat spesifik untuk m-banking (mutasi CR/DB, terdebit/didebit, dikredit/bertambah)
        if (Regex("\\b(mutasi\\s+cr|kredit|dikredit(?:kan)?|pengkreditan|credit|credited)\\b").containsMatchIn(lowerNoThanks) ||
            lowerNoThanks.contains("mutasi masuk") ||
            lowerNoThanks.contains("uang masuk") ||
            lowerNoThanks.contains("dana masuk") ||
            lowerNoThanks.contains("saldo masuk") ||
            lowerNoThanks.contains("transfer masuk") ||
            lowerNoThanks.contains("masuk ke rek") ||
            lowerNoThanks.contains("masuk ke saldo") ||
            lowerNoThanks.contains("masuk ke tabungan") ||
            lowerNoThanks.contains("masuk ke dompet") ||
            lowerNoThanks.contains("masuk ke kantong") ||
            lowerNoThanks.contains("bertambah") ||
            lowerNoThanks.contains("menerima") ||
            Regex("\\bterima\\b").containsMatchIn(lowerNoThanks) ||
            lowerNoThanks.contains("diterima") ||
            lowerNoThanks.contains("received") ||
            lowerNoThanks.contains("top up") ||
            lowerNoThanks.contains("top-up") ||
            lowerNoThanks.contains("topup") ||
            lowerNoThanks.contains("isi saldo") ||
            lowerNoThanks.contains("refund") ||
            lowerNoThanks.contains("pengembalian dana") ||
            lowerNoThanks.contains("pencairan") ||
            lowerNoThanks.contains("bunga tabungan")
        ) {
            return TransactionType.INCOME
        }

        // Format pengirim di awal: "Budi baru saja mengirim Rp1 ke GoPay kamu"
        if (isSenderFirstIncoming(rawBody, lower)) {
            return TransactionType.INCOME
        }

        // Transfer dari seseorang: "Transfer Rp 50.000 dari Budi"
        if (lower.contains("transfer") && (lower.contains(" dari ") || lower.contains(" from ")) && !lower.contains(" ke ")) {
            return TransactionType.INCOME
        }

        // Sinyal pengeluaran
        if (Regex("\\b(mutasi\\s+db|debit|terdebit|didebit(?:kan)?|pendebitan|debited)\\b").containsMatchIn(lower) ||
            lower.contains("pembayaran") ||
            lower.contains("membayar") ||
            lower.contains("bayar") ||
            lower.contains("pembelian") ||
            lower.contains("beli") ||
            lower.contains("terpakai") ||
            lower.contains("terpotong") ||
            lower.contains("berkurang") ||
            lower.contains("transfer keluar") ||
            lower.contains("uang keluar") ||
            lower.contains("mengirim") ||
            lower.contains("kirim") ||
            lower.contains("terkirim") ||
            lower.contains("qris") ||
            lower.contains("tarik tunai") ||
            lower.contains("tagihan") ||
            lower.contains("autodebet") ||
            lower.contains("payment") ||
            lower.contains("paid") ||
            lower.contains("purchase") ||
            lower.contains("sent") ||
            (lower.contains("transfer") && (lower.contains(" ke ") || lower.contains(" to ")))
        ) {
            return TransactionType.EXPENSE
        }

        return null
    }

    private fun isSenderFirstIncoming(rawBody: String, lower: String): Boolean {
        val pattern = Pattern.compile(
            "(?:^|\\n|!\\s+)([\\p{L}0-9 ._-]{2,40}?)\\s+(?:baru saja\\s+)?(?:mengirim(?:kan)?|kirim|transfer|transferred|sent(?:\\s+you)?)\\s+(?:saldo\\s+|uang\\s+)?(?:gopay\\s+|dana\\s+|ovo\\s+)?(?:sebesar\\s+)?$AMOUNT_REGEX",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = pattern.matcher(rawBody)
        if (!matcher.find()) return false
        val rawSender = matcher.group(1)?.trim()?.lowercase() ?: return false
        val nonSenderPrefixes = listOf(
            "kamu", "anda", "you", "berhasil", "sukses", "pembayaran",
            "transaksi", "trx", "gopay", "dana", "ovo", "shopeepay",
            "bca", "mandiri", "livin", "bni", "wondr", "seabank", "brimo",
            "ada", "saldo", "rekening", "mutasi"
        )
        val isNotPerson = nonSenderPrefixes.any { rawSender == it || rawSender.startsWith("$it ") }
        val isOutgoingToOther = Regex("\\bke\\s+(?!gopay|dana|ovo|shopeepay|saldo|kamu|anda|rekening|dompet)", RegexOption.IGNORE_CASE)
            .containsMatchIn(lower)
        return !isNotPerson && !isOutgoingToOther
    }

    private fun extractIncomeSource(cleanedText: String, rawBody: String, lower: String): String {
        // 1. Refund / Pengembalian dana
        if (lower.contains("refund") || lower.contains("pengembalian dana")) {
            return "Refund $appDisplayName"
        }

        // 2. Top up / Isi saldo
        if (lower.contains("top up") || lower.contains("top-up") || lower.contains("topup") || lower.contains("isi saldo")) {
            val viaMatcher = Pattern.compile("\\b(?:melalui|via|dari)\\s+(.+)", Pattern.CASE_INSENSITIVE).matcher(cleanedText)
            if (viaMatcher.find()) {
                val via = cleanPartyName(viaMatcher.group(1), "")
                if (via.isNotBlank()) return "Top Up dari $via"
            }
            return "Top Up $appDisplayName"
        }

        // 3. BCA format "/BY. NAMA PENGIRIM"
        val bcaByMatcher = Pattern.compile("/BY\\.?\\s+([A-Za-z0-9 ._-]+)", Pattern.CASE_INSENSITIVE).matcher(cleanedText)
        if (bcaByMatcher.find()) {
            val name = cleanPartyName(bcaByMatcher.group(1), "")
            if (name.isNotBlank()) return "Transfer dari $name"
        }

        // 4. Pola "oleh <Nama>" (GoPay: "oleh Budi Santoso", BNI: "oleh Transfer Pihak Lain")
        val olehMatcher = Pattern.compile("\\boleh\\s+(.+)", Pattern.CASE_INSENSITIVE).matcher(cleanedText)
        if (olehMatcher.find()) {
            val name = cleanPartyName(olehMatcher.group(1), "")
            if (name.isNotBlank()) {
                return if (name.lowercase().startsWith("transfer")) name else "Transfer dari $name"
            }
        }

        // 5. Pola "dari <Nama>" / "from <Nama>" (hindari "dari transfer sesama ...")
        val dariMatcher = Pattern.compile("\\b(?:dari|from)\\s+(?!transfer\\b)(.+)", Pattern.CASE_INSENSITIVE).matcher(cleanedText)
        if (dariMatcher.find()) {
            val name = cleanPartyName(dariMatcher.group(1), "")
            if (name.isNotBlank()) return "Transfer dari $name"
        }

        // 6. Pola pengirim di awal: "Rafa baru saja mengirim Rp1 ke GoPay kamu"
        val senderFirstPattern = Pattern.compile(
            "(?:^|\\n|!\\s+)([\\p{L}0-9 ._-]{2,40}?)\\s+(?:baru saja\\s+)?(?:mengirim(?:kan)?|kirim|transfer|transferred|sent(?:\\s+you)?)\\s+",
            Pattern.CASE_INSENSITIVE
        )
        val sfMatcher = senderFirstPattern.matcher(rawBody)
        if (sfMatcher.find()) {
            val name = cleanPartyName(sfMatcher.group(1), "")
            val nLower = name.lowercase()
            if (name.isNotBlank() && nLower != "kamu" && nLower != "anda" && nLower != "berhasil" && nLower != "yeay") {
                return "Transfer dari $name"
            }
        }

        return "Transfer Masuk $appDisplayName"
    }

    private fun extractExpenseMerchant(cleanedText: String, lower: String): String {
        // 1. BCA format: "TRANSFER M-BCA KE 1234567890 ANDI"
        val bcaTransferKe = Pattern.compile("transfer\\s+(?:m-bca\\s+)?ke\\s+(?:[0-9xX*]+\\s+)?(.+)", Pattern.CASE_INSENSITIVE)
            .matcher(cleanedText)
        if (bcaTransferKe.find()) {
            val target = cleanPartyName(bcaTransferKe.group(1), "")
            if (target.isNotBlank()) return "Transfer ke $target"
        }

        // 2. QRIS / Pembayaran / Transfer dengan "ke <Merchant>" atau "di <Merchant>" atau "untuk <Merchant>"
        val kePattern = Pattern.compile(
            "\\b(?:ke\\s+merchant|ke|di|untuk|at|to)\\s+(.+)",
            Pattern.CASE_INSENSITIVE
        )
        val keMatcher = kePattern.matcher(cleanedText)
        if (keMatcher.find()) {
            val candidate = cleanPartyName(keMatcher.group(1), "")
            val candLower = candidate.lowercase()
            val isOwnAccountRef = candLower.startsWith("nomor ") ||
                candLower.startsWith("rek ") ||
                candLower.startsWith("rek.") ||
                candLower.startsWith("rekening") ||
                Regex("^[0-9xX*\\-\\s]+$").matches(candidate)
            if (candidate.isNotBlank() && !isOwnAccountRef) {
                val isTransfer = (lower.contains("transfer") || lower.contains("mengirim") || lower.contains("kirim")) &&
                    !lower.contains("qris") && !lower.contains("pembayaran") && !lower.contains("bayar")
                return if (isTransfer && !candidate.lowercase().startsWith("transfer")) {
                    "Transfer ke $candidate"
                } else {
                    candidate
                }
            }
        }

        // 3. Pola "Pembayaran <Merchant> sebesar/senilai Rp..." atau "Pembelian <Item> Rp..." atau "membayar <Item> sebesar Rp..."
        val actionTargetPattern = Pattern.compile(
            "\\b(?:pembayaran|pembelian|membayar|bayar)\\s+(?:qris\\s+)?(.+?)\\s+(?:sebesar|senilai|rp\\.?\\s*|idr\\s*)",
            Pattern.CASE_INSENSITIVE
        )
        val atMatcher = actionTargetPattern.matcher(cleanedText)
        if (atMatcher.find()) {
            val target = cleanPartyName(atMatcher.group(1), "")
            if (target.isNotBlank() && target.lowercase() != "berhasil" && target.lowercase() != "sukses") {
                return target
            }
        }

        // 4. Fallback deskriptif sesuai jenis transaksi
        return when {
            lower.contains("qris") -> "QRIS $appDisplayName"
            lower.contains("transfer") || lower.contains("kirim") -> "Transfer $appDisplayName"
            lower.contains("tarik tunai") -> "Tarik Tunai $appDisplayName"
            else -> "Transaksi $appDisplayName"
        }
    }
}
