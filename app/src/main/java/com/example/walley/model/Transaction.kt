package com.example.walley.model

data class Transaction(
    val id: String,
    val merchant: String,
    val amount: Double,
    val type: TransactionType,
    val categoryId: String,
    val categoryName: String,
    val dateFormatted: String, // e.g. "14:30" or "14 Nov 2026"
    val dayGroup: String, // e.g. "Hari Ini", "Kemarin", "13 Nov 2026"
    val isAutoParsed: Boolean,
    val needsReview: Boolean,
    val sourceAppName: String? = null,
    val rawText: String? = null,
    val note: String? = null
) {
    companion object {
        val MOCK_TRANSACTIONS = listOf(
            Transaction(
                id = "tx_1",
                merchant = "Kopi Janji Jiwa",
                amount = 24000.0,
                type = TransactionType.EXPENSE,
                categoryId = "cat_1",
                categoryName = "Makan & Minum",
                dateFormatted = "14:20",
                dayGroup = "Hari Ini",
                isAutoParsed = true,
                needsReview = true,
                sourceAppName = "DANA",
                rawText = "Pembayaran Rp 24.000 ke Kopi Janji Jiwa via DANA berhasil."
            ),
            Transaction(
                id = "tx_2",
                merchant = "Gojek Ride",
                amount = 15000.0,
                type = TransactionType.EXPENSE,
                categoryId = "cat_2",
                categoryName = "Transport",
                dateFormatted = "08:15",
                dayGroup = "Hari Ini",
                isAutoParsed = true,
                needsReview = false,
                sourceAppName = "GoPay",
                rawText = "GoPay Rp 15.000 terpakai untuk GoRide"
            ),
            Transaction(
                id = "tx_3",
                merchant = "Transfer Masuk Proyek",
                amount = 750000.0,
                type = TransactionType.INCOME,
                categoryId = "cat_5",
                categoryName = "Pemasukan",
                dateFormatted = "19:00",
                dayGroup = "Kemarin",
                isAutoParsed = false,
                needsReview = false,
                sourceAppName = null,
                note = "Honor desain poster"
            ),
            Transaction(
                id = "tx_4",
                merchant = "Indomaret Demangan",
                amount = 45500.0,
                type = TransactionType.EXPENSE,
                categoryId = "cat_3",
                categoryName = "Belanja",
                dateFormatted = "16:45",
                dayGroup = "Kemarin",
                isAutoParsed = true,
                needsReview = false,
                sourceAppName = "BCA Mobile",
                rawText = "QRIS Rp 45.500 ke INDOMARET DEMANGAN via BCA Mobile"
            )
        )
    }
}
