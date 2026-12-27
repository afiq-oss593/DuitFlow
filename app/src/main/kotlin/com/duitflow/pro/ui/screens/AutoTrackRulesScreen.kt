package com.duitflow.pro.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.data.model.AutoTrackRule
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val icon: ImageBitmap?,
    val isFinancePreset: Boolean
)

private val priorityFinanceKeywords = listOf(
    "mae", "maybank",
    "cimb", "octo",
    "samsung pay", "samsung wallet", "spay", "samsung.android.spay",
    "google wallet", "walletnfcrel",
    "gxbank", "gx bank",
    "setel",
    "shopee",
    "tng", "touch 'n go", "tngdigital"
)

@Composable
fun AutoTrackRulesScreen(
    accounts: List<Account>,
    rules: List<AutoTrackRule>,
    onSaveRule: (AutoTrackRule) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var listenerActive by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    val isXiaomiFamily = remember {
        val m = Build.MANUFACTURER.lowercase(Locale.US)
        m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")
    }
    val powerMgr = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var isIgnoringBattery by remember {
        mutableStateOf(powerMgr?.isIgnoringBatteryOptimizations(context.packageName) ?: true)
    }
    val prefs = remember { context.getSharedPreferences("duitflow_autotrack_prefs", Context.MODE_PRIVATE) }
    var listenerDebugLog by remember { mutableStateOf(prefs.getString("listener_debug_log", "").orEmpty()) }
    var showDebugLog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerActive = isNotificationListenerEnabled(context)
                isIgnoringBattery = powerMgr?.isIgnoringBatteryOptimizations(context.packageName) ?: true
                listenerDebugLog = prefs.getString("listener_debug_log", "").orEmpty()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var installedApps by remember { mutableStateOf(emptyArray<InstalledAppItem>()) }
    var loadingApps by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var showMoreApps by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        loadingApps = true
        installedApps = loadInstalledApps(context)
        loadingApps = false
    }

    val rulesByPackage = remember(rules) { rules.associateBy { it.packageName } }

    // Mirror enabled packages & configured wallet names to SharedPreferences for instant background lookup
    LaunchedEffect(rules) {
        val maybankPkgs = setOf("com.maybank2u.life", "com.maybank2u.m2umobile")
        val enabledSet = rules.filter { it.isEnabled }.map { it.packageName }.toMutableSet()
        if (enabledSet.any { it in maybankPkgs || it.lowercase(Locale.US).contains("maybank") }) {
            enabledSet.addAll(maybankPkgs)
        }
        val editor = context.getSharedPreferences("duitflow_autotrack_prefs", Context.MODE_PRIVATE).edit()
        editor.putStringSet("enabled_packages", enabledSet)
        rules.forEach { rule ->
            val walletName = rule.targetAccountName.ifBlank { rule.appName }
            if (walletName.isNotBlank()) {
                editor.putString("wallet_map_${rule.packageName}", walletName)
            }
        }
        editor.apply()
    }

    val filteredApps = remember(installedApps, searchQuery, showMoreApps, rulesByPackage) {
        val q = searchQuery.trim().lowercase(Locale.US)
        installedApps
            .filter { app ->
                val isEnabled = rulesByPackage[app.packageName]?.isEnabled == true
                if (q.isNotEmpty()) {
                    app.appName.lowercase(Locale.US).contains(q) || app.packageName.lowercase(Locale.US).contains(q)
                } else {
                    showMoreApps || app.isFinancePreset || isEnabled
                }
            }
            .sortedWith(
                compareByDescending<InstalledAppItem> { rulesByPackage[it.packageName]?.isEnabled == true }
                    .thenByDescending { it.isFinancePreset }
                    .thenBy { it.appName.lowercase(Locale.US) }
            )
    }

    val hiddenOtherCount = remember(installedApps, rulesByPackage) {
        installedApps.count { !it.isFinancePreset && rulesByPackage[it.packageName]?.isEnabled != true }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Auto-Track App Rules", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text("Only installed apps on your phone are listed", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DuitCard(containerColor = if (listenerActive) EmeraldSoft else RoseSoft) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
Icon(
imageVector = if (listenerActive) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
contentDescription = null,
tint = if (listenerActive) EmeraldPrimary else RoseExpense,
modifier = Modifier.size(26.dp)
)
Column(modifier = Modifier.weight(1f)) {
Text(
text = if (listenerActive) "Notification Access: Active" else "Notification Access: Inactive",
style = MaterialTheme.typography.titleMedium,
color = if (listenerActive) EmeraldPrimary else RoseExpense
)
Text(
text = if (listenerActive) "Listening for payment alerts from enabled apps." else "Enable DuitFlow in Android Settings to capture alerts.",
style = MaterialTheme.typography.labelSmall,
color = TextPrimary
)
}
}
Spacer(Modifier.height(10.dp))
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
Icon(Icons.Rounded.Security, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
Text("OTP, TAC & PIN codes are strictly ignored", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
}
Spacer(Modifier.width(8.dp))
Button(
onClick = {
val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
context.startActivity(intent)
},
colors = ButtonDefaults.buttonColors(
containerColor = if (listenerActive) SurfaceElevated else EmeraldPrimary,
contentColor = if (listenerActive) TextPrimary else BackgroundDark
),
contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
shape = RoundedCornerShape(10.dp)
) {
Text(if (listenerActive) "Manage" else "Enable Access", fontWeight = FontWeight.SemiBold)
}
}
}
}
            if (!isIgnoringBattery || isXiaomiFamily || !listenerActive) {
                item {
                    DuitCard(containerColor = SurfaceDark) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(20.dp))
                                Text(
                                    text = if (isXiaomiFamily) "Xiaomi / HyperOS Background Guide" else "Keep Auto-Track Running",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (isXiaomiFamily) {
                                    "On Xiaomi / Redmi / POCO (HyperOS/MIUI): 1) Open App Info → Allow Restricted Settings (if Notification Access is greyed out), 2) Enable Autostart, 3) Set Battery Saver to No restrictions & allow background pop-up windows for widgets."
                                } else {
                                    "Set Battery usage to Unrestricted so Android does not kill Auto-Track in the background."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.parse("package:${context.packageName}")
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("App Info", fontSize = 12.sp, color = TextPrimary)
                                }
                                if (!isIgnoringBattery) {
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Battery Settings", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                DuitCard(containerColor = SurfaceDark) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    listenerDebugLog = prefs.getString("listener_debug_log", "").orEmpty()
                                    showDebugLog = !showDebugLog
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Listener Activity Log",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (showDebugLog) "Hide ▴" else "View ▾",
                                color = EmeraldPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (showDebugLog) {
                            Text(
                                text = listenerDebugLog.ifBlank { "No notifications received by listener yet." },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
            item {
OutlinedTextField(
value = searchQuery,
onValueChange = { searchQuery = it },
placeholder = { Text("Search installed apps...") },
leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
singleLine = true,
modifier = Modifier.fillMaxWidth(),
shape = RoundedCornerShape(14.dp)
)
}
if (loadingApps) {
item {
Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
CircularProgressIndicator(color = EmeraldPrimary)
}
}
} else if (filteredApps.isEmpty()) {
item {
EmptyStateCard(
icon = Icons.Rounded.Apps,
title = "No bank or e-wallet app found",
subtitle = "Tap Show More below to view other installed apps on this phone."
)
}
} else {
items(filteredApps, key = { it.packageName }) { app ->
val existingRule = rulesByPackage[app.packageName]
val isEnabled = existingRule?.isEnabled == true
val defaultAccount = accounts.firstOrNull()
val selectedAccount = accounts.firstOrNull { it.id == existingRule?.targetAccountId } ?: defaultAccount
InstalledAppRuleCard(
app = app,
isEnabled = isEnabled,
selectedAccount = selectedAccount,
allAccounts = accounts.toTypedArray(),
onToggle = { checked ->
onSaveRule(
AutoTrackRule(
packageName = app.packageName,
appName = app.appName,
isEnabled = checked,
targetAccountId = selectedAccount?.id,
targetAccountName = selectedAccount?.name.orEmpty()
)
)
},
onSelectAccount = { acc ->
onSaveRule(
AutoTrackRule(
packageName = app.packageName,
appName = app.appName,
isEnabled = isEnabled,
targetAccountId = acc.id,
targetAccountName = acc.name
)
)
}
)
}
}
if (searchQuery.isBlank() && hiddenOtherCount > 0) {
item {
TextButton(
onClick = { showMoreApps = !showMoreApps },
modifier = Modifier.fillMaxWidth()
) {
Text(
text = if (showMoreApps) "Show Less" else "Show More ($hiddenOtherCount other installed apps)",
color = EmeraldPrimary,
fontWeight = FontWeight.Bold
)
}
}
}
}
}
}
@Composable
private fun InstalledAppRuleCard(
app: InstalledAppItem,
isEnabled: Boolean,
selectedAccount: Account?,
allAccounts: Array<Account>,
onToggle: (Boolean) -> Unit,
onSelectAccount: (Account) -> Unit
) {
var showAccountMenu by remember { mutableStateOf(false) }
DuitCard(containerColor = if (isEnabled) SurfaceElevated else SurfaceDark) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
if (app.icon != null) {
Image(bitmap = app.icon, contentDescription = app.appName, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)))
} else {
Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(SurfaceElevated), contentAlignment = Alignment.Center) {
Icon(Icons.Rounded.Apps, contentDescription = null, tint = EmeraldPrimary)
}
}
Spacer(Modifier.width(12.dp))
Column(modifier = Modifier.weight(1f)) {
Text(app.appName, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
Switch(
checked = isEnabled,
onCheckedChange = onToggle,
colors = SwitchDefaults.colors(checkedThumbColor = BackgroundDark, checkedTrackColor = EmeraldPrimary)
)
}
if (allAccounts.isNotEmpty()) {
Spacer(Modifier.height(8.dp))
Box {
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(10.dp))
.background(BackgroundDark.copy(alpha = 0.55f))
.border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
.clickable { showAccountMenu = true }
.padding(horizontal = 12.dp, vertical = 8.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
Text("Log into: ${selectedAccount?.name ?: "Select Account"}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
}
Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = TextSecondary)
}
DropdownMenu(expanded = showAccountMenu, onDismissRequest = { showAccountMenu = false }) {
allAccounts.forEach { acc ->
DropdownMenuItem(
text = { Text("${acc.name} (${acc.type.label})") },
onClick = { onSelectAccount(acc); showAccountMenu = false }
)
}
}
}
}
}
}
private fun isNotificationListenerEnabled(context: Context): Boolean {
return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}
private suspend fun loadInstalledApps(context: Context): Array<InstalledAppItem> = withContext(Dispatchers.IO) {
val pm = context.packageManager
val launcherIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
} else {
@Suppress("DEPRECATION")
pm.queryIntentActivities(launcherIntent, 0)
}
val seen = HashSet<String>()
val results = mutableListOf<InstalledAppItem>()
for (info in resolveInfos) {
val pkg = info.activityInfo?.packageName ?: continue
if (pkg == context.packageName || !seen.add(pkg)) continue
val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
val bitmap = runCatching { info.loadIcon(pm).toBitmap(width = 96, height = 96).asImageBitmap() }.getOrNull()
val lowerLabel = label.lowercase(Locale.US)
val lowerPkg = pkg.lowercase(Locale.US)
val isPreset = priorityFinanceKeywords.any { kw -> lowerLabel.contains(kw) || lowerPkg.contains(kw) }
results.add(InstalledAppItem(packageName = pkg, appName = label, icon = bitmap, isFinancePreset = isPreset))
}
    results.toTypedArray()
}


