package com.example.walley.parser

import com.example.walley.model.SourceCategory

data class SupportedAppRule(
    val id: String,
    val displayName: String,
    val exactPackages: Set<String>,
    val segmentKeywords: Set<String>,
    val category: SourceCategory,
    /**
     * Jika false, kata kunci tanpa titik hanya cocok dengan segmen paket yang sama persis
     * (misal "dana" cocok dengan "id.dana" tetapi tidak dengan "danamon").
     */
    val allowPartialSegmentMatch: Boolean = true
) {
    fun matches(packageName: String): Boolean {
        val pkg = packageName.lowercase().trim()
        if (pkg in exactPackages) return true
        val segments = pkg.split('.')
        return segmentKeywords.any { kw ->
            if (kw.contains('.')) pkg.contains(kw) else segments.any { seg ->
                seg == kw || allowPartialSegmentMatch && seg.contains(kw) && kw.length >= 4
            }
        }
    }
}

object NotificationParserEngine {

    val supportedApps: List<SupportedAppRule> = listOf(
        // Email (Pemasukan Transfer Bank via Gmail)
        SupportedAppRule(
            id = "gmail",
            displayName = "Gmail (Transfer Bank)",
            exactPackages = setOf("com.google.android.gm", "com.google.android.gm.lite"),
            segmentKeywords = emptySet(),
            category = SourceCategory.EMAIL
        ),

        // E-Wallets
        SupportedAppRule(
            id = "gopay",
            displayName = "GoPay",
            exactPackages = setOf("com.gojek.gopay", "com.gojek.app", "com.gopay"),
            segmentKeywords = setOf("gopay", "gojek"),
            category = SourceCategory.E_WALLET
        ),
        SupportedAppRule(
            id = "dana",
            displayName = "DANA",
            exactPackages = setOf("id.dana", "com.dana"),
            segmentKeywords = setOf("dana"),
            category = SourceCategory.E_WALLET,
            // "dana" adalah bagian dari "danamon" (Bank Danamon), jadi harus cocok persis.
            allowPartialSegmentMatch = false
        ),
        SupportedAppRule(
            id = "shopeepay",
            displayName = "ShopeePay",
            exactPackages = setOf("com.shopeepay.id", "id.co.shopeepay", "com.shopeepay", "com.shopee.id"),
            segmentKeywords = setOf("shopeepay", "shopee"),
            category = SourceCategory.E_WALLET
        ),
        SupportedAppRule(
            id = "ovo",
            displayName = "OVO",
            exactPackages = setOf("ovo.id", "net.oneoryx.ovo", "com.ovo"),
            segmentKeywords = setOf("ovo"),
            category = SourceCategory.E_WALLET
        ),
        SupportedAppRule(
            id = "linkaja",
            displayName = "LinkAja",
            exactPackages = setOf("com.telkom.mwallet"),
            segmentKeywords = setOf("linkaja", "telkom.mwallet"),
            category = SourceCategory.E_WALLET
        ),

        // Mobile Banking & Digital Banks
        SupportedAppRule(
            id = "bca",
            displayName = "BCA",
            exactPackages = setOf("com.bca", "com.bca.mybca.omni.android", "com.bca.mybca", "com.bca.digital", "com.bcadigital.blu"),
            segmentKeywords = setOf("bca", "mybca", "bcadigital"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "mandiri",
            displayName = "Livin' by Mandiri",
            exactPackages = setOf("id.bmri.livin", "com.mandiri.livin", "com.bankmandiri.mandirionline"),
            segmentKeywords = setOf("livin", "mandiri", "bmri"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "bni",
            displayName = "BNI / wondr",
            exactPackages = setOf("src.com.bni", "id.bni.wondr", "id.co.bni.mbanking", "com.bni"),
            segmentKeywords = setOf("bni", "wondr"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "seabank",
            displayName = "SeaBank",
            exactPackages = setOf("id.co.bankbkemobile.digitalbank", "com.seabank"),
            segmentKeywords = setOf("seabank", "bankbkemobile"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "bri",
            displayName = "BRImo",
            exactPackages = setOf("id.co.bri.brimo"),
            segmentKeywords = setOf("brimo", "co.bri"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "jago",
            displayName = "Bank Jago",
            exactPackages = setOf("com.jago.digitalbanking", "com.jago.digital"),
            segmentKeywords = setOf("com.jago"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "bsi",
            displayName = "BSI / BYOND",
            exactPackages = setOf("com.bsm.activity2", "id.co.bankbsi.byond"),
            segmentKeywords = setOf("bankbsi", "byond", "bsm.activity"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "cimb",
            displayName = "OCTO Mobile",
            exactPackages = setOf("id.co.cimbniaga.mobile.android"),
            segmentKeywords = setOf("cimbniaga"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "permata",
            displayName = "PermataME",
            exactPackages = setOf("net.myinfosys.permatamobilex"),
            segmentKeywords = setOf("permatamobile"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "jenius",
            displayName = "Jenius",
            exactPackages = setOf("com.btpn.dc"),
            segmentKeywords = setOf("btpn.dc", "jenius"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "neobank",
            displayName = "neobank",
            exactPackages = setOf("com.bnc.finance"),
            segmentKeywords = setOf("bnc.finance", "neobank"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "allo",
            displayName = "Allo Bank",
            exactPackages = setOf("com.allo.bank"),
            segmentKeywords = setOf("allo.bank"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "superbank",
            displayName = "Superbank",
            exactPackages = setOf("com.superbank", "id.co.superbank"),
            segmentKeywords = setOf("superbank"),
            category = SourceCategory.M_BANKING
        ),
        SupportedAppRule(
            id = "krom",
            displayName = "Krom Bank",
            exactPackages = setOf("id.co.krom"),
            segmentKeywords = setOf("co.krom"),
            category = SourceCategory.M_BANKING
        )
    )

    fun findAppRule(packageName: String): SupportedAppRule? {
        return supportedApps.firstOrNull { it.matches(packageName) }
    }

    fun isSupportedPaymentApp(packageName: String): Boolean {
        return findAppRule(packageName) != null
    }

    fun getDisplayName(packageName: String): String {
        return findAppRule(packageName)?.displayName ?: "Payment App"
    }

    fun parseNotification(packageName: String, title: String, text: String): ParsedTransaction? {
        val rule = findAppRule(packageName) ?: return null

        val parser: AppNotificationParser = when (rule.id) {
            "gmail" -> GmailBankTransferParser()
            "dana" -> DanaParser()
            "gopay" -> GopayParser()
            "bca" -> BcaParser()
            else -> IndonesianBankParser(rule.displayName)
        }

        return parser.parse(title, text)
    }

    /**
     * Aturan routing transaksi otomatis:
     * - EMAIL (Gmail): HANYA mencatat pemasukan (transfer masuk dari bank resmi).
     * - M_BANKING: HANYA mencatat pengeluaran (pemasukan bank diambil eksklusif dari Gmail agar tidak tercampur notif random).
     * - E_WALLET: Mencatat baik pemasukan maupun pengeluaran.
     */
    fun shouldRecordTransaction(rule: SupportedAppRule, parsed: ParsedTransaction): Boolean {
        if (parsed.amount <= 0.0) return false
        return when (rule.category) {
            SourceCategory.EMAIL -> parsed.type == com.example.walley.model.TransactionType.INCOME
            SourceCategory.M_BANKING -> parsed.type == com.example.walley.model.TransactionType.EXPENSE
            SourceCategory.E_WALLET -> true
        }
    }
}
