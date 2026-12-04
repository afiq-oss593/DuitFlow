package com.duitflow.pro.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.data.model.AutoTrackRule
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.theme.BackgroundDark
import com.duitflow.pro.ui.theme.BorderSubtle
import com.duitflow.pro.ui.theme.EmeraldPrimary
import com.duitflow.pro.ui.theme.EmeraldSoft
import com.duitflow.pro.ui.theme.RoseExpense
import com.duitflow.pro.ui.theme.RoseSoft
import com.duitflow.pro.ui.theme.SurfaceDark
import com.duitflow.pro.ui.theme.SurfaceElevated
import com.duitflow.pro.ui.theme.TextMuted
import com.duitflow.pro.ui.theme.TextPrimary
import com.duitflow.pro.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val icon: ImageBitmap?,
    val isFinancePreset: Boolean
)

private data class QuickFilterPreset(
    val label: String,
    val keywords: List<String>
)

private val malaysianFinancePresets = listOf(
    QuickFilterPreset("All", emptyList()),
    QuickFilterPreset("MAE", listOf("mae", "maybank")),
    QuickFilterPreset("CIMB OCTO", listOf("cimb", "octo")),
    QuickFilterPreset("GXBank", listOf("gxbank", "gx bank")),
    QuickFilterPreset("TNG eWallet", listOf("tng", "touch 'n go", "tngdigital", "ewallet")),
    QuickFilterPreset("Shopee", listOf("shopee")),
    QuickFilterPreset("Grab", listOf("grab")),
    QuickFilterPreset("Setel", listOf("setel")),
    QuickFilterPreset("Samsung Pay", listOf("samsung pay", "samsung wallet", "spay"))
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

    var listenerActive by remember {
        mutableStateOf(isNotificationListenerEnabled(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerActive = isNotificationListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf("All") }

    LaunchedEffect(Unit) {
        loadingApps = true
        installedApps = loadInstalledApps(context)
        loadingApps = false
    }

    val rulesByPackage = remember(rules) { rules.associateBy { it.packageName } }

    val filteredApps = remember(installedApps, searchQuery, selectedPreset, rulesByPackage) {
        val preset = malaysianFinancePresets.firstOrNull { it.label == selectedPreset }
        val q = searchQuery.trim().lowercase(Locale.US)
        installedApps
            .filter { app ->
                val matchesSearch = q.isEmpty() ||
                    app.appName.lowercase(Locale.US).contains(q) ||
                    app.packageName.lowercase(Locale.US).contains(q)
                val matchesPreset = preset == null || preset.keywords.isEmpty() || preset.keywords.any { kw ->
                    app.appName.lowercase(Locale.US).contains(kw) ||
                        app.packageName.lowercase(Locale.US).contains(kw)
                }
                matchesSearch && matchesPreset
            }
            .sortedWith(
                compareByDescending<InstalledAppItem> { rulesByPackage[it.packageName]?.isEnabled == true }
                    .thenByDescending { it.isFinancePreset }
                    .thenBy { it.appName.lowercase(Locale.US) }
            )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Auto-Track App Rules", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text("Map banking & e-wallet alerts to accounts", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Notification Access Status Banner
            item {
                DuitCard(
                    containerColor = if (listenerActive) EmeraldSoft else RoseSoft
                ) {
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
                                text = if (listenerActive) {
                                    "Listening for payment alerts from enabled apps."
                                } else {
                                    "Enable DuitFlow Auto-Track in Android Settings to capture alerts."
                                },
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                            Text(
                                "OTP, TAC, PIN & verification codes are strictly ignored",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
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

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search installed apps or packages...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            // Quick-Filter Chips for Malaysian banks & e-wallets
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    malaysianFinancePresets.forEach { preset ->
                        val selected = selectedPreset == preset.label
                        FilterChip(
                            selected = selected,
                            onClick = { selectedPreset = preset.label },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldSoft,
                                selectedLabelColor = EmeraldPrimary
                            )
                        )
                    }
                }
            }

            if (loadingApps) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = EmeraldPrimary)
                    }
                }
            } else if (filteredApps.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Apps,
                        title = "No matching apps found",
                        subtitle = "Try clearing the search query or selecting \"All\" to view all installed apps on this device."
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
                        allAccounts = accounts,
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
        }
    }
}

@Composable
private fun InstalledAppRuleCard(
    app: InstalledAppItem,
    isEnabled: Boolean,
    selectedAccount: Account?,
    allAccounts: List<Account>,
    onToggle: (Boolean) -> Unit,
    onSelectAccount: (Account) -> Unit
) {
    var showAccountMenu by remember { mutableStateOf(false) }

    DuitCard(containerColor = if (isEnabled) SurfaceElevated else SurfaceDark) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.appName,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, tint = EmeraldPrimary)
                }
            }

            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = isEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = BackgroundDark,
                    checkedTrackColor = EmeraldPrimary
                )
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
                        Text(
                            text = "Log into: ${selectedAccount?.name ?: "Select Account"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = TextSecondary)
                }

                DropdownMenu(
                    expanded = showAccountMenu,
                    onDismissRequest = { showAccountMenu = false }
                ) {
                    allAccounts.forEach { acc ->
                        DropdownMenuItem(
                            text = { Text("${acc.name} (${acc.type.label})") },
                            onClick = {
                                onSelectAccount(acc)
                                showAccountMenu = false
                            }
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

private suspend fun loadInstalledApps(context: Context): List<InstalledAppItem> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }

    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launcherIntent, 0)
    }

    val financeKeywords = malaysianFinancePresets
        .flatMap { it.keywords }
        .filter { it.isNotBlank() }

    val seen = HashSet<String>()
    val results = mutableListOf<InstalledAppItem>()

    for (info in resolveInfos) {
        val pkg = info.activityInfo?.packageName ?: continue
        if (pkg == context.packageName || !seen.add(pkg)) continue

        val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
        val bitmap = runCatching {
            info.loadIcon(pm).toBitmap(width = 96, height = 96).asImageBitmap()
        }.getOrNull()

        val lowerLabel = label.lowercase(Locale.US)
        val lowerPkg = pkg.lowercase(Locale.US)
        val isPreset = financeKeywords.any { kw -> lowerLabel.contains(kw) || lowerPkg.contains(kw) }

        results.add(
            InstalledAppItem(
                packageName = pkg,
                appName = label,
                icon = bitmap,
                isFinancePreset = isPreset
            )
        )
    }
    results
}

