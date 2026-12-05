package com.duitflow.pro.ui.components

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class DefaultSubcategoryPreset(
    val name: String,
    val icon: String
)

data class DefaultCategoryPreset(
    val name: String,
    val icon: String,
    val isIncome: Boolean = false,
    val subcategories: List<DefaultSubcategoryPreset>
)

object SubcategoryIconResolver {

    val defaultExpenseCategories = listOf(
        DefaultCategoryPreset(
            name = "Keperluan",
            icon = "🏠",
            subcategories = listOf(
                DefaultSubcategoryPreset("Makan", "🍱"),
                DefaultSubcategoryPreset("Minum", "🥤"),
                DefaultSubcategoryPreset("Minyak", "⛽"),
                DefaultSubcategoryPreset("Bil", "💡"),
                DefaultSubcategoryPreset("Personal Care", "🧴"),
                DefaultSubcategoryPreset("Barang Dapur", "🛒"),
                DefaultSubcategoryPreset("Kesihatan", "💊")
            )
        ),
        DefaultCategoryPreset(
            name = "Kemahuan",
            icon = "🛍️",
            subcategories = listOf(
                DefaultSubcategoryPreset("Makan", "🍔"),
                DefaultSubcategoryPreset("Minum", "☕"),
                DefaultSubcategoryPreset("Leisure", "🏖️"),
                DefaultSubcategoryPreset("Entertainment", "🎬"),
                DefaultSubcategoryPreset("Saja", "✨")
            )
        ),
        DefaultCategoryPreset(
            name = "Pelaburan",
            icon = "📈",
            subcategories = listOf(
                DefaultSubcategoryPreset("Moomoo Malaysia", "🐂"),
                DefaultSubcategoryPreset("ASNB Ria", "🏦"),
                DefaultSubcategoryPreset("TNG GOinvest", "📈"),
                DefaultSubcategoryPreset("Versa Emas", "🪙"),
                DefaultSubcategoryPreset("Versa ETF", "📊"),
                DefaultSubcategoryPreset("Luno Malaysia", "₿"),
                DefaultSubcategoryPreset("Emas Fizikal", "🥇")
            )
        ),
        DefaultCategoryPreset(
            name = "Akhirat",
            icon = "🕌",
            subcategories = listOf(
                DefaultSubcategoryPreset("Sedekah", "🤲"),
                DefaultSubcategoryPreset("Zakat / Wakaf", "🕌"),
                DefaultSubcategoryPreset("Keluarga", "👨‍👩‍👧")
            )
        )
    )

    val defaultIncomeCategories = listOf(
        DefaultCategoryPreset(
            name = "Gaji / Income",
            icon = "💵",
            isIncome = true,
            subcategories = listOf(
                DefaultSubcategoryPreset("Gaji Bulanan", "💵"),
                DefaultSubcategoryPreset("Bonus / Elaun", "🎁"),
                DefaultSubcategoryPreset("Side Income", "💼"),
                DefaultSubcategoryPreset("Pulangan / Dividen", "📈")
            )
        )
    )

    fun resolveIcon(category: String?, subcategory: String?, isIncome: Boolean = false): String {
        val cat = category?.trim().orEmpty()
        val sub = subcategory?.trim().orEmpty()

        if (isIncome || cat.equals("Income", ignoreCase = true) || cat.contains("Gaji", ignoreCase = true)) {
            return when {
                sub.contains("bonus", true) -> "🎁"
                sub.contains("dividen", true) || sub.contains("pulangan", true) -> "📈"
                sub.contains("side", true) -> "💼"
                else -> "💵"
            }
        }

        if (sub.isNotEmpty()) {
            val isKemahuan = cat.equals("Kemahuan", ignoreCase = true) || cat.equals("Wants", ignoreCase = true)

            when (sub.lowercase()) {
                "makan", "food", "makanan" -> return if (isKemahuan) "🍔" else "🍱"
                "minum", "drink", "minuman", "kopi", "coffee" -> return if (isKemahuan) "☕" else "🥤"
                "minyak", "petrol", "fuel" -> return "⛽"
                "bil", "bills", "utiliti", "elektrik", "air", "internet" -> return "💡"
                "personal care", "penjagaan diri", "skincare", "rambut", "perfume" -> return "🧴"
                "barang dapur", "groceries", "runcit" -> return "🛒"
                "kesihatan", "health", "ubat", "klinik" -> return "💊"
                "leisure", "santai", "travel", "cuti" -> return "🏖️"
                "entertainment", "hiburan", "wayang", "game" -> return "🎬"
                "saja", "shopping", "belanja" -> return "✨"
                "sedekah", "derma", "infaq" -> return "🤲"
                "zakat", "wakaf", "zakat / wakaf" -> return "🕌"
                "keluarga", "parents", "mak ayah" -> return "👨‍👩‍👧"
                "moomoo", "moomoo malaysia" -> return "🐂"
                "asb", "asnb", "asnb ria" -> return "🏦"
                "tng goinvest", "goinvest", "retireeasy", "global titans" -> return "📈"
                "versa emas" -> return "🪙"
                "versa etf" -> return "📊"
                "luno", "luno malaysia", "crypto" -> return "₿"
                "emas", "emas fizikal", "gold" -> return "🥇"
                "saham", "saham / etf", "etf", "pelaburan" -> return "📊"
                "simpanan", "saving" -> return "🏦"
                "rent", "sewa" -> return "🏠"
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
                sub.contains("sedekah", true) -> return "🤲"
                sub.contains("moomoo", true) -> return "🐂"
                sub.contains("asb", true) || sub.contains("asnb", true) -> return "🏦"
                sub.contains("goinvest", true) -> return "📈"
                sub.contains("versa emas", true) -> return "🪙"
                sub.contains("versa etf", true) -> return "📊"
                sub.contains("luno", true) -> return "₿"
                sub.contains("emas", true) -> return "🥇"
            }
        }

        return when {
            cat.equals("Keperluan", true) || cat.equals("Needs", true) -> "🏠"
            cat.equals("Kemahuan", true) || cat.equals("Wants", true) -> "🛍️"
            cat.equals("Pelaburan", true) -> "📈"
            cat.equals("Akhirat", true) -> "🕌"
            cat.contains("Food", true) -> "🍱"
            cat.contains("Bill", true) -> "💡"
            cat.contains("Transport", true) -> "⛽"
            cat.contains("Shopping", true) -> "✨"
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
    val emoji = SubcategoryIconResolver.resolveIcon(category, subcategory, isIncome)
    val bgTint = SubcategoryIconResolver.resolveBadgeTint(category, isIncome)
    var visible by remember(emoji) { mutableStateOf(false) }
    LaunchedEffect(emoji) { visible = true }
    val popScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.78f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "iconPop"
    )

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(bgTint)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emoji,
            fontSize = (sizeDp * 0.46).sp
        )
    }
}
