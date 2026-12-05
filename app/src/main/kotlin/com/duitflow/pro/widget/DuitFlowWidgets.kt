package com.duitflow.pro.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.room.Room
import com.duitflow.pro.MainActivity
import com.duitflow.pro.R
import com.duitflow.pro.data.local.DuitFlowDatabase
import com.duitflow.pro.data.local.TransactionEntity
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

object DuitFlowWidgetUpdater {
    const val EXTRA_OPEN_ADD_TX = "OPEN_ADD_TX"

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val db = Room.databaseBuilder(
                    appContext,
                    DuitFlowDatabase::class.java,
                    "duitflow.db"
                ).fallbackToDestructiveMigration().build()

                val accounts = db.accountDao().observeAll().first()
                val allTxs = db.transactionDao().observeAll().first().filter { !it.isDeleted }
                db.close()

                val todayStr = LocalDate.now().toString()
                val todayExpense = allTxs
                    .filter { it.date == todayStr && it.type == TransactionType.EXPENSE.name }
                    .sumOf { it.amount }
                val totalBalance = accounts.sumOf { it.balance }
                val recentTxs = allTxs
                    .sortedWith(compareByDescending<TransactionEntity> { it.date }.thenByDescending { it.updatedAt })
                    .take(2)

                val manager = AppWidgetManager.getInstance(appContext)

                // 1. Widget Summary (4x2)
                val summaryIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowSummaryWidget::class.java))
                if (summaryIds.isNotEmpty()) {
                    val views = RemoteViews(appContext.packageName, R.layout.widget_duitflow_summary)
                    views.setTextViewText(R.id.tv_summary_today_expense, formatRm(todayExpense))
                    views.setTextViewText(R.id.tv_summary_total_balance, formatRm(totalBalance))

                    if (recentTxs.isNotEmpty()) {
                        val t1 = recentTxs[0]
                        val e1 = SubcategoryIconResolver.resolveIcon(t1.category, t1.subcategory, t1.type == TransactionType.INCOME.name)
val sign1 = if (t1.type == TransactionType.INCOME.name) "+" else "-"
views.setTextViewText(R.id.tv_summary_tx1, "  ()")
} else {
views.setTextViewText(R.id.tv_summary_tx1, "🧾 Tiada transaksi direkodkan lagi")
}
if (recentTxs.size >= 2) {
val t2 = recentTxs[1]
val e2 = SubcategoryIconResolver.resolveIcon(t2.category, t2.subcategory, t2.type == TransactionType.INCOME.name)
val sign2 = if (t2.type == TransactionType.INCOME.name) "+" else "-"
views.setTextViewText(R.id.tv_summary_tx2, "  ()")
} else {
views.setTextViewText(R.id.tv_summary_tx2, "Ketik + Log untuk rekod pantas")
}
views.setOnClickPendingIntent(R.id.widget_root_summary, buildOpenAppIntent(appContext, false, 101))
views.setOnClickPendingIntent(R.id.btn_summary_quick_add, buildOpenAppIntent(appContext, true, 102))
manager.updateAppWidget(summaryIds, views)
}
// 2. Widget Quick Bar (4x1)
val barIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowQuickBarWidget::class.java))
if (barIds.isNotEmpty()) {
val views = RemoteViews(appContext.packageName, R.layout.widget_duitflow_bar)
views.setTextViewText(R.id.tv_bar_today_expense, formatRm(todayExpense))
views.setTextViewText(R.id.tv_bar_total_balance, formatRm(totalBalance))
views.setOnClickPendingIntent(R.id.widget_root_bar, buildOpenAppIntent(appContext, false, 201))
views.setOnClickPendingIntent(R.id.btn_bar_quick_add, buildOpenAppIntent(appContext, true, 202))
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
views.setOnClickPendingIntent(R.id.widget_root_wallets, buildOpenAppIntent(appContext, false, 301))
views.setOnClickPendingIntent(R.id.btn_wallets_quick_add, buildOpenAppIntent(appContext, true, 302))
manager.updateAppWidget(walletIds, views)
}
}
}
}
private fun formatRm(amount: Double): String {
return "RM " + String.format(Locale.US, "%,.2f", amount)
}
private fun buildOpenAppIntent(context: Context, openAddTx: Boolean, reqCode: Int): PendingIntent {
val intent = Intent(context, MainActivity::class.java).apply {
flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
putExtra(EXTRA_OPEN_ADD_TX, openAddTx)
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
DuitFlowWidgetUpdater.refreshAll(context)
}
}
class DuitFlowQuickBarWidget : AppWidgetProvider() {
override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
DuitFlowWidgetUpdater.refreshAll(context)
}
}
class DuitFlowWalletsWidget : AppWidgetProvider() {
override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
DuitFlowWidgetUpdater.refreshAll(context)
}
}
