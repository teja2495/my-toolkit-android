package com.tk.myapp.feature.buzzkill

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/** Watches posted notifications and applies the first matching Buzzkill rule. */
class BuzzkillListenerService : NotificationListenerService() {

    private val store by lazy { BuzzkillStore.getInstance(this) }

    // Last text we alarmed on per notification key, so silent updates don't retrigger.
    private val alarmedContent = HashMap<String, String>()

    override fun onListenerConnected() {
        // Clean up notifications that were already showing when the listener started.
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it, dismissOnly = true) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handle(sbn, dismissOnly = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        alarmedContent.remove(sbn.key)
    }

    private fun handle(sbn: StatusBarNotification, dismissOnly: Boolean) {
        if (!store.enabled.value || sbn.packageName == packageName) return
        val text = notificationText(sbn.notification)
        val rule = store.rules.value.firstOrNull { it.matches(sbn.packageName, text) } ?: return
        if (dismissOnly && rule.action != BuzzkillAction.Dismiss) return

        when (rule.action) {
            BuzzkillAction.Dismiss -> {
                runCatching { cancelNotification(sbn.key) }
                    .onFailure { Log.w(TAG, "Failed to dismiss ${sbn.key}", it) }
                store.recordHit(rule.id)
            }
            BuzzkillAction.Alarm -> {
                // Group summaries duplicate their children; alarm on the children only.
                if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
                if (alarmedContent[sbn.key] == text) return
                alarmedContent[sbn.key] = text
                BuzzkillAlarm.start(this, sbn.packageName, appLabel(sbn.packageName), title(sbn.notification), body(sbn.notification))
                store.recordHit(rule.id)
            }
        }
    }

    private fun appLabel(packageName: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    companion object {
        private const val TAG = "Buzzkill"

        private fun title(notification: Notification): String =
            notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()

        private fun body(notification: Notification): String {
            val extras = notification.extras
            return (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        }

        /** Everything a keyword can match against: title, text, big text, sub text and inbox lines. */
        fun notificationText(notification: Notification): String {
            val extras = notification.extras ?: return ""
            val parts = buildList {
                add(extras.getCharSequence(Notification.EXTRA_TITLE))
                add(extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
                add(extras.getCharSequence(Notification.EXTRA_TEXT))
                add(extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
                add(extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
                extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.let { addAll(it) }
                add(notification.tickerText)
            }
            return parts.filterNotNull().joinToString("\n")
        }
    }
}
