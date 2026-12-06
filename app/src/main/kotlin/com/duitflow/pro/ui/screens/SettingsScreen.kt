package com.duitflow.pro.ui.screens
import android.Manifest
import android.os.Build
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.graphics.Color
import com.duitflow.pro.service.DuitFlowNotificationHelper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.duitflow.pro.ui.components.UserProfileStorage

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
    onGoogleSignIn: () -> Unit = {},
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
    onOpenCategories: () -> Unit = {},
    daysTrackingCount: Int = 0,
    totalLoggedCount: Int = 0,
    thisMonthCount: Int = 0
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
    var profileName by remember { mutableStateOf("Add your name") }
    var showEditNamePopup by remember { mutableStateOf(false) }
    var showCloudAuthPopup by remember { mutableStateOf(false) }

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

    val dialogCtx = LocalContext.current
    if (showEditNamePopup) {
        var tempName by remember { mutableStateOf(if (profileName == "Add your name") "" else profileName) }
        AlertDialog(
            onDismissRequest = { showEditNamePopup = false },
            containerColor = SurfaceDark,
            title = { Text("Edit Display Name", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    placeholder = { Text("Enter your name...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        profileName = tempName.trim(); UserProfileStorage.setCustomName(dialogCtx, tempName.trim().ifBlank { "Add your name" })
                        showEditNamePopup = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text("Save", color = BackgroundDark, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showEditNamePopup = false }) { Text("Cancel", color = TextMuted) } }
        )
    }

    if (showCloudAuthPopup) {
        var emailTxt by remember { mutableStateOf("") }
        var passTxt by remember { mutableStateOf("") }
        var isRegister by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCloudAuthPopup = false },
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(22.dp),
            title = { Text(if (isRegister) "Create Cloud Account" else "Cloud Sync Sign In", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showCloudAuthPopup = false
                            onGoogleSignIn()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = androidx.compose.ui.graphics.Color.White,
                            contentColor = androidx.compose.ui.graphics.Color(0xFF111827)
                        )
                    ) {
                        Text("G   Continue with Google", fontWeight = FontWeight.Black, fontSize = 14.sp)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
                        Text("atau guna emel", color = TextMuted, fontSize = 11.sp)
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
                    }

                    OutlinedTextField(value = emailTxt, onValueChange = { emailTxt = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = passTxt, onValueChange = { passTxt = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = { isRegister = !isRegister }) {
                        Text(if (isRegister) "Already have an account? Sign In" else "New user? Sign Up", color = EmeraldPrimary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (emailTxt.isNotBlank() && passTxt.length >= 6) {
                            if (isRegister) onSignUp(emailTxt.trim(), passTxt) else onSignIn(emailTxt.trim(), passTxt)
                            showCloudAuthPopup = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text(if (isRegister) "Sign Up" else "Sign In", color = BackgroundDark, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showCloudAuthPopup = false }) { Text("Cancel", color = TextMuted) } }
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

        // Kad Profil PRO (Seperti Gambar Rujukan)
        item {
            val isSynced = sessionStatus is SessionStatus.Authenticated
            DuitCard(containerColor = SurfaceDark) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Baris Atas: Avatar + Nama + Lencana PRO
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val profCtx = LocalContext.current
var selectedAvatar by remember { mutableStateOf(UserProfileStorage.getSelectedAvatar(profCtx)) }
var showAvatarPicker by remember { mutableStateOf(false) }

if (showAvatarPicker) {
    AlertDialog(
        onDismissRequest = { showAvatarPicker = false },
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Pilih Avatar Kucing", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                UserProfileStorage.builtInAvatars.chunked(4).forEach { rowAvatars ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        rowAvatars.forEach { av ->
                            val isSel = av.id == selectedAvatar.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel) EmeraldSoft else SurfaceElevated)
                                    .border(1.5.dp, if (isSel) EmeraldPrimary else BorderSubtle, RoundedCornerShape(14.dp))
                                    .clickable {
                                        UserProfileStorage.setSelectedAvatarId(profCtx, av.id)
                                        selectedAvatar = av
                                        showAvatarPicker = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text(av.emoji, fontSize = 26.sp)
                                Text(av.label, color = if (isSel) EmeraldPrimary else TextMuted, fontSize = 9.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { showAvatarPicker = false }) { Text("Tutup", color = TextMuted) }
        }
    )
}

LaunchedEffect(sessionStatus, userEmail) {
    val savedName = UserProfileStorage.getCustomName(profCtx)
    if (!savedName.isNullOrBlank()) {
        profileName = savedName
    } else if (!userEmail.isNullOrBlank() && (profileName == "Add your name" || profileName.isBlank())) {
        profileName = userEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
    }
}

Box(
    modifier = Modifier
        .size(58.dp)
        .clip(androidx.compose.foundation.shape.CircleShape)
        .background(Color(selectedAvatar.bgHex))
        .border(2.dp, EmeraldPrimary.copy(alpha = 0.7f), androidx.compose.foundation.shape.CircleShape)
        .clickable { showAvatarPicker = true },
    contentAlignment = Alignment.Center
) {
    Text(text = selectedAvatar.emoji, fontSize = 28.sp)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.clickable { showEditNamePopup = true }
                            ) {
                                Text(profileName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text("✎", color = TextMuted, fontSize = 14.sp)
                            }
                            Text("Tracking since Dec 2026", color = TextSecondary, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(SurfaceElevated)
                                    .clickable { if (isSynced) onSyncNow() else showCloudAuthPopup = true }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("☁️", fontSize = 11.sp)
                                Text(
                                    text = if (isSynced) "Cloud Sync • Active >" else "Cloud Sync • Off >",
                                    color = if (isSynced) EmeraldPrimary else TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Lencana PRO
                        Box(
                            modifier = Modifier
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(EmeraldSoft)
                                .border(1.dp, EmeraldPrimary, androidx.compose.foundation.shape.CircleShape)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("PRO", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }

                    HorizontalDivider(color = BorderSubtle)

                    // Baris Tengah: 3 Statistik (Days tracking, Logged, This month)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📅", fontSize = 14.sp)
                            Text("$daysTrackingCount", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("Days tracking", color = TextSecondary, fontSize = 11.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🧾", fontSize = 14.sp)
                            Text("$totalLoggedCount", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("Logged", color = TextSecondary, fontSize = 11.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📈", fontSize = 14.sp)
                            Text("$thisMonthCount", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("This month", color = TextSecondary, fontSize = 11.sp)
                        }
                    }

HorizontalDivider(color = BorderSubtle)
// Baris Bawah: Account Email & Sign Out / Sign In
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(8.dp),
modifier = Modifier.weight(1f).clickable { if (!isSynced) showCloudAuthPopup = true }
) {
Text("👤", fontSize = 14.sp)
Text(
text = userEmail ?: (if (isSynced) "Connected to Cloud" else "Tap to link email >"),
color = TextPrimary,
fontSize = 13.sp,
maxLines = 1
)
}
TextButton(onClick = { if (isSynced) onSignOut() else showCloudAuthPopup = true }) {
Text(
text = if (isSynced) "Sign out" else "Sign in",
color = if (isSynced) RoseExpense else EmeraldPrimary,
fontWeight = FontWeight.Bold,
fontSize = 13.sp
)
}
}
}
}
}
// Seksyen 1: Pengurusan & Automasi
item {
Text("MANAGEMENT & AUTOMATION", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontWeight = FontWeight.Bold)
}
item {
DuitCard(onClick = { onOpenCategories() }, modifier = Modifier.fillMaxWidth()) {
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
DuitCard(onClick = { onOpenAutoTrackRules() }, modifier = Modifier.fillMaxWidth()) {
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
            val nCtx = LocalContext.current
            val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) DuitFlowNotificationHelper.scheduleAllSummaries(nCtx)
            }
            var nAutoTrack by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(nCtx, "notif_autotrack", true)) }
            var nDaily by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(nCtx, "notif_daily", true)) }
            var nWeekly by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(nCtx, "notif_weekly", true)) }
            var nMonthly by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(nCtx, "notif_monthly", true)) }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                DuitFlowNotificationHelper.scheduleAllSummaries(nCtx)
            }

            DuitCard(containerColor = SurfaceDark) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("🔔 Notifikasi & Ringkasan", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        TextButton(onClick = { DuitFlowNotificationHelper.triggerSummaryNow(nCtx, forceAll = true) }) {
                            Text("Test Ringkasan", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    listOf(
                        Triple("Pengesahan Pantas Auto-Track", nAutoTrack) { v: Boolean -> nAutoTrack = v; DuitFlowNotificationHelper.setEnabled(nCtx, "notif_autotrack", v) },
                        Triple("Ringkasan Harian (9:30 Malam)", nDaily) { v: Boolean -> nDaily = v; DuitFlowNotificationHelper.setEnabled(nCtx, "notif_daily", v) },
                        Triple("Ringkasan Mingguan (Ahad)", nWeekly) { v: Boolean -> nWeekly = v; DuitFlowNotificationHelper.setEnabled(nCtx, "notif_weekly", v) },
                        Triple("Ringkasan Bulanan (Hujung Bulan)", nMonthly) { v: Boolean -> nMonthly = v; DuitFlowNotificationHelper.setEnabled(nCtx, "notif_monthly", v) }
                    ).forEach { (lbl, stateVal, onToggle) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(lbl, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Switch(
                                checked = stateVal,
                                onCheckedChange = onToggle,
                                colors = SwitchDefaults.colors(checkedThumbColor = BackgroundDark, checkedTrackColor = EmeraldPrimary)
                            )
                        }
                    }
                }
            }
        }
item {
Spacer(Modifier.height(4.dp))
Text("PREFERENCES", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontWeight = FontWeight.Bold)
}
item {
DuitCard(onClick = { showWeekPopup = true }, modifier = Modifier.fillMaxWidth()) {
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
}
item {
DuitCard(onClick = { showCurrencyPopup = true }, modifier = Modifier.fillMaxWidth()) {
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
DuitCard(onClick = { showBackupMenu = true }, modifier = Modifier.fillMaxWidth()) {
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
















