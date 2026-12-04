package com.duitflow.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class CurrencyOption(val symbol: String, val code: String, val name: String)

object DuitFlowPrefsState {
    var currencySymbol by mutableStateOf("RM")
    var currencyCode by mutableStateOf("MYR")
    var appLanguage by mutableStateOf("MS") // MS = Bahasa Melayu, EN = English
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
        return "$sign$currencySymbol${String.format("%.2f", kotlin.math.abs(amount))}"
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
        Text(
            text = if (isEn) "Settings" else "Tetapan",
            color = textColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black
        )

        // 1. Kad Akaun Cloud Supabase (Log In / Sign Up)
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
                    text = if (DuitFlowPrefsState.loggedInEmail != null)
                        (if (isEn) "Synced with Supabase Cloud" else "Disegerakkan ke Awan Supabase")
                    else
                        (if (isEn) "Sign in to sync across phones" else "Log masuk untuk simpan data di awan"),
                    color = Color.Gray,
                    fontSize = 11.sp
                )
            }
            Button(
                onClick = {
                    if (DuitFlowPrefsState.loggedInEmail != null) onSupabaseLogout() else showAuthPopup = true
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (DuitFlowPrefsState.loggedInEmail != null) Color(0xFF2E141D) else accent
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (DuitFlowPrefsState.loggedInEmail != null)
                        (if (isEn) "Log Out" else "Log Keluar")
                    else
                        (if (isEn) "Log In / Sign Up" else "Log Masuk / Daftar"),
                    color = if (DuitFlowPrefsState.loggedInEmail != null) Color(0xFFF43F5E) else Color(0xFF042F2E),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
            }
        }

        // 2. Pengurusan Kategori & Automasi
        Text(if (isEn) "CATEGORIES & AUTOMATION" else "KATEGORI & AUTOMASI", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg)) {
            SettingsRowItem(
                icon = "🗂️",
                title = if (isEn) "Categories & Subcategories" else "Kategori & Sub-Kategori",
                subtitle = if (isEn) "Manage expense & income categories" else "Urus kategori perbelanjaan & pendapatan",
                textColor = textColor,
                onClick = onOpenCategories
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            SettingsRowItem(
                icon = "📲",
                title = if (isEn) "Auto-Track Bank & E-Wallet" else "Auto-Track Notifikasi Bank & E-Wallet",
                subtitle = if (isEn) "Map phone notifications to wallets" else "Rekod automatik dari notifikasi bayaran",
                textColor = textColor,
                onClick = onOpenAutoTrack
            )
        }

        // 3. Keutamaan Umum (Week Start, Bahasa, Currency Symbol, Daily Limit)
        Text(if (isEn) "PREFERENCES & CURRENCY" else "KEUTAMAAN & MATA WANG", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg)) {
            SettingsRowItem(
                icon = "📆",
                title = if (isEn) "Week Starts On" else "Hari Mula Minggu",
                subtitle = if (DuitFlowPrefsState.weekStartsOnMonday)
                    (if (isEn) "Monday" else "Isnin (Monday)")
                else
                    (if (isEn) "Sunday" else "Ahad (Sunday)"),
                textColor = textColor,
                onClick = { showWeekPopup = true }
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            SettingsRowItem(
                icon = "🌐",
                title = if (isEn) "Language" else "Bahasa Aplikasi",
                subtitle = if (isEn) "English" else "Bahasa Melayu",
                textColor = textColor,
                onClick = { showLangPopup = true }
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            SettingsRowItem(
                icon = "💱",
                title = if (isEn) "Currency Symbol" else "Simbol Mata Wang",
                subtitle = "${DuitFlowPrefsState.currencySymbol} (${DuitFlowPrefsState.currencyCode})",
                textColor = textColor,
                onClick = { showCurrencyPopup = true }
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            SettingsRowItem(
                icon = "🎯",
                title = if (isEn) "Daily Spend Limit & Budget" else "Had Belanja Harian & Bajet",
                subtitle = if (isEn) "Set daily limit & 50/30/20 ratio" else "Tetapkan had harian & agihan 50/30/20",
                textColor = textColor,
                onClick = onOpenDailyLimit
            )
        }

        // 4. Panel Paparan & Tema (Dark/Light Mode, Warna Tema, Ikon Apl)
        DisplayCustomizationPanel()

        // 5. Sandaran & Data (Backup)
        Text(if (isEn) "BACKUP & DATA" else "SANDARAN & DATA", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(cardBg)) {
            SettingsRowItem(
                icon = "💾",
                title = if (isEn) "Backup & Restore" else "Sandaran & Pulihkan Data (Backup)",
                subtitle = if (isEn) "Export JSON backup, restore or CSV" else "Eksport fail sandaran, pulihkan atau CSV",
                textColor = textColor,
                onClick = { showBackupPopup = true }
            )
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

// POP-UP 1: Pilih Hari Mula Minggu (Sunday / Monday)
if (showWeekPopup) {
AlertDialog(
onDismissRequest = { showWeekPopup = false },
containerColor = Color(0xFF141923),
title = { Text(if (isEn) "Week Starts On" else "Pilih Hari Mula Minggu", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
listOf(false to (if (isEn) "Sunday (Ahad)" else "Ahad (Sunday)"), true to (if (isEn) "Monday (Isnin)" else "Isnin (Monday)")).forEach { (isMon, label) ->
val selected = DuitFlowPrefsState.weekStartsOnMonday == isMon
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(12.dp))
.background(if (selected) Color(0xFF0E3326) else Color(0xFF1C2331))
.clickable {
DuitFlowPrefsState.weekStartsOnMonday = isMon
DuitFlowAppearanceState.firstDayOfWeekMon = isMon
showWeekPopup = false
}
.padding(14.dp),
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
// POP-UP 2: Pilih Bahasa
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
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(12.dp))
.background(if (selected) Color(0xFF0E3326) else Color(0xFF1C2331))
.clickable {
DuitFlowPrefsState.appLanguage = code
showLangPopup = false
}
.padding(14.dp),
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
// POP-UP 3: Pilih Simbol Mata Wang (Currency Symbol)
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
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(12.dp))
.background(if (selected) Color(0xFF0E3326) else Color(0xFF1C2331))
.clickable {
DuitFlowPrefsState.currencySymbol = cur.symbol
DuitFlowPrefsState.currencyCode = cur.code
showCurrencyPopup = false
}
.padding(12.dp),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
Box(
modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF0B0E14)),
contentAlignment = Alignment.Center
) { Text(cur.symbol, color = Color(0xFF10B981), fontWeight = FontWeight.Black) }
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
// POP-UP 4: Backup & Restore
if (showBackupPopup) {
AlertDialog(
onDismissRequest = { showBackupPopup = false },
containerColor = Color(0xFF141923),
title = { Text(if (isEn) "Backup & Restore" else "Sandaran & Pulihkan Data", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
Button(
onClick = { showBackupPopup = false; onExportBackup() },
modifier = Modifier.fillMaxWidth(),
colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
) { Text("💾 Eksport Fail Sandaran (JSON)", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold) }
OutlinedButton(
onClick = { showBackupPopup = false; onImportBackup() },
modifier = Modifier.fillMaxWidth()
) { Text("📥 Pulihkan Dari Fail (Restore)", color = Color.White) }
OutlinedButton(
onClick = { showBackupPopup = false; onExportCsv() },
modifier = Modifier.fillMaxWidth()
) { Text("📊 Eksport Laporan Excel (CSV)", color = Color.White) }
}
},
confirmButton = { TextButton(onClick = { showBackupPopup = false }) { Text("Tutup", color = Color.Gray) } }
)
}
// POP-UP 5: Log In / Sign Up Supabase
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
if (ok) {
DuitFlowPrefsState.loggedInEmail = email.trim()
showAuthPopup = false
} else {
statusMsg = msg
}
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
modifier = Modifier
.fillMaxWidth()
.clickable { onClick() }
.padding(horizontal = 16.dp, vertical = 14.dp),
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
// Komponen Pop-up Bersih untuk Pilih Akaun & Kategori dalam Skrin Tambah Perbelanjaan
@Composable
fun CleanTransactionPickers(
selectedAccountName: String,
selectedCategoryName: String,
selectedCategoryIcon: String,
accountNames: List,
categoryItems: List<Pair<String, String>>, // Pair(icon, name)
onAccountSelected: (String) -> Unit,
onCategorySelected: (icon: String, name: String) -> Unit
) {
var openAccountPopup by remember { mutableStateOf(false) }
var openCategoryPopup by remember { mutableStateOf(false) }
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
// Kotak Pilih Akaun (Buka Pop-up)
Column(
modifier = Modifier
.weight(1f)
.clip(RoundedCornerShape(14.dp))
.background(Color(0xFF1C2331))
.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
.clickable { openAccountPopup = true }
.padding(12.dp)
) {
Text("AKAUN / DOMPET", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Spacer(modifier = Modifier.height(4.dp))
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
Text(selectedAccountName.ifBlank { "Pilih Akaun" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
Text("▾", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
// Kotak Pilih Kategori (Buka Pop-up)
Column(
modifier = Modifier
.weight(1f)
.clip(RoundedCornerShape(14.dp))
.background(Color(0xFF1C2331))
.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
.clickable { openCategoryPopup = true }
.padding(12.dp)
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
items(accountNames) { acc ->
val active = acc == selectedAccountName
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(12.dp))
.background(if (active) Color(0xFF0E3326) else Color(0xFF1C2331))
.clickable { onAccountSelected(acc); openAccountPopup = false }
.padding(12.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(10.dp)
) {
ProviderLogoBadge(acc.lowercase(), acc, 32)
Text(acc, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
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
items(categoryItems) { (icon, name) ->
val active = name == selectedCategoryName
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(12.dp))
.background(if (active) Color(0xFF0E3326) else Color(0xFF1C2331))
.clickable { onCategorySelected(icon, name); openCategoryPopup = false }
.padding(12.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(10.dp)
) {
Text(icon, fontSize = 20.sp)
Text(name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
if (active) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
}
},
confirmButton = { TextButton(onClick = { openCategoryPopup = false }) { Text("Tutup", color = Color.Gray) } }
)
}
}
