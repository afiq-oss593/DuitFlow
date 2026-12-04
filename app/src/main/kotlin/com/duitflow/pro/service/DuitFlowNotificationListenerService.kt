package com.duitflow.pro.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.duitflow.pro.DuitFlowApp
import com.duitflow.pro.data.model.TransactionItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DuitFlowNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentHashes = ConcurrentHashMap<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val body = if (bigText.length >= normalText.length) bigText else normalText

        if (title.isBlank() && body.isBlank()) return

        // Deduplicate rapid re-posts of the same notification within 15 seconds
        val nowMs = System.currentTimeMillis()
        val fingerprint = "${sbn.packageName}|$title|$body"
        val prevMs = recentHashes[fingerprint]
        if (prevMs != null && (nowMs - prevMs) < 15_000L) return
        recentHashes[fingerprint] = nowMs
        if (recentHashes.size > 100) {
            recentHashes.entries.removeIf { (nowMs - it.value) > 60_000L }
        }

        val app = applicationContext as? DuitFlowApp ?: return
        val repo = app.container.repository

        serviceScope.launch {
            val rule = repo.getEnabledAutoTrackRule(sbn.packageName) ?: return@launch
            val parsed = NotificationPaymentParser.parse(
                appName = rule.appName,
                packageName = sbn.packageName,
                title = title,
                body = body
            ) ?: return@launch

            val account = repo.resolveAutoTrackAccount(rule.targetAccountId)
            repo.saveTransaction(
                TransactionItem(
                    id = UUID.randomUUID().toString(),
                    title = parsed.title,
                    amount = parsed.amount,
                    type = parsed.type,
                    category = parsed.category,
                    subcategory = parsed.subcategory,
                    accountId = account?.id ?: rule.targetAccountId,
                    accountName = account?.name ?: rule.targetAccountName,
                    date = LocalDate.now().toString(),
                    icon = parsed.icon
                )
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
