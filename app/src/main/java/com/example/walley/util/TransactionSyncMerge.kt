package com.example.walley.util

import com.example.walley.data.local.entity.TransactionEntity

/** Satu dokumen transaksi dari cloud. [deleted] = transaksi sudah dihapus (tanda hapus). */
data class RemoteTransaction(val tx: TransactionEntity, val deleted: Boolean)

/** Hasil perbandingan data HP dan cloud: apa yang harus diubah di masing-masing sisi. */
data class SyncPlan(
    val upsertLocal: List<TransactionEntity> = emptyList(),
    val deleteLocal: List<String> = emptyList(),
    val pushRemote: List<TransactionEntity> = emptyList(),
    /** id transaksi yang harus diberi tanda hapus di cloud, beserta waktu hapusnya. */
    val markDeletedRemote: Map<String, Long> = emptyMap(),
    /** Tanda hapus lokal yang tidak berlaku lagi karena transaksinya diubah lagi di cloud. */
    val dropTombstones: List<String> = emptyList()
)

/**
 * Aturan gabung transaksi saat sinkron. Murni Kotlin supaya bisa diuji tanpa Firebase.
 *
 * - Versi dengan `updatedAt` paling baru yang dipakai, ke arah mana pun.
 * - Transaksi yang dihapus disimpan sebagai tanda hapus (di HP dan di cloud), sehingga tidak muncul
 *   lagi dan tidak diunggah ulang oleh HP lain yang masih menyimpan salinannya.
 * - Teks notifikasi asli ([TransactionEntity.rawText]) hanya ada di HP, jadi tidak ditimpa oleh data cloud.
 */
object TransactionSyncMerge {

    /**
     * @param tombstones id transaksi yang dihapus di HP ini -> waktu hapus.
     * @param remote dokumen cloud. Saat sinkron awal ini berisi semua dokumen; untuk listener realtime
     *   hanya dokumen yang berubah.
     * @param pushLocalOnly unggah transaksi HP yang belum ada di cloud (hanya saat sinkron awal).
     */
    fun plan(
        local: List<TransactionEntity>,
        tombstones: Map<String, Long>,
        remote: List<RemoteTransaction>,
        pushLocalOnly: Boolean
    ): SyncPlan {
        val localById = local.associateBy { it.id }
        val upsertLocal = mutableListOf<TransactionEntity>()
        val deleteLocal = mutableListOf<String>()
        val pushRemote = mutableListOf<TransactionEntity>()
        val markDeletedRemote = linkedMapOf<String, Long>()
        val dropTombstones = mutableListOf<String>()

        remote.forEach { r ->
            val id = r.tx.id
            val mine = localById[id]
            val deletedAt = tombstones[id]
            when {
                r.deleted -> if (mine != null) {
                    // Diubah di HP ini setelah dihapus di tempat lain: perubahan terbaru yang menang.
                    if (mine.updatedAt > r.tx.updatedAt) pushRemote += mine else deleteLocal += id
                }
                mine != null -> when {
                    r.tx.updatedAt > mine.updatedAt -> upsertLocal += r.tx.copy(rawText = mine.rawText ?: r.tx.rawText)
                    mine.updatedAt > r.tx.updatedAt -> pushRemote += mine
                }
                deletedAt != null -> if (deletedAt >= r.tx.updatedAt) {
                    markDeletedRemote[id] = deletedAt
                } else {
                    upsertLocal += r.tx
                    dropTombstones += id
                }
                else -> upsertLocal += r.tx
            }
        }

        if (pushLocalOnly) {
            val remoteIds = remote.map { it.tx.id }.toSet()
            local.filter { it.id !in remoteIds }.forEach { pushRemote += it }
        }

        return SyncPlan(upsertLocal, deleteLocal, pushRemote, markDeletedRemote, dropTombstones)
    }
}
