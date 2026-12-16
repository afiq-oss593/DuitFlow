package com.duitflow.pro.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.duitflow.pro.MainActivity
import com.duitflow.pro.QuickLogActivity
import com.duitflow.pro.R
import com.duitflow.pro.data.local.DuitFlowDatabase
import com.duitflow.pro.data.local.SettingsDataStore
import com.duitflow.pro.data.model.BudgetSplitCalculator
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.theme.ThemeStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object DuitFlowWidgetUpdater {
    const val EXTRA_OPEN_ADD_TX = "extra_open_add_tx"
    const val EXTRA_INITIAL_TX_TYPE = "extra_initial_tx_type"
    const val EXTRA_OPEN_TAB = "extra_open_tab"

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        widgetScope.launch {
            runCatching {
                val manager = AppWidgetManager.getInstance(appContext)
                val summaryIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowSummaryWidget::class.java))
                val barIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowQuickBarWidget::class.java))
                val compactIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowCompactBarWidget::class.java))
                val walletIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowWalletsWidget::class.java))
                val cashflowIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowCashflowWidget::class.java))
                val miniIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowMiniPaceWidget::class.java))
                val add1x1Ids = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowQuickAdd1x1Widget::class.java))
                val splitIds = manager.getAppWidgetIds(ComponentName(appContext, DuitFlowSplitWidget::class.java))

                if (summaryIds.isEmpty() && barIds.isEmpty() && compactIds.isEmpty() && walletIds.isEmpty() &&
                    cashflowIds.isEmpty() && miniIds.isEmpty() && add1x1Ids.isEmpty() && splitIds.isEmpty()
                ) {
                    return@runCatching
                }

                val db = DuitFlowDatabase.create(appContext)
                val settings = SettingsDataStore(appContext).settingsFlow.first()
                val sym = settings.currencySymbol.ifBlank { "RM" }
                val accounts = db.accountDao().observeAll().first()
                val allTxs = db.transactionDao().observeAll().first().filter { !it.isDeleted }
                val countedTxs = allTxs.filter { !it.category.equals("Transfer - own", ignoreCase = true) }
                val commitments = db.commitmentDao().observeAll().first()

                val today = LocalDate.now()
                val ym = YearMonth.from(today)
                val todayStr = today.toString()
                val monthPrefix = ym.toString()

                val todayExpense = countedTxs
                    .filter { it.date == todayStr && it.type == TransactionType.EXPENSE.name }
                    .sumOf { it.amount }
                val monthExpense = countedTxs
                    .filter { it.date.startsWith(monthPrefix) && it.type == TransactionType.EXPENSE.name }
                    .sumOf { it.amount }
                val monthIncome = countedTxs
                    .filter { it.date.startsWith(monthPrefix) && it.type == TransactionType.INCOME.name }
                    .sumOf { it.amount }

                val daysLeft = (ym.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
                val dailyLimit = if (settings.dailyLimit > 0.0) settings.dailyLimit else 100.0
                val hasIncome = monthIncome > 0.0
                val monthlyBudget = if (hasIncome) monthIncome else dailyLimit * ym.lengthOfMonth()
                val leftToday = dailyLimit - todayExpense
                val rawLeftMonth = monthlyBudget - monthExpense
                val leftMonthPositive = rawLeftMonth.coerceAtLeast(0.0)
                val pacePerDay = leftMonthPositive / daysLeft
                val progressPct = if (monthlyBudget > 0.0) {
                    ((monthExpense / monthlyBudget) * 100.0).roundToInt().coerceIn(0, 100)
                } else 0
                val isOverDaily = leftToday < 0.0
                val isOverMonth = rawLeftMonth < 0.0
                val latestTx = allTxs.firstOrNull()

                val isDarkTheme = ThemeStorage.isDarkEffective(appContext)
                val cardBgRes = if (isDarkTheme) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
                val pillBgRes = if (isDarkTheme) R.drawable.widget_pill_dark else R.drawable.widget_pill_light
                val incomeSoftRes = if (isDarkTheme) R.drawable.widget_pill_income_soft else R.drawable.widget_pill_income_soft_light
                val expenseSoftRes = if (isDarkTheme) R.drawable.widget_pill_expense_soft else R.drawable.widget_pill_expense_soft_light
                val primaryTextColor = if (isDarkTheme) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt()
                val secondaryTextColor = if (isDarkTheme) 0xFF94A3B8.toInt() else 0xFF64748B.toInt()

                // 1. Budget Pace Card (4x2)
                if (summaryIds.isNotEmpty()) {
                    val leftMonthText = if (isOverMonth) {
                        "-${formatMoney(abs(rawLeftMonth), sym)}"
                    } else if (hasIncome) {
                        formatMoney(rawLeftMonth, sym)
                    } else {
                        formatWholeMoney(rawLeftMonth, sym)
                    }

                    val rv = RemoteViews(appContext.packageName, R.layout.widget_duitflow_summary).apply {
                        setTextViewText(R.id.tv_summary_left_today, formatMoney(leftToday, sym))
                        setTextColor(R.id.tv_summary_left_today, if (isOverDaily) 0xFFEF4444.toInt() else 0xFFFFFFFF.toInt())

                        setTextViewText(
                            R.id.tv_summary_month_label,
                            if (hasIncome) "Left this month" else "Month limit left"
                        )
                        setTextViewText(R.id.tv_summary_left_month, leftMonthText)
                        setTextColor(R.id.tv_summary_left_month, if (isOverMonth) 0xFFFCA5A5.toInt() else 0xFFFFFFFF.toInt())

                        val subText = when {
                            todayExpense == 0.0 -> "Nothing spent today · ≈ ${formatMoney(pacePerDay, sym)} a day"
                            isOverDaily -> "Spent ${formatMoney(todayExpense, sym)} today (Over limit) · ≈ ${formatMoney(pacePerDay, sym)}/day"
                            else -> "Spent ${formatMoney(todayExpense, sym)} today · ≈ ${formatMoney(pacePerDay, sym)} a day"
                        }
                        setTextViewText(R.id.tv_summary_pace_sub, subText)
                        if (isOverDaily) {
                            setViewVisibility(R.id.pb_summary_month, View.GONE)
                            setViewVisibility(R.id.pb_summary_month_over, View.VISIBLE)
                            setProgressBar(R.id.pb_summary_month_over, 100, progressPct, false)
                        } else {
                            setViewVisibility(R.id.pb_summary_month, View.VISIBLE)
                            setViewVisibility(R.id.pb_summary_month_over, View.GONE)
                            setProgressBar(R.id.pb_summary_month, 100, progressPct, false)
                        }

                        val spentMeta = if (hasIncome) {
                            "Spent ${formatMoney(monthExpense, sym)} of ${formatWholeMoney(monthlyBudget, sym)} income · $daysLeft days left"
                        } else {
                            "Spent ${formatMoney(monthExpense, sym)} of ${formatWholeMoney(monthlyBudget, sym)} limit · $daysLeft days left"
                        }
                        setTextViewText(R.id.tv_summary_spent_line, spentMeta)
                        setTextViewText(R.id.tv_summary_pct, "$progressPct%")
                        setTextColor(
                            R.id.tv_summary_pct,
                            when {
                                progressPct >= 100 || isOverMonth -> 0xFFFCA5A5.toInt()
                                progressPct >= 80 -> 0xFFFCD34D.toInt()
                                else -> 0xFFA7F3D0.toInt()
                            }
                        )

                        if (latestTx != null) {
                            val isIncome = latestTx.type == TransactionType.INCOME.name
                            val emo = SubcategoryIconResolver.resolveIcon(latestTx.category, latestTx.subcategory, isIncome, appContext)
                            val sign = if (isIncome) "+" else "-"
                            setTextViewText(R.id.tv_summary_tx1, "$emo ${latestTx.title} · $sign${formatMoney(latestTx.amount, sym)}")
                        } else {
                            setTextViewText(R.id.tv_summary_tx1, "🧾 Ketik + Log untuk rekod hari ini")
                        }

                        setOnClickPendingIntent(
                            R.id.widget_root_summary,
                            buildOpenAppIntent(appContext, openAddTx = false, txType = null, targetTab = "HOME", reqCode = 101)
                        )
                        setOnClickPendingIntent(
                            R.id.btn_summary_quick_add,
                            buildQuickOverlayIntent(appContext, TransactionType.EXPENSE.name, reqCode = 102)
                        )
                    }
                    summaryIds.forEach { manager.updateAppWidget(it, rv) }
                }

                // 2. Quick Log Dual Circles ↑ / ↓ (2x1) -> Opens Floating Calculator Overlay!
                if (barIds.isNotEmpty()) {
                    val rv = RemoteViews(appContext.packageName, R.layout.widget_duitflow_bar).apply {
                        setOnClickPendingIntent(
                            R.id.btn_bar_quick_income,
                            buildQuickOverlayIntent(appContext, TransactionType.INCOME.name, reqCode = 201)
                        )
                        setOnClickPendingIntent(
                            R.id.btn_bar_quick_expense,
                            buildQuickOverlayIntent(appContext, TransactionType.EXPENSE.name, reqCode = 202)
                        )
                    }
                    barIds.forEach { manager.updateAppWidget(it, rv) }
                }

                // 3. Compact Daily Pace & Quick Log Bar (4x1)
                if (compactIds.isNotEmpty()) {
                    val rv = RemoteViews(appContext.packageName, R.layout.widget_duitflow_compact_bar).apply {
                        setInt(R.id.widget_root_compact_bar, "setBackgroundResource", cardBgRes)
                        setTextColor(R.id.tv_compact_label, secondaryTextColor)
                        setTextViewText(R.id.tv_compact_left_today, formatMoney(leftToday, sym))
                        setTextColor(
                            R.id.tv_compact_left_today,
                            when {
                                isOverDaily -> 0xFFEF4444.toInt()
                                leftToday <= dailyLimit * 0.2 -> 0xFFF59E0B.toInt()
                                else -> 0xFF10B981.toInt()
                            }
                        )
                        if (isOverDaily) {
                            setViewVisibility(R.id.pb_compact_month, View.GONE)
                            setViewVisibility(R.id.pb_compact_month_over, View.VISIBLE)
                            setProgressBar(R.id.pb_compact_month_over, 100, progressPct, false)
                        } else {
                            setViewVisibility(R.id.pb_compact_month, View.VISIBLE)
                            setViewVisibility(R.id.pb_compact_month_over, View.GONE)
                            setProgressBar(R.id.pb_compact_month, 100, progressPct, false)
                        }
                        setTextViewText(
                            R.id.tv_compact_sub,
                            "Spent ${formatMoney(todayExpense, sym)} today · Left ${formatWholeMoney(leftMonthPositive, sym)} (${daysLeft}d)"
                        )
                        setTextColor(R.id.tv_compact_sub, secondaryTextColor)
                        setOnClickPendingIntent(
                            R.id.widget_root_compact_bar,
                            buildOpenAppIntent(appContext, openAddTx = false, txType = null, targetTab = "HOME", reqCode = 301)
                        )
                        setOnClickPendingIntent(
                            R.id.btn_compact_income,
                            buildQuickOverlayIntent(appContext, TransactionType.INCOME.name, reqCode = 302)
                        )
                        setOnClickPendingIntent(
                            R.id.btn_compact_expense,
                            buildQuickOverlayIntent(appContext, TransactionType.EXPENSE.name, reqCode = 303)
                        )
                    }
                    compactIds.forEach { manager.updateAppWidget(it, rv) }
                }

                // 4. Multi-Wallets & Total Balance (4x2)
                if (walletIds.isNotEmpty()) {
                    val totalBal = accounts.sumOf { it.balance }
                    val top4 = accounts.take(4)
                    val cardIds = listOf(R.id.card_wallet_1, R.id.card_wallet_2, R.id.card_wallet_3, R.id.card_wallet_4)
                    val nameIds = listOf(R.id.tv_w1_name, R.id.tv_w2_name, R.id.tv_w3_name, R.id.tv_w4_name)
                    val balIds = listOf(R.id.tv_w1_bal, R.id.tv_w2_bal, R.id.tv_w3_bal, R.id.tv_w4_bal)

                    val rv = RemoteViews(appContext.packageName, R.layout.widget_duitflow_wallets).apply {
                        setInt(R.id.widget_root_wallets, "setBackgroundResource", cardBgRes)
                        setTextColor(R.id.tv_wallets_label, secondaryTextColor)
                        setTextViewText(R.id.tv_wallets_total, formatMoney(totalBal, sym))
                        for (i in 0 until 4) {
                            val acc = top4.getOrNull(i)
                            if (acc != null) {
                                setViewVisibility(cardIds[i], View.VISIBLE)
                                setInt(cardIds[i], "setBackgroundResource", pillBgRes)
                                setTextViewText(nameIds[i], acc.name)
                                setTextColor(nameIds[i], secondaryTextColor)
                                setTextViewText(balIds[i], formatMoney(acc.balance, sym))
                                setTextColor(balIds[i], primaryTextColor)
                            } else {
                                setViewVisibility(cardIds[i], View.INVISIBLE)
                            }
                        }
                        setOnClickPendingIntent(
                            R.id.widget_root_wallets,
                            buildOpenAppIntent(appContext, openAddTx = false, txType = null, targetTab = "WALLET", reqCode = 401)
                        )
                        setOnClickPendingIntent(
                            R.id.btn_wallets_quick_add,
                            buildQuickOverlayIntent(appContext, TransactionType.EXPENSE.name, reqCode = 402)
                        )
                    }
                    walletIds.forEach { manager.updateAppWidget(it, rv) }
                }

                // 5. Monthly Cashflow & Commitments (4x2)
                if (cashflowIds.isNotEmpty()) {
                    val monthExps = countedTxs.filter { it.date.startsWith(monthPrefix) && it.type == TransactionType.EXPENSE.name }
                    val net = monthIncome - monthExpense
                    val topCatEntry = monthExps
                        .groupBy { it.category.trim().ifBlank { "Lain-lain" } }
                        .mapValues { (_, list) -> list.sumOf { it.amount } }
                        .maxByOrNull { it.value }

                    val nextBill = commitments.minByOrNull { c ->
                        val diff = c.billingDay - today.dayOfMonth
                        if (diff >= 0) diff else diff + ym.lengthOfMonth()
                    }

                    val rv = RemoteViews(appContext.packageName, R.layout.widget_duitflow_cashflow).apply {
                        setInt(R.id.widget_root_cashflow, "setBackgroundResource", cardBgRes)
                        setInt(R.id.card_cf_income, "setBackgroundResource", incomeSoftRes)
                        setInt(R.id.card_cf_expense, "setBackgroundResource", expenseSoftRes)
                        setInt(R.id.card_cf_bottom, "setBackgroundResource", pillBgRes)
                        setTextViewText(R.id.tv_cf_month, "${ym.month.name.take(3)} ${ym.year} CASHFLOW")
                        setTextColor(R.id.tv_cf_month, secondaryTextColor)
                        setTextViewText(
                            R.id.tv_cf_net,
                            "Net ${if (net >= 0.0) "+" else "-"}${formatMoney(abs(net), sym)}"
                        )
                        setTextColor(R.id.tv_cf_net, if (net >= 0.0) 0xFF10B981.toInt() else 0xFFEF4444.toInt())
                        setTextViewText(R.id.tv_cf_income, formatMoney(monthIncome, sym))
                        setTextColor(R.id.tv_cf_income, primaryTextColor)
                        setTextViewText(R.id.tv_cf_expense, formatMoney(monthExpense, sym))
                        setTextColor(R.id.tv_cf_expense, primaryTextColor)
                        setTextColor(R.id.tv_cf_top_cat, primaryTextColor)
                        setTextColor(R.id.tv_cf_next_bill, secondaryTextColor)

                        if (topCatEntry != null && monthExpense > 0.0) {
                            val emo = SubcategoryIconResolver.resolveIcon(topCatEntry.key, "", false, appContext)
                            val pct = ((topCatEntry.value / monthExpense) * 100.0).roundToInt()
                            setTextViewText(R.id.tv_cf_top_cat, "$emo Tertinggi: ${topCatEntry.key} · ${formatMoney(topCatEntry.value, sym)} ($pct%)")
                        } else {
                            setTextViewText(R.id.tv_cf_top_cat, "🏷️ Kategori tertinggi: Tiada perbelanjaan lagi")
                        }

                        if (nextBill != null) {
                            setTextViewText(
                                R.id.tv_cf_next_bill,
                                "🗓️ Bil seterusnya: ${nextBill.name} (Hb ${nextBill.billingDay}) · ${formatMoney(nextBill.amount, sym)}"
                            )
                        } else {
                            setTextViewText(R.id.tv_cf_next_bill, "🗓️ Tiada komitmen bil bulanan aktif")
                        }

                        setOnClickPendingIntent(
                            R.id.widget_root_cashflow,
                            buildOpenAppIntent(appContext, openAddTx = false, txType = null, targetTab = "ANALYTICS", reqCode = 501)
                        )
                        setOnClickPendingIntent(
                            R.id.card_cf_income,
                            buildQuickOverlayIntent(appContext, TransactionType.INCOME.name, reqCode = 502)
                        )
                        setOnClickPendingIntent(
                            R.id.card_cf_expense,
                            buildQuickOverlayIntent(appContext, TransactionType.EXPENSE.name, reqCode = 503)
                        )
                    }
                    cashflowIds.forEach { manager.updateAppWidget(it, rv) }
                }

                // 6. Mini Daily Left (1x1)
                if (miniIds.isNotEmpty()) {
                    val amtText = if (abs(leftToday) >= 1000.0) {
                        String.format(Locale.US, "%,.0f", leftToday)
                    } else {
                        String.format(Locale.US, "%.2f", leftToday)
                    }
                    val rv = RemoteViews(appContext.packageName, R.layout.widget_duitflow_mini_1x1).apply {
                        setTextViewText(R.id.tv_mini_currency, sym)
                        setTextColor(R.id.tv_mini_currency, if (isOverDaily) 0xFFEF4444.toInt() else 0xFFA7F3D0.toInt())
                        setTextViewText(R.id.tv_mini_amount, amtText)
                        setTextColor(R.id.tv_mini_amount, if (isOverDaily) 0xFFEF4444.toInt() else 0xFFFFFFFF.toInt())
                        if (isOverDaily) {
                            setViewVisibility(R.id.pb_mini_month, View.GONE)
                            setViewVisibility(R.id.pb_mini_month_over, View.VISIBLE)
                            setProgressBar(R.id.pb_mini_month_over, 100, progressPct, false)
                        } else {
                            setViewVisibility(R.id.pb_mini_month, View.VISIBLE)
                            setViewVisibility(R.id.pb_mini_month_over, View.GONE)
                            setProgressBar(R.id.pb_mini_month, 100, progressPct, false)
                        }
                        setOnClickPendingIntent(
                            R.id.widget_root_mini_1x1,
                            buildOpenAppIntent(appContext, openAddTx = false, txType = null, targetTab = "HOME", reqCode = 601)
                        )
                    }
                    miniIds.forEach { manager.updateAppWidget(it, rv) }
                }

                // 7. Quick Add + (1x1) -> Opens Floating Calculator Overlay!
                if (add1x1Ids.isNotEmpty()) {
                    val rv = RemoteViews(appContext.packageName, R.layout.widget_duitflow_add_1x1).apply {
                        setOnClickPendingIntent(
                            R.id.btn_add_1x1,
                            buildQuickOverlayIntent(appContext, TransactionType.EXPENSE.name, reqCode = 701)
                        )
                    }
                    add1x1Ids.forEach { manager.updateAppWidget(it, rv) }
                }

                // 8. Budget Split 50/30/20 (4x2)
                if (splitIds.isNotEmpty()) {
                    val monthModels = countedTxs
                        .filter { it.date.startsWith(monthPrefix) && it.type == TransactionType.EXPENSE.name }
                        .map {
                            TransactionItem(
                                id = it.id,
                                title = it.title,
                                amount = it.amount,
                                type = TransactionType.EXPENSE,
                                category = it.category,
                                subcategory = it.subcategory,
                                accountId = it.accountId,
                                accountName = it.accountName,
                                date = it.date,
                                icon = it.icon
                            )
                        }
                    val summary = BudgetSplitCalculator.calculate(
                        expenses = monthModels,
                        incomeTotal = monthIncome,
                        fallbackBudget = dailyLimit * ym.lengthOfMonth(),
                        settings = settings
                    )
                    val needs = summary.entries[0]
                    val wants = summary.entries[1]
                    val invest = summary.entries[2]

                    val rv = RemoteViews(appContext.packageName, R.layout.widget_duitflow_split).apply {
                        setInt(R.id.widget_root_split, "setBackgroundResource", cardBgRes)
                        setTextViewText(R.id.tv_split_title, "BAJET ${settings.allocNeeds} / ${settings.allocWants} / ${settings.allocInvest}")
                        setTextColor(R.id.tv_split_title, secondaryTextColor)
                        setTextViewText(
                            R.id.tv_split_base,
                            if (summary.isFromIncome) "Income ${formatWholeMoney(summary.baseAmount, sym)}"
                            else "Had ${formatWholeMoney(summary.baseAmount, sym)}"
                        )

                        fun bindSplitRow(
                            lblId: Int,
                            valId: Int,
                            pbOkId: Int,
                            pbOverId: Int,
                            pctId: Int,
                            remId: Int,
                            title: String,
                            entry: com.duitflow.pro.data.model.BudgetSplitEntry
                        ) {
                            setTextViewText(lblId, title)
                            setTextColor(lblId, primaryTextColor)
                            setTextViewText(valId, "${formatWholeMoney(entry.actualAmount, sym)} / ${formatWholeMoney(entry.targetAmount, sym)}")
                            setTextViewText(pctId, "${entry.usedPct}% digunakan")
                            if (entry.isOver) {
                                val overColor = 0xFFEF4444.toInt()
                                setTextColor(valId, overColor)
                                setTextColor(pctId, overColor)
                                setTextViewText(remId, "Lebih ${formatWholeMoney(abs(entry.remaining), sym)}")
                                setTextColor(remId, overColor)
                                setViewVisibility(pbOkId, View.GONE)
                                setViewVisibility(pbOverId, View.VISIBLE)
                                setProgressBar(pbOverId, 100, 100, false)
                            } else {
                                val okColor = 0xFF10B981.toInt()
                                setTextColor(valId, okColor)
                                setTextColor(pctId, okColor)
                                setTextViewText(remId, "Baki ${formatWholeMoney(entry.remaining.coerceAtLeast(0.0), sym)}")
                                setTextColor(remId, secondaryTextColor)
                                setViewVisibility(pbOkId, View.VISIBLE)
                                setViewVisibility(pbOverId, View.GONE)
                                setProgressBar(pbOkId, 100, entry.usedPct.coerceIn(0, 100), false)
                            }
                        }

                        bindSplitRow(
                            R.id.tv_split_needs_lbl, R.id.tv_split_needs_val,
                            R.id.pb_split_needs, R.id.pb_split_needs_over,
                            R.id.tv_split_needs_pct, R.id.tv_split_needs_rem,
                            "🏠 Keperluan (${needs.targetPct}%)", needs
                        )
                        bindSplitRow(
                            R.id.tv_split_wants_lbl, R.id.tv_split_wants_val,
                            R.id.pb_split_wants, R.id.pb_split_wants_over,
                            R.id.tv_split_wants_pct, R.id.tv_split_wants_rem,
                            "🛍️ Kemahuan (${wants.targetPct}%)", wants
                        )
                        bindSplitRow(
                            R.id.tv_split_invest_lbl, R.id.tv_split_invest_val,
                            R.id.pb_split_invest, R.id.pb_split_invest_over,
                            R.id.tv_split_invest_pct, R.id.tv_split_invest_rem,
                            "📈 Pelaburan (${invest.targetPct}%)", invest
                        )

                        setOnClickPendingIntent(
                            R.id.widget_root_split,
                            buildOpenAppIntent(appContext, openAddTx = false, txType = null, targetTab = "ANALYTICS", reqCode = 801)
                        )
                    }
                    splitIds.forEach { manager.updateAppWidget(it, rv) }
                }
            }
        }
    }

    private fun formatMoney(amount: Double, symbol: String): String {
        val sym = symbol.ifBlank { "RM" }
        return "$sym ${String.format(Locale.US, "%,.2f", amount)}"
    }

    private fun formatWholeMoney(amount: Double, symbol: String): String {
        val sym = symbol.ifBlank { "RM" }
        return "$sym ${String.format(Locale.US, "%,.0f", amount)}"
    }

    private fun buildQuickOverlayIntent(
        context: Context,
        txType: String,
        reqCode: Int
    ): PendingIntent {
        val intent = Intent(context, QuickLogActivity::class.java).apply {
            action = "com.duitflow.pro.QUICK_OVERLAY_$reqCode"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_INITIAL_TX_TYPE, txType)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildOpenAppIntent(
        context: Context,
        openAddTx: Boolean,
        txType: String?,
        targetTab: String?,
        reqCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.duitflow.pro.WIDGET_ACTION_$reqCode"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_ADD_TX, openAddTx)
            if (txType != null) putExtra(EXTRA_INITIAL_TX_TYPE, txType)
            if (targetTab != null) putExtra(EXTRA_OPEN_TAB, targetTab)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

abstract class BaseDuitFlowWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        DuitFlowWidgetUpdater.refreshAll(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        DuitFlowWidgetUpdater.refreshAll(context)
    }

    override fun onEnabled(context: Context) {
        DuitFlowWidgetUpdater.refreshAll(context)
    }
}

class DuitFlowSummaryWidget : BaseDuitFlowWidgetProvider()
class DuitFlowQuickBarWidget : BaseDuitFlowWidgetProvider()
class DuitFlowCompactBarWidget : BaseDuitFlowWidgetProvider()
class DuitFlowWalletsWidget : BaseDuitFlowWidgetProvider()
class DuitFlowCashflowWidget : BaseDuitFlowWidgetProvider()
class DuitFlowMiniPaceWidget : BaseDuitFlowWidgetProvider()
class DuitFlowQuickAdd1x1Widget : BaseDuitFlowWidgetProvider()
class DuitFlowSplitWidget : BaseDuitFlowWidgetProvider()
