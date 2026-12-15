package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.ConcurrentHashMap

sealed interface GamingAlertEvent {
    data class BannerAlert(
        val key: String,
        val packageName: String,
        val appName: String,
        val title: String,
        val body: String,
        val contentIntent: PendingIntent?,
        val replyAction: PendingIntent? = null,
        val replyInputKey: String? = null,
        val timestampMillis: Long = System.currentTimeMillis()
    ) : GamingAlertEvent

    data class IncomingCallAlert(
        val key: String,
        val packageName: String,
        val callerName: String,
        val callLabel: String,
        val answerIntent: PendingIntent?,
        val declineIntent: PendingIntent?,
        val contentIntent: PendingIntent?,
        val timestampMillis: Long = System.currentTimeMillis()
    ) : GamingAlertEvent

    data class CallDismissed(val key: String) : GamingAlertEvent
}

class TurboNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
    }

    override fun onListenerDisconnected() {
        isConnected = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()

        val appName = runCatching {
            val info = packageManager.getApplicationInfo(sbn.packageName, PackageManager.ApplicationInfoFlags.of(0L))
            packageManager.getApplicationLabel(info).toString()
        }.recoverCatching {
            @Suppress("DEPRECATION")
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrElse { sbn.packageName }

        if (notification.category == Notification.CATEGORY_CALL) {
            val actions = notification.actions.orEmpty()
            val answerAction = actions.firstOrNull { act ->
                val t = act.title?.toString()?.lowercase().orEmpty()
                t.contains("answer") || t.contains("accept") || t.contains("pick") || t.contains("join")
            }
            val declineAction = actions.firstOrNull { act ->
                val t = act.title?.toString()?.lowercase().orEmpty()
                t.contains("decline") || t.contains("reject") || t.contains("dismiss") || t.contains("hang") || t.contains("end")
            }
            _events.tryEmit(
                GamingAlertEvent.IncomingCallAlert(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    callerName = title.ifBlank { "Incoming Call" },
                    callLabel = body.ifBlank { appName },
                    answerIntent = answerAction?.actionIntent,
                    declineIntent = declineAction?.actionIntent,
                    contentIntent = notification.contentIntent
                )
            )
            return
        }

        // Ignore ongoing background service notifications unless they are messaging/important alerts
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        if (isOngoing && notification.category != Notification.CATEGORY_MESSAGE) return
        if (title.isBlank() && body.isBlank()) return

        var replyPending: PendingIntent? = null
        var replyKey: String? = null
        notification.actions.orEmpty().forEach { act ->
            val ri = act.remoteInputs?.firstOrNull()
            if (ri != null && act.actionIntent != null && replyPending == null) {
                replyPending = act.actionIntent
                replyKey = ri.resultKey
            }
        }

        val banner = GamingAlertEvent.BannerAlert(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            title = title.ifBlank { appName },
            body = body,
            contentIntent = notification.contentIntent,
            replyAction = replyPending,
            replyInputKey = replyKey
        )
        val bucket = recentByPackage.getOrPut(sbn.packageName) { ArrayDeque() }
        synchronized(bucket) {
            bucket.removeAll { it.key == banner.key }
            bucket.addFirst(banner)
            while (bucket.size > 12) bucket.removeLast()
        }
        _events.tryEmit(banner)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.notification?.category == Notification.CATEGORY_CALL) {
            _events.tryEmit(GamingAlertEvent.CallDismissed(sbn.key))
        }
    }

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set

        private val _events = MutableSharedFlow<GamingAlertEvent>(extraBufferCapacity = 24)
        val events = _events.asSharedFlow()

        private val recentByPackage = ConcurrentHashMap<String, ArrayDeque<GamingAlertEvent.BannerAlert>>()

        fun getRecentForPackage(packageName: String): List<GamingAlertEvent.BannerAlert> {
            val bucket = recentByPackage[packageName] ?: return emptyList()
            return synchronized(bucket) { bucket.toList() }
        }

        fun sendInlineReply(
            context: android.content.Context,
            alert: GamingAlertEvent.BannerAlert,
            replyText: String
        ): Boolean {
            val pending = alert.replyAction ?: return false
            val key = alert.replyInputKey ?: return false
            return runCatching {
                val bundle = Bundle().apply { putCharSequence(key, replyText) }
                val remoteInput = RemoteInput.Builder(key).build()
                val fillIntent = Intent()
                RemoteInput.addResultsToIntent(arrayOf(remoteInput), fillIntent, bundle)
                pending.send(context, 0, fillIntent)
                true
            }.getOrDefault(false)
        }

        fun buildPreviewNotification(packageName: String): GamingAlertEvent.BannerAlert =
            GamingAlertEvent.BannerAlert(
                key = "preview_msg_${System.currentTimeMillis()}",
                packageName = packageName,
                appName = "Squad Chat",
                title = "SquadMate • Ready?",
                body = "Drop Pochinki! Pushing now — floating banner preview.",
                contentIntent = null
            )

        fun buildPreviewCallPopup(packageName: String): GamingAlertEvent.IncomingCallAlert =
            GamingAlertEvent.IncomingCallAlert(
                key = "preview_call_${System.currentTimeMillis()}",
                packageName = packageName,
                callerName = "Team Captain",
                callLabel = "Incoming Voice Call • Mini-Window",
                answerIntent = null,
                declineIntent = null,
                contentIntent = null
            )

        fun emitPreviewNotification(packageName: String) {
            _events.tryEmit(buildPreviewNotification(packageName))
        }

        fun emitPreviewCallPopup(packageName: String) {
            _events.tryEmit(buildPreviewCallPopup(packageName))
        }
    }
}
