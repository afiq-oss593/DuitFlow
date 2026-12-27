package com.duitflow.pro.service

import android.app.Notification
import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.duitflow.pro.DuitFlowApp
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.components.UserProfileStorage
import com.duitflow.pro.widget.DuitFlowWidgetUpdater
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

    private val knownFinancePackages = listOf(
        "maybank" to "MAE",
        "mae" to "MAE",
        "tngdigital" to "TNG eWallet",
        "cimb" to "CIMB OCTO",
        "gxbank" to "GXBank",
        "setel" to "Setel",
        "boost" to "Boost",
        "shopeepay" to "ShopeePay",
        "ryt" to "Ryt Bank",
        "rhb" to "RHB",
        "pbb" to "Public Bank",
        "hlb" to "HLB Connect",
        "spay" to "Samsung Pay",
        "samsungpay" to "Samsung Pay",
        "samsung.android.wallet" to "Samsung Pay",
        "walletnfcrel" to "Google Wallet",
        "google.android.apps.wallet" to "Google Wallet"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        applicationContext.getSharedPreferences("duitflow_autotrack_prefs", MODE_PRIVATE)
            .edit()
            .putLong("last_listener_connected_ms", System.currentTimeMillis())
            .apply()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { requestRebind(ComponentName(this, javaClass)) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val title = (extras.getCharSequence(Notification.EXTRA_TITLE_BIG)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString().orEmpty()
        val linesText = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString(" ") { it.toString() }
            .orEmpty()
        val ticker = notification.tickerText?.toString().orEmpty()

        val body = listOf(bigText, normalText, linesText, subText, infoText, ticker)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .trim()

        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 &&
            !Regex("""(?i)(?:RM|MYR)\s*[0-9]""").containsMatchIn("$title $body")
        ) return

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
        val matchedFinance = knownFinancePackages.firstOrNull { (kw, _) -> pkgLower.contains(kw) }

        serviceScope.launch {
            val allRules = runCatching { repo.autoTrackRules.first() }.getOrDefault(emptyList())
            val prefs = applicationContext.getSharedPreferences("duitflow_autotrack_prefs", MODE_PRIVATE)
            val prefsEnabled = prefs.getStringSet("enabled_packages", emptySet()).orEmpty()
            val maybankPackages = setOf("com.maybank2u.life", "com.maybank2u.m2umobile")
            val enabledPackages = (allRules.filter { it.isEnabled }.map { it.packageName } + prefsEnabled).toMutableSet()
            val isMaybankEnabled = enabledPackages.any { it in maybankPackages || it.lowercase(Locale.US).contains("maybank") }
            if (isMaybankEnabled) {
                enabledPackages.addAll(maybankPackages)
            }

            val isMaybankPkg = sbn.packageName in maybankPackages || pkgLower.contains("maybank") || pkgLower.contains(".mae")
            val ruleForPkg = allRules.firstOrNull { it.packageName == sbn.packageName }
                ?: if (isMaybankPkg && isMaybankEnabled) {
                    allRules.firstOrNull { it.isEnabled && (it.packageName in maybankPackages || it.packageName.lowercase(Locale.US).contains("maybank")) }
                } else null

            // Dynamic all-apps scope: process ANY package toggled ON in Auto-Track Settings (DB or SharedPreferences),
            // plus known Malaysian finance packages unless explicitly disabled by the user.
            val isExplicitlyDisabled = ruleForPkg != null && !ruleForPkg.isEnabled
            val isUserEnabled = sbn.packageName in enabledPackages || (isMaybankPkg && isMaybankEnabled)
            if (!isUserEnabled) {
                if (isExplicitlyDisabled || matchedFinance == null) {
                    appendListenerLog(prefs, sbn.packageName, title, "SKIP_DISABLED")
                    return@launch
                }
            }

            val prefsWalletName = prefs.getString("wallet_map_${sbn.packageName}", null).orEmpty()
            val baseWalletName = when {
                ruleForPkg?.targetAccountName?.isNotBlank() == true -> ruleForPkg.targetAccountName
                prefsWalletName.isNotBlank() -> prefsWalletName
                ruleForPkg?.appName?.isNotBlank() == true -> ruleForPkg.appName
                isSamsungPayPkg -> "Samsung Pay"
                matchedFinance != null -> matchedFinance.second
                else -> runCatching {
                    val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
                    packageManager.getApplicationLabel(ai).toString()
                }.getOrDefault(sbn.packageName)
            }

            val parsedFromParser = NotificationPaymentParser.parse(
                appName = baseWalletName,
                packageName = sbn.packageName,
                title = title,
                body = body
            )
            if (parsedFromParser == null) {
                appendListenerLog(prefs, sbn.packageName, "$title | $body".take(80), "SKIP_PARSER")
                return@launch
            }

            val parsed = TransactionItem(
                id = UUID.randomUUID().toString(),
                title = parsedFromParser.title,
                amount = parsedFromParser.amount,
                type = parsedFromParser.type,
                category = parsedFromParser.category,
                subcategory = parsedFromParser.subcategory,
                accountId = "",
                accountName = parsedFromParser.channelLabel.ifBlank { baseWalletName },
                date = LocalDate.now().toString(),
                icon = parsedFromParser.icon
            )

            val amtKey = "${parsed.type.name}|${String.format(Locale.US, "%.2f", parsed.amount)}"
            val lastSameAmtMs = recentAmountDedupe[amtKey]
            if (lastSameAmtMs != null && (nowMs - lastSameAmtMs) < 60_000L) return@launch
            recentAmountDedupe[amtKey] = nowMs
            if (recentAmountDedupe.size > 100) {
                recentAmountDedupe.entries.removeIf { (nowMs - it.value) > 120_000L }
            }

            val allAccounts = runCatching { repo.accounts.first() }.getOrDefault(emptyList())
            val maeAccount = allAccounts.firstOrNull { it.name.equals("MAE", ignoreCase = true) }
            val resolvedAccount = when {
                isSamsungPayPkg && maeAccount != null -> maeAccount
                ruleForPkg?.targetAccountId?.isNotBlank() == true -> repo.resolveAutoTrackAccount(ruleForPkg.targetAccountId)
                matchedFinance != null -> allAccounts.firstOrNull {
                    it.name.contains(matchedFinance.second, ignoreCase = true) ||
                        it.name.contains(matchedFinance.first, ignoreCase = true)
                } ?: maeAccount ?: allAccounts.firstOrNull()
                else -> allAccounts.firstOrNull()
            }

            val ownerName = UserProfileStorage.getCustomName(applicationContext)?.lowercase(Locale.US).orEmpty()
            val fullNotifLower = "$title $body".lowercase(Locale.US)
            val isOwnTransfer = (fullNotifLower.contains("transfer") || fullNotifLower.contains("duitnow") ||
                fullNotifLower.contains("top up") || fullNotifLower.contains("reload") || fullNotifLower.contains("pemindahan")) &&
                ((ownerName.length >= 3 && fullNotifLower.contains(ownerName)) ||
                    fullNotifLower.contains("afiq") ||
                    fullNotifLower.contains("own account") ||
                    fullNotifLower.contains("akaun sendiri") ||
                    fullNotifLower.contains("to your"))

            val displayChannel = NotificationPaymentParser.detectPaymentChannel(
                appName = resolvedAccount?.name ?: baseWalletName,
                packageName = sbn.packageName,
                combinedText = "$title $body",
                type = parsed.type
            )

            val finalTx = parsed.copy(
                title = if (isOwnTransfer) "Transfer - own" else parsed.title,
                category = if (isOwnTransfer) "Transfer - own" else parsed.category,
                subcategory = if (isOwnTransfer) "" else parsed.subcategory,
                icon = if (isOwnTransfer) "⇄" else parsed.icon,
                accountId = resolvedAccount?.id ?: (ruleForPkg?.targetAccountId ?: ""),
                accountName = displayChannel
            )
            repo.saveTransaction(finalTx)
            appendListenerLog(prefs, sbn.packageName, "${finalTx.title} RM${String.format(Locale.US, "%.2f", finalTx.amount)} (${finalTx.accountName})", "SAVED")
            DuitFlowWidgetUpdater.refreshAll(applicationContext)
            DuitFlowNotificationHelper.notifyAutoTrackLogged(
                applicationContext,
                finalTx.title,
                finalTx.amount,
                finalTx.accountName,
                isOwnTransfer
            )
        }
    }

    private fun appendListenerLog(prefs: android.content.SharedPreferences, pkg: String, summary: String, status: String) {
        val time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
        val cleanSummary = summary.replace("\n", " ").replace("|", " ").take(70)
        val entry = "$time [$status] $pkg: $cleanSummary"
        val prev = prefs.getString("listener_debug_log", "").orEmpty()
        val lines = (listOf(entry) + prev.lines().filter { it.isNotBlank() }).take(15)
        prefs.edit().putString("listener_debug_log", lines.joinToString("\n")).apply()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
