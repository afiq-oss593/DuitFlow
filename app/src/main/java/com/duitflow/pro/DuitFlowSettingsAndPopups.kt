package com.duitflow.pro

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min

enum class AppThemeAccent(val label: String, val hex: Long) {
    EMERALD("Emerald", 0xFF10B981),
    OCEAN("Ocean Blue", 0xFF38BDF8),
    PURPLE("Royal Purple", 0xFFA855F7),
    ORANGE("Sunset Orange", 0xFFF97316),
    ROSE("Rose Pink", 0xFFF43F5E)
}

object DuitFlowAppearanceState {
    var isDarkMode by mutableStateOf(true)
    var accentTheme by mutableStateOf(AppThemeAccent.EMERALD)
    var firstDayOfMonth by mutableIntStateOf(1)
    var firstDayOfWeekMon by mutableStateOf(true)
    var selectedIconAlias by mutableStateOf("MainActivity")

    fun switchLauncherIcon(context: Context, targetAlias: String) {
        val pm = context.packageManager
        val pkg = context.packageName
        val aliases = listOf("MainActivity", "IconGoldAlias", "IconMinimalAlias")
        aliases.forEach { alias ->
            val state = if (alias == targetAlias) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            runCatching {
                pm.setComponentEnabledSetting(ComponentName(pkg, "$pkg.$alias"), state, PackageManager.DONT_KILL_APP)
            }
        }
        selectedIconAlias = targetAlias
    }
}

data class CurrencyOption(val symbol: String, val code: String, val name: String)
data class CategoryChoice(val icon: String, val name: String)

object DuitFlowPrefsState {
    var currencySymbol by mutableStateOf("RM")
    var currencyCode by mutableStateOf("MYR")
    var appLanguage by mutableStateOf("MS")
    var weekStartsOnMonday by mutableStateOf(true)
    var loggedInEmail by mutableStateOf<String?>(null)

    val supportedCurrencies = listOf(
        CurrencyOption("RM", "MYR", "Ringgit Malaysia"),
        CurrencyOption("$", "USD", "US Dollar"),
        CurrencyOption("¥", "JPY", "Japanese Yen"),
        CurrencyOption("S$", "SGD", "Singapore Dollar"),
        CurrencyOption("€", "EUR", "Euro"),
        CurrencyOption("£", "GBP", "British Pound"),
        CurrencyOption("฿", "THB", "Thai Baht"),
        CurrencyOption("Rp", "IDR", "Indonesian Rupiah")
    )

    fun formatMoney(amount: Double): String {
        val sign = if (amount < 0) "-" else ""
        return "$sign$currencySymbol${String.format("%.2f", abs(amount))}"
    }
}

@Composable
fun DynamicCashflowHeatmapCell(
    dayNumber: Int,
    dailyIncome: Double,
    dailyExpense: Double,
    dailyLimit: Double = 50.0,
    modifier: Modifier = Modifier
) {
    val net = dailyIncome - dailyExpense
    val intensity = min(abs(net) / (dailyLimit * 2.0), 1.0).toFloat()

    val targetColor = when {
        net < 0 -> Color(
            red = (0.35f + 0.65f * intensity).coerceIn(0f, 1f),
            green = 0.06f,
            blue = 0.14f,
            alpha = 0.45f + 0.55f * intensity
        )
        net > 0 -> Color(
            red = 0.04f,
            green = (0.38f + 0.62f * intensity).coerceIn(0f, 1f),
            blue = 0.25f,
            alpha = 0.45f + 0.55f * intensity
        )
        else -> if (DuitFlowAppearanceState.isDarkMode) Color(0xFF1A2230) else Color(0xFFE2E8F0)
    }

    val animatedBg by animateColorAsState(targetValue = targetColor, label = "heatmapColor")
    val animatedScale by animateFloatAsState(
        targetValue = if (net != 0.0) 1.02f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "heatmapScale"
    )

    Box(
        modifier = modifier
            .scale(animatedScale)
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(animatedBg)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = dayNumber.toString(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (DuitFlowAppearanceState.isDarkMode || net != 0.0) Color.White else Color(0xFF0F172A)
            )
            if (net != 0.0) {
                Text(
                    text = if (net > 0) "+${net.toInt()}" else "${net.toInt()}",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun DisplayCustomizationPanel() {
    val context = LocalContext.current
    val cardBg = if (DuitFlowAppearanceState.isDarkMode) Color(0xFF141923) else Color.White
    val textColor = if (DuitFlowAppearanceState.isDarkMode) Color.White else Color(0xFF0F172A)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("🎨 Paparan, Tema & Kitaran Tarikh", color = textColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (DuitFlowAppearanceState.isDarkMode) "🌙 Mod Gelap (Night Mode)" else "☀️ Mod Terang (Light Mode)", color = textColor, fontSize = 14.sp)
            Switch(checked = DuitFlowAppearanceState.isDarkMode, onCheckedChange = { DuitFlowAppearanceState.isDarkMode = it })
        }

        Text("Warna Tema Utama", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppThemeAccent.entries.forEach { theme ->
                val selected = DuitFlowAppearanceState.accentTheme == theme
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(theme.hex))
                        .border(if (selected) 3.dp else 0.dp, Color.White, CircleShape)
                        .clickable { DuitFlowAppearanceState.accentTheme = theme }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Hari Mula Bulan (Hari Gaji)", color = textColor, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    DuitFlowAppearanceState.firstDayOfMonth = if (DuitFlowAppearanceState.firstDayOfMonth <= 1) 28 else DuitFlowAppearanceState.firstDayOfMonth - 1
                }) { Text("-") }
                Text("${DuitFlowAppearanceState.firstDayOfMonth}hb", color = textColor, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = {
                    DuitFlowAppearanceState.firstDayOfMonth = if (DuitFlowAppearanceState.firstDayOfMonth >= 28) 1 else DuitFlowAppearanceState.firstDayOfMonth + 1
                }) { Text("+") }
            }
        }

        Text("Ikon Aplikasi (Launcher Icon)", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("MainActivity" to "DuitFlow", "IconGoldAlias" to "Gold", "IconMinimalAlias" to "Minimal").forEach { (alias, label) ->
                FilterChip(
                    selected = DuitFlowAppearanceState.selectedIconAlias == alias,
                    onClick = { DuitFlowAppearanceState.switchLauncherIcon(context, alias) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
fun CleanSettingsScreen(
    onOpenCategories: () -> Unit,
    onOpenAutoTrack: () -> Unit,
    onOpenDailyLimit: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onSupabaseAuth: (email: String, pass: String, isSignUp: Boolean, onDone: (Boolean, String) -> Unit) -> Unit,
    onSupabaseLogout: () -> Unit
) {
    var showWeekPopup by remember { mutableStateOf(false) }
    var showLangPopup by remember { mutableStateOf(false) }
    var showCurrencyPopup by remember { mutableStateOf(false) }
    var showAuthPopup by remember { mutableStateOf(false) }
var showBackupPopup by remember { mutableStateOf(false) }
val isEn = DuitFlowPrefsState.appLanguage == "EN"
val bg = if (DuitFlowAppearanceState.isDarkMode) Color(0xFF0B0E14) else Color(0xFFF8FAFC)
val cardBg = if (DuitFlowAppearanceState.isDarkMode) Color(0xFF141923) else Color.White
val textColor = if (DuitFlowAppearanceState.isDarkMode) Color.White else Color(0xFF0F172A)
val accent = Color(DuitFlowAppearanceState.accentTheme.hex)
Column(
modifier = Modifier
.fillMaxSize()
.background(bg)
.verticalScroll(rememberScrollState())
.padding(horizontal = 16.dp, vertical = 18.dp),
verticalArrangement = Arrangement.spacedBy(14.dp)
) {
Text(if (isEn) "Settings" else "Tetapan", color = textColor, fontSize = 24.sp, fontWeight = FontWeight.Black)
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(20.dp))
.background(cardBg)
.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
.padding(16.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Column(modifier = Modifier.weight(1f)) {
Text(
text = DuitFlowPrefsState.loggedInEmail ?: if (isEn) "Local Account (Offline)" else "Akaun Tempatan (Offline)",
color = textColor,
fontWeight = FontWeight.Bold,
fontSize = 15.sp
)
Text(
text = if (DuitFlowPrefsState.loggedInEmail != null) (if (isEn) "Synced with Supabase Cloud" else "Disegerakkan ke Awan Supabase") else (if (isEn) "Sign in to sync across phones" else "Log masuk untuk simpan data di awan"),
color = Color.Gray,
fontSize = 11.sp
)
}
Button(
onClick = { if (DuitFlowPrefsState.loggedInEmail != null) onSupabaseLogout() else showAuthPopup = true },
colors = ButtonDefaults.buttonColors(containerColor = if (DuitFlowPrefsState.loggedInEmail != null) Color(0xFF2E141D) else accent),
shape = RoundedCornerShape(12.dp)
) {
Text(
text = if (DuitFlowPrefsState.loggedInEmail != null) (if (isEn) "Log Out" else "Log Keluar") else (if (isEn) "Log In / Sign Up" else "Log Masuk / Daftar"),
color = if (DuitFlowPrefsState.loggedInEmail != null) Color(0xFFF43F5E) else Color(0xFF042F2E),
fontWeight = FontWeight.ExtraBold,
fontSize = 12.sp
)
}
}
Text(if (isEn) "CATEGORIES & AUTOMATION" else "KATEGORI & AUTOMASI", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg)) {
SettingsRowItem("🗂️", if (isEn) "Categories & Subcategories" else "Kategori & Sub-Kategori", if (isEn) "Manage expense & income categories" else "Urus kategori perbelanjaan & pendapatan", textColor, onOpenCategories)
HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
SettingsRowItem("📲", if (isEn) "Auto-Track Bank & E-Wallet" else "Auto-Track Notifikasi Bank & E-Wallet", if (isEn) "Map phone notifications to wallets" else "Rekod automatik dari notifikasi bayaran", textColor, onOpenAutoTrack)
}
Text(if (isEn) "PREFERENCES & CURRENCY" else "KEUTAMAAN & MATA WANG", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg)) {
SettingsRowItem("📆", if (isEn) "Week Starts On" else "Hari Mula Minggu", if (DuitFlowPrefsState.weekStartsOnMonday) "Isnin (Monday)" else "Ahad (Sunday)", textColor) { showWeekPopup = true }
HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
SettingsRowItem("🌐", if (isEn) "Language" else "Bahasa Aplikasi", if (isEn) "English" else "Bahasa Melayu", textColor) { showLangPopup = true }
HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
SettingsRowItem("💱", if (isEn) "Currency Symbol" else "Simbol Mata Wang", "${DuitFlowPrefsState.currencySymbol} (${DuitFlowPrefsState.currencyCode})", textColor) { showCurrencyPopup = true }
HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
SettingsRowItem("🎯", if (isEn) "Daily Spend Limit & Budget" else "Had Belanja Harian & Bajet", if (isEn) "Set daily limit & 50/30/20 ratio" else "Tetapkan had harian & agihan 50/30/20", textColor, onOpenDailyLimit)
}
DisplayCustomizationPanel()
Text(if (isEn) "BACKUP & DATA" else "SANDARAN & DATA", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg)) {
SettingsRowItem("💾", if (isEn) "Backup & Restore" else "Sandaran & Pulihkan Data (Backup)", if (isEn) "Export JSON backup, restore or CSV" else "Eksport fail sandaran, pulihkan atau CSV", textColor) { showBackupPopup = true }
}
Spacer(modifier = Modifier.height(80.dp))
}
if (showWeekPopup) {
AlertDialog(
onDismissRequest = { showWeekPopup = false },
containerColor = Color(0xFF141923),
title = { Text(if (isEn) "Week Starts On" else "Pilih Hari Mula Minggu", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
listOf(false to "Ahad (Sunday)", true to "Isnin (Monday)").forEach { (isMon, label) ->
val selected = DuitFlowPrefsState.weekStartsOnMonday == isMon
Row(
modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable {
DuitFlowPrefsState.weekStartsOnMonday = isMon
DuitFlowAppearanceState.firstDayOfWeekMon = isMon
showWeekPopup = false
}.padding(14.dp),
horizontalArrangement = Arrangement.SpaceBetween
) {
Text(label, color = Color.White, fontWeight = FontWeight.Bold)
if (selected) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
}
},
confirmButton = { TextButton(onClick = { showWeekPopup = false }) { Text("Tutup", color = Color.Gray) } }
)
}
if (showLangPopup) {
AlertDialog(
onDismissRequest = { showLangPopup = false },
containerColor = Color(0xFF141923),
title = { Text(if (isEn) "Select Language" else "Pilih Bahasa", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
listOf("MS" to "Bahasa Melayu", "EN" to "English").forEach { (code, label) ->
val selected = DuitFlowPrefsState.appLanguage == code
Row(
modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable {
DuitFlowPrefsState.appLanguage = code
showLangPopup = false
}.padding(14.dp),
horizontalArrangement = Arrangement.SpaceBetween
) {
Text(label, color = Color.White, fontWeight = FontWeight.Bold)
if (selected) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
}
},
confirmButton = { TextButton(onClick = { showLangPopup = false }) { Text("Tutup", color = Color.Gray) } }
)
}
if (showCurrencyPopup) {
AlertDialog(
onDismissRequest = { showCurrencyPopup = false },
containerColor = Color(0xFF141923),
title = { Text(if (isEn) "Select Currency Symbol" else "Pilih Simbol Mata Wang", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
items(DuitFlowPrefsState.supportedCurrencies) { cur ->
val selected = DuitFlowPrefsState.currencyCode == cur.code
Row(
modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable {
DuitFlowPrefsState.currencySymbol = cur.symbol
DuitFlowPrefsState.currencyCode = cur.code
showCurrencyPopup = false
}.padding(12.dp),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF0B0E14)), contentAlignment = Alignment.Center) {
Text(cur.symbol, color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
Column {
Text(cur.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
Text(cur.code, color = Color.Gray, fontSize = 11.sp)
}
}
if (selected) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
}
},
confirmButton = { TextButton(onClick = { showCurrencyPopup = false }) { Text("Tutup", color = Color.Gray) } }
)
}
if (showBackupPopup) {
AlertDialog(
onDismissRequest = { showBackupPopup = false },
containerColor = Color(0xFF141923),
title = { Text(if (isEn) "Backup & Restore" else "Sandaran & Pulihkan Data", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
Button(onClick = { showBackupPopup = false; onExportBackup() }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))) {
Text("💾 Eksport Fail Sandaran (JSON)", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
}
OutlinedButton(onClick = { showBackupPopup = false; onImportBackup() }, modifier = Modifier.fillMaxWidth()) { Text("📥 Pulihkan Dari Fail (Restore)", color = Color.White) }
OutlinedButton(onClick = { showBackupPopup = false; onExportCsv() }, modifier = Modifier.fillMaxWidth()) { Text("📊 Eksport Laporan Excel (CSV)", color = Color.White) }
}
},
confirmButton = { TextButton(onClick = { showBackupPopup = false }) { Text("Tutup", color = Color.Gray) } }
)
}
if (showAuthPopup) {
var email by remember { mutableStateOf("") }
var password by remember { mutableStateOf("") }
var isSignUp by remember { mutableStateOf(false) }
var statusMsg by remember { mutableStateOf("") }
var loading by remember { mutableStateOf(false) }
AlertDialog(
onDismissRequest = { showAuthPopup = false },
containerColor = Color(0xFF141923),
title = { Text(if (isSignUp) "Daftar Akaun Baharu" else "Log Masuk Akaun Cloud", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
Text("Simpan rekod anda di awan Supabase supaya selamat apabila tukar telefon.", color = Color.Gray, fontSize = 12.sp)
OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Emel") }, singleLine = true, modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Kata Laluan (min 6 aksara)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
if (statusMsg.isNotEmpty()) Text(statusMsg, color = Color(0xFFF43F5E), fontSize = 12.sp)
TextButton(onClick = { isSignUp = !isSignUp; statusMsg = "" }) {
Text(if (isSignUp) "Sudah ada akaun? Log Masuk" else "Belum ada akaun? Daftar Sekarang", color = Color(0xFF10B981), fontSize = 12.sp)
}
}
},
confirmButton = {
Button(
enabled = !loading,
onClick = {
loading = true
onSupabaseAuth(email.trim(), password, isSignUp) { ok, msg ->
loading = false
if (ok) { DuitFlowPrefsState.loggedInEmail = email.trim(); showAuthPopup = false } else { statusMsg = msg }
}
},
colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
) { Text(if (loading) "Sila tunggu..." else if (isSignUp) "Daftar" else "Log Masuk", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold) }
},
dismissButton = { TextButton(onClick = { showAuthPopup = false }) { Text("Batal", color = Color.Gray) } }
)
}
}
@Composable
private fun SettingsRowItem(icon: String, title: String, subtitle: String, textColor: Color, onClick: () -> Unit) {
Row(
modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 14.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
Text(icon, fontSize = 20.sp)
Column(modifier = Modifier.weight(1f)) {
Text(title, color = textColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
Text(subtitle, color = Color.Gray, fontSize = 12.sp)
}
Text("›", color = Color.Gray, fontSize = 20.sp, fontWeight = FontWeight.Bold)
}
}
@Composable
fun CleanTransactionPickers(
selectedAccountName: String,
selectedCategoryName: String,
selectedCategoryIcon: String,
accountNames: Array<String>,
categoryItems: Array<CategoryChoice>,
onAccountSelected: (String) -> Unit,
onCategorySelected: (icon: String, name: String) -> Unit
) {
var openAccountPopup by remember { mutableStateOf(false) }
var openCategoryPopup by remember { mutableStateOf(false) }
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
Column(
modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C2331)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).clickable { openAccountPopup = true }.padding(12.dp)
) {
Text("AKAUN / E-WALLET", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Spacer(modifier = Modifier.height(4.dp))
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
Text(selectedAccountName.ifBlank { "Pilih Akaun" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
Text("▾", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
Column(
modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C2331)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).clickable { openCategoryPopup = true }.padding(12.dp)
) {
Text("KATEGORI", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Spacer(modifier = Modifier.height(4.dp))
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
Text("$selectedCategoryIcon ${selectedCategoryName.ifBlank { "Pilih" }}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
Text("▾", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
}
if (openAccountPopup) {
AlertDialog(
onDismissRequest = { openAccountPopup = false },
containerColor = Color(0xFF141923),
title = { Text("Pilih Akaun / E-Wallet", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
items(accountNames) { accName ->
val active = accName == selectedAccountName
Row(
modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable { onAccountSelected(accName); openAccountPopup = false }.padding(12.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(10.dp)
) {
ProviderLogoBadge(accName.lowercase(), accName, 32)
Text(accName, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
if (active) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
}
},
confirmButton = { TextButton(onClick = { openAccountPopup = false }) { Text("Tutup", color = Color.Gray) } }
)
}
if (openCategoryPopup) {
AlertDialog(
onDismissRequest = { openCategoryPopup = false },
containerColor = Color(0xFF141923),
title = { Text("Pilih Kategori", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
items(categoryItems) { item ->
val active = item.name == selectedCategoryName
Row(
modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable { onCategorySelected(item.icon, item.name); openCategoryPopup = false }.padding(12.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(10.dp)
) {
Text(item.icon, fontSize = 20.sp)
Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
if (active) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
}
},
confirmButton = { TextButton(onClick = { openCategoryPopup = false }) { Text("Tutup", color = Color.Gray) } }
)
}
}

