package com.duitflow.pro.data.model

import kotlin.math.roundToInt

enum class BudgetBucket {
    NEEDS,
    WANTS,
    INVEST
}

data class BudgetSplitEntry(
    val bucket: BudgetBucket,
    val label: String,
    val emoji: String,
    val targetPct: Int,
    val targetAmount: Double,
    val actualAmount: Double
) {
    val ratio: Float
        get() = if (targetAmount > 0.0) (actualAmount / targetAmount).toFloat().coerceIn(0f, 1.5f) else 0f
    val progressFloat: Float
        get() = ratio.coerceIn(0f, 1f)
    val usedPct: Int
        get() = if (targetAmount > 0.0) ((actualAmount / targetAmount) * 100.0).roundToInt() else 0
    val remaining: Double
        get() = targetAmount - actualAmount
    val isOver: Boolean
        get() = targetAmount > 0.0 && actualAmount > targetAmount
}

data class BudgetSplitSummary(
    val baseAmount: Double,
    val isFromIncome: Boolean,
    val entries: List<BudgetSplitEntry>
)

object BudgetSplitCalculator {
    fun classifyCategory(category: String?): BudgetBucket {
        val c = category?.trim()?.lowercase().orEmpty()
        return when {
            c.contains("pelaburan") || c.contains("invest") || c.contains("akhirat") ||
                c.contains("saving") || c.contains("simpanan") || c.contains("sedekah") ||
                c.contains("zakat") || c.contains("tabung") -> BudgetBucket.INVEST

            c.contains("keperluan") || c.contains("need") || c.contains("bill") ||
                c.contains("bil") || c.contains("transport") || c.contains("food") ||
                c.contains("health") || c.contains("kesihatan") || c.contains("sewa") ||
                c.contains("rent") || c.contains("dapur") -> BudgetBucket.NEEDS

            else -> BudgetBucket.WANTS
        }
    }

    fun calculate(
        expenses: List<TransactionItem>,
        incomeTotal: Double,
        fallbackBudget: Double,
        settings: UserSettings
    ): BudgetSplitSummary {
        val isFromIncome = incomeTotal > 0.0
        val base = if (isFromIncome) incomeTotal else fallbackBudget.coerceAtLeast(0.0)
        val counted = expenses.filter {
            it.type == TransactionType.EXPENSE && !it.category.equals("Transfer - own", ignoreCase = true)
        }

        val needsSpent = counted.filter { classifyCategory(it.category) == BudgetBucket.NEEDS }.sumOf { it.amount }
        val wantsSpent = counted.filter { classifyCategory(it.category) == BudgetBucket.WANTS }.sumOf { it.amount }
        val investSpent = counted.filter { classifyCategory(it.category) == BudgetBucket.INVEST }.sumOf { it.amount }

        val entries = listOf(
            BudgetSplitEntry(
                bucket = BudgetBucket.NEEDS,
                label = "Keperluan (Needs)",
                emoji = "🏠",
                targetPct = settings.allocNeeds,
                targetAmount = base * (settings.allocNeeds / 100.0),
                actualAmount = needsSpent
            ),
            BudgetSplitEntry(
                bucket = BudgetBucket.WANTS,
                label = "Kemahuan (Wants)",
                emoji = "🛍️",
                targetPct = settings.allocWants,
                targetAmount = base * (settings.allocWants / 100.0),
                actualAmount = wantsSpent
            ),
            BudgetSplitEntry(
                bucket = BudgetBucket.INVEST,
                label = "Pelaburan & Simpanan",
                emoji = "📈",
                targetPct = settings.allocInvest,
                targetAmount = base * (settings.allocInvest / 100.0),
                actualAmount = investSpent
            )
        )
        return BudgetSplitSummary(baseAmount = base, isFromIncome = isFromIncome, entries = entries)
    }
}
