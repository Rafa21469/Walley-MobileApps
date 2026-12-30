package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

/**
 * Parser khusus notifikasi Gmail untuk mendeteksi transaksi keuangan (baik pemasukan
 * transfer masuk maupun pengeluaran transfer keluar / QRIS / pembayaran / debit)
 * yang dikirim oleh bank resmi Indonesia
 * (prioritas Bank Mandiri / Livin' by Mandiri, serta BCA, BNI, BRI, SeaBank,
 * Bank Jago, BSI, CIMB Niaga, Permata, Jenius, Danamon, OCBC, dll.).
 *
 * Email promo, OTP, e-statement, tagihan kartu kredit, bunga/cashback,
 * maupun email pribadi non-bank selalu diabaikan (mengembalikan null).
 */
class GmailBankTransferParser : AppNotificationParser {

    data class UnparsedBankEmailHint(
        val bankName: String,
        val likelyType: TransactionType,
        val fallbackMerchant: String
    )

    private data class BankSignature(
        val displayName: String,
        val senderPatterns: List<Regex>,
        val bodyBrandPatterns: List<Regex>
    )

    override fun parse(title: String, text: String): ParsedTransaction? {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        val rawFull = "$cleanTitle\n$cleanText".trim()
        if (rawFull.isBlank()) return null

        val lowerTitle = cleanTitle.lowercase()
        val lowerText = cleanText.lowercase()
        val lowerRaw = rawFull.lowercase()

        // 1. Abaikan balasan/terusan email pribadi (Re:, Fwd:) atau ajakan/permintaan transfer
        if (isPersonalOrForwardedEmail(lowerTitle, lowerText)) return null

        // 2. Pastikan notifikasi email benar-benar berasal dari bank resmi yang dikenal
        val bankName = detectBankName(lowerTitle, lowerText) ?: return null

        // 3. Abaikan OTP, keamanan, promo, e-statement, bunga, cashback, dan tagihan kartu kredit
        if (isNonTransferBankEmail(lowerRaw)) return null

        // 4. Bersihkan kalimat penutup ("Terima kasih..."), sisa saldo, biaya admin, dll.
        val withoutPoliteClosing = stripPoliteClosing(rawFull)
        val cleaned = stripBalanceAndTrailingInfo(withoutPoliteClosing)
        val lowerCleaned = cleaned.lowercase()

        // 5. Deteksi arah transaksi: EXPENSE (keluar/debit/pembayaran) vs INCOME (masuk/kredit)
        val isOutgoing = isOutgoingOrDebitTransaction(lowerCleaned)
        val isIncoming = hasIncomingTransferSignal(lowerCleaned)
        val type = when {
            isOutgoing -> TransactionType.EXPENSE
            isIncoming -> TransactionType.INCOME
            isOwnTransactionReceipt(lowerCleaned) -> TransactionType.EXPENSE
            else -> return null
        }

        // 6. Wajib ada nominal uang yang valid (> 0)
        val amount = extractTransferAmount(cleaned).takeIf { it > 0.0 } ?: return null

        // 7. Ekstrak nama pihak (pengirim untuk pemasukan, penerima/merchant untuk pengeluaran)
        return if (type == TransactionType.INCOME) {
            val sender = extractSenderName(cleaned, cleanText, bankName)
            val merchant = if (sender != null) {
                "Transfer dari $sender"
            } else {
                "Transfer Masuk $bankName"
            }
            ParsedTransaction(
                merchant = merchant,
                amount = amount,
                type = TransactionType.INCOME,
                suggestedCategoryName = "Pemasukan",
                sourceLabelOverride = "Gmail • $bankName"
            )
        } else {
            val merchant = extractOutgoingTarget(cleaned, lowerCleaned, bankName)
            val category = guessExpenseCategory(merchant, cleaned)
            ParsedTransaction(
                merchant = merchant,
                amount = amount,
                type = TransactionType.EXPENSE,
                suggestedCategoryName = category,
                sourceLabelOverride = "Gmail • $bankName"
            )
        }
    }

    /**
     * Mendeteksi email bukti/notifikasi transaksi dari bank resmi yang cuplikan notifikasi
     * Gmail-nya terpotong sebelum nominal muncul, agar bisa disimpan sebagai "Perlu ditinjau"
     * alih-alih hilang diam-diam.
     */
    fun detectUnparsedBankTransaction(title: String, text: String): UnparsedBankEmailHint? {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        val rawFull = "$cleanTitle\n$cleanText".trim()
        if (rawFull.isBlank()) return null

        val lowerTitle = cleanTitle.lowercase()
        val lowerText = cleanText.lowercase()
        val lowerRaw = rawFull.lowercase()

        if (isPersonalOrForwardedEmail(lowerTitle, lowerText)) return null
        val bankName = detectBankName(lowerTitle, lowerText) ?: return null
        if (isNonTransferBankEmail(lowerRaw)) return null

        val cleaned = stripBalanceAndTrailingInfo(stripPoliteClosing(rawFull))
        val lowerCleaned = cleaned.lowercase()

        val hasReceiptSubject = listOf(
            "bukti transaksi", "notifikasi transaksi", "informasi transaksi",
            "resi transaksi", "e-receipt", "receipt", "transaksi berhasil",
            "transfer berhasil", "pembayaran berhasil", "pembelian berhasil",
            "top up berhasil", "isi saldo berhasil", "tarik tunai berhasil",
            "mutasi rekening", "notifikasi mutasi", "transaction notification"
        ).any { lowerCleaned.contains(it) } ||
            Regex("\\b(?:transfer|pembayaran|pembelian|top\\s*up|qris|bi[\\s-]?fast)\\b[^\\n]*\\b(?:berhasil|sukses|successful)\\b", RegexOption.IGNORE_CASE)
                .containsMatchIn(lowerCleaned)

        val isIncoming = hasIncomingTransferSignal(lowerCleaned)
        val isOutgoing = isOutgoingOrDebitTransaction(lowerCleaned)

        if (!hasReceiptSubject && !isIncoming && !isOutgoing) return null

        val likelyType = when {
            isOutgoing -> TransactionType.EXPENSE
            isIncoming -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }
        val fallbackMerchant = if (likelyType == TransactionType.INCOME) {
            "Transfer Masuk $bankName"
        } else {
            "Transaksi $bankName"
        }
        return UnparsedBankEmailHint(
            bankName = bankName,
            likelyType = likelyType,
            fallbackMerchant = fallbackMerchant
        )
    }

    private fun isPersonalOrForwardedEmail(lowerTitle: String, lowerText: String): Boolean {
        if (Regex("^(re|fwd|fw)\\s*:", RegexOption.IGNORE_CASE).containsMatchIn(lowerText)) return true
        if (Regex("^(re|fwd|fw)\\s*:", RegexOption.IGNORE_CASE).containsMatchIn(lowerTitle)) return true
        if (lowerText.contains("tolong transfer") ||
            lowerText.contains("minta transfer") ||
            lowerText.contains("jangan lupa transfer") ||
            lowerText.contains("mohon ditransfer") ||
            lowerText.contains("please transfer")
        ) {
            return true
        }
        return false
    }

    private fun detectBankName(lowerTitle: String, lowerText: String): String? {
        // Prioritaskan kecocokan di pengirim email (EXTRA_TITLE)
        for (bank in RECOGNIZED_BANKS) {
            if (bank.senderPatterns.any { it.containsMatchIn(lowerTitle) }) {
                return bank.displayName
            }
        }
        // Fallback: cek brand/domain bank resmi secara eksplisit di subjek/awal body email
        for (bank in RECOGNIZED_BANKS) {
            if (bank.bodyBrandPatterns.any { it.containsMatchIn(lowerText) }) {
                return bank.displayName
            }
        }
        return null
    }

    private fun isNonTransferBankEmail(lower: String): Boolean {
        val blockedKeywords = listOf(
            // OTP & Keamanan
            "otp", "kode verifikasi", "verification code", "jangan bagikan", "do not share",
            "kode rahasia", "login baru", "perangkat baru", "reset password", "ubah password",
            "ubah pin", "aktivasi akun", "verifikasi email",
            // Promo, newsletter & non-transfer rewards
            "promo", "diskon", "voucher", "kupon", "undian", "cashback", "klaim sekarang",
            "penawaran spesial", "livin'poin", "livin poin", "fiestapoin", "reward", "bonus poin",
            "bunga tabungan", "bunga rekening", "bunga deposito", "interest paid", "suku bunga",
            // Laporan & Tagihan
            "e-statement", "estatement", "rekening koran", "laporan transaksi bulanan",
            "billing statement", "tagihan kartu kredit", "jatuh tempo", "minimum payment",
            "pembayaran minimum", "cicilan", "kredit disetujui", "pengajuan kartu",
            // Refund / pengembalian bukan transfer dari orang lain
            "pengembalian dana", "refund"
        )
        return blockedKeywords.any { lower.contains(it) }
    }

    private fun stripPoliteClosing(text: String): String {
        return text
            .replace(Regex("terima\\s+kasih[^\\n]*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("thank\\s+you[^\\n]*", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun isOutgoingOrDebitTransaction(lower: String): Boolean {
        // Sinyal debit/keluar eksplisit
        if (Regex("\\b(mutasi\\s+db|transaksi\\s+debit|transaction\\s+type\\s*:\\s*debit|type\\s*:\\s*debit|debit\\s+notification|terdebit|uang\\s+keluar|dana\\s+keluar|transfer\\s+keluar|outgoing\\s+transfer)\\b")
                .containsMatchIn(lower)
        ) {
            return true
        }

        // Pembayaran / pembelian / QRIS / tarik tunai / VA
        val expenseActions = listOf(
            "pembayaran berhasil", "pembayaran tagihan", "pembelian berhasil",
            "pembelian pulsa", "bayar tagihan", "qris payment", "pembayaran qris",
            "tarik tunai", "autodebet", "auto debit", "virtual account",
            "telah mengirim", "anda mengirim", "kamu mengirim", "berhasil mengirim",
            "transfer berhasil ke", "berhasil transfer ke", "transfer ke rekening tujuan",
            "rekening tujuan transfer", "you sent", "payment successful", "purchase successful",
            "top up berhasil", "isi saldo berhasil"
        )
        if (expenseActions.any { lower.contains(it) }) {
            return true
        }

        // Jika ada field penerima/merchant/tujuan transfer (tanpa sinyal masuk eksplisit)
        val hasExplicitIncoming = hasIncomingTransferSignal(lower)
        if (!hasExplicitIncoming && Regex("\\b(?:nama\\s+penerima|penerima|tujuan\\s+transfer|rekening\\s+tujuan|nama\\s+merchant|merchant|beneficiary(?:\\s+name)?|recipient)\\s*[:\\-]\\s*[^\\n]+", RegexOption.IGNORE_CASE).containsMatchIn(lower)) {
            return true
        }

        // Jika ada pola "transfer ... ke <Pihak Lain>" yang BUKAN ke rekening sendiri ("ke rekening anda/mandiri/tabungan/sendiri")
        val hasOutgoingTarget = Regex(
            "\\btransfer\\b[^\\n]*\\bke\\s+(?!rekening\\s+(?:anda|kamu|mandiri|bca|bni|bri|bsi|seabank|jago|cimb|permata|tabungan)|tabungan\\s+(?:anda|kamu)|no\\.?\\s*rek(?:ening)?\\s+(?:anda|kamu)|saldo\\s+(?:anda|kamu))",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(lower)

        if (hasOutgoingTarget && !hasExplicitIncoming) {
            return true
        }

        return false
    }

    /**
     * Bukti transaksi tanpa keterangan arah, misalnya subjek Livin' "Transfer Berhasil". Bank mengirimnya
     * kepada pihak yang melakukan transaksi, jadi dihitung pengeluaran. Jika ada kata yang mengarah ke uang
     * masuk, hasilnya false agar transaksi tetap ditandai "Perlu ditinjau".
     */
    private fun isOwnTransactionReceipt(lower: String): Boolean {
        if (Regex("\\b(?:diterima|menerima|penerimaan|masuk|received)\\b").containsMatchIn(lower)) return false
        return Regex("\\b(?:transfer|pembayaran|pembelian|qris|bi[\\s-]?fast)\\b[^\\n]*\\b(?:berhasil|sukses|successful)\\b")
            .containsMatchIn(lower)
    }

    private fun hasIncomingTransferSignal(lower: String): Boolean {
        val exactPhrases = listOf(
            "transfer masuk",
            "dana masuk",
            "uang masuk",
            "saldo masuk",
            "mutasi masuk",
            "mutasi kredit",
            "mutasi cr",
            "transaksi kredit",
            "pengkreditan",
            "dikreditkan",
            "terima transfer",
            "menerima transfer",
            "diterima transfer",
            "transfer diterima",
            "menerima dana",
            "dana diterima",
            "menerima uang",
            "telah menerima",
            "anda menerima",
            "kamu menerima",
            "rekening anda bertambah",
            "kiriman dana",
            "kiriman uang",
            "bi-fast masuk",
            "bifast masuk",
            "masuk ke rekening",
            "incoming transfer",
            "credit notification",
            "credit advice",
            "credited to your account",
            "has been credited",
            "funds received",
            "transfer received",
            "received transfer",
            "you received",
            "you have received"
        )
        if (exactPhrases.any { lower.contains(it) }) return true

        // Format key-value korporat / MCM: "Transaction Type: Credit" atau "Jenis Transaksi: Kredit"
        if (Regex("\\b(?:transaction\\s+type|type|jenis\\s+transaksi|tipe\\s+transaksi)\\s*[:\\-]\\s*(?:credit|kredit|cr)\\b")
                .containsMatchIn(lower)
        ) {
            return true
        }

        // Format "Transfer Rp... dari <Pengirim>" (tanpa indikasi keluar)
        if (Regex("\\btransfer\\b[^\\n]*\\b(?:dari|from)\\s+[\\p{L}0-9]").containsMatchIn(lower) &&
            !Regex("\\b(?:ke\\s+rekening\\s+tujuan|penerima\\s*:)").containsMatchIn(lower)
        ) {
            return true
        }

        return false
    }

    private fun extractTransferAmount(cleanedText: String): Double {
        // 1. Prioritaskan baris terstruktur seperti "Nominal: Rp 500.000,00" atau "Total Bayar: Rp 45.000"
        val labeledPattern = Pattern.compile(
            "(?:nominal(?:\\s+transfer|\\s+transaksi)?|jumlah(?:\\s+transfer|\\s+dana|\\s+transaksi)?|total(?:\\s+transfer|\\s+bayar|\\s+pembayaran|\\s+transaksi)?|amount|nilai(?:\\s+transfer|\\s+transaksi)?)\\s*[:\\-]\\s*$AMOUNT_REGEX",
            Pattern.CASE_INSENSITIVE
        )
        val labeledMatcher = labeledPattern.matcher(cleanedText)
        if (labeledMatcher.find()) {
            val parsed = parseIndonesianAmount(labeledMatcher.group(1))
            if (parsed > 0.0) return parsed
        }

        // 2. Fallback: nominal pertama dengan prefix Rp / IDR
        return extractFirstAmount(cleanedText)
    }

    private fun extractOutgoingTarget(cleanedText: String, lowerCleaned: String, bankName: String): String {
        val isTransfer = (lowerCleaned.contains("transfer") || lowerCleaned.contains("mengirim") || lowerCleaned.contains("sent")) &&
            !lowerCleaned.contains("qris") && !lowerCleaned.contains("pembayaran") && !lowerCleaned.contains("pembelian")

        // 1. Format key-value terstruktur pada email struk bank
        val labeledPatterns = listOf(
            Pattern.compile("(?:nama\\s+penerima|penerima|tujuan\\s+transfer|rekening\\s+tujuan|beneficiary(?:\\s+name)?|recipient|to\\s+account)\\s*[:\\-]\\s*([^\\n]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(?:nama\\s+merchant|merchant|penyedia\\s+jasa|biller)\\s*[:\\-]\\s*([^\\n]+)", Pattern.CASE_INSENSITIVE)
        )
        for (pattern in labeledPatterns) {
            val matcher = pattern.matcher(cleanedText)
            if (matcher.find()) {
                val candidate = sanitizeEmailSender(matcher.group(1), bankName)
                if (candidate != null) {
                    return if (isTransfer && !candidate.lowercase().startsWith("transfer")) {
                        "Transfer ke $candidate"
                    } else {
                        candidate
                    }
                }
            }
        }

        // 2. Format kalimat natural: "ke <Penerima/Merchant>" atau "di <Merchant>"
        val naturalPatterns = listOf(
            Pattern.compile("\\b(?:di\\s+merchant|ke\\s+merchant|di|ke|to|at)\\s+(?:rekening\\s+)?([^\\n]+)", Pattern.CASE_INSENSITIVE)
        )
        for (pattern in naturalPatterns) {
            val matcher = pattern.matcher(cleanedText)
            if (matcher.find()) {
                val candidate = sanitizeEmailSender(matcher.group(1), bankName)
                if (candidate != null) {
                    return if (isTransfer && !candidate.lowercase().startsWith("transfer")) {
                        "Transfer ke $candidate"
                    } else {
                        candidate
                    }
                }
            }
        }

        // 3. Fallback deskriptif
        return when {
            lowerCleaned.contains("qris") -> "QRIS $bankName"
            lowerCleaned.contains("tarik tunai") -> "Tarik Tunai $bankName"
            lowerCleaned.contains("top up") || lowerCleaned.contains("isi saldo") -> "Top Up $bankName"
            isTransfer -> "Transfer Keluar $bankName"
            else -> "Transaksi $bankName"
        }
    }

    private fun extractSenderName(cleanedText: String, rawBody: String, bankName: String): String? {
        // 1. Format baris key-value email bank (sangat umum pada email Mandiri, BCA, BNI, BRI, MCM)
        val labeledPatterns = listOf(
            Pattern.compile("(?:nama\\s+pengirim|pengirim|dari\\s+pengirim|sumber\\s+dana|sender(?:\\s+name)?|remitter|originator)\\s*[:\\-]\\s*([^\\n]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(?:from\\s+account\\s*/\\s*sender|from\\s+account|dari\\s+rekening|rekening\\s+pengirim|from)\\s*[:\\-]\\s*([^\\n]+)", Pattern.CASE_INSENSITIVE)
        )
        for (pattern in labeledPatterns) {
            val matcher = pattern.matcher(cleanedText)
            if (matcher.find()) {
                val candidate = sanitizeEmailSender(matcher.group(1), bankName)
                if (candidate != null) return candidate
            }
        }

        // 2. Format BCA "/BY. NAMA PENGIRIM"
        val bcaByMatcher = Pattern.compile("/BY\\.?\\s+([A-Za-z0-9 ._-]+)", Pattern.CASE_INSENSITIVE).matcher(cleanedText)
        if (bcaByMatcher.find()) {
            val candidate = sanitizeEmailSender(bcaByMatcher.group(1), bankName)
            if (candidate != null) return candidate
        }

        // 3. Format kalimat natural: "dari <Nama>" / "from <Nama>" / "oleh <Nama>"
        val naturalPatterns = listOf(
            Pattern.compile("\\b(?:dari|from)\\s+(?!rekening\\s+anda\\b|bank\\s+mandiri\\b|transfer\\b)([^\\n]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\boleh\\s+([^\\n]+)", Pattern.CASE_INSENSITIVE)
        )
        for (pattern in naturalPatterns) {
            val matcher = pattern.matcher(cleanedText)
            if (matcher.find()) {
                val candidate = sanitizeEmailSender(matcher.group(1), bankName)
                if (candidate != null) return candidate
            }
        }

        // 4. Fallback pada rawBody jika nama berada sebelum "mengirim/transfer"
        val senderFirstMatcher = Pattern.compile(
            "(?:^|\\n)([\\p{L}0-9 ._-]{2,40}?)\\s+(?:baru saja\\s+)?(?:mengirim(?:kan)?|transfer|transferred|sent(?:\\s+you)?)\\s+",
            Pattern.CASE_INSENSITIVE
        ).matcher(rawBody)
        if (senderFirstMatcher.find()) {
            val candidate = sanitizeEmailSender(senderFirstMatcher.group(1), bankName)
            if (candidate != null) return candidate
        }

        return null
    }

    private fun sanitizeEmailSender(raw: String?, bankName: String): String? {
        if (raw.isNullOrBlank()) return null
        // Hapus nomor rekening di depan jika formatnya "1234567890 - BUDI SANTOSO" atau "****1234 / BUDI"
        var stripped = raw
            .replace(Regex("^[0-9xX*\\-]{4,}\\s*(?:[-/|]\\s*)?"), "")
            .replace(Regex("\\s*\\([^)]*\\d{3,}[^)]*\\)"), "") // hapus "(No. Rek 1234...)"
            .replace(Regex("\\s+(?:ke\\s+rekening|to\\s+account|pada\\s+\\d|tanggal|date|nominal|jumlah|amount|ref|berita|remark).*$", RegexOption.IGNORE_CASE), "")
            .trim()

        stripped = cleanPartyName(stripped, "")
        if (stripped.length < 2) return null

        val lower = stripped.lowercase()
        val invalidNames = setOf(
            "anda", "kamu", "you", "nasabah", "rekening", "rekening anda",
            "transfer", "pihak lain", "bank", bankName.lowercase(),
            "mandiri", "bank mandiri", "livin", "livin' by mandiri",
            "bca", "bni", "bri", "bsi", "seabank", "jago"
        )
        if (lower in invalidNames) return null
        if (Regex("^[0-9xX*\\-\\s]+$").matches(stripped)) return null

        return stripped
    }

    companion object {
        private val RECOGNIZED_BANKS = listOf(
            // Prioritas utama: Bank Mandiri / Livin' by Mandiri
            BankSignature(
                displayName = "Bank Mandiri",
                senderPatterns = listOf(
                    Regex("\\bmandiri\\b"),
                    Regex("\\blivin\\b"),
                    Regex("bankmandiri\\.co\\.id")
                ),
                bodyBrandPatterns = listOf(
                    Regex("\\bbank\\s+mandiri\\b"),
                    Regex("\\blivin['’]?\\s+by\\s+mandiri\\b"),
                    Regex("bankmandiri\\.co\\.id"),
                    Regex("\\bmandiri\\s+cash\\s+management\\b")
                )
            ),
            BankSignature(
                displayName = "BCA",
                senderPatterns = listOf(
                    Regex("\\bbca\\b"),
                    Regex("\\bmybca\\b"),
                    Regex("\\bklikbca\\b"),
                    Regex("\\bblu\\s+by\\s+bca\\b"),
                    Regex("bca\\.co\\.id")
                ),
                bodyBrandPatterns = listOf(
                    Regex("\\bbank\\s+bca\\b"),
                    Regex("\\bmybca\\b"),
                    Regex("\\bklikbca\\b"),
                    Regex("\\bblu\\s+by\\s+bca\\b"),
                    Regex("bca\\.co\\.id")
                )
            ),
            BankSignature(
                displayName = "BNI",
                senderPatterns = listOf(
                    Regex("\\bbni\\b"),
                    Regex("\\bwondr\\b"),
                    Regex("bni\\.co\\.id")
                ),
                bodyBrandPatterns = listOf(
                    Regex("\\bbank\\s+bni\\b"),
                    Regex("\\bwondr\\s+by\\s+bni\\b"),
                    Regex("bni\\.co\\.id")
                )
            ),
            BankSignature(
                displayName = "BRI",
                senderPatterns = listOf(
                    Regex("\\bbri\\b"),
                    Regex("\\bbrimo\\b"),
                    Regex("bri\\.co\\.id")
                ),
                bodyBrandPatterns = listOf(
                    Regex("\\bbank\\s+bri\\b"),
                    Regex("\\bbrimo\\b"),
                    Regex("bri\\.co\\.id")
                )
            ),
            BankSignature(
                displayName = "SeaBank",
                senderPatterns = listOf(Regex("\\bseabank\\b"), Regex("seabank\\.co\\.id")),
                bodyBrandPatterns = listOf(Regex("\\bseabank\\b"), Regex("seabank\\.co\\.id"))
            ),
            BankSignature(
                displayName = "Bank Jago",
                senderPatterns = listOf(Regex("\\bbank\\s+jago\\b"), Regex("^jago$"), Regex("jago\\.com")),
                bodyBrandPatterns = listOf(Regex("\\bbank\\s+jago\\b"), Regex("jago\\.com"))
            ),
            BankSignature(
                displayName = "BSI",
                senderPatterns = listOf(Regex("\\bbsi\\b"), Regex("\\bbyond\\b"), Regex("bankbsi\\.co\\.id")),
                bodyBrandPatterns = listOf(Regex("\\bbank\\s+syariah\\s+indonesia\\b"), Regex("\\bbyond\\s+by\\s+bsi\\b"), Regex("bankbsi\\.co\\.id"))
            ),
            BankSignature(
                displayName = "CIMB Niaga",
                senderPatterns = listOf(Regex("\\bcimb\\b"), Regex("\\bocto\\b"), Regex("cimbniaga\\.co\\.id")),
                bodyBrandPatterns = listOf(Regex("\\bcimb\\s+niaga\\b"), Regex("\\bocto\\s+mobile\\b"), Regex("cimbniaga\\.co\\.id"))
            ),
            BankSignature(
                displayName = "PermataBank",
                senderPatterns = listOf(Regex("\\bpermata\\b"), Regex("permatabank\\.co\\.id")),
                bodyBrandPatterns = listOf(Regex("\\bpermatabank\\b"), Regex("\\bpermatame\\b"), Regex("permatabank\\.co\\.id"))
            ),
            BankSignature(
                displayName = "Jenius",
                senderPatterns = listOf(Regex("\\bjenius\\b"), Regex("\\bbtpn\\b"), Regex("\\bsmbc\\b")),
                bodyBrandPatterns = listOf(Regex("\\bjenius\\b"), Regex("jenius\\.com"))
            ),
            BankSignature(
                displayName = "Bank Danamon",
                senderPatterns = listOf(Regex("\\bdanamon\\b"), Regex("danamon\\.co\\.id")),
                bodyBrandPatterns = listOf(Regex("\\bbank\\s+danamon\\b"), Regex("danamon\\.co\\.id"))
            ),
            BankSignature(
                displayName = "OCBC",
                senderPatterns = listOf(Regex("\\bocbc\\b"), Regex("ocbc\\.id")),
                bodyBrandPatterns = listOf(Regex("\\bocbc\\b"), Regex("ocbc\\.id"))
            ),
            BankSignature(
                displayName = "neobank",
                senderPatterns = listOf(Regex("\\bneobank\\b"), Regex("\\bbank\\s+neo\\b")),
                bodyBrandPatterns = listOf(Regex("\\bneobank\\b"), Regex("\\bbank\\s+neo\\s+commerce\\b"))
            ),
            BankSignature(
                displayName = "Allo Bank",
                senderPatterns = listOf(Regex("\\ballo\\s+bank\\b")),
                bodyBrandPatterns = listOf(Regex("\\ballo\\s+bank\\b"))
            ),
            BankSignature(
                displayName = "Superbank",
                senderPatterns = listOf(Regex("\\bsuperbank\\b")),
                bodyBrandPatterns = listOf(Regex("\\bsuperbank\\b"))
            ),
            BankSignature(
                displayName = "Krom Bank",
                senderPatterns = listOf(Regex("\\bkrom\\s+bank\\b"), Regex("^krom$")),
                bodyBrandPatterns = listOf(Regex("\\bkrom\\s+bank\\b"))
            ),
            BankSignature(
                displayName = "BTN",
                senderPatterns = listOf(Regex("\\bbtn\\b"), Regex("btn\\.co\\.id")),
                bodyBrandPatterns = listOf(Regex("\\bbank\\s+btn\\b"), Regex("btn\\.co\\.id"))
            )
        )
    }
}
