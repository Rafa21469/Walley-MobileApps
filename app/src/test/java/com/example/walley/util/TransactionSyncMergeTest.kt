package com.example.walley.util

import com.example.walley.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionSyncMergeTest {

    private fun tx(id: String, updatedAt: Long, merchant: String = "Warkop", rawText: String? = null) = TransactionEntity(
        id = id, merchant = merchant, amount = 10000.0, type = "EXPENSE", categoryId = "cat_1",
        categoryName = "Makan & Minum", timestamp = 1L, dayGroup = "Hari ini", isAutoParsed = false,
        needsReview = false, rawText = rawText, updatedAt = updatedAt
    )

    private fun remote(id: String, updatedAt: Long, deleted: Boolean = false, merchant: String = "Warkop") =
        RemoteTransaction(tx(id, updatedAt, merchant), deleted)

    @Test
    fun deletedInCloud_isRemovedLocally_andNotUploadedAgain() {
        // HP lain menghapus "a" (tanda hapus di cloud lebih baru dari salinan di HP ini).
        val plan = TransactionSyncMerge.plan(
            local = listOf(tx("a", 100)),
            tombstones = emptyMap(),
            remote = listOf(remote("a", 200, deleted = true)),
            pushLocalOnly = true
        )
        assertEquals(listOf("a"), plan.deleteLocal)
        assertTrue(plan.pushRemote.isEmpty())
        assertTrue(plan.upsertLocal.isEmpty())
    }

    @Test
    fun deletedOnThisPhone_isNotRestoredFromCloud_andCloudGetsMarked() {
        // Penghapusan di HP ini belum sampai ke cloud (misalnya sedang offline).
        val plan = TransactionSyncMerge.plan(
            local = emptyList(),
            tombstones = mapOf("a" to 300L),
            remote = listOf(remote("a", 200)),
            pushLocalOnly = true
        )
        assertTrue(plan.upsertLocal.isEmpty())
        assertEquals(mapOf("a" to 300L), plan.markDeletedRemote)
    }

    @Test
    fun editedInCloudAfterLocalDelete_comesBack() {
        val plan = TransactionSyncMerge.plan(
            local = emptyList(),
            tombstones = mapOf("a" to 100L),
            remote = listOf(remote("a", 200)),
            pushLocalOnly = true
        )
        assertEquals(listOf("a"), plan.upsertLocal.map { it.id })
        assertEquals(listOf("a"), plan.dropTombstones)
        assertTrue(plan.markDeletedRemote.isEmpty())
    }

    @Test
    fun newerVersionWins_inBothDirections() {
        val plan = TransactionSyncMerge.plan(
            local = listOf(tx("cloudNewer", 100, "Lama"), tx("localNewer", 300, "Baru di HP"), tx("same", 50)),
            tombstones = emptyMap(),
            remote = listOf(remote("cloudNewer", 200, merchant = "Baru di cloud"), remote("localNewer", 200), remote("same", 50)),
            pushLocalOnly = true
        )
        assertEquals(listOf("Baru di cloud"), plan.upsertLocal.map { it.merchant })
        assertEquals(listOf("Baru di HP"), plan.pushRemote.map { it.merchant })
    }

    @Test
    fun cloudUpdate_keepsNotificationTextStoredOnlyOnPhone() {
        val plan = TransactionSyncMerge.plan(
            local = listOf(tx("a", 100, rawText = "Pembayaran Rp10.000 berhasil")),
            tombstones = emptyMap(),
            remote = listOf(remote("a", 200)),
            pushLocalOnly = true
        )
        assertEquals("Pembayaran Rp10.000 berhasil", plan.upsertLocal.single().rawText)
    }

    @Test
    fun newInCloud_isDownloaded_andLocalOnlyIsUploaded() {
        val plan = TransactionSyncMerge.plan(
            local = listOf(tx("lokal", 100)),
            tombstones = emptyMap(),
            remote = listOf(remote("cloud", 100)),
            pushLocalOnly = true
        )
        assertEquals(listOf("cloud"), plan.upsertLocal.map { it.id })
        assertEquals(listOf("lokal"), plan.pushRemote.map { it.id })
    }

    @Test
    fun realtimeChanges_doNotUploadUnrelatedLocalTransactions() {
        val plan = TransactionSyncMerge.plan(
            local = listOf(tx("lokal", 100)),
            tombstones = emptyMap(),
            remote = listOf(remote("cloud", 100)),
            pushLocalOnly = false
        )
        assertTrue(plan.pushRemote.isEmpty())
    }

    @Test
    fun deletedInCloud_butMissingLocally_doesNothing() {
        val plan = TransactionSyncMerge.plan(
            local = emptyList(),
            tombstones = emptyMap(),
            remote = listOf(remote("a", 200, deleted = true)),
            pushLocalOnly = true
        )
        assertTrue(plan.upsertLocal.isEmpty() && plan.deleteLocal.isEmpty() && plan.pushRemote.isEmpty())
    }
}
