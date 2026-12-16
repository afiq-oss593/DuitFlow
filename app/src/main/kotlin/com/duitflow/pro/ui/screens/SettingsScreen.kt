package com.duitflow.pro.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.duitflow.pro.data.model.SyncState
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.WeekStart
import com.duitflow.pro.ui.components.DailyLimitDialog
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.UserProfileStorage
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.*
import com.duitflow.pro.widget.DuitFlowWidgetUpdater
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
    onResetPassword: (String) -> Unit = {},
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
    onOpenNotifications: () -> Unit = {},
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
    var showThemePopup by remember { mutableStateOf(false) }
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
                        profileName = tempName.trim()
                        UserProfileStorage.setCustomName(dialogCtx, tempName.trim().ifBlank { "Add your name" })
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
        var showPassword by remember { mutableStateOf(false) }
        var authError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!authBusy) showCloudAuthPopup = false },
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
                        enabled = !authBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF111827)
                        )
                    ) {
                        Text("G   Continue with Google", fontWeight = FontWeight.Black, fontSize = 14.sp)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
                        Text("atau guna emel", color = TextMuted, fontSize = 11.sp)
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
                    }

                    OutlinedTextField(
                        value = emailTxt,
                        onValueChange = { emailTxt = it; authError = null },
                        label = { Text("Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passTxt,
                        onValueChange = { passTxt = it; authError = null },
                        label = { Text("Password (min 6 chars)") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle password",
                                    tint = TextSecondary
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    authError?.let { err ->
                        Text(err, color = RoseExpense, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { isRegister = !isRegister; authError = null }) {
                            Text(if (isRegister) "Ada akaun? Sign In" else "Akaun baru? Sign Up", color = EmeraldPrimary, fontSize = 12.sp)
                        }
                        if (!isRegister) {
                            TextButton(onClick = {
                                val cleanEmail = emailTxt.trim()
                                if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                                    authError = "Masukkan emel anda dahulu untuk reset kata laluan."
                                } else {
                                    onResetPassword(cleanEmail)
                                    showCloudAuthPopup = false
                                }
                            }) {
                                Text("Lupa kata laluan?", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !authBusy,
                    onClick = {
                        val cleanEmail = emailTxt.trim()
                        when {
                            !cleanEmail.contains("@") || !cleanEmail.contains(".") -> authError = "Sila masukkan alamat emel yang sah."
                            passTxt.length < 6 -> authError = "Kata laluan mestilah sekurang-kurangnya 6 aksara."
                            else -> {
                                if (isRegister) onSignUp(cleanEmail, passTxt) else onSignIn(cleanEmail, passTxt)
                                showCloudAuthPopup = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    if (authBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = BackgroundDark, strokeWidth = 2.dp)
                    } else {
                        Text(if (isRegister) "Sign Up" else "Sign In", color = BackgroundDark, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = { TextButton(enabled = !authBusy, onClick = { showCloudAuthPopup = false }) { Text("Cancel", color = TextMuted) } }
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
if (showThemePopup) {
    AlertDialog(
        onDismissRequest = { showThemePopup = false },
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Theme / Appearance", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    val active = DuitFlowThemeState.currentMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) EmeraldSoft else SurfaceElevated)
                            .border(1.dp, if (active) EmeraldPrimary else BorderSubtle, RoundedCornerShape(12.dp))
                            .clickable {
                                ThemeStorage.setMode(context, mode)
                                DuitFlowWidgetUpdater.refreshAll(context)
                                showThemePopup = false
                            }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(mode.label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(mode.subtitle, color = TextSecondary, fontSize = 11.sp)
                        }
                        if (active) Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showThemePopup = false }) { Text("Close", color = TextMuted) } }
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
item {
val isSynced = sessionStatus is SessionStatus.Authenticated
DuitCard(containerColor = SurfaceDark) {
Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(14.dp)
) {
val profCtx = LocalContext.current
var selectedAvatar by remember { mutableStateOf(UserProfileStorage.getSelectedAvatar(profCtx)) }
var customPhoto by remember { mutableStateOf(UserProfileStorage.loadCustomPhoto(profCtx)) }
var showAvatarPicker by remember { mutableStateOf(false) }
var showFullPhotoPreview by remember { mutableStateOf(false) }
val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
) { uri ->
    if (uri != null && UserProfileStorage.saveCustomPhoto(profCtx, uri)) {
        customPhoto = UserProfileStorage.loadCustomPhoto(profCtx)
        showAvatarPicker = false
        onNotify("Gambar profil dikemas kini!")
    }
}
if (showFullPhotoPreview) {
    Dialog(
        onDismissRequest = { showFullPhotoPreview = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.88f))
                .clickable { showFullPhotoPreview = false }
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.clickable(enabled = false) {}
            ) {
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .clip(CircleShape)
                        .background(Color(selectedAvatar.bgHex))
                        .border(3.dp, EmeraldPrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (customPhoto != null) {
                        Image(
                            bitmap = customPhoto!!,
                            contentDescription = "Profile Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(text = selectedAvatar.emoji, fontSize = 110.sp)
                    }
                }
                Text(profileName, color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                userEmail?.let { Text(it, color = TextSecondary, fontSize = 13.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            showFullPhotoPreview = false
                            showAvatarPicker = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                    ) {
                        Text("Tukar Foto / Avatar", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showFullPhotoPreview = false },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Tutup", color = Color.White)
                    }
                }
            }
        }
    }
}
if (showAvatarPicker) {
AlertDialog(
onDismissRequest = { showAvatarPicker = false },
containerColor = SurfaceDark,
shape = RoundedCornerShape(22.dp),
title = { Text("Gambar Profil & Avatar", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Button(
    onClick = {
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    },
    modifier = Modifier.weight(1f),
    shape = RoundedCornerShape(12.dp),
    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
) {
    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(6.dp))
    Text("Foto Galeri", fontWeight = FontWeight.Bold, fontSize = 12.sp)
}
if (customPhoto != null) {
    OutlinedButton(
        onClick = {
            UserProfileStorage.clearCustomPhoto(profCtx)
            customPhoto = null
        },
        shape = RoundedCornerShape(12.dp)
    ) {
        Text("Buang Foto", color = RoseExpense, fontSize = 12.sp)
    }
}
}
Text("Atau pilih Avatar Kucing:", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
UserProfileStorage.builtInAvatars.chunked(4).forEach { rowAvatars ->
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceEvenly
) {
rowAvatars.forEach { av ->
val isSel = customPhoto == null && av.id == selectedAvatar.id
Column(
horizontalAlignment = Alignment.CenterHorizontally,
modifier = Modifier
.clip(RoundedCornerShape(14.dp))
.background(if (isSel) EmeraldSoft else SurfaceElevated)
.border(1.5.dp, if (isSel) EmeraldPrimary else BorderSubtle, RoundedCornerShape(14.dp))
.clickable {
UserProfileStorage.clearCustomPhoto(profCtx)
customPhoto = null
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
Box(modifier = Modifier.clickable { showFullPhotoPreview = true }) {
Box(
modifier = Modifier
.size(60.dp)
.clip(CircleShape)
.background(Color(selectedAvatar.bgHex))
.border(2.dp, EmeraldPrimary.copy(alpha = 0.8f), CircleShape),
contentAlignment = Alignment.Center
) {
if (customPhoto != null) {
    Image(
        bitmap = customPhoto!!,
        contentDescription = "Profile Photo",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
} else {
    Text(text = selectedAvatar.emoji, fontSize = 28.sp)
}
}
Box(
    modifier = Modifier
        .align(Alignment.BottomEnd)
        .size(21.dp)
        .clip(CircleShape)
        .background(EmeraldPrimary)
        .border(1.5.dp, SurfaceDark, CircleShape)
        .clickable { showAvatarPicker = true },
    contentAlignment = Alignment.Center
) {
    Icon(Icons.Rounded.CameraAlt, contentDescription = "Tukar Foto", tint = BackgroundDark, modifier = Modifier.size(11.dp))
}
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
val syncLabel = when {
    syncState is SyncState.Syncing -> "Cloud Sync • Syncing..."
    syncState is SyncState.Error -> "Cloud Sync • Ralat >"
    isSynced && lastSyncMs > 0L -> {
        val minsAgo = ((System.currentTimeMillis() - lastSyncMs) / 60_000L).coerceAtLeast(0L)
        if (minsAgo == 0L) "Cloud Sync • Baru disegerak ›" else "Cloud Sync • ${minsAgo}m lalu ›"
    }
    isSynced -> "Cloud Sync • Active ›"
    else -> "Cloud Sync • Off ›"
}
Row(
modifier = Modifier
.clip(CircleShape)
.background(SurfaceElevated)
.clickable { if (isSynced) onSyncNow() else showCloudAuthPopup = true }
.padding(horizontal = 10.dp, vertical = 4.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
if (syncState is SyncState.Syncing) {
    CircularProgressIndicator(modifier = Modifier.size(11.dp), color = EmeraldPrimary, strokeWidth = 1.5.dp)
} else {
    Text("☁️", fontSize = 11.sp)
}
Text(
text = syncLabel,
color = when {
    syncState is SyncState.Error -> RoseExpense
    isSynced -> EmeraldPrimary
    else -> TextSecondary
},
fontSize = 11.sp,
fontWeight = FontWeight.SemiBold
)
}
}
Box(
modifier = Modifier
.clip(CircleShape)
.background(EmeraldSoft)
.border(1.dp, EmeraldPrimary, CircleShape)
.padding(horizontal = 12.dp, vertical = 4.dp)
) {
Text("PRO", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
}
}
HorizontalDivider(color = BorderSubtle)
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
item {
DuitCard(onClick = { onOpenNotifications() }, modifier = Modifier.fillMaxWidth()) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
Text("🔔", fontSize = 22.sp)
Column {
Text("Notifications", color = TextPrimary, fontWeight = FontWeight.Bold)
Text("Auto-Track, amaran bajet, bil & ringkasan", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
}
}
Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
}
}
}
item {
Spacer(Modifier.height(4.dp))
Text("PREFERENCES", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontWeight = FontWeight.Bold)
}
item {
DuitCard(onClick = { showThemePopup = true }, modifier = Modifier.fillMaxWidth()) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
Text(if (DuitFlowThemeState.isDark) "🌙" else "☀️", fontSize = 22.sp)
Column {
Text("Appearance / Theme", color = TextPrimary, fontWeight = FontWeight.Bold)
Text(DuitFlowThemeState.currentMode.label, color = EmeraldPrimary, style = MaterialTheme.typography.bodySmall)
}
}
Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextMuted)
}
}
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
val nVal = nText.toIntOrNull() ?: 0
val wVal = wText.toIntOrNull() ?: 0
val iVal = iText.toIntOrNull() ?: 0
val totalPct = nVal + wVal + iVal
val isValidTotal = totalPct == 100 && nVal >= 0 && wVal >= 0 && iVal >= 0
AlertDialog(
onDismissRequest = onDismiss,
containerColor = SurfaceDark,
title = { Text("50 / 30 / 20 Budget Split (%)", color = TextPrimary, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
OutlinedTextField(value = nText, onValueChange = { nText = it }, label = { Text("Needs / Keperluan (%)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = wText, onValueChange = { wText = it }, label = { Text("Wants / Kemahuan (%)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = iText, onValueChange = { iText = it }, label = { Text("Invest / Simpanan (%)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(
        text = "Jumlah: $totalPct% ${if (isValidTotal) "✓" else "(Mesti 100%)"}",
        color = if (isValidTotal) EmeraldPrimary else RoseExpense,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
    TextButton(onClick = { nText = "50"; wText = "30"; iText = "20" }) {
        Text("Reset 50/30/20", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
}
},
confirmButton = {
Button(
enabled = isValidTotal,
onClick = { onSave(nVal, wVal, iVal) },
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
) {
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