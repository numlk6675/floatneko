package com.floatneko.mobile.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.floatneko.mobile.MainActivity
import com.floatneko.mobile.data.ChatMessage
import com.floatneko.mobile.data.DesktopEvent
import com.floatneko.mobile.ui.i18n.AppStrings
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class NotificationHelper(private val context: Context) {
    companion object {
        const val CHANNEL_MESSAGES = "floatneko_messages"
        const val CHANNEL_KEEPALIVE = "floatneko_keepalive"
        const val CHANNEL_DESKTOP_EVENTS = "floatneko_desktop_events"
        const val EXTRA_OPEN_DEST = "openDest"
        const val DEST_WORKBENCH = "workbench"
        private const val NOTIF_ID_DESKTOP_EVENT_LEGACY = 4001
        private const val NOTIF_ID_DESKTOP_EVENT_BASE = 4100
        private const val DESKTOP_NOTIFICATION_SLOTS = 16
        const val NOTIF_ID_KEEPALIVE = 1001
        private const val NOTIF_ID_MESSAGE_BASE = 2000
        private const val NOTIF_ID_PERMISSION = 3001
        private val STICKER_ONLY_RE = Regex("""^\[表情[:：]\s*([^\]\r\n]{1,24})\]$""")
    }

    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val desktopNotifCounter = AtomicInteger(0)
    private val activeDesktopNotifIds = Collections.synchronizedSet(mutableSetOf<Int>())

    private val recentLines = ArrayDeque<String>(6)

    init {
        ensureChannels()
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val msgChannel = NotificationChannel(
                    CHANNEL_MESSAGES,
                    "FloatNeko 消息",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "App 在后台或锁屏时收到新消息的横幅与提示音"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 90, 60, 90)
                    setShowBadge(true)
                }

                val keepAliveChannel = NotificationChannel(
                    CHANNEL_KEEPALIVE,
                    "后台连接状态",
                    NotificationManager.IMPORTANCE_MIN,
                ).apply {
                    description = "保持电脑网关连接在线以接收后台消息"
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                }

                val desktopChannel = NotificationChannel(
                    CHANNEL_DESKTOP_EVENTS,
                    "电脑完工提醒",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "电脑端会话完成或异常时的浮窗与叮铃提醒"
                    setShowBadge(true)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 70, 50, 70)
                    setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                }

                runCatching { manager.createNotificationChannel(msgChannel) }
                runCatching { manager.createNotificationChannel(keepAliveChannel) }
                runCatching { manager.createNotificationChannel(desktopChannel) }
            }
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun openChatIntent(chatId: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!chatId.isNullOrBlank()) putExtra("chatId", chatId)
        }
        return PendingIntent.getActivity(
            context,
            (chatId ?: "default").hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openWorkbenchIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "${context.packageName}.OPEN_WORKBENCH"
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DEST, DEST_WORKBENCH)
        }
        return PendingIntent.getActivity(
            context,
            NOTIF_ID_DESKTOP_EVENT_LEGACY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun notifyDesktopEvent(event: DesktopEvent, strings: AppStrings) {
        if (!hasNotificationPermission()) return
        val title = if (event.isError) strings.desktopNoticeErrorTitle else strings.desktopNoticeDoneTitle
        val body = event.summary.ifBlank { event.title.ifBlank { strings.desktopNoticeDefaultBody } }
        val notification = NotificationCompat.Builder(context, CHANNEL_DESKTOP_EVENTS)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title.format(event.projectName))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setWhen(event.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(openWorkbenchIntent())
            .build()

        synchronized(activeDesktopNotifIds) {
            val notifId = NOTIF_ID_DESKTOP_EVENT_BASE +
                Math.floorMod(desktopNotifCounter.getAndIncrement(), DESKTOP_NOTIFICATION_SLOTS)
            runCatching {
                // A slot can still be occupied after the counter wraps or the app process restarts.
                manager.cancel(notifId)
                activeDesktopNotifIds.add(notifId)
                NotificationManagerCompat.from(context).notify(notifId, notification)
            }
        }
    }

    fun clearDesktopEventNotifications() {
        synchronized(activeDesktopNotifIds) {
            runCatching { manager.cancel(NOTIF_ID_DESKTOP_EVENT_LEGACY) }
            val ids = activeDesktopNotifIds.toMutableSet()
            runCatching {
                manager.activeNotifications
                    .filter { it.notification.channelId == CHANNEL_DESKTOP_EVENTS }
                    .mapTo(ids) { it.id }
            }
            ids.forEach { id -> runCatching { manager.cancel(id) } }
            activeDesktopNotifIds.clear()
        }
    }

    fun buildKeepAliveNotification(connected: Boolean): Notification {
        val text = if (connected) "电脑网关已在线 · 界面外可接收消息提醒" else "正在等待连接电脑网关…"
        return NotificationCompat.Builder(context, CHANNEL_KEEPALIVE)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("FloatNeko")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openChatIntent())
            .build()
    }

    fun updateKeepAliveStatus(connected: Boolean) {
        if (!hasNotificationPermission()) return
        runCatching {
            NotificationManagerCompat.from(context).notify(
                NOTIF_ID_KEEPALIVE,
                buildKeepAliveNotification(connected),
            )
        }
    }

    fun notifyIncomingMessage(chatId: String, message: ChatMessage) {
        if (!hasNotificationPermission()) return
        val formatted = formatPreview(message.text)
        synchronized(recentLines) {
            recentLines.addLast(formatted)
            while (recentLines.size > 5) recentLines.removeFirst()
        }

        val inbox = NotificationCompat.InboxStyle().setBigContentTitle("FloatNeko")
        synchronized(recentLines) {
            recentLines.forEach { inbox.addLine(it) }
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("FloatNeko")
            .setContentText(formatted)
            .setStyle(if (recentLines.size > 1) inbox else NotificationCompat.BigTextStyle().bigText(formatted))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openChatIntent(chatId))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_MESSAGE_BASE, notif)
        }
    }

    fun notifyPermissionRequest(chatId: String, title: String) {
        if (!hasNotificationPermission()) return
        val notif = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("电脑操作待确认")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openChatIntent(chatId))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_PERMISSION, notif)
        }
    }

    fun clearMessageNotifications() {
        synchronized(recentLines) { recentLines.clear() }
        runCatching {
            manager.cancel(NOTIF_ID_MESSAGE_BASE)
            manager.cancel(NOTIF_ID_PERMISSION)
        }
    }

    private fun formatPreview(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "[图片]"
        val m = STICKER_ONLY_RE.matchEntire(trimmed)
        if (m != null) return "[表情] ${m.groupValues[1]}"
        return trimmed.replace(Regex("""\s+"""), " ").take(120)
    }
}
