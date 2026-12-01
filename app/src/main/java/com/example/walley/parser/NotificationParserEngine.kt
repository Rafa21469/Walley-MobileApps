package com.example.walley.parser

data class SupportedAppRule(
    val id: String,
    val displayName: String,
    val exactPackages: Set<String>,
    val segmentKeywords: Set<String>
) {
    fun matches(packageName: String): Boolean {
        val pkg = packageName.lowercase().trim()
        if (pkg in exactPackages) return true
        val segments = pkg.split('.')
        return segmentKeywords.any { kw ->
            if (kw.contains('.')) pkg.contains(kw) else segments.any { seg -> seg == kw || seg.contains(kw) && kw.length >= 4 }
        }
    }
}

object NotificationParserEngine {

    val supportedApps: List<SupportedAppRule> = listOf(
        // E-Wallets
        SupportedAppRule(
            id = "gopay",
            displayName = "GoPay",
            exactPackages = setOf("com.gojek.gopay", "com.gojek.app", "com.gopay"),
            segmentKeywords = setOf("gopay", "gojek")
        ),
        SupportedAppRule(
            id = "dana",
            displayName = "DANA",
            exactPackages = setOf("id.dana", "com.dana"),
            segmentKeywords = setOf("dana")
        ),
        SupportedAppRule(
            id = "shopeepay",
            displayName = "ShopeePay",
            exactPackages = setOf("com.shopeepay.id", "id.co.shopeepay", "com.shopeepay", "com.shopee.id"),
            segmentKeywords = setOf("shopeepay", "shopee")
        ),
        SupportedAppRule(
            id = "ovo",
            displayName = "OVO",
            exactPackages = setOf("ovo.id", "net.oneoryx.ovo", "com.ovo"),
            segmentKeywords = setOf("ovo")
        ),
        SupportedAppRule(
            id = "linkaja",
            displayName = "LinkAja",
            exactPackages = setOf("com.telkom.mwallet"),
            segmentKeywords = setOf("linkaja", "telkom.mwallet")
        ),

        // Mobile Banking & Digital Banks
        SupportedAppRule(
            id = "bca",
            displayName = "BCA",
            exactPackages = setOf("com.bca", "com.bca.mybca.omni.android", "com.bca.mybca", "com.bca.digital", "com.bcadigital.blu"),
            segmentKeywords = setOf("bca", "mybca", "bcadigital")
        ),
        SupportedAppRule(
            id = "mandiri",
            displayName = "Livin' by Mandiri",
            exactPackages = setOf("id.bmri.livin", "com.mandiri.livin", "com.bankmandiri.mandirionline"),
            segmentKeywords = setOf("livin", "mandiri", "bmri")
        ),
        SupportedAppRule(
            id = "bni",
            displayName = "BNI / wondr",
            exactPackages = setOf("src.com.bni", "id.bni.wondr", "id.co.bni.mbanking", "com.bni"),
            segmentKeywords = setOf("bni", "wondr")
        ),
        SupportedAppRule(
            id = "seabank",
            displayName = "SeaBank",
            exactPackages = setOf("id.co.bankbkemobile.digitalbank", "com.seabank"),
            segmentKeywords = setOf("seabank", "bankbkemobile")
        ),
        SupportedAppRule(
            id = "bri",
            displayName = "BRImo",
            exactPackages = setOf("id.co.bri.brimo"),
            segmentKeywords = setOf("brimo", "co.bri")
        ),
        SupportedAppRule(
            id = "jago",
            displayName = "Bank Jago",
            exactPackages = setOf("com.jago.digitalbanking", "com.jago.digital"),
            segmentKeywords = setOf("com.jago")
        ),
        SupportedAppRule(
            id = "bsi",
            displayName = "BSI / BYOND",
            exactPackages = setOf("com.bsm.activity2", "id.co.bankbsi.byond"),
            segmentKeywords = setOf("bankbsi", "byond", "bsm.activity")
        ),
        SupportedAppRule(
            id = "cimb",
            displayName = "OCTO Mobile",
            exactPackages = setOf("id.co.cimbniaga.mobile.android"),
            segmentKeywords = setOf("cimbniaga")
        ),
        SupportedAppRule(
            id = "permata",
            displayName = "PermataME",
            exactPackages = setOf("net.myinfosys.permatamobilex"),
            segmentKeywords = setOf("permatamobile")
        ),
        SupportedAppRule(
            id = "jenius",
            displayName = "Jenius",
            exactPackages = setOf("com.btpn.dc"),
            segmentKeywords = setOf("btpn.dc", "jenius")
        ),
        SupportedAppRule(
            id = "neobank",
            displayName = "neobank",
            exactPackages = setOf("com.bnc.finance"),
            segmentKeywords = setOf("bnc.finance", "neobank")
        ),
        SupportedAppRule(
            id = "allo",
            displayName = "Allo Bank",
            exactPackages = setOf("com.allo.bank"),
            segmentKeywords = setOf("allo.bank")
        ),
        SupportedAppRule(
            id = "superbank",
            displayName = "Superbank",
            exactPackages = setOf("com.superbank", "id.co.superbank"),
            segmentKeywords = setOf("superbank")
        ),
        SupportedAppRule(
            id = "krom",
            displayName = "Krom Bank",
            exactPackages = setOf("id.co.krom"),
            segmentKeywords = setOf("co.krom")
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
            "dana" -> DanaParser()
            "gopay" -> GopayParser()
            "bca" -> BcaParser()
            else -> IndonesianBankParser(rule.displayName)
        }

        return parser.parse(title, text)
    }
}
