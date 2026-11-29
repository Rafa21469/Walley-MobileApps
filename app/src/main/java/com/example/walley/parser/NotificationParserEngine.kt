package com.example.walley.parser

object NotificationParserEngine {
    private val parsers = mapOf(
        "com.dana" to DanaParser(),
        "com.gopay" to GopayParser(),
        "com.ovo" to DanaParser(), // fallback
        "com.shopeepay" to DanaParser(), // fallback
        "com.bca" to BcaParser(),
        "com.mandiri.livin" to BcaParser(), // fallback
        "com.seabank" to BcaParser() // fallback
    )

    fun parseNotification(packageName: String, title: String, text: String): ParsedTransaction? {
        val parser = parsers[packageName.lowercase()] ?: DanaParser()
        return parser.parse(title, text)
    }
}
