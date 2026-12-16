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
import com.duitflow.pro.widget.DuitFlowWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
    const val CHANNEL_BUDGET = "duitflow_budget"
    private const val PREFS_NOTIF = "duitflow_notif_prefs"

    const val KEY_AUTOTRACK = "notif_autotrack"
    const val KEY_BUDGET_ALERT = "notif_budget_alert"
    const val KEY_LOG_REMINDER = "notif_log_reminder"
    const val KEY_BILL_REMINDER = "notif_bill_reminder"
    const val KEY_DAILY = "notif_daily"
    const val KEY_WEEKLY = "notif_weekly"
    const val KEY_MONTHLY = "notif_monthly"

    private val notifScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun isEnabled(context: Context, key: String, defaultVal: Boolean = true): Boolean =
        context.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE).getBoolean(key, defaultVal)

    fun setEnabled(context: Context, key: String, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE).edit().putBoolean(key, enabled).apply()
        scheduleAllSummaries(context)
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS, "Auto-Track & Peringatan Log", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Pengesahan Auto-Track dan peringatan log harian"
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_BUDGET, "Amaran Bajet & Bil Komitmen", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Amaran had belanja harian (80%/100%) dan bil komitmen"
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_SUMMARIES, "Ringkasan Harian, Mingguan & Bulanan", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Laporan ringkasan kewangan berjadual"
                }
            )
        }
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notifId: Int,
        title: String,
        body: String,
        addQuickLogAction: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.duitflow.pro.NOTIF_TAP_$notifId"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_duitflow)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)

        if (addQuickLogAction) {
            val quickIntent = Intent(context, com.duitflow.pro.QuickLogActivity::class.java).apply {
                action = "com.duitflow.pro.NOTIF_ADD_$notifId"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(DuitFlowWidgetUpdater.EXTRA_INITIAL_TX_TYPE, TransactionType.EXPENSE.name)
            }
            val quickPi = PendingIntent.getActivity(
                context,
                notifId + 10000,
                quickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "+ Log Belanja", quickPi)
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
            true
        }.getOrDefault(false)
    }

    fun notifyAutoTrackLogged(context: Context, title: String, amount: Double, wallet: String, isOwnTransfer: Boolean) {
        if (!isEnabled(context, KEY_AUTOTRACK, true)) return
        val rm = String.format(Locale.US, "RM %.2f", amount)
        val notifId = 8300 + ((System.currentTimeMillis() % 90).toInt())
        if (isOwnTransfer) {
            showNotification(
                context,
                CHANNEL_ALERTS,
                notifId,
                "⇄ Transfer - own ($rm)",
                "$wallet • Direkod sebagai not counted"
            )
        } else {
            showNotification(
                context,
                CHANNEL_ALERTS,
                notifId,
                "Auto-Track: $title (-$rm)",
                "Ditolak daripada $wallet",
                addQuickLogAction = true
            )
        }
    }

    fun checkDailyBudgetAlert(context: Context) {
        val appContext = context.applicationContext
        if (!isEnabled(appContext, KEY_BUDGET_ALERT, true)) return
        notifScope.launch {
            runCatching {
                val db = DuitFlowDatabase.create(appContext)
                val settings = SettingsDataStore(appContext).settingsFlow.first()
                val sym = settings.currencySymbol.ifBlank { "RM" }
                val today = LocalDate.now()
                val todayStr = today.toString()
                val dailyLimit = if (settings.dailyLimit > 0.0) settings.dailyLimit else 100.0
                if (dailyLimit <= 0.0) return@runCatching

                val todaySpent = db.transactionDao().observeAll().first()
                    .filter {
                        !it.isDeleted &&
                            it.date == todayStr &&
                            it.type == TransactionType.EXPENSE.name &&
                            !it.category.equals("Transfer - own", ignoreCase = true)
                    }
                    .sumOf { it.amount }

                val prefs = appContext.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
                val overKey = "budget_alert_over_$todayStr"
                val warnKey = "budget_alert_80_$todayStr"

                if (todaySpent > dailyLimit && !prefs.getBoolean(overKey, false)) {
                    prefs.edit().putBoolean(overKey, true).putBoolean(warnKey, true).apply()
                    val overBy = todaySpent - dailyLimit
                    showNotification(
                        appContext,
                        CHANNEL_BUDGET,
                        8402,
                        "⚠️ Melebihi Had Harian!",
                        "Belanja hari ini $sym ${fmt(todaySpent)} telah melebihi had $sym ${fmt(dailyLimit)} sebanyak $sym ${fmt(overBy)}."
                    )
                } else if (todaySpent >= dailyLimit * 0.8 && todaySpent <= dailyLimit && !prefs.getBoolean(warnKey, false)) {
                    prefs.edit().putBoolean(warnKey, true).apply()
                    val left = (dailyLimit - todaySpent).coerceAtLeast(0.0)
                    val pct = ((todaySpent / dailyLimit) * 100.0).toInt().coerceIn(80, 100)
                    showNotification(
                        appContext,
                        CHANNEL_BUDGET,
                        8401,
                        "⚡ $pct% Had Harian Digunakan",
                        "Sudah belanja $sym ${fmt(todaySpent)} hari ini. Baki had tinggal $sym ${fmt(left)}."
                    )
                }
            }
        }
    }

    fun scheduleAllSummaries(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reminderOn = isEnabled(context, KEY_LOG_REMINDER, true)
        val billOn = isEnabled(context, KEY_BILL_REMINDER, true)
        val summaryOn = isEnabled(context, KEY_DAILY, true) ||
            isEnabled(context, KEY_WEEKLY, true) ||
            isEnabled(context, KEY_MONTHLY, true)

        data class Slot(val reqCode: Int, val hour: Int, val minute: Int, val enabled: Boolean)
        val slots = listOf(
            Slot(7009, 9, 0, billOn),
            Slot(7012, 12, 0, reminderOn),
            Slot(7016, 16, 0, reminderOn),
            Slot(7021, 21, 30, summaryOn),
            Slot(7022, 22, 0, reminderOn)
        )

        slots.forEach { slot ->
            val intent = Intent(context, DuitFlowSummaryReceiver::class.java).apply {
                action = "com.duitflow.pro.ALARM_SLOT_${slot.reqCode}"
                putExtra("SLOT_HOUR", slot.hour)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                slot.reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (!slot.enabled) {
                runCatching { am.cancel(pi) }
                return@forEach
            }
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, slot.hour)
                set(Calendar.MINUTE, slot.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                }
            }
        }
    }

    fun triggerSlot(context: Context, slotHour: Int) {
        scheduleAllSummaries(context)
        val appContext = context.applicationContext

        if (slotHour == 9) {
            if (!isEnabled(appContext, KEY_BILL_REMINDER, true)) return
            notifScope.launch {
                runCatching {
                    val db = DuitFlowDatabase.create(appContext)
                    val settings = SettingsDataStore(appContext).settingsFlow.first()
                    val sym = settings.currencySymbol.ifBlank { "RM" }
                    val today = LocalDate.now()
                    val tomorrow = today.plusDays(1)
                    val commitments = db.commitmentDao().observeAll().first()
                    val dueToday = commitments.filter { it.billingDay == today.dayOfMonth }
                    val dueTomorrow = commitments.filter { it.billingDay == tomorrow.dayOfMonth }

                    when {
                        dueToday.isNotEmpty() -> {
                            val names = dueToday.joinToString(", ") { "${it.name} ($sym ${fmt(it.amount)})" }
                            showNotification(
                                appContext,
                                CHANNEL_BUDGET,
                                8501,
                                "🗓️ Bil Komitmen Hari Ini",
                                "Tarikh bil hari ini: $names.",
                                addQuickLogAction = true
                            )
                        }
                        dueTomorrow.isNotEmpty() -> {
                            val names = dueTomorrow.joinToString(", ") { "${it.name} ($sym ${fmt(it.amount)})" }
                            showNotification(
                                appContext,
                                CHANNEL_BUDGET,
                                8502,
                                "🗓️ Bil Komitmen Esok",
                                "Bersedia untuk bil esok: $names."
                            )
                        }
                    }
                }
            }
            return
        }

        if (slotHour in listOf(12, 16, 22)) {
            if (!isEnabled(appContext, KEY_LOG_REMINDER, true)) return
            notifScope.launch {
                runCatching {
                    val db = DuitFlowDatabase.create(appContext)
                    val settings = SettingsDataStore(appContext).settingsFlow.first()
                    val sym = settings.currencySymbol.ifBlank { "RM" }
                    val todayStr = LocalDate.now().toString()
                    val dailyLimit = if (settings.dailyLimit > 0.0) settings.dailyLimit else 100.0
                    val todaySpent = db.transactionDao().observeAll().first()
                        .filter {
                            !it.isDeleted &&
                                it.date == todayStr &&
                                it.type == TransactionType.EXPENSE.name &&
                                !it.category.equals("Transfer - own", ignoreCase = true)
                        }
                        .sumOf { it.amount }
                    val left = (dailyLimit - todaySpent).coerceAtLeast(0.0)
                    val label = when (slotHour) {
                        12 -> "Tengah Hari"
                        16 -> "Petang"
                        else -> "Malam"
                    }
                    val body = if (todaySpent == 0.0) {
                        "Belum ada rekod belanja hari ini. Baki had harian: $sym ${fmt(left)}."
                    } else {
                        "Belanja hari ini: $sym ${fmt(todaySpent)} • Baki had: $sym ${fmt(left)}. Ada resit belum direkod?"
                    }
                    showNotification(
                        appContext,
                        CHANNEL_ALERTS,
                        8200 + slotHour,
                        "📝 Peringatan Log ($label)",
                        body,
                        addQuickLogAction = true
                    )
                }
            }
            return
        }

        triggerSummaryNow(appContext, forceAll = false)
    }

    fun triggerSummaryNow(context: Context, forceAll: Boolean = false): Boolean {
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return false

        notifScope.launch {
            runCatching {
                val db = DuitFlowDatabase.create(appContext)
                val settings = SettingsDataStore(appContext).settingsFlow.first()
                val sym = settings.currencySymbol.ifBlank { "RM" }
                val txs = db.transactionDao().observeAll().first().filter {
                    !it.isDeleted && !it.category.equals("Transfer - own", ignoreCase = true)
                }
                val today = LocalDate.now()
                val ym = YearMonth.from(today)

                val dailySpent = txs.filter { it.date == today.toString() && it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                val dailyLimit = if (settings.dailyLimit > 0.0) settings.dailyLimit else 100.0
                val dailyLeft = (dailyLimit - dailySpent).coerceAtLeast(0.0)

                if (forceAll || isEnabled(appContext, KEY_DAILY, true)) {
                    val dailyMsg = if (dailySpent == 0.0) {
                        "Tiada belanja direkod hari ini. Baki had harian: $sym ${fmt(dailyLeft)}."
                    } else {
                        "Belanja hari ini: $sym ${fmt(dailySpent)} • Baki had: $sym ${fmt(dailyLeft)}."
                    }
                    showNotification(appContext, CHANNEL_SUMMARIES, 8101, "Ringkasan Harian DuitFlow", dailyMsg, addQuickLogAction = true)
                }

                if (forceAll || (today.dayOfWeek == DayOfWeek.SUNDAY && isEnabled(appContext, KEY_WEEKLY, true))) {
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
                        "Ringkasan Mingguan DuitFlow",
                        "Masuk: $sym ${fmt(wInc)} | Belanja: $sym ${fmt(wExp)} • Tertinggi: $topCat"
                    )
                }

                if (forceAll || (today.dayOfMonth == ym.lengthOfMonth() && isEnabled(appContext, KEY_MONTHLY, true))) {
                    val mPrefix = ym.toString()
                    val mTxs = txs.filter { it.date.startsWith(mPrefix) }
                    val mExp = mTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                    val mInc = mTxs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
                    val wantsTarget = if (mInc > 0.0) mInc * (settings.allocWants / 100.0) else 0.0
                    val wantsSpent = mTxs.filter {
                        it.type == TransactionType.EXPENSE.name &&
                            com.duitflow.pro.data.model.BudgetSplitCalculator.classifyCategory(it.category) == com.duitflow.pro.data.model.BudgetBucket.WANTS
                    }.sumOf { it.amount }
                    val splitNote = if (wantsTarget > 0.0) {
                        val wPct = ((wantsSpent / mInc) * 100.0).toInt()
                        " | Kemahuan: $wPct%/${settings.allocWants}%"
                    } else ""
                    showNotification(
                        appContext,
                        CHANNEL_SUMMARIES,
                        8103,
                        "Ringkasan Bulanan (${ym.month.name})",
                        "Masuk: $sym ${fmt(mInc)} | Belanja: $sym ${fmt(mExp)} | Bersih: $sym ${fmt(mInc - mExp)}$splitNote"
                    )
                }
            }
        }
        return true
    }

    private fun fmt(amount: Double): String = String.format(Locale.US, "%,.2f", amount)
}

class DuitFlowSummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val slotHour = intent?.getIntExtra("SLOT_HOUR", 21) ?: 21
        DuitFlowNotificationHelper.triggerSlot(context, slotHour)
    }
}

class DuitFlowBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            DuitFlowNotificationHelper.ensureChannels(context)
            DuitFlowNotificationHelper.scheduleAllSummaries(context)
        }
    }
}
