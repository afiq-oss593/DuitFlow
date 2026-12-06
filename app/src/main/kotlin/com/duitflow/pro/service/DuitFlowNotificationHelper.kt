package com.duitflow.pro.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.duitflow.pro.MainActivity
import com.duitflow.pro.R
import com.duitflow.pro.data.local.DuitFlowDatabase
import com.duitflow.pro.data.local.SettingsDataStore
import com.duitflow.pro.data.model.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.util.Calendar
import java.util.Locale

object DuitFlowNotificationHelper {
    const val CHANNEL_ALERTS = "duitflow_alerts"
    const val CHANNEL_SUMMARIES = "duitflow_summaries"
    private const val PREFS_NOTIF = "duitflow_notif_prefs"

    fun isEnabled(context: Context, key: String, defaultVal: Boolean = true): Boolean =
        context.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE).getBoolean(key, defaultVal)

    fun setEnabled(context: Context, key: String, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE).edit().putBoolean(key, enabled).apply()
        if (enabled) scheduleAllSummaries(context)
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS, "Auto-Track & Amaran Bajet", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Pengesahan Auto-Track dan amaran had harian"
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_SUMMARIES, "Ringkasan Harian, Mingguan & Bulanan", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Laporan ringkasan kewangan berjadual"
                }
            )
        }
    }

    fun showNotification(context: Context, channelId: String, notifId: Int, title: String, body: String) {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(context, notifId, tapIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.duitflow_app_icon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notifId, notif) }
    }

    fun notifyAutoTrackLogged(context: Context, title: String, amount: Double, wallet: String, isOwnTransfer: Boolean) {
        if (!isEnabled(context, "notif_autotrack", true)) return
        val rm = String.format(Locale.US, "RM %.2f", amount)
        if (isOwnTransfer) {
            showNotification(context, CHANNEL_ALERTS, (System.currentTimeMillis() % 10000).toInt(), "⇄ Transfer - own ($rm)", "$wallet • Direkod sebagai not counted")
        } else {
            showNotification(context, CHANNEL_ALERTS, (System.currentTimeMillis() % 10000).toInt(), "Auto-Track: $title (-$rm)", "Ditolak daripada $wallet")
        }
    }

    fun scheduleAllSummaries(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DuitFlowSummaryReceiver::class.java)
        val pi = PendingIntent.getBroadcast(context, 7001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        runCatching {
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
        }
    }

    fun triggerSummaryNow(context: Context, forceAll: Boolean = false) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val db = DuitFlowDatabase.create(appContext)
                val settings = SettingsDataStore(appContext).settingsFlow.first()
                val txs = db.transactionDao().observeAll().first().filter {
                    !it.isDeleted && !it.category.equals("Transfer - own", ignoreCase = true)
                }
                val today = LocalDate.now()
                val ym = YearMonth.from(today)

                val dailySpent = txs.filter { it.date == today.toString() && it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                val dailyLimit = if (settings.dailyLimit > 0.0) settings.dailyLimit else 60.0
                val dailyLeft = (dailyLimit - dailySpent).coerceAtLeast(0.0)

                if (forceAll || isEnabled(appContext, "notif_daily", true)) {
                    val dailyMsg = if (dailySpent == 0.0) {
                        "Tiada belanja direkod hari ini. Baki had harian: RM ${String.format(Locale.US, "%.2f", dailyLeft)}."
                    } else {
                        "Belanja hari ini: RM ${String.format(Locale.US, "%.2f", dailySpent)} • Baki had: RM ${String.format(Locale.US, "%.2f", dailyLeft)}."
                    }
                    showNotification(appContext, CHANNEL_SUMMARIES, 8101, "📊 Ringkasan Harian DuitFlow", dailyMsg)
                }

                if (forceAll || (today.dayOfWeek == DayOfWeek.SUNDAY && isEnabled(appContext, "notif_weekly", true))) {
                    val startWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val weekTxs = txs.filter { runCatching { !LocalDate.parse(it.date).isBefore(startWeek) }.getOrDefault(false) }
                    val wExp = weekTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                    val wInc = weekTxs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
                    val topCat = weekTxs.filter { it.type == TransactionType.EXPENSE.name }
                        .groupBy { it.category }.maxByOrNull { e -> e.value.sumOf { it.amount } }?.key ?: "-"
                    showNotification(
                        appContext,
                        CHANNEL_SUMMARIES,
                        8102,
                        "📅 Ringkasan Mingguan DuitFlow",
                        "Masuk: RM ${String.format(Locale.US, "%.2f", wInc)} | Belanja: RM ${String.format(Locale.US, "%.2f", wExp)} • Tertinggi: $topCat"
                    )
                }

                if (forceAll || (today.dayOfMonth == ym.lengthOfMonth() && isEnabled(appContext, "notif_monthly", true))) {
                    val mPrefix = ym.toString()
                    val mTxs = txs.filter { it.date.startsWith(mPrefix) }
                    val mExp = mTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                    val mInc = mTxs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
                    showNotification(
                        appContext,
                        CHANNEL_SUMMARIES,
                        8103,
                        "🗓️ Ringkasan Bulanan (${ym.month.name})",
                        "Masuk: RM ${String.format(Locale.US, "%.2f", mInc)} | Belanja: RM ${String.format(Locale.US, "%.2f", mExp)} | Bersih: RM ${String.format(Locale.US, "%.2f", mInc - mExp)}"
                    )
                }
            }
        }
    }
}

class DuitFlowSummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        DuitFlowNotificationHelper.triggerSummaryNow(context, forceAll = false)
    }
}
