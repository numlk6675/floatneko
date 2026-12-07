package com.floatneko.mobile

import android.app.Application
import com.floatneko.mobile.data.GatewayClient
import com.floatneko.mobile.data.GatewayEvent
import com.floatneko.mobile.data.PreferencesStore
import com.floatneko.mobile.service.NotificationHelper
import com.floatneko.mobile.service.KeepAliveService
import com.floatneko.mobile.service.SoundEffects
import com.floatneko.mobile.ui.i18n.resolveAppStrings
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppApplication : Application() {
    private val safeHandler = CoroutineExceptionHandler { _, _ -> }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + safeHandler)

    lateinit var prefs: PreferencesStore
        private set
    lateinit var gateway: GatewayClient
        private set
    lateinit var soundEffects: SoundEffects
        private set
    lateinit var notifications: NotificationHelper
        private set

    @Volatile
    var isForeground: Boolean = false
        private set

    @Volatile
    var isWsConnected: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = PreferencesStore(this)
        gateway = GatewayClient(appScope) { isForeground }
        soundEffects = SoundEffects(this)
        notifications = NotificationHelper(this)

        observeForSoundAndNotifications()
    }

    fun setForeground(foreground: Boolean) {
        isForeground = foreground
        if (foreground) {
            notifications.clearMessageNotifications()
            notifications.clearDesktopEventNotifications()
            syncKeepAliveService()
        }
    }

    fun syncKeepAliveService() {
        val enabled = prefs.loadNotificationsEnabled()
        if (enabled && notifications.hasNotificationPermission()) {
            if (!KeepAliveService.isRunning) {
                KeepAliveService.start(this)
            } else {
                notifications.updateKeepAliveStatus(isWsConnected)
            }
        } else if (!enabled && KeepAliveService.isRunning) {
            KeepAliveService.stop(this)
        }
    }

    private fun observeForSoundAndNotifications() {
        appScope.launch(Dispatchers.Main.immediate) {
            gateway.events.collect { event ->
                when (event) {
                    is GatewayEvent.Connected -> {
                        isWsConnected = event.connected
                        if (KeepAliveService.isRunning) {
                            notifications.updateKeepAliveStatus(event.connected)
                        }
                    }
                    is GatewayEvent.AssistantDone -> {
                        if (isForeground) {
                            if (prefs.loadSoundEnabled()) {
                                soundEffects.playReceive()
                            }
                        } else {
                            if (prefs.loadNotificationsEnabled()) {
                                notifications.notifyIncomingMessage(event.chatId, event.message)
                            }
                        }
                    }
                    is GatewayEvent.DesktopEventReceived -> {
                        if (isForeground && event.receivedInForeground) {
                            if (prefs.loadSoundEnabled()) soundEffects.playCompletionChime()
                        } else if (!isForeground && !event.receivedInForeground && prefs.loadNotificationsEnabled()) {
                            notifications.notifyDesktopEvent(event.event, resolveAppStrings(prefs.loadLanguage()))
                        }
                    }
                    is GatewayEvent.Permission -> {
                        if (!isForeground && prefs.loadNotificationsEnabled()) {
                            notifications.notifyPermissionRequest(event.request.chatId, event.request.title)
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    override fun onTerminate() {
        soundEffects.release()
        gateway.dispose()
        super.onTerminate()
    }
}
