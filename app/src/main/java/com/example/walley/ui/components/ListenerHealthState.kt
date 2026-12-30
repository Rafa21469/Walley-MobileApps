package com.example.walley.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.walley.service.ListenerConnection
import com.example.walley.util.ListenerHealth
import com.example.walley.util.NotificationPermissionHelper
import kotlinx.coroutines.delay

/** Keadaan pembaca notifikasi saat ini; izinnya diperiksa ulang setiap kali layar kembali aktif. */
@Composable
fun rememberListenerHealth(): ListenerHealth {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isConnected by ListenerConnection.isConnected.collectAsState()
    val waitingSince by ListenerConnection.waitingSince.collectAsState()
    var hasAccess by remember {
        mutableStateOf(NotificationPermissionHelper.isNotificationAccessGranted(context))
    }
    var waitedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime() - waitingSince) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = NotificationPermissionHelper.isNotificationAccessGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasAccess, isConnected, waitingSince) {
        waitedMs = SystemClock.elapsedRealtime() - waitingSince
        if (hasAccess && !isConnected && waitedMs < ListenerHealth.WARN_AFTER_MS) {
            delay(ListenerHealth.WARN_AFTER_MS - waitedMs)
            waitedMs = ListenerHealth.WARN_AFTER_MS
        }
    }

    return ListenerHealth.of(hasAccess, isConnected, waitedMs)
}
