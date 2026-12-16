package com.duitflow.pro

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.ui.components.AccountLogoWithCustom
import com.duitflow.pro.ui.components.CategorySubcategoryIconBox
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.components.bouncyTap
import com.duitflow.pro.ui.theme.*
import com.duitflow.pro.widget.DuitFlowWidgetUpdater
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class QuickLogActivity : ComponentActivity() {
    private val initialTypeState = mutableStateOf(TransactionType.EXPENSE)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseTypeFromIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DuitFlowThemeState.syncFromContext(this)
        parseTypeFromIntent(intent)
        val app = application as DuitFlowApp
        setContent {
            DuitFlowTheme {
                QuickLogOverlayScreen(
                    app = app,
                    initialType = initialTypeState.value,
                    onClose = { finish() },
                    onOpenFullEditor = { type ->
                        val fullIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(DuitFlowWidgetUpdater.EXTRA_OPEN_ADD_TX, true)
                            putExtra(DuitFlowWidgetUpdater.EXTRA_INITIAL_TX_TYPE, type.name)
                        }
                        startActivity(fullIntent)
                        finish()
                    }
                )
            }
        }
    }

    private fun parseTypeFromIntent(intent: Intent?) {
        val raw = intent?.getStringExtra(DuitFlowWidgetUpdater.EXTRA_INITIAL_TX_TYPE)
        initialTypeState.value = raw?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() } ?: TransactionType.EXPENSE
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuickLogOverlayScreen(
    app: DuitFlowApp,
    initialType: TransactionType,
    onClose: () -> Unit,
    onOpenFullEditor: (TransactionType) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = app.container.repository

    val accounts by repo.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by repo.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = UserSettings())

    var txType by remember(initialType) { mutableStateOf(initialType) }
    var expr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    var selectedAccountId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(accounts) {
        if (selectedAccountId == null && accounts.isNotEmpty()) {
            selectedAccountId = accounts.first().id
        }
    }
    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()

    val matchingCategories = remember(categories, txType) {
        categories.filter { it.type == txType }
    }
    var selectedCategoryName by remember(txType) { mutableStateOf("") }
    var selectedSubcategory by remember(txType) { mutableStateOf("") }

    LaunchedEffect(matchingCategories, txType) {
        val current = matchingCategories.firstOrNull { it.name == selectedCategoryName }
            ?: matchingCategories.firstOrNull()
        if (current != null) {
            selectedCategoryName = current.name
            if (selectedSubcategory.isBlank() || selectedSubcategory !in current.subcategories) {
                selectedSubcategory = current.subcategories.firstOrNull().orEmpty()
            }
        } else {
            selectedCategoryName = if (txType == TransactionType.EXPENSE) "Keperluan" else "Income"
            selectedSubcategory = ""
        }
    }

    var showAccountMenu by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }

    val evaluatedAmount = remember(expr) { evaluateQuickMath(expr) }
    val sym = settings.currencySymbol.ifBlank { "RM" }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { ms ->
                        selectedDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK", color = EmeraldPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = TextMuted) }
            }
        ) { DatePicker(state = dpState) }
    }

    if (showAccountMenu) {
        Dialog(
            onDismissRequest = { showAccountMenu = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Pilih Payment Method", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(accounts) { acc ->
                        val isSel = acc.id == selectedAccountId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) EmeraldSoft else SurfaceElevated)
                                .border(1.dp, if (isSel) EmeraldPrimary.copy(alpha = 0.5f) else BorderSubtle, RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedAccountId = acc.id
                                    showAccountMenu = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AccountLogoWithCustom(accountName = acc.name, sizeDp = 34)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("$sym ${String.format(Locale.US, "%,.2f", acc.balance)}", color = TextSecondary, fontSize = 12.sp)
                            }
                            if (isSel) Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showAccountMenu = false }) {
                        Text("Tutup", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showCategorySheet) {
        Dialog(
            onDismissRequest = { showCategorySheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Pilih Kategori & Sub-Kategori", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                val catsToShow = if (matchingCategories.isNotEmpty()) matchingCategories.map { it.name to it.subcategories }
                else if (txType == TransactionType.EXPENSE) listOf("Keperluan" to listOf("Makan", "Minum", "Minyak", "Bil"), "Kemahuan" to listOf("Makan", "Minum", "Leisure"))
                else listOf("Income" to listOf("Gaji", "Bonus", "Bisnes"))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(catsToShow) { (catName, subs) ->
                        val activeCat = selectedCategoryName.equals(catName, ignoreCase = true)
                        val isInc = txType == TransactionType.INCOME
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (activeCat) EmeraldSoft else SurfaceElevated)
                                .border(1.dp, if (activeCat) EmeraldPrimary.copy(alpha = 0.5f) else BorderSubtle, RoundedCornerShape(16.dp))
                                .clickable {
                                    selectedCategoryName = catName
                                    selectedSubcategory = subs.firstOrNull().orEmpty()
                                    if (subs.isEmpty()) showCategorySheet = false
                                }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CategorySubcategoryIconBox(
                                    category = catName,
                                    subcategory = "",
                                    isIncome = isInc,
                                    sizeDp = 36
                                )
                                Text(
                                    text = catName,
                                    color = if (activeCat) EmeraldPrimary else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activeCat && subs.isEmpty()) {
                                    Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                }
                            }
                            if (subs.isNotEmpty()) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    subs.forEach { sub ->
                                        val actSub = activeCat && selectedSubcategory.equals(sub, ignoreCase = true)
                                        val sEmo = SubcategoryIconResolver.resolveIcon(catName, sub, isInc, context)
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (actSub) EmeraldPrimary else BackgroundDark)
                                                .border(1.dp, if (actSub) EmeraldPrimary else BorderSubtle, RoundedCornerShape(12.dp))
                                                .clickable {
                                                    selectedCategoryName = catName
                                                    selectedSubcategory = sub
                                                    showCategorySheet = false
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(sEmo, fontSize = 15.sp)
                                            Text(
                                                text = sub,
                                                color = if (actSub) BackgroundDark else TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showCategorySheet = false }) {
                        Text("Selesai", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(SurfaceDark)
                .border(1.dp, BorderSubtle, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
        ) {
            // Header Berwarna Dua Bahagian (Akaun & Kategori) seperti rujukan
            val accentColor = if (txType == TransactionType.INCOME) Color(0xFF0E7452) else Color(0xFF88293B)
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                    // Kiri: From / To Account
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(accentColor)
                            .clickable { showAccountMenu = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Column {
                            Text(
                                text = if (txType == TransactionType.INCOME) "To account" else "From account",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (selectedAccount != null) {
                                    AccountLogoWithCustom(accountName = selectedAccount.name, sizeDp = 18)
                                }
                                Text(
                                    text = selectedAccount?.name ?: "Cash",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Kanan: Category & Subcategory
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(SurfaceElevated)
                            .clickable { showCategorySheet = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Column {
                            Text(
                                text = if (txType == TransactionType.INCOME) "Source" else "To category",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            val catEmo = SubcategoryIconResolver.resolveIcon(
                                selectedCategoryName,
                                selectedSubcategory,
                                txType == TransactionType.INCOME,
                                context
                            )
                            Text(
                                text = if (selectedSubcategory.isNotBlank()) "$catEmo $selectedSubcategory" else "$catEmo $selectedCategoryName",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Butang Tengah: Tukar Jenis (Expense / Income) & Butang ••• (Full Editor)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(BackgroundDark.copy(alpha = 0.72f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                            .clickable {
                                txType = if (txType == TransactionType.EXPENSE) TransactionType.INCOME else TransactionType.EXPENSE
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (txType == TransactionType.INCOME) "↑ In" else "↓ Out",
                            color = if (txType == TransactionType.INCOME) EmeraldPrimary else RoseExpense,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(BackgroundDark.copy(alpha = 0.72f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                            .clickable { onOpenFullEditor(txType) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = "Full Editor", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Paparan Jumlah Besar
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (txType == TransactionType.INCOME) "Income" else "Expense",
                        color = if (txType == TransactionType.INCOME) EmeraldPrimary else RoseExpense,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val displayMain = if (expr.isBlank()) "$sym 0" else "$sym $expr"
                    Text(
                        text = displayMain,
                        color = TextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (expr.any { it in listOf('+', '-', '*', '/') } && evaluatedAmount != null && evaluatedAmount > 0.0) {
                        Text(
                            text = "= $sym ${String.format(Locale.US, "%.2f", evaluatedAmount)}",
                            color = EmeraldPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Nota / Nama Kedai
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Notes (cth: Nasi Lemak, Kopi)...", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Pad Kekunci Kalkulator (4 Lajur x 4 Baris + Butang ✓ Tinggi)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    fun appendToken(tok: String) {
                        val ops = setOf('+', '-', '*', '/')
                        if (tok.length == 1 && tok[0] in ops) {
                            if (expr.isEmpty()) return
                            if (expr.last() in ops) {
                                expr = expr.dropLast(1) + tok
                                return
                            }
                        }
                        if (tok == ".") {
                            val lastPart = expr.split('+', '-', '*', '/').lastOrNull().orEmpty()
                            if (lastPart.contains('.')) return
                            if (lastPart.isEmpty()) {
                                expr += "0."
                                return
                            }
                        }
                        if (expr.length < 18) expr += tok
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalcKey("÷", modifier = Modifier.weight(1f), isOperator = true) { appendToken("/") }
                        CalcKey("7", modifier = Modifier.weight(1f)) { appendToken("7") }
                        CalcKey("8", modifier = Modifier.weight(1f)) { appendToken("8") }
                        CalcKey("9", modifier = Modifier.weight(1f)) { appendToken("9") }
                        CalcIconKey(
                            icon = Icons.AutoMirrored.Rounded.Backspace,
                            modifier = Modifier.weight(1f),
                            onClick = { if (expr.isNotEmpty()) expr = expr.dropLast(1) }
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalcKey("×", modifier = Modifier.weight(1f), isOperator = true) { appendToken("*") }
                        CalcKey("4", modifier = Modifier.weight(1f)) { appendToken("4") }
                        CalcKey("5", modifier = Modifier.weight(1f)) { appendToken("5") }
                        CalcKey("6", modifier = Modifier.weight(1f)) { appendToken("6") }
                        CalcIconKey(
                            icon = Icons.Rounded.CalendarToday,
                            modifier = Modifier.weight(1f),
                            onClick = { showDatePicker = true }
                        )
                    }

                    // Baris 3 & 4 dengan Butang ✓ Tinggi di Lajur Kanan
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(4f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CalcKey("-", modifier = Modifier.weight(1f), isOperator = true) { appendToken("-") }
                                CalcKey("1", modifier = Modifier.weight(1f)) { appendToken("1") }
                                CalcKey("2", modifier = Modifier.weight(1f)) { appendToken("2") }
                                CalcKey("3", modifier = Modifier.weight(1f)) { appendToken("3") }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CalcKey("+", modifier = Modifier.weight(1f), isOperator = true) { appendToken("+") }
                                CalcKey(sym, modifier = Modifier.weight(1f), isOperator = true) {
                                    if (evaluatedAmount != null && evaluatedAmount > 0.0) {
                                        expr = if (evaluatedAmount % 1.0 == 0.0) evaluatedAmount.toInt().toString() else String.format(Locale.US, "%.2f", evaluatedAmount)
                                    }
                                }
                                CalcKey("0", modifier = Modifier.weight(1f)) { appendToken("0") }
                                CalcKey(".", modifier = Modifier.weight(1f)) { appendToken(".") }
                            }
                        }

                        val canSave = evaluatedAmount != null && evaluatedAmount > 0.0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(112.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (canSave) (if (txType == TransactionType.INCOME) EmeraldPrimary else RoseExpense)
                                    else SurfaceElevated
                                )
                                .bouncyTap()
                                .clickable(enabled = canSave) {
                                    val amt = evaluatedAmount ?: return@clickable
                                    val finalTitle = notes.trim().ifBlank {
                                        selectedSubcategory.ifBlank { selectedCategoryName }
                                    }
                                    val tx = TransactionItem(
                                        id = "",
                                        title = finalTitle,
                                        amount = amt,
                                        type = txType,
                                        category = selectedCategoryName,
                                        subcategory = selectedSubcategory,
                                        accountId = selectedAccount?.id,
                                        accountName = selectedAccount?.name ?: "Cash",
                                        date = selectedDate.toString(),
                                        icon = SubcategoryIconResolver.resolveIcon(
                                            selectedCategoryName,
                                            selectedSubcategory,
                                            txType == TransactionType.INCOME,
                                            context
                                        )
                                    )
                                    scope.launch {
                                        repo.saveTransaction(tx)
                                        Toast.makeText(
                                            context,
                                            "✓ ${tx.title} ($sym ${String.format(Locale.US, "%.2f", amt)})",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onClose()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Save",
                                tint = if (canSave) Color.White else TextMuted,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                // Tarikh di Bawah
                val dateLabel = if (selectedDate == LocalDate.now()) {
                    "Today, ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))}"
                } else {
                    selectedDate.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US))
                }
                Text(
                    text = dateLabel,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clickable { showDatePicker = true }
                        .padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    modifier: Modifier = Modifier,
    isOperator: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isOperator) Color(0xFF1A2232) else SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .bouncyTap(0.94f)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isOperator) EmeraldPrimary else TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CalcIconKey(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1A2232))
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .bouncyTap(0.94f)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
    }
}

private fun evaluateQuickMath(input: String): Double? {
    val clean = input.replace(" ", "").trimEnd('+', '-', '*', '/', '.')
    if (clean.isEmpty()) return null
    val tokens = mutableListOf<String>()
    var numBuf = StringBuilder()
    for (ch in clean) {
        if (ch.isDigit() || ch == '.') {
            numBuf.append(ch)
        } else if (ch in listOf('+', '-', '*', '/')) {
            if (numBuf.isNotEmpty()) {
                tokens.add(numBuf.toString())
                numBuf = StringBuilder()
            }
            tokens.add(ch.toString())
        }
    }
    if (numBuf.isNotEmpty()) tokens.add(numBuf.toString())
    if (tokens.isEmpty()) return null

    // Handle * and / first
    val afterMulDiv = mutableListOf<String>()
    var i = 0
    while (i < tokens.size) {
        val tok = tokens[i]
        if ((tok == "*" || tok == "/") && afterMulDiv.isNotEmpty() && i + 1 < tokens.size) {
            val left = afterMulDiv.removeAt(afterMulDiv.lastIndex).toDoubleOrNull() ?: return null
            val right = tokens[i + 1].toDoubleOrNull() ?: return null
            val res = if (tok == "*") left * right else if (right != 0.0) left / right else return null
            afterMulDiv.add(res.toString())
            i += 2
        } else {
            afterMulDiv.add(tok)
            i++
        }
    }

    // Handle + and -
    var result = afterMulDiv.firstOrNull()?.toDoubleOrNull() ?: return null
    var j = 1
    while (j + 1 < afterMulDiv.size) {
        val op = afterMulDiv[j]
        val right = afterMulDiv[j + 1].toDoubleOrNull() ?: return null
        result = when (op) {
            "+" -> result + right
            "-" -> result - right
            else -> result
        }
        j += 2
    }
    return result
}
