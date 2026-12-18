package com.example.walley.model

/** Tindakan untuk batas anggaran saat akun Google mulai sinkron. */
sealed interface BudgetSyncAction {
    /** Dokumen cloud ada: batas di HP diganti dengan isi cloud. */
    data class UseCloud(val limits: BudgetLimits) : BudgetSyncAction

    /** Cloud belum punya dokumen, HP punya batas milik akun ini: kirim batas HP ke cloud. */
    data class PushLocal(val limits: BudgetLimits) : BudgetSyncAction

    /** Cloud dan HP sama-sama belum punya batas untuk akun ini: tetap kosong. */
    data object KeepEmpty : BudgetSyncAction
}

/**
 * Menentukan sumber batas anggaran untuk akun Google [uid] saat sinkron dimulai.
 * Fungsi murni (tanpa Firebase) supaya bisa diuji.
 *
 * @param cloud isi dokumen cloud, atau null jika dokumen belum ada.
 * @param local batas yang tersimpan di HP.
 * @param localOwner pemilik batas di HP (uid Google atau "local"), null jika belum ada.
 */
fun decideBudgetSync(
    uid: String,
    cloud: BudgetLimits?,
    local: BudgetLimits,
    localOwner: String?
): BudgetSyncAction = when {
    cloud != null -> BudgetSyncAction.UseCloud(cloud)
    localOwner == uid && local.hasAnyLimit -> BudgetSyncAction.PushLocal(local)
    else -> BudgetSyncAction.KeepEmpty
}
