package com.duitflow.pro.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.duitflow.pro.data.model.SyncState
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.WeekStart
import com.duitflow.pro.ui.components.DailyLimitDialog
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.*
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun SettingsScreen(
    settings: UserSettings,
    sessionStatus: SessionStatus,
    userEmail: String?,
    syncState: SyncState,
    lastSyncMs: Long,
    authBusy: Boolean,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String) -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onUpdateDailyLimit: (Double) -> Unit,
    onUpdateAllocation: (Int, Int, Int) -> Unit,
    onToggleWeekStart: () -> Unit,
    onUpdateCurrency: (String) -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: (String) -> Unit,
    onNotify: (String) -> Unit,
    enabledAutoTrackCount: Int,
    onOpenAutoTrackRules: () -> Unit,
    onOpenCategories: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showLimitDialog by remember { mutableStateOf(false) }
    var showAllocDialog by remember { mutableStateOf(false) }
    var showPasteBackupDialog by remember { mutableStateOf(false) }
    var showBackupMenu by remember { mutableStateOf(false) }
    var showWeekPopup by remember { mutableStateOf(false) }
    var showCurrencyPopup by remember { mutableStateOf(false) }
    var showLangPopup by remember { mutableStateOf(false) }
    var selectedLang by remember { mutableStateOf("Bahasa Melayu") }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val jsonString = onExportJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonString.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess { onNotify("Backup exported successfully") }
                 .onFailure { onNotify("Export failed: ${it.message}") }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read file")
                }.onSuccess { content -> onImportJson(content) }
                 .onFailure { onNotify("Import failed: ${it.message}") }
            }
        }
    }

    if (showLimitDialog) {
        DailyLimitDialog(
            currentLimit = settings.dailyLimit,
            currency = settings.currencySymbol,
            onDismiss = { showLimitDialog = false },
            onSave = onUpdateDailyLimit
        )
    }

    if (showAllocDialog) {
        AllocationEditorDialog(
            needs = settings.allocNeeds,
            wants = settings.allocWants,
            invest = settings.allocInvest,
            onDismiss = { showAllocDialog = false },
            onSave = { n, w, i ->
                onUpdateAllocation(n, w, i)
                showAllocDialog = false
            }
        )
    }

    if (showPasteBackupDialog) {
        PasteJsonImportDialog(
            onDismiss = { showPasteBackupDialog = false },
            onImport = {
                onImportJson(it)
                showPasteBackupDialog = false
            }
        )
    }

    if (showWeekPopup) {
        AlertDialog(
            onDismissRequest = { showWeekPopup = false },
            containerColor = SurfaceDark,
            title = { Text("Week Starts On", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(WeekStart.SUN to "Sunday (Ahad)", WeekStart.MON to "Monday (Isnin)").forEach { (ws, label) ->
                        val active = settings.weekStart == ws
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) EmeraldSoft else SurfaceElevated)
                                .clickable {
                                    if (!active) onToggleWeekStart()
                                    showWeekPopup = false
                                }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, color = TextPrimary, fontWeight = FontWeight.Bold)
                            if (active) Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showWeekPopup = false }) { Text("Close", color = TextMuted) } }
        )
    }

    if (showLangPopup) {
        AlertDialog(
            onDismissRequest = { showLangPopup = false },
            containerColor = SurfaceDark,
            title = { Text("Language / Bahasa", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Bahasa Melayu", "English").forEach { lang ->
                        val active = selectedLang == lang
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) EmeraldSoft else SurfaceElevated)
                                .clickable {
                                    selectedLang = lang
                                    onNotify("Language: $lang")
                                    showLangPopup = false
                                }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(lang, color = TextPrimary, fontWeight = FontWeight.Bold)
                            if (active) Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLangPopup = false }) { Text("Close", color = TextMuted) } }
        )
    }

    if (showCurrencyPopup) {
        AlertDialog(
            onDismissRequest = { showCurrencyPopup = false },
            containerColor = SurfaceDark,
            title = { Text("Select Currency Symbol", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("RM" to "Ringgit Malaysia (RM)", "$" to "US Dollar ($)", "S$" to "Singapore Dollar (S$)", "¥" to "Japanese Yen (¥)", "€" to "Euro (€)", "฿" to "Thai Baht (฿)").forEach { (sym, label) ->
                        val active = settings.currencySymbol == sym
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) EmeraldSoft else SurfaceElevated)
                                .clickable {
                                    onUpdateCurrency(sym)
                                    showCurrencyPopup = false
                                }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, color = TextPrimary, fontWeight = FontWeight.Bold)
                            if (active) Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black)
                        }
                    }
                }
            },
confirmButton = { TextButton(onClick = { showCurrencyPopup = false }) { Text("Close", color = TextMuted) } }
)
}
if (showBackupMenu) {
AlertDialog(
onDismissRequest = { showBackupMenu = false },
containerColor = SurfaceDark,
title = { Text("Backup & Restore", color = TextPrimary, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
Button(
onClick = {
showBackupMenu = false
exportLauncher.launch("duitflow-backup-${LocalDate.now()}.json")
},
modifier = Modifier.fillMaxWidth(),
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
) { Text("💾 Export Backup File (.json)", color = BackgroundDark, fontWeight = FontWeight.Bold) }
OutlinedButton(
onClick = {
showBackupMenu = false
importLauncher.launch(arrayOf("application/json", "text/*"))
},
modifier = Modifier.fillMaxWidth()
) { Text("📥 Restore From File", color = TextPrimary) }
OutlinedButton(
onClick = {
showBackupMenu = false
showPasteBackupDialog = true
},
modifier = Modifier.fillMaxWidth()
) { Text("📋 Paste Backup JSON", color = TextPrimary) }
}
},
confirmButton = { TextButton(onClick = { showBackupMenu = false }) { Text("Close", color = TextMuted) } }
)
}
LazyColumn(
modifier = Modifier.fillMaxSize(),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 36.dp),
verticalArrangement = Arrangement.spacedBy(12.dp)
) {
item {
Text("Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, fontWeight = FontWeight.Black)
}
// Seksyen 1: Pengurusan & Automasi
item {
Text("MANAGEMENT & AUTOMATION", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontWeight = FontWeight.Bold)
}
item {
DuitCard(modifier = Modifier.fillMaxWidth().clickable { onOpenCategories() }) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
Text("🗂️", fontSize = 22.sp)
Column {
Text("Categories & Subcategories", color = TextPrimary, fontWeight = FontWeight.Bold)
Text("Add or edit expense & income categories", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
}
}
Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
}
}
}
item {
val lifecycleOwner = LocalLifecycleOwner.current
var listenerEnabled by remember {
mutableStateOf(NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName))
}
DisposableEffect(lifecycleOwner) {
val observer = LifecycleEventObserver { _, event ->
if (event == Lifecycle.Event.ON_RESUME) {
listenerEnabled = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}
}
lifecycleOwner.lifecycle.addObserver(observer)
onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
}
DuitCard(modifier = Modifier.fillMaxWidth().clickable { onOpenAutoTrackRules() }) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
Text("📲", fontSize = 22.sp)
Column {
Text("Auto-Track Bank & E-Wallet", color = TextPrimary, fontWeight = FontWeight.Bold)
Text(
text = if (listenerEnabled) "Active • $enabledAutoTrackCount apps tracked" else "Inactive • Tap to enable permission",
color = if (listenerEnabled) EmeraldPrimary else RoseExpense,
style = MaterialTheme.typography.bodySmall
)
}
}
Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
}
}
}
// Seksyen 2: Keutamaan Paparan (Pop-up)
item {
Spacer(Modifier.height(4.dp))
Text("PREFERENCES", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontWeight = FontWeight.Bold)
}
item {
DuitCard(modifier = Modifier.fillMaxWidth().clickable { showWeekPopup = true }) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
Text("📆", fontSize = 22.sp)
Column {
Text("Week Starts On", color = TextPrimary, fontWeight = FontWeight.Bold)
Text(if (settings.weekStart == WeekStart.MON) "Monday (Isnin)" else "Sunday (Ahad)", color = EmeraldPrimary, style = MaterialTheme.typography.bodySmall)
}
}
Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
}
}
}
item {
DuitCard(modifier = Modifier.fillMaxWidth().clickable { showLangPopup = true }) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
Text("🌐", fontSize = 22.sp)
Column {
Text("Language / Bahasa", color = TextPrimary, fontWeight = FontWeight.Bold)
Text(selectedLang, color = EmeraldPrimary, style = MaterialTheme.typography.bodySmall)
}
}
Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
}
}
}
item {
DuitCard(modifier = Modifier.fillMaxWidth().clickable { showCurrencyPopup = true }) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
Text("💱", fontSize = 22.sp)
Column {
Text("Currency Symbol", color = TextPrimary, fontWeight = FontWeight.Bold)
Text(settings.currencySymbol, color = EmeraldPrimary, style = MaterialTheme.typography.bodySmall)
}
}
Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
}
}
}
// Seksyen 3: Bajet (Tanpa Currency Symbol di dalamnya)
item {
Spacer(Modifier.height(4.dp))
Text("BUDGET & TARGETS", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontWeight = FontWeight.Bold)
}
item {
DuitCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
Row(
modifier = Modifier.fillMaxWidth().clickable { showLimitDialog = true },
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Column {
Text("🎯 Daily Spend Limit", color = TextPrimary, fontWeight = FontWeight.Bold)
Text("Target maximum spend per day", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
}
Text(formatMoney(settings.dailyLimit, settings.currencySymbol), color = EmeraldPrimary, fontWeight = FontWeight.Bold)
}
HorizontalDivider(color = BorderSubtle)
Row(
modifier = Modifier.fillMaxWidth().clickable { showAllocDialog = true },
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Column {
Text("📊 50 / 30 / 20 Budget Split", color = TextPrimary, fontWeight = FontWeight.Bold)
Text("Needs / Wants / Invest ratio", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
}
Text("${settings.allocNeeds}% / ${settings.allocWants}% / ${settings.allocInvest}%", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
}
}
}
}
// Seksyen 4: Sandaran
item {
Spacer(Modifier.height(4.dp))
Text("DATA & BACKUP", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontWeight = FontWeight.Bold)
}
item {
DuitCard(modifier = Modifier.fillMaxWidth().clickable { showBackupMenu = true }) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
Text("💾", fontSize = 22.sp)
Column {
Text("Backup & Restore", color = TextPrimary, fontWeight = FontWeight.Bold)
Text("Export or restore your transaction history", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
}
}
Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
}
}
}
}
}

@Composable
private fun AllocationEditorDialog(
    needs: Int,
    wants: Int,
    invest: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int) -> Unit
) {
    var nText by remember { mutableStateOf(needs.toString()) }
    var wText by remember { mutableStateOf(wants.toString()) }
    var iText by remember { mutableStateOf(invest.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("50 / 30 / 20 Budget Split (%)", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nText, onValueChange = { nText = it }, label = { Text("Needs / Keperluan (%)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = wText, onValueChange = { wText = it }, label = { Text("Wants / Kemahuan (%)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = iText, onValueChange = { iText = it }, label = { Text("Invest / Simpanan (%)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(nText.toIntOrNull() ?: 50, wText.toIntOrNull() ?: 30, iText.toIntOrNull() ?: 20)
            }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)) {
                Text("Save", color = BackgroundDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun PasteJsonImportDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var rawJson by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Paste Backup JSON", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = rawJson,
                onValueChange = { rawJson = it },
                placeholder = { Text("Paste backup text here...") },
                modifier = Modifier.fillMaxWidth().height(140.dp)
            )
        },
        confirmButton = {
            Button(onClick = { if (rawJson.isNotBlank()) onImport(rawJson.trim()) }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)) {
                Text("Restore", color = BackgroundDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}
