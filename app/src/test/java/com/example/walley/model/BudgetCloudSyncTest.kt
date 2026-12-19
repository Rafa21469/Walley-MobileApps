package com.example.walley.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetCloudSyncTest {

    private val uid = "uidA"
    private val saved = BudgetLimits(
        monthlyLimit = 2_500_000.0,
        categoryLimits = mapOf("Transport" to 500_000.0)
    )

    @Test
    fun cloudDocumentExists_cloudWins() {
        val cloud = BudgetLimits(monthlyLimit = 4_000_000.0, categoryLimits = mapOf("Belanja" to 900_000.0))
        assertEquals(
            BudgetSyncAction.UseCloud(cloud),
            decideBudgetSync(uid, cloud = cloud, local = saved, localOwner = uid)
        )
    }

    @Test
    fun cloudDocumentExistsButEmpty_stillUsesCloud() {
        val emptyCloud = BudgetLimits()
        assertEquals(
            BudgetSyncAction.UseCloud(emptyCloud),
            decideBudgetSync(uid, cloud = emptyCloud, local = saved, localOwner = uid)
        )
    }

    @Test
    fun noCloudDocument_localOwnedBySameAccount_pushesLocal() {
        assertEquals(
            BudgetSyncAction.PushLocal(saved),
            decideBudgetSync(uid, cloud = null, local = saved, localOwner = uid)
        )
    }

    @Test
    fun noCloudDocument_localOwnedByOtherAccount_staysEmpty() {
        assertEquals(
            BudgetSyncAction.KeepEmpty,
            decideBudgetSync(uid, cloud = null, local = saved, localOwner = "uidB")
        )
    }

    @Test
    fun noCloudDocument_localModeBudget_isNotCarriedOver() {
        assertEquals(
            BudgetSyncAction.KeepEmpty,
            decideBudgetSync(uid, cloud = null, local = saved, localOwner = "local")
        )
    }

    @Test
    fun noCloudDocument_nothingSavedLocally_staysEmpty() {
        assertEquals(
            BudgetSyncAction.KeepEmpty,
            decideBudgetSync(uid, cloud = null, local = BudgetLimits(), localOwner = uid)
        )
    }
}
