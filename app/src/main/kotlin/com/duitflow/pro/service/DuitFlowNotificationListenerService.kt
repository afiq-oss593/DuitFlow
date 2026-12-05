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


private fun resolveSmartWalletName(pkg: String, fullText: String, fallbackName: String): String {
    val p = pkg.lowercase()
    val t = fullText.lowercase()
    return when {
        p.contains("spay") || p.contains("samsungpay") || t.contains("samsung pay") || t.contains("samsung wallet") -> "Samsung Pay"
        p.contains("walletnfcrel") || t.contains("google wallet") || t.contains("google pay") -> "Google Wallet"
        p.contains("tng") || t.contains("touch 'n go") || t.contains("tng ewallet") || t.contains("tng digital") -> "Touch 'n Go eWallet"
        p.contains("shopee") || t.contains("shopeepay") || t.contains("spaylater") -> "ShopeePay"
        p.contains("maybank") || t.contains("mae") -> "MAE"
        t.contains("maybank2u") || t.contains("maybank") -> "Maybank2u"
        p.contains("cimb") || t.contains("cimb octo") || t.contains("cimb") -> "CIMB Bank / OCTO"
        p.contains("grab") || t.contains("grabpay") -> "GrabPay"
        p.contains("myboost") || t.contains("boost ewallet") || t.contains("boost pay") -> "Boost eWallet"
        p.contains("bigpay") || t.contains("bigpay") -> "BigPay"
        p.contains("setel") || t.contains("setel") -> "Setel"
        p.contains("gxbank") || t.contains("gxbank") -> "GXBank"
        p.contains("aeon") || t.contains("aeon bank") || t.contains("aeon wallet") || t.contains("aeon credit") -> "AEON Bank"
        p.contains("publicbank") || t.contains("public bank") || t.contains("mypb") -> "Public Bank"
        p.contains("rhb") || t.contains("rhb") -> "RHB Bank"
        p.contains("hongleong") || t.contains("hong leong") || t.contains("hlb") -> "Hong Leong Bank"
        p.contains("ambank") || t.contains("ambank") || t.contains("amonline") -> "AmBank"
        p.contains("bankislam") || t.contains("bank islam") || t.contains("bimb") -> "Bank Islam"
        p.contains("bankrakyat") || t.contains("bank rakyat") || t.contains("irakyat") -> "Bank Rakyat"
        p.contains("bsn") || t.contains("mybsn") || t.contains("bsn") -> "BSN"
        p.contains("affin") || t.contains("affin") -> "Affin Bank"
        p.contains("alliance") || t.contains("alliance") -> "Alliance Bank"
        p.contains("muamalat") || t.contains("muamalat") -> "Bank Muamalat"
        p.contains("agrobank") || t.contains("agrobank") -> "Agrobank"
        p.contains("uob") || t.contains("uob") -> "UOB Malaysia"
        p.contains("ocbc") || t.contains("ocbc") -> "OCBC Bank"
        p.contains("hsbc") || t.contains("hsbc") -> "HSBC Malaysia"
        p.contains("scb") || t.contains("standard chartered") -> "Standard Chartered"
        p.contains("atome") || t.contains("atome") -> "Atome"
        p.contains("transferwise") || t.contains("wise") -> "Wise"
        else -> fallbackName
    }
}
