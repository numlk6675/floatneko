package com.floatneko.mobile.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.floatneko.mobile.AppApplication

class KeepAliveService : Service() {
    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, KeepAliveService::class.java)
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, KeepAliveService::class.java))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as AppApplication
        val notification = app.notifications.buildKeepAliveNotification(app.isWsConnected)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NotificationHelper.NOTIF_ID_KEEPALIVE,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_KEEPALIVE, notification)
            }
            isRunning = true
        }
        // Make sure WebSocket stays connected even if Activity was killed
        if (!app.isWsConnected) {
            val cfg = app.prefs.loadConnection()
            if (cfg.serverUrl.isNotBlank() && cfg.token.isNotBlank()) {
                app.gateway.connectWebSocket(cfg)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
