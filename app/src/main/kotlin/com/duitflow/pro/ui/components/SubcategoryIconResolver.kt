package com.duitflow.pro.ui.components

import android.content.Context
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object SubcategoryIconResolver {
    private const val PREFS_ICONS = "duitflow_custom_category_icons"

    val quickEmojiChoices = listOf(
        "🍱", "🍔", "🍜", "🍛", "🍗", "☕", "🧋", "🥤",
        "⛽", "🚗", "🛵", "🚆", "✈️", "🏖️", "🎬", "🎮",
        "💡", "📱", "💻", "🧴", "🛒", "👕", "👟", "💊",
        "🏥", "📚", "✨", "🛍️", "🏠", "🐾", "💍", "🏋️",
        "🐂", "🏦", "📈", "🪙", "📊", "₿", "🥇", "🤲",
        "🕌", "👨‍👩‍👧", "💵", "🎁", "💼", "🧾"
    )

    fun setCustomCategoryIcon(context: Context, categoryName: String, emoji: String) {
        val key = "cat_${categoryName.trim().lowercase()}"
        context.getSharedPreferences(PREFS_ICONS, Context.MODE_PRIVATE).edit().putString(key, emoji).apply()
    }

    fun clearCustomCategoryIcon(context: Context, categoryName: String) {
        val key = "cat_${categoryName.trim().lowercase()}"
        context.getSharedPreferences(PREFS_ICONS, Context.MODE_PRIVATE).edit().remove(key).apply()
    }

    fun setCustomSubcategoryIcon(context: Context, categoryName: String, subcategoryName: String, emoji: String) {
        val key = "sub_${categoryName.trim().lowercase()}_${subcategoryName.trim().lowercase()}"
        context.getSharedPreferences(PREFS_ICONS, Context.MODE_PRIVATE).edit().putString(key, emoji).apply()
    }

    fun clearCustomSubcategoryIcon(context: Context, categoryName: String, subcategoryName: String) {
        val key = "sub_${categoryName.trim().lowercase()}_${subcategoryName.trim().lowercase()}"
        context.getSharedPreferences(PREFS_ICONS, Context.MODE_PRIVATE).edit().remove(key).apply()
    }

    fun getCustomCategoryIcon(context: Context?, categoryName: String): String? {
        if (context == null || categoryName.isBlank()) return null
        val key = "cat_${categoryName.trim().lowercase()}"
        return context.getSharedPreferences(PREFS_ICONS, Context.MODE_PRIVATE).getString(key, null)?.takeIf { it.isNotBlank() }
    }

    fun getCustomSubcategoryIcon(context: Context?, categoryName: String, subcategoryName: String): String? {
        if (context == null || subcategoryName.isBlank()) return null
        val key = "sub_${categoryName.trim().lowercase()}_${subcategoryName.trim().lowercase()}"
        return context.getSharedPreferences(PREFS_ICONS, Context.MODE_PRIVATE).getString(key, null)?.takeIf { it.isNotBlank() }
    }

    fun resolveIcon(category: String?, subcategory: String?, isIncome: Boolean = false, context: Context? = null): String {
        val cat = category?.trim().orEmpty()
        val sub = subcategory?.trim().orEmpty()

        if (sub.isNotEmpty()) {
            getCustomSubcategoryIcon(context, cat, sub)?.let { return it }
            val isKemahuan = cat.equals("Kemahuan", ignoreCase = true) || cat.equals("Wants", ignoreCase = true)
            when (sub.lowercase()) {
                "makan", "food", "makanan" -> return if (isKemahuan) "🍔" else "🍱"
                "minum", "drink", "minuman", "kopi", "coffee" -> return if (isKemahuan) "☕" else "🥤"
                "minyak", "petrol", "fuel", "minyak & tol" -> return "⛽"
                "bil", "bills", "utiliti", "bil & utiliti", "elektrik", "air", "internet" -> return "💡"
                "personal care", "penjagaan diri", "skincare", "rambut", "perfume" -> return "🧴"
                "barang dapur", "groceries", "runcit" -> return "🛒"
                "kesihatan", "health", "ubat", "klinik" -> return "💊"
                "leisure", "santai", "travel", "cuti" -> return "🏖️"
                "entertainment", "hiburan", "wayang", "game" -> return "🎬"
                "saja", "shopping", "belanja" -> return "✨"
                "sedekah", "derma", "infaq", "infaq / wakaf" -> return "🤲"
                "zakat", "wakaf", "zakat / wakaf" -> return "🕌"
                "keluarga", "parents", "mak ayah", "ibu bapa" -> return "👨‍👩‍👧"
                "moomoo", "moomoo malaysia" -> return "🐂"
                "asb", "asnb", "asnb ria", "asb / tabung haji" -> return "🏦"
                "tng goinvest", "goinvest" -> return "📈"
                "versa emas" -> return "🪙"
                "versa etf" -> return "📊"
                "luno", "luno malaysia", "crypto" -> return "₿"
                "emas", "emas fizikal", "gold" -> return "🥇"
                "saham", "saham / etf", "etf", "pelaburan" -> return "📊"
                "simpanan", "saving", "simpanan kecemasan" -> return "🏦"
                "rent", "sewa", "sewa / rumah" -> return "🏠"
            }
            when {
                sub.contains("makan", true) -> return if (isKemahuan) "🍔" else "🍱"
                sub.contains("minum", true) || sub.contains("kopi", true) -> return if (isKemahuan) "☕" else "🥤"
                sub.contains("minyak", true) -> return "⛽"
                sub.contains("bil", true) -> return "💡"
                sub.contains("personal", true) || sub.contains("care", true) -> return "🧴"
                sub.contains("leisure", true) -> return "🏖️"
                sub.contains("entertain", true) -> return "🎬"
                sub.contains("saja", true) -> return "✨"
                sub.contains("sedekah", true) || sub.contains("infaq", true) -> return "🤲"
                sub.contains("zakat", true) -> return "🕌"
                sub.contains("ibu", true) || sub.contains("keluarga", true) -> return "👨‍👩‍👧"
                sub.contains("moomoo", true) -> return "🐂"
                sub.contains("asb", true) || sub.contains("asnb", true) -> return "🏦"
                sub.contains("goinvest", true) -> return "📈"
                sub.contains("versa emas", true) -> return "🪙"
                sub.contains("versa etf", true) -> return "📊"
                sub.contains("luno", true) -> return "₿"
                sub.contains("emas", true) -> return "🥇"
                sub.contains("boba", true) || sub.contains("tea", true) -> return "🧋"
                sub.contains("flight", true) || sub.contains("tiket", true) -> return "✈️"
                sub.contains("buku", true) || sub.contains("book", true) -> return "📚"
                sub.contains("baju", true) || sub.contains("pakaian", true) -> return "👕"
                sub.contains("kasut", true) -> return "👟"
                sub.contains("telefon", true) || sub.contains("topup", true) -> return "📱"
                sub.contains("kucing", true) || sub.contains("pet", true) -> return "🐾"
                sub.contains("gym", true) || sub.contains("sukan", true) -> return "🏋️"
            }
        }

        getCustomCategoryIcon(context, cat)?.let { return it }
        if (isIncome || cat.equals("Income", ignoreCase = true) || cat.contains("Gaji", ignoreCase = true)) return "💵"
        return when {
            cat.equals("Keperluan", true) || cat.equals("Needs", true) -> "🏠"
            cat.equals("Kemahuan", true) || cat.equals("Wants", true) -> "🛍️"
            cat.equals("Pelaburan", true) -> "📈"
            cat.equals("Akhirat", true) -> "🕌"
            cat.contains("Food", true) || cat.contains("Makan", true) -> "🍱"
            cat.contains("Bill", true) || cat.contains("Bil", true) -> "💡"
            cat.contains("Transport", true) -> "⛽"
            cat.contains("Shopping", true) -> "✨"
            cat.contains("Health", true) || cat.contains("Kesihatan", true) -> "💊"
            cat.contains("Travel", true) || cat.contains("Cuti", true) -> "✈️"
            cat.contains("Keluarga", true) || cat.contains("Family", true) -> "👨‍👩‍👧"
            cat.contains("Bonus", true) || cat.contains("Gift", true) -> "🎁"
            else -> "🧾"
        }
    }

    fun resolveBadgeTint(category: String?, isIncome: Boolean = false): Color {
        if (isIncome) return Color(0xFF0E3326)
        val cat = category?.trim().orEmpty()
        return when {
            cat.equals("Keperluan", true) -> Color(0xFF172B4D)
            cat.equals("Kemahuan", true) -> Color(0xFF331B3F)
            cat.equals("Pelaburan", true) -> Color(0xFF3D3212)
            cat.equals("Akhirat", true) -> Color(0xFF133B2E)
            else -> Color(0xFF1E293B)
        }
    }
}

@Composable
fun CategorySubcategoryIconBox(
    category: String?,
    subcategory: String?,
    isIncome: Boolean = false,
    sizeDp: Int = 44
) {
    val ctx = LocalContext.current
    val emoji = SubcategoryIconResolver.resolveIcon(category, subcategory, isIncome, ctx)
    val bgTint = SubcategoryIconResolver.resolveBadgeTint(category, isIncome)
    var visible by remember(emoji) { mutableStateOf(false) }
    LaunchedEffect(emoji) { visible = true }
    val popScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.8f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "iconPop"
    )

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .graphicsLayer { scaleX = popScale; scaleY = popScale }
            .clip(RoundedCornerShape(14.dp))
            .background(bgTint)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = (sizeDp * 0.46).sp)
    }
}
