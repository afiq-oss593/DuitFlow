package com.duitflow.pro.widget
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.duitflow.pro.MainActivity
import com.duitflow.pro.R
import com.duitflow.pro.data.local.DuitFlowDatabase
import com.duitflow.pro.data.local.SettingsDataStore
import com.duitflow.pro.data.local.TransactionEntity
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
object DuitFlowWidgetUpdater {
const val EXTRA_OPEN_ADD_TX = "OPEN_ADD_TX"
const val EXTRA_INITIAL_TX_TYPE = "INITIAL_TX_TYPE"
fun refreshAll(context: Context) {
val appContext = context.applicationContext
CoroutineScope(Dispatchers.IO).launch {
runCatching {
val db = DuitFlowDatabase.create(appContext)
val settings = SettingsDataStore(appContext).settingsFlow.first()
val accounts = db.accountDao().observeAll().first()
val allTxs = db.transactionDao().observeAll().first().filter { !it.isDeleted }
val today = LocalDate.now()
val ym = YearMonth.from(today)
val todayStr = today.toString()
val monthPrefix = ym.toString()
val todayExpense = allTxs.filter { it.date == todayStr && it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
val monthExpense = allTxs.filter { it.date.startsWith(monthPrefix) && it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
val totalBalance = accounts.sumOf { it.balance }
val daysLeft = (ym.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
val dailyLimit = if (settings.dailyLimit > 0.0) settings.dailyLimit else 60.0
val monthlyBudget = dailyLimit * ym.lengthOfMonth()
val leftToday = (dailyLimit - todayExpense).coerceAtLeast(0.0)
val leftMonth = (monthlyBudget - monthExpense).coerceAtLeast(0.0)
val pacePerDay = leftMonth / daysLeft
val progressPct = if (monthlyBudget > 0.0) ((monthExpense / monthlyBudget) * 100.0).toInt().coerceIn(0, 100) else 0
val latestTx = allTxs.lastOrNull()
val manager = AppWidgetManager.getInstance(appContext)
// 1. Widget Summary Pace (4x2)
val summaryIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowSummaryWidget::class.java))
if (summaryIds.isNotEmpty()) {
val views = RemoteViews(appContext.packageName, R.layout.widget_duitflow_summary)
views.setTextViewText(R.id.tv_summary_left_today, formatRm(leftToday))
views.setTextViewText(R.id.tv_summary_left_month, "RM " + String.format(Locale.US, "%,.0f", leftMonth))
views.setTextViewText(
R.id.tv_summary_pace_sub,
if (todayExpense == 0.0) "Tiada belanja hari ini • ≈ ${formatRm(pacePerDay)} / hari"
else "Belanja hari ini ${formatRm(todayExpense)} • ≈ ${formatRm(pacePerDay)} / hari"
)

views.setTextViewText(
R.id.tv_summary_spent_line,
"Belanja ${formatRm(monthExpense)} drpd RM ${String.format(Locale.US, "%,.0f", monthlyBudget)} • $daysLeft hari lagi"
)
if (latestTx != null) {
val emo = SubcategoryIconResolver.resolveIcon(latestTx.category, latestTx.subcategory, latestTx.type == TransactionType.INCOME.name)
val sign = if (latestTx.type == TransactionType.INCOME.name) "+" else "-"
views.setTextViewText(R.id.tv_summary_tx1, "$emo ${latestTx.title} ($sign${formatRm(latestTx.amount)})")
} else {
views.setTextViewText(R.id.tv_summary_tx1, "🧾 Tiada transaksi terkini • Ketik + Log")
}
views.setOnClickPendingIntent(R.id.widget_root_summary, buildOpenAppIntent(appContext, false, null, 101))
views.setOnClickPendingIntent(R.id.btn_summary_quick_add, buildOpenAppIntent(appContext, true, "EXPENSE", 102))
manager.updateAppWidget(summaryIds, views)
}
// 2. Widget Quick Income ↑ & Expense ↓ (2x1)
val barIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowQuickBarWidget::class.java))
if (barIds.isNotEmpty()) {
val views = RemoteViews(appContext.packageName, R.layout.widget_duitflow_bar)
views.setOnClickPendingIntent(R.id.btn_bar_quick_income, buildOpenAppIntent(appContext, true, "INCOME", 201))
views.setOnClickPendingIntent(R.id.btn_bar_quick_expense, buildOpenAppIntent(appContext, true, "EXPENSE", 202))
manager.updateAppWidget(barIds, views)
}
// 3. Widget Multi-Wallets (4x2)
val walletIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowWalletsWidget::class.java))
if (walletIds.isNotEmpty()) {
val views = RemoteViews(appContext.packageName, R.layout.widget_duitflow_wallets)
val top4 = accounts.take(4)
val nameIds = listOf(R.id.tv_w1_name, R.id.tv_w2_name, R.id.tv_w3_name, R.id.tv_w4_name)
val balIds = listOf(R.id.tv_w1_bal, R.id.tv_w2_bal, R.id.tv_w3_bal, R.id.tv_w4_bal)
for (i in 0 until 4) {
val acc = top4.getOrNull(i)
views.setTextViewText(nameIds[i], acc?.name ?: "Dompet ${i + 1}")
views.setTextViewText(balIds[i], formatRm(acc?.balance ?: 0.0))
}
views.setOnClickPendingIntent(R.id.widget_root_wallets, buildOpenAppIntent(appContext, false, null, 301))
views.setOnClickPendingIntent(R.id.btn_wallets_quick_add, buildOpenAppIntent(appContext, true, "EXPENSE", 302))
manager.updateAppWidget(walletIds, views)
}
}
}
}
private fun formatRm(amount: Double): String = "RM " + String.format(Locale.US, "%,.2f", amount)
private fun buildOpenAppIntent(context: Context, openAddTx: Boolean, txType: String?, reqCode: Int): PendingIntent {
val intent = Intent(context, MainActivity::class.java).apply {
flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
putExtra(EXTRA_OPEN_ADD_TX, openAddTx)
if (txType != null) putExtra(EXTRA_INITIAL_TX_TYPE, txType)
}
return PendingIntent.getActivity(
context,
reqCode,
intent,
PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
)
}
}
class DuitFlowSummaryWidget : AppWidgetProvider() {
override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, RemoteViews(context.packageName, R.layout.widget_duitflow_bar)) }; DuitFlowWidgetUpdater.refreshAll(context)
}
}
class DuitFlowQuickBarWidget : AppWidgetProvider() {
override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, RemoteViews(context.packageName, R.layout.widget_duitflow_bar)) }; DuitFlowWidgetUpdater.refreshAll(context)
}
}
class DuitFlowWalletsWidget : AppWidgetProvider() {
override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, RemoteViews(context.packageName, R.layout.widget_duitflow_bar)) }; DuitFlowWidgetUpdater.refreshAll(context)
}
}




