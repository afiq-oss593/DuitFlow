package com.duitflow.pro.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.CategoryItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ui.components.CategorySubcategoryIconBox
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.components.bouncyTap
import com.duitflow.pro.ui.theme.*
import org.json.JSONArray
import java.util.Locale

private val clayIconChoices = listOf(
    "clay_home" to "🏠",
    "clay_bag" to "🛍️",
    "clay_invest" to "📈",
    "clay_mosque" to "🕌",
    "clay_food" to "🍜",
    "clay_groceries" to "🧺",
    "clay_car" to "🚗",
    "clay_bills" to "💡",
    "clay_money" to "💰",
    "clay_gift" to "🎁",
    "clay_health" to "💊",
    "clay_travel" to "✈️"
)

private fun resolveClayEmoji(iconKey: String, categoryName: String): String {
    clayIconChoices.firstOrNull { it.first == iconKey }?.let { return it.second }
    val low = "$iconKey $categoryName".lowercase(Locale.US)
    return when {
        low.contains("keperluan") || low.contains("home") || low.contains("shield") -> "🏠"
        low.contains("kemahuan") || low.contains("shopping") || low.contains("bag") -> "🛍️"
        low.contains("pelaburan") || low.contains("invest") || low.contains("trending") -> "📈"
        low.contains("akhirat") || low.contains("mosque") || low.contains("favorite") -> "🕌"
        low.contains("makan") || low.contains("food") -> "🍜"
        low.contains("grocer") || low.contains("dapur") -> "🧺"
        low.contains("transport") || low.contains("car") || low.contains("minyak") -> "🚗"
        low.contains("bill") || low.contains("bil") -> "💡"
        low.contains("salary") || low.contains("gaji") || low.contains("income") -> "💰"
        low.contains("bonus") || low.contains("gift") -> "🎁"
        else -> "📦"
    }
}

private object CategoryOrderPrefs {
    private const val PREF = "duitflow_cat_order_pref"
    private const val KEY = "cat_order_ids"

    fun loadOrder(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun saveOrder(context: Context, ids: List<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

@Composable
private fun ClayIconBadge(iconKey: String, categoryName: String, sizeDp: Int = 42) {
    val emoji = resolveClayEmoji(iconKey, categoryName)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .shadow(4.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF283244), Color(0xFF171E2B))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = (sizeDp * 0.52).sp)
    }
}

@Composable
private fun EmojiPickerStrip(
    selectedEmoji: String?,
    autoSuggestedEmoji: String,
    onSelectEmoji: (String?) -> Unit
) {
    var customInput by remember(selectedEmoji) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, EmeraldPrimary.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(selectedEmoji ?: autoSuggestedEmoji, fontSize = 20.sp)
                }
                Column {
                    Text(
                        text = if (selectedEmoji == null) "Ikon Cadangan Automatik" else "Ikon Pilihan Sendiri",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ketik emoji di bawah atau taip emoji sendiri",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selectedEmoji == null) EmeraldSoft else SurfaceElevated)
                    .border(1.dp, if (selectedEmoji == null) EmeraldPrimary else BorderSubtle, CircleShape)
                    .clickable { onSelectEmoji(null) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Auto ($autoSuggestedEmoji)",
                    color = if (selectedEmoji == null) EmeraldPrimary else TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SubcategoryIconResolver.quickEmojiChoices.chunked(8).take(3).forEach { rowIcons ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowIcons.forEach { emo ->
                        val active = (selectedEmoji ?: autoSuggestedEmoji) == emo && selectedEmoji != null
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) EmeraldSoft else SurfaceElevated)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) EmeraldPrimary else BorderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectEmoji(emo) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emo, fontSize = 17.sp)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SubcategoryIconResolver.quickEmojiChoices.drop(24).forEach { emo ->
                    val active = selectedEmoji == emo
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) EmeraldSoft else SurfaceElevated)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) EmeraldPrimary else BorderSubtle,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectEmoji(emo) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emo, fontSize = 17.sp)
                    }
                }
            }
        }

        OutlinedTextField(
            value = customInput,
            onValueChange = { raw ->
                val trimmed = raw.trim()
                customInput = trimmed
                if (trimmed.isNotEmpty()) {
                    val firstGraphemeCount = Character.codePointCount(trimmed, 0, trimmed.length).coerceAtMost(2)
                    val endIdx = trimmed.offsetByCodePoints(0, firstGraphemeCount)
                    onSelectEmoji(trimmed.substring(0, endIdx))
                }
            },
            placeholder = { Text("Atau taip/tampal emoji lain (cth: 🍕, 🐱, 🎯)...", fontSize = 11.sp) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun CategoriesScreen(
    categories: List<CategoryItem>,
    onSaveCategory: (existingId: String, name: String, type: TransactionType, icon: String, subcategories: List<String>) -> Unit,
    onDeleteCategory: (CategoryItem) -> Unit,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    val expandedIds = remember { mutableStateMapOf<String, Boolean>() }
    var iconRefreshTick by remember { mutableIntStateOf(0) }

    var savedOrder by remember { mutableStateOf(CategoryOrderPrefs.loadOrder(context)) }
    val defaultPriority = mapOf("keperluan" to 0, "kemahuan" to 1, "pelaburan" to 2, "akhirat" to 3)
    val filteredRaw = remember(categories, selectedType) {
        categories.filter { it.type == selectedType }.sortedBy { defaultPriority[it.name.trim().lowercase()] ?: 99 }
    }
    val orderedList = remember(filteredRaw, savedOrder) {
        val orderMap = savedOrder.withIndex().associate { it.value to it.index }
        filteredRaw.sortedBy { orderMap[it.id] ?: Int.MAX_VALUE }.toMutableStateList()
    }

    // State Dialog Tambah / Edit Kategori
    var editingCategory by remember { mutableStateOf<CategoryItem?>(null) }
    var showCategoryEditor by remember { mutableStateOf(false) }

    // State Dialog Pantas Tambah / Edit Sub-kategori
    var quickSubTargetCat by remember { mutableStateOf<CategoryItem?>(null) }
    var editingSubOldName by remember { mutableStateOf<String?>(null) }

    // State Drag-to-Reorder
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // Dialog Tambah / Edit Kategori (dengan Pilihan Ikon Bebas + Auto-Cadangan)
    if (showCategoryEditor) {
        var catName by remember { mutableStateOf(editingCategory?.name ?: "") }
        var catIconKey by remember { mutableStateOf(editingCategory?.icon ?: "clay_home") }
        val existingCustomEmoji = remember(editingCategory) {
            editingCategory?.let { SubcategoryIconResolver.getCustomCategoryIcon(context, it.name) }
        }
        var customCatEmoji by remember { mutableStateOf(existingCustomEmoji) }
        val subItems = remember {
            mutableStateListOf<String>().apply {
                addAll(editingCategory?.subcategories ?: emptyList())
            }
        }
        var newSubText by remember { mutableStateOf("") }
        var newSubEmoji by remember { mutableStateOf<String?>(null) }

        val suggestedCatEmoji = remember(catName, catIconKey, selectedType) {
            if (catName.isBlank()) resolveClayEmoji(catIconKey, "")
            else SubcategoryIconResolver.resolveIcon(catName, "", selectedType == TransactionType.INCOME, null)
        }

        AlertDialog(
            onDismissRequest = { showCategoryEditor = false; editingCategory = null },
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = if (editingCategory == null) "Tambah Kategori" else "Edit Kategori",
                    color = TextPrimary,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        label = { Text("Nama Kategori") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Pilih Ikon Kategori", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    EmojiPickerStrip(
                        selectedEmoji = customCatEmoji,
                        autoSuggestedEmoji = suggestedCatEmoji,
                        onSelectEmoji = { emo ->
                            customCatEmoji = emo
                            if (emo != null) {
                                clayIconChoices.firstOrNull { it.second == emo }?.let { catIconKey = it.first }
                            }
                        }
                    )

                    Text("Sub-kategori (${subItems.size})", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newSubText,
                            onValueChange = { newSubText = it },
                            placeholder = { Text("Tambah sub-kategori...", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val clean = newSubText.trim()
                                if (clean.isNotBlank() && clean !in subItems) {
                                    subItems.add(clean)
                                    val chosenEmo = newSubEmoji
                                    if (chosenEmo != null && catName.isNotBlank()) {
                                        SubcategoryIconResolver.setCustomSubcategoryIcon(context, catName, clean, chosenEmo)
                                    }
                                    newSubText = ""
                                    newSubEmoji = null
                                }
                            },
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(EmeraldPrimary)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Sub", tint = BackgroundDark)
                        }
                    }

                    if (newSubText.isNotBlank()) {
                        val autoSub = SubcategoryIconResolver.resolveIcon(catName, newSubText, selectedType == TransactionType.INCOME, null)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ikon:", color = TextMuted, fontSize = 11.sp)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (newSubEmoji == null) EmeraldSoft else SurfaceElevated)
                                    .clickable { newSubEmoji = null }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Auto $autoSub", color = if (newSubEmoji == null) EmeraldPrimary else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            SubcategoryIconResolver.quickEmojiChoices.take(16).forEach { emo ->
                                val act = newSubEmoji == emo
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (act) EmeraldSoft else SurfaceElevated)
                                        .border(if (act) 1.dp else 0.dp, EmeraldPrimary, RoundedCornerShape(8.dp))
                                        .clickable { newSubEmoji = emo },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emo, fontSize = 15.sp)
                                }
                            }
                        }
                    }

                    if (subItems.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            subItems.forEach { s ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SurfaceElevated)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "${SubcategoryIconResolver.resolveIcon(catName.ifBlank { editingCategory?.name ?: "" }, s, selectedType == TransactionType.INCOME, context)}  $s",
                                        color = TextPrimary,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "✕",
                                        color = RoseExpense,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { subItems.remove(s) }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = catName.isNotBlank(),
                    onClick = {
                        val finalName = catName.trim().replaceFirstChar { it.uppercase() }
                        val chosenEmoji = customCatEmoji
                        if (chosenEmoji != null) {
                            SubcategoryIconResolver.setCustomCategoryIcon(context, finalName, chosenEmoji)
                        } else {
                            SubcategoryIconResolver.clearCustomCategoryIcon(context, finalName)
                        }
                        iconRefreshTick++
                        onSaveCategory(
                            editingCategory?.id ?: "",
                            finalName,
                            selectedType,
                            catIconKey,
                            subItems.toList()
                        )
                        showCategoryEditor = false
                        editingCategory = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                ) {
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryEditor = false; editingCategory = null }) {
                    Text("Batal", color = TextMuted)
                }
            }
        )
    }

    // Dialog Pantas Tambah / Edit Sub-kategori (Dengan Pemilih Ikon Sendiri + Auto Cadangan!)
    quickSubTargetCat?.let { targetCat ->
        var subInput by remember(targetCat.id, editingSubOldName) { mutableStateOf(editingSubOldName ?: "") }
        val existingCustomSub = remember(targetCat.id, editingSubOldName) {
            editingSubOldName?.let { SubcategoryIconResolver.getCustomSubcategoryIcon(context, targetCat.name, it) }
        }
        var selectedSubEmoji by remember(targetCat.id, editingSubOldName) { mutableStateOf(existingCustomSub) }
        val autoSuggestedSub = remember(subInput, targetCat.name, targetCat.type) {
            SubcategoryIconResolver.resolveIcon(
                targetCat.name,
                subInput.ifBlank { "default" },
                targetCat.type == TransactionType.INCOME,
                null
            )
        }

        AlertDialog(
            onDismissRequest = { quickSubTargetCat = null; editingSubOldName = null },
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = if (editingSubOldName == null) "Tambah Sub-kategori (${targetCat.name})" else "Edit Sub-kategori",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = subInput,
                        onValueChange = { subInput = it },
                        label = { Text("Nama Sub-kategori") },
                        placeholder = { Text("cth: Makan Tengah Hari, ASB, Sedekah...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Ikon Sub-kategori", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    EmojiPickerStrip(
                        selectedEmoji = selectedSubEmoji,
                        autoSuggestedEmoji = autoSuggestedSub,
                        onSelectEmoji = { selectedSubEmoji = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = subInput.isNotBlank(),
                    onClick = {
                        val clean = subInput.trim().replaceFirstChar { it.uppercase() }
                        if (editingSubOldName != null && !editingSubOldName.equals(clean, ignoreCase = true)) {
                            SubcategoryIconResolver.clearCustomSubcategoryIcon(context, targetCat.name, editingSubOldName!!)
                        }
                        if (selectedSubEmoji != null) {
                            SubcategoryIconResolver.setCustomSubcategoryIcon(context, targetCat.name, clean, selectedSubEmoji!!)
                        } else {
                            SubcategoryIconResolver.clearCustomSubcategoryIcon(context, targetCat.name, clean)
                        }
                        val updatedSubs = if (editingSubOldName != null) {
                            targetCat.subcategories.map { if (it == editingSubOldName) clean else it }
                        } else {
                            (targetCat.subcategories + clean).distinct()
                        }
                        iconRefreshTick++
                        onSaveCategory(targetCat.id, targetCat.name, targetCat.type, targetCat.icon, updatedSubs)
                        expandedIds[targetCat.id] = true
                        quickSubTargetCat = null
                        editingSubOldName = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                ) {
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { quickSubTargetCat = null; editingSubOldName = null }) {
                    Text("Batal", color = TextMuted)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(38.dp).clip(CircleShape).background(SurfaceDark).bouncyTap()
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text(
                text = "Categories",
                color = TextPrimary,
                fontWeight = FontWeight.Black,
                fontSize = 19.sp
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFFFB7185), Color(0xFFE11D48)))
                    )
                    .bouncyTap()
                    .clickable {
                        editingCategory = null
                        showCategoryEditor = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Category", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(SurfaceDark)
                .border(1.dp, BorderSubtle, CircleShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(TransactionType.EXPENSE to "Expense", TransactionType.INCOME to "Income").forEach { (t, lbl) ->
                val active = selectedType == t
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (active) SurfaceElevated else Color.Transparent)
                        .bouncyTap(0.97f)
                        .clickable { selectedType = t }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        color = if (active) TextPrimary else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(orderedList, key = { _, item -> item.id }) { index, cat ->
                val isExpanded = expandedIds[cat.id] == true
                val arrowAngle by animateFloatAsState(targetValue = if (isExpanded) 90f else 0f, label = "cat_arrow")
                val isDragging = draggingIndex == index
                val customCatEmo = remember(cat.name, iconRefreshTick) {
                    SubcategoryIconResolver.getCustomCategoryIcon(context, cat.name)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isDragging) SurfaceElevated else SurfaceDark)
                        .border(
                            width = 1.dp,
                            color = if (isDragging) EmeraldPrimary else BorderSubtle,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { expandedIds[cat.id] = !isExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = arrowAngle }
                            )
                            Box(
                                modifier = Modifier.clickable {
                                    editingCategory = cat
                                    showCategoryEditor = true
                                }
                            ) {
                                if (customCatEmo != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SubcategoryIconResolver.resolveBadgeTint(cat.name, cat.type == TransactionType.INCOME)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(customCatEmo, fontSize = 20.sp)
                                    }
                                } else {
                                    ClayIconBadge(iconKey = cat.icon, categoryName = cat.name, sizeDp = 40)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name.replaceFirstChar { it.uppercase() }, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                if (cat.subcategories.isNotEmpty()) {
                                    Text("${cat.subcategories.size} sub-kategori", color = TextMuted, fontSize = 11.sp)
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF17253B))
                                .bouncyTap()
                                .clickable {
                                    editingSubOldName = null
                                    quickSubTargetCat = cat
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Subcategory", tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                        }

                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "Drag to reorder",
                            tint = TextMuted,
                            modifier = Modifier
                                .size(22.dp)
                                .pointerInput(cat.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingIndex = index
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val rowHeightPx = 150f
                                            if (dragOffsetY > rowHeightPx && draggingIndex < orderedList.lastIndex) {
                                                val item = orderedList.removeAt(draggingIndex)
                                                orderedList.add(draggingIndex + 1, item)
                                                draggingIndex++
                                                dragOffsetY = 0f
                                            } else if (dragOffsetY < -rowHeightPx && draggingIndex > 0) {
                                                val item = orderedList.removeAt(draggingIndex)
                                                orderedList.add(draggingIndex - 1, item)
                                                draggingIndex--
                                                dragOffsetY = 0f
                                            }
                                        },
                                        onDragEnd = {
                                            draggingIndex = -1
                                            dragOffsetY = 0f
                                            val newIds = orderedList.map { it.id }
                                            savedOrder = newIds
                                            CategoryOrderPrefs.saveOrder(context, newIds)
                                        },
                                        onDragCancel = {
                                            draggingIndex = -1
                                            dragOffsetY = 0f
                                        }
                                    )
                                }
                        )
                    }

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, start = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = BorderSubtle)
                            if (cat.subcategories.isEmpty()) {
                                Text("Tiada sub-kategori lagi. Tekan + di atas untuk tambah.", color = TextMuted, fontSize = 12.sp)
                            } else {
                                cat.subcategories.forEach { subName ->
                                    key(subName, iconRefreshTick) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(SurfaceElevated)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f).clickable {
                                                    editingSubOldName = subName
                                                    quickSubTargetCat = cat
                                                },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                CategorySubcategoryIconBox(
                                                    category = cat.name,
                                                    subcategory = subName,
                                                    isIncome = cat.type == TransactionType.INCOME,
                                                    sizeDp = 30
                                                )
                                                Column {
                                                    Text(
                                                        text = subName.replaceFirstChar { it.uppercase() },
                                                        color = TextPrimary,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = "Ketik untuk edit nama & ikon",
                                                        color = TextMuted,
                                                        fontSize = 9.5.sp
                                                    )
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "✎",
                                                    color = Color(0xFF38BDF8),
                                                    fontSize = 14.sp,
                                                    modifier = Modifier.clickable {
                                                        editingSubOldName = subName
                                                        quickSubTargetCat = cat
                                                    }
                                                )
                                                Text(
                                                    text = "✕",
                                                    color = RoseExpense,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.clickable {
                                                        val remaining = cat.subcategories.filterNot { it == subName }
                                                        onSaveCategory(cat.id, cat.name, cat.type, cat.icon, remaining)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    editingCategory = cat
                                    showCategoryEditor = true
                                }) {
                                    Text("✎ Edit Kategori & Ikon", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { onDeleteCategory(cat) }) {
                                    Text("🗑️ Padam", color = RoseExpense, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
