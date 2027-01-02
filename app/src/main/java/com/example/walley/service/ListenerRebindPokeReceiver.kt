package com.example.walley.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Komponen penerima pasif tanpa aksi latar belakang.
 * Dipakai khusus oleh NotificationPermissionHelper untuk memicu sinyal ACTION_PACKAGE_CHANGED
 * secara aman ke NotificationManagerService (ManagedServices.rebindServices) tanpa pernah
 * menonaktifkan komponen WalleyNotificationListenerService itu sendiri pada Android 14/15.
 */
class ListenerRebindPokeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) = Unit
}
