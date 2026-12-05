package com.duitflow.pro.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.core.app.NotificationManagerCompat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.duitflow.pro.data.model.SyncState
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.ui.components.DailyLimitDialog
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.BackgroundDark
import com.duitflow.pro.ui.theme.EmeraldPrimary
import com.duitflow.pro.ui.theme.EmeraldSoft
import com.duitflow.pro.ui.theme.RoseExpense
import com.duitflow.pro.ui.theme.SurfaceDark
import com.duitflow.pro.ui.theme.SurfaceElevated
import com.duitflow.pro.ui.theme.TextMuted
import com.duitflow.pro.ui.theme.TextPrimary
import com.duitflow.pro.ui.theme.TextSecondary
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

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

    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showLimitDialog by remember { mutableStateOf(false) }
    var showAllocDialog by remember { mutableStateOf(false) }
    var showPasteBackupDialog by remember { mutableStateOf(false) }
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
                }.onSuccess {
                    onNotify("Backup exported successfully")
                }.onFailure {
                    onNotify("Export failed: ${it.message}")
                }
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
                }.onSuccess { content ->
                    onImportJson(content)
                }.onFailure {
                    onNotify("Import failed: ${it.message}")
                }
            }
        }
    }

        if (showWeekPopup) {
        AlertDialog(
            onDismissRequest = { showWeekPopup = false },
            containerColor = SurfaceDark,
            title = { Text("Week Starts On", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SUNDAY" to "Sunday (Ahad)", "MONDAY" to "Monday (Isnin)").forEach { (code, label) ->
                        val active = settings.weekStart.name.equals(code, ignoreCase = true)
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) EmeraldSoft else SurfaceElevated).clickable {
                                if (!active) onToggleWeekStart()
                                showWeekPopup = false
                            }.padding(14.dp),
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
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) EmeraldSoft else SurfaceElevated).clickable {
                                selectedLang = lang
                                onNotify("Language: $lang")
                                showLangPopup = false
                            }.padding(14.dp),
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
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) EmeraldSoft else SurfaceElevated).clickable {
                                onUpdateCurrency(sym)
                                showCurrencyPopup = false
                            }.padding(14.dp),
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

    val isAuthenticated = sessionStatus is SessionStatus.Authenticated

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
                item {
            Text("Categories", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        }
        item {
            DuitCard(modifier = Modifier.fillMaxWidth().clickable { onOpenCategories() }) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("🗂️ Categories & Subcategories", color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Manage expense & income categories", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
                }
            }
        }
        item {
            DuitCard(modifier = Modifier.fillMaxWidth().clickable { showWeekPopup = true }) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("📆 Week Starts On", color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(if (settings.weekStart.name.equals("MONDAY", true)) "Monday (Isnin)" else "Sunday (Ahad)", color = EmeraldPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
                }
            }
        }
        item {
            DuitCard(modifier = Modifier.fillMaxWidth().clickable { showLangPopup = true }) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("🌐 Language / Bahasa", color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(selectedLang, color = EmeraldPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
                }
            }
        }
        item {
            DuitCard(modifier = Modifier.fillMaxWidth().clickable { showCurrencyPopup = true }) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("💱 Currency Symbol", color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Current: ${settings.currencySymbol}", color = EmeraldPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
                }
            }
        }

        // Smart Auto-Track App Rules Card
        item {
            val lifecycleOwner = LocalLifecycleOwner.current
            var listenerEnabled by remember {
                mutableStateOf(
                    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
                )
            }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        listenerEnabled = NotificationManagerCompat
                            .getEnabledListenerPackages(context)
                            .contains(context.packageName)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            DuitCard(onClick = onOpenAutoTrackRules) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (listenerEnabled) EmeraldPrimary else TextSecondary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Track App Rules", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = if (listenerEnabled) {
                                "Active Â· $enabledAutoTrackCount app(s) mapped"
                            } else {
                                "Inactive Â· Tap to configure bank & e-wallet alerts"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (listenerEnabled) EmeraldPrimary else TextMuted
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Open Auto-Track rules", tint = TextSecondary)
                }
            }
        }

        // Supabase Auth & Sync Card
        item {
            DuitCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = if (isAuthenticated) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (isAuthenticated) EmeraldPrimary else TextSecondary
                        )
                        Column {
                            Text("Supabase Cloud Sync", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = if (isAuthenticated) "Signed in: ${userEmail ?: "Authenticated"}" else "Offline mode (local Room storage active)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAuthenticated) EmeraldPrimary else TextMuted
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (!isAuthenticated) {
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSignIn(emailInput, passwordInput) },
                            enabled = !authBusy && emailInput.isNotBlank() && passwordInput.length >= 6,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                        ) {
                            if (authBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = BackgroundDark, strokeWidth = 2.dp)
                            } else {
                                Text("Sign In", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            onClick = { onSignUp(emailInput, passwordInput) },
                            enabled = !authBusy && emailInput.isNotBlank() && passwordInput.length >= 6,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sign Up", color = TextPrimary)
                        }
                    }
                } else {
                    if (lastSyncMs > 0L) {
                        val formatted = remember(lastSyncMs) {
                            SimpleDateFormat("d MMM yyyy, HH:mm", Locale.US).format(Date(lastSyncMs))
                        }
                        Text("Last synced: $formatted", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                    }
                    when (syncState) {
                        is SyncState.Success -> Text(syncState.message, style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                        is SyncState.Error -> Text(syncState.message, style = MaterialTheme.typography.labelSmall, color = RoseExpense)
                        else -> Unit
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSyncNow,
                            enabled = syncState !is SyncState.Syncing,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                        ) {
                            if (syncState is SyncState.Syncing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = BackgroundDark, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Now", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sign Out", color = RoseExpense)
                        }
                    }
                }
            }
        }

        // Budget & Preferences Card
        item {
            DuitCard {
                Text("Budget & Display", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceElevated)
                        .clickable { showLimitDialog = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Daily Spend Limit", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text("Tap to edit limit", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Text(
                        formatMoney(settings.dailyLimit, settings.currencySymbol),
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceElevated)
                        .clickable { showAllocDialog = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Allocation Targets", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text("Needs / Wants / Invest", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Text(
                        "${settings.allocNeeds}/${settings.allocWants}/${settings.allocInvest}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceElevated)
                        .clickable(onClick = onToggleWeekStart)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Week Starts On", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text("Affects calendar & analytics", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Text(settings.weekStart.label, style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary)
                }

                Spacer(Modifier.height(10.dp))
                Text("Currency Symbol", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("RM", "$", "S$", "â‚¬", "Â£").forEach { sym ->
                        FilterChip(
                            selected = settings.currencySymbol == sym,
                            onClick = { onUpdateCurrency(sym) },
                            label = { Text(sym) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldSoft,
                                selectedLabelColor = EmeraldPrimary
                            )
                        )
                    }
                }
            }
        }

        // JSON Backup Export / Import Card
        item {
            DuitCard {
                Text("JSON Backup", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Export or restore all accounts, transactions, categories, goals, commitments, and settings as JSON.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            exportLauncher.launch("duitflow-backup-${LocalDate.now()}.json")
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import", color = TextPrimary)
                    }
                }
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = { showPasteBackupDialog = true },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Or paste JSON manually", color = EmeraldPrimary)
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
    var needsText by remember { mutableStateOf(needs.toString()) }
    var wantsText by remember { mutableStateOf(wants.toString()) }
    var investText by remember { mutableStateOf(invest.toString()) }

    val n = needsText.toIntOrNull() ?: -1
    val w = wantsText.toIntOrNull() ?: -1
    val i = investText.toIntOrNull() ?: -1
    val valid = n >= 0 && w >= 0 && i >= 0 && (n + w + i == 100)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Allocation Split (%)", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Percentages must add up to 100%.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                OutlinedTextField(
                    value = needsText,
                    onValueChange = { needsText = it },
                    label = { Text("Needs %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = wantsText,
                    onValueChange = { wantsText = it },
                    label = { Text("Wants %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = investText,
                    onValueChange = { investText = it },
                    label = { Text("Invest / Save %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                if (!valid) {
                    Text("Current total: ${(n.coerceAtLeast(0) + w.coerceAtLeast(0) + i.coerceAtLeast(0))}% (must equal 100%)", color = RoseExpense, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(n, w, i) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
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
        title = { Text("Paste JSON Backup", color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = rawJson,
                onValueChange = { rawJson = it },
                label = { Text("Backup JSON") },
                minLines = 5,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onImport(rawJson) },
                enabled = rawJson.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
            ) { Text("Restore") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}


