package com.duitflow.pro.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.duitflow.pro.DuitFlowApp
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.components.UserProfileStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DuitFlowNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentHashes = ConcurrentHashMap<String, Long>()
    private val recentAmountDedupe = ConcurrentHashMap<String, Long>()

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
        val pkgLower = sbn.packageName.lowercase(Locale.US)
        val isSamsungPayPkg = pkgLower.contains("spay") || pkgLower.contains("samsungpay") || pkgLower.contains("samsung.android.wallet")

        serviceScope.launch {
            val rule = repo.getEnabledAutoTrackRule(sbn.packageName)
            if (rule == null && !isSamsungPayPkg) return@launch

            val effectiveAppName = when {
                isSamsungPayPkg -> "Samsung Pay"
                rule != null -> rule.appName
                else -> sbn.packageName
            }

            val parsed: TransactionItem? = NotificationPaymentParser.parse(
                appName = effectiveAppName,
                packageName = sbn.packageName,
                title = title,
                body = body
            )?.let { p ->
                TransactionItem(
                    id = UUID.randomUUID().toString(),
                    title = p.title,
                    amount = p.amount,
                    type = p.type,
                    category = p.category,
                    subcategory = p.subcategory,
                    accountId = "",
                    accountName = effectiveAppName,
                    date = LocalDate.now().toString(),
                    icon = p.icon
                )
            } ?: if (isSamsungPayPkg) parseSamsungPayFallback(title, body) else null

            parsed ?: return@launch

            val amtKey = "${parsed.type.name}|${String.format(Locale.US, "%.2f", parsed.amount)}"
            val lastSameAmtMs = recentAmountDedupe[amtKey]
            if (lastSameAmtMs != null && (nowMs - lastSameAmtMs) < 60_000L) return@launch
            recentAmountDedupe[amtKey] = nowMs
            if (recentAmountDedupe.size > 100) {
                recentAmountDedupe.entries.removeIf { (nowMs - it.value) > 120_000L }
            }

            val allAccounts = runCatching { repo.accounts.first() }.getOrDefault(emptyList())
            val maeAccount = allAccounts.firstOrNull { it.name.equals("MAE", ignoreCase = true) }
            val resolvedAccount = if (isSamsungPayPkg && maeAccount != null) {
                maeAccount
            } else if (rule != null) {
                repo.resolveAutoTrackAccount(rule.targetAccountId)
            } else {
                maeAccount ?: allAccounts.firstOrNull()
            }

            val ownerName = UserProfileStorage.getCustomName(applicationContext)?.lowercase(Locale.US).orEmpty()
            val fullNotifLower = "$title $body".lowercase(Locale.US)
            val isOwnTransfer = (fullNotifLower.contains("transfer") || fullNotifLower.contains("duitnow") || fullNotifLower.contains("top up") || fullNotifLower.contains("reload")) &&
                ((ownerName.length >= 3 && fullNotifLower.contains(ownerName)) || fullNotifLower.contains("afiq") || fullNotifLower.contains("own account") || fullNotifLower.contains("to your"))

            val finalTx = parsed.copy(
                title = if (isOwnTransfer) "Transfer - own" else parsed.title,
                category = if (isOwnTransfer) "Transfer - own" else parsed.category,
                subcategory = if (isOwnTransfer) "" else parsed.subcategory,
                icon = if (isOwnTransfer) "⇄" else parsed.icon,
                accountId = resolvedAccount?.id ?: (rule?.targetAccountId ?: ""),
                accountName = resolvedAccount?.name ?: (rule?.targetAccountName ?: "MAE")
            )
            repo.saveTransaction(finalTx)
            DuitFlowNotificationHelper.notifyAutoTrackLogged(applicationContext, finalTx.title, finalTx.amount, finalTx.accountName, isOwnTransfer)
        }
    }

    private fun parseSamsungPayFallback(title: String, body: String): TransactionItem? {
        val full = "$title $body".trim()
        val lower = full.lowercase(Locale.US)
        val ignored = listOf("otp", "tac", "verification", "promo", "cashback", "points", "reward", "failed", "declined", "unsuccessful")
        if (ignored.any { lower.contains(it) }) return null

        val amtRegex = Regex("""(?:RM|MYR)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        val match = amtRegex.find(full) ?: return null
        val amount = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0.0) return null

        val merchant = title
            .replace(amtRegex, "")
            .replace("Samsung Pay", "", ignoreCase = true)
            .replace("Samsung Wallet", "", ignoreCase = true)
            .trim(' ', '-', ':', '|', '•')
            .ifBlank { "Samsung Pay (MAE)" }

        return TransactionItem(
            id = UUID.randomUUID().toString(),
            title = merchant,
            amount = amount,
            type = TransactionType.EXPENSE,
            category = "Keperluan",
            subcategory = "",
            accountId = "",
            accountName = "MAE",
            date = LocalDate.now().toString(),
            icon = SubcategoryIconResolver.resolveIcon("Keperluan", "", false)
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}

