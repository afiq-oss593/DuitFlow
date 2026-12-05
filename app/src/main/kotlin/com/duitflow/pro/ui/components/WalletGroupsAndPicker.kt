package com.duitflow.pro.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.AccountType
import com.duitflow.pro.ui.theme.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object WalletGroupStorage {
    private const val PREF = "duitflow_wallet_groups_pref"
    private const val KEY_GROUPS = "custom_groups_json"
    private const val KEY_ACC_META = "account_group_meta_json"

    val defaultGroups = listOf("Cash", "E-Wallets", "Bank Accounts", "Credit Cards")

    fun loadAllGroups(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_GROUPS, null)
        val custom = if (raw.isNullOrBlank()) emptyList() else runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
        return (defaultGroups + custom).distinct()
    }

    fun addGroup(context: Context, name: String): List<String> {
        val clean = name.trim()
        if (clean.isBlank()) return loadAllGroups(context)
        val current = loadAllGroups(context)
        if (current.any { it.equals(clean, ignoreCase = true) }) return current
        val customOnly = (current.filterNot { it in defaultGroups } + clean)
        val arr = JSONArray()
        customOnly.forEach { arr.put(it) }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_GROUPS, arr.toString()).apply()
        return loadAllGroups(context)
    }

    fun deleteCustomGroup(context: Context, name: String): List<String> {
        if (name in defaultGroups) return loadAllGroups(context)
        val remaining = loadAllGroups(context).filterNot { it in defaultGroups || it.equals(name, ignoreCase = true) }
        val arr = JSONArray()
        remaining.forEach { arr.put(it) }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_GROUPS, arr.toString()).apply()
        return loadAllGroups(context)
    }

    fun saveAccountMeta(context: Context, accountName: String, groupName: String, badgeType: String, customLogoPath: String?) {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val obj = runCatching { JSONObject(sp.getString(KEY_ACC_META, "{}") ?: "{}") }.getOrDefault(JSONObject())
        obj.put(accountName.lowercase(), JSONObject().apply {
            put("group", groupName)
            put("badge", badgeType)
            if (!customLogoPath.isNullOrBlank()) put("logoPath", customLogoPath)
        })
        sp.edit().putString(KEY_ACC_META, obj.toString()).apply()
    }

    fun getAccountGroup(context: Context, accountName: String, fallbackType: AccountType): String {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val obj = runCatching { JSONObject(sp.getString(KEY_ACC_META, "{}") ?: "{}") }.getOrDefault(JSONObject())
        val saved = obj.optJSONObject(accountName.lowercase())?.optString("group").orEmpty()
        if (saved.isNotBlank()) return saved
        val low = accountName.lowercase()
        return when {
            low == "cash" -> "Cash"
            fallbackType == AccountType.CARD || low.contains("credit") || low.contains("cc") -> "Credit Cards"
            fallbackType == AccountType.BANK || low.contains("maybank2u") || low.contains("cimb") || low.contains("bank") -> "Bank Accounts"
            else -> "E-Wallets"
        }
    }

    fun getAccountBadge(context: Context, accountName: String, fallbackType: AccountType): String {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val obj = runCatching { JSONObject(sp.getString(KEY_ACC_META, "{}") ?: "{}") }.getOrDefault(JSONObject())
        val saved = obj.optJSONObject(accountName.lowercase())?.optString("badge").orEmpty()
        if (saved.isNotBlank()) return saved
        return if (fallbackType == AccountType.CARD) "Credit" else "Debit"
    }

    fun getCustomLogoPath(context: Context, accountName: String): String? {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val obj = runCatching { JSONObject(sp.getString(KEY_ACC_META, "{}") ?: "{}") }.getOrDefault(JSONObject())
        return obj.optJSONObject(accountName.lowercase())?.optString("logoPath")?.takeIf { it.isNotBlank() }
    }
    fun copyUriToInternalLogo(context: Context, uri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, "custom_logos").apply { mkdirs() }
            val dest = File(dir, "logo_${UUID.randomUUID()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        }.getOrNull()
    }
}

@Composable
fun AccountLogoWithCustom(accountName: String, sizeDp: Int = 40) {
    val context = LocalContext.current
    val customPath = remember(accountName) { WalletGroupStorage.getCustomLogoPath(context, accountName) }
    val customBitmap = remember(customPath) {
        customPath?.let { path ->
            val f = File(path)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        }
    }
    if (customBitmap != null) {
        Image(
            bitmap = customBitmap,
            contentDescription = accountName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(11.dp))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(11.dp))
        )
    } else {
        MalaysiaAccountLogo(name = accountName, sizeDp = sizeDp)
    }
}

// SKRIN 2: Create group (Seperti Gambar 2)
@Composable
fun CreateGroupFullScreen(
    onCancel: () -> Unit,
    onSave: (String) -> Unit
) {
    BackHandler { onCancel() }
    var groupName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(SurfaceDark)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    text = "Create group",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(end = 38.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("GROUP NAME", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    placeholder = { Text("Spendings", color = TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onCancel,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = TextPrimary)
            ) {
                Text("Cancel", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { if (groupName.isNotBlank()) onSave(groupName.trim()) },
enabled = groupName.isNotBlank(),
modifier = Modifier.weight(1f).height(50.dp),
shape = RoundedCornerShape(14.dp),
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
) {
Text("Save", fontWeight = FontWeight.Bold)
}
}
}
}
// SKRIN 3: New Account (Seperti Gambar 3)
@Composable
fun NewAccountFullScreen(
    initialGroup: String,
    allGroups: Array<String>,
    currency: String,
    onCancel: () -> Unit,
    onSave: (name: String, type: AccountType, groupName: String, badgeType: String, colorHex: String, customLogoPath: String?) -> Unit
) {
    var showLogoPicker by remember { mutableStateOf(false) }
    var showQuickDropdown by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf("Debit") }
    var accountName by remember { mutableStateOf("") }
    var selectedProviderName by remember { mutableStateOf("") }
    var selectedColorHex by remember { mutableStateOf("#10B981") }
    var customLogoPath by remember { mutableStateOf<String?>(null) }
    var selectedGroup by remember { mutableStateOf(if (initialGroup in allGroups) initialGroup else (allGroups.firstOrNull() ?: "E-Wallets")) }
    var showGroupDropdown by remember { mutableStateOf(false) }

    if (showLogoPicker) {
        ChooseLogoFullScreen(
            onBack = { showLogoPicker = false },
            onSelectLibrary = { provider ->
                selectedProviderName = provider.name
                selectedColorHex = provider.colorHex
                customLogoPath = null
                accountName = provider.name
                if (provider.name.equals("Cash", ignoreCase = true)) selectedGroup = "Cash"
                else if (provider.type == AccountType.BANK) selectedGroup = "Bank Accounts"
                else if (provider.type == AccountType.CARD) { selectedGroup = "Credit Cards"; selectedType = "Credit" }
                showLogoPicker = false
            },
            onSelectCustomPath = { path ->
                customLogoPath = path
                showLogoPicker = false
            }
        )
        return
    }

    BackHandler { onCancel() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(SurfaceDark)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    text = "New Account",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(end = 38.dp)
                )
            }

            // 1. PILIH TERUS DARI DROPDOWN / LIBRARY LOGO (Auto-isi nama & logo)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("PILIH BANK / E-WALLET / KAD (DROPDOWN)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceDark)
                            .border(1.dp, EmeraldPrimary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable { showQuickDropdown = true }
                            .padding(14.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
if (customLogoPath != null) {
val bmp = remember(customLogoPath) { BitmapFactory.decodeFile(customLogoPath)?.asImageBitmap() }
if (bmp != null) {
Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)))
}
} else if (selectedProviderName.isNotBlank()) {
MalaysiaAccountLogo(selectedProviderName, 34)
} else {
Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(SurfaceElevated), contentAlignment = Alignment.Center) {
Text("🏦", fontSize = 16.sp)
}
}
Column {
Text(
text = if (selectedProviderName.isNotBlank()) selectedProviderName else "Ketik untuk pilih dari senarai",
color = TextPrimary,
fontWeight = FontWeight.Bold,
fontSize = 14.sp
)
Text("Cash, MAE, TnG, ShopeePay, Samsung Pay...", color = TextMuted, fontSize = 11.sp)
}
}
Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = EmeraldPrimary)
}
DropdownMenu(expanded = showQuickDropdown, onDismissRequest = { showQuickDropdown = false }) {
MalaysiaProviders.all.forEach { item ->
DropdownMenuItem(
text = {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
MalaysiaAccountLogo(item.name, 26)
Text(item.name, fontWeight = FontWeight.SemiBold)
}
},
onClick = {
selectedProviderName = item.name
selectedColorHex = item.colorHex
customLogoPath = null
accountName = item.name
if (item.name.equals("Cash", ignoreCase = true)) selectedGroup = "Cash"
else if (item.type == AccountType.BANK) selectedGroup = "Bank Accounts"
else if (item.type == AccountType.CARD) { selectedGroup = "Credit Cards"; selectedType = "Credit" }
else selectedGroup = "E-Wallets"
showQuickDropdown = false
}
)
}
}
}
// Butang buka Grid Library Penuh & Custom Logo Galeri
TextButton(
onClick = { showLogoPicker = true },
contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
) {
Text("🖼️ Lihat semua ikon dalam Library / Upload Logo Custom >", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
}
}
// 2. NAMA AKAUN (Automatik terisi, ubah/tulis hanya jika tiada dalam senarai)
Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
Text("NAMA AKAUN (TULIS JIKA TIADA DALAM SENARAI)", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
OutlinedTextField(
value = accountName,
onValueChange = { accountName = it },
placeholder = { Text("Tulis nama akaun jika custom...", color = TextMuted) },
singleLine = true,
shape = RoundedCornerShape(14.dp),
modifier = Modifier.fillMaxWidth()
)
}
// 3. TYPE: Debit | Credit | Loan
Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
Text("TYPE", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
listOf("Debit" to "🏦", "Credit" to "💳", "Loan" to "🛍️").forEach { (lbl, emo) ->
val active = selectedType == lbl
Row(
modifier = Modifier
.clip(RoundedCornerShape(12.dp))
.background(if (active) EmeraldSoft else SurfaceDark)
.border(1.dp, if (active) EmeraldPrimary else BorderSubtle, RoundedCornerShape(12.dp))
.clickable { selectedType = lbl }
.padding(horizontal = 14.dp, vertical = 9.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
Text(emo, fontSize = 14.sp)
Text(lbl, color = if (active) EmeraldPrimary else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}
}
}
}
// 4. Account group dropdown
Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
Text("Account group", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
Box {
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(14.dp))
.background(SurfaceDark)
.border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
.clickable { showGroupDropdown = true }
.padding(14.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Text(selectedGroup, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = TextSecondary)
}
DropdownMenu(expanded = showGroupDropdown, onDismissRequest = { showGroupDropdown = false }) {
allGroups.forEach { grp ->
DropdownMenuItem(
text = { Text(grp) },
onClick = { selectedGroup = grp; showGroupDropdown = false }
)
}
}
}
}
}
Row(
modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
Button(
onClick = onCancel,
modifier = Modifier.weight(1f).height(50.dp),
shape = RoundedCornerShape(14.dp),
colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = TextPrimary)
) {
Text("Cancel", fontWeight = FontWeight.Bold)
}
Button(
onClick = {
if (accountName.isNotBlank()) {
val accType = when {
selectedType == "Credit" || selectedGroup == "Credit Cards" -> AccountType.CARD
selectedGroup == "Bank Accounts" -> AccountType.BANK
else -> AccountType.CASH
}
onSave(accountName.trim(), accType, selectedGroup, selectedType, selectedColorHex, customLogoPath)
}
},
enabled = accountName.isNotBlank(),
modifier = Modifier.weight(1f).height(50.dp),
shape = RoundedCornerShape(14.dp),
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
) {
Text("Save", fontWeight = FontWeight.Bold)
}
}
}
}// SKRIN 4: Choose logo (Library 3-Kolum + Custom dari Galeri seperti Gambar 4)
@Composable
fun ChooseLogoFullScreen(
onBack: () -> Unit,
onSelectLibrary: (MyBankProvider) -> Unit,
onSelectCustomPath: (String) -> Unit
) {
BackHandler { onBack() }
val context = LocalContext.current
var selectedTab by remember { mutableIntStateOf(0) }
var search by remember { mutableStateOf("") }
val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
if (uri != null) {
val savedPath = WalletGroupStorage.copyUriToInternalLogo(context, uri)
if (savedPath != null) onSelectCustomPath(savedPath)
}
}
val filteredLogos = remember(search) {
MalaysiaProviders.all.filter {
search.isBlank() || it.name.contains(search, ignoreCase = true) || it.code.contains(search, ignoreCase = true)
}
}
Column(
modifier = Modifier
.fillMaxSize()
.background(BackgroundDark)
.padding(horizontal = 16.dp, vertical = 12.dp),
verticalArrangement = Arrangement.spacedBy(12.dp)
) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
IconButton(
onClick = onBack,
modifier = Modifier.size(38.dp).clip(CircleShape).background(SurfaceDark)
) {
Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
}
Text(
text = "Choose logo",
color = TextPrimary,
fontWeight = FontWeight.Bold,
fontSize = 18.sp,
textAlign = TextAlign.Center,
modifier = Modifier.weight(1f).padding(end = 38.dp)
)
}
// Tab Library | Custom
Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
listOf("Library", "Custom").forEachIndexed { idx, title ->
val active = selectedTab == idx
Column(
modifier = Modifier.clickable { selectedTab = idx },
horizontalAlignment = Alignment.CenterHorizontally
) {
Text(
text = title,
color = if (active) Color(0xFF38BDF8) else TextSecondary,
fontWeight = FontWeight.Bold,
fontSize = 15.sp
)
Spacer(Modifier.height(4.dp))
Box(
modifier = Modifier
.width(46.dp)
.height(2.5.dp)
.background(if (active) Color(0xFF38BDF8) else Color.Transparent)
)
}
}
}
if (selectedTab == 0) {
// Grid 3-Kolum Library Logo Malaysia
LazyVerticalGrid(
columns = GridCells.Fixed(3),
modifier = Modifier.weight(1f),
horizontalArrangement = Arrangement.spacedBy(12.dp),
verticalArrangement = Arrangement.spacedBy(16.dp)
) {
items(filteredLogos) { item ->
Column(
modifier = Modifier
.fillMaxWidth()
.clickable { onSelectLibrary(item) }
.padding(vertical = 4.dp),
horizontalAlignment = Alignment.CenterHorizontally,
verticalArrangement = Arrangement.spacedBy(8.dp)
) {
MalaysiaAccountLogo(item.name, 56)
Text(
text = item.name,
color = TextPrimary,
fontSize = 12.sp,
fontWeight = FontWeight.SemiBold,
textAlign = TextAlign.Center,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
}
}
}
// Bar Carian di Bawah (Seperti Gambar 4)
OutlinedTextField(
value = search,
onValueChange = { search = it },
placeholder = { Text("🇲🇾  Search banks & wallets", fontSize = 13.sp) },
singleLine = true,
shape = RoundedCornerShape(16.dp),
modifier = Modifier.fillMaxWidth()
)
} else {
// Tab Custom: Pilih logo daripada Galeri Telefon
Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
DuitCard(containerColor = SurfaceDark) {
Column(
modifier = Modifier.fillMaxWidth().padding(20.dp),
horizontalAlignment = Alignment.CenterHorizontally,
verticalArrangement = Arrangement.spacedBy(12.dp)
) {
Text("🖼️", fontSize = 40.sp)
Text("Upload Custom Logo", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
Text(
text = "Pilih gambar logo bank, e-wallet atau kad daripada galeri telefon anda.",
color = TextSecondary,
fontSize = 13.sp,
textAlign = TextAlign.Center
)
Button(
onClick = { galleryLauncher.launch("image/*") },
shape = RoundedCornerShape(12.dp),
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
) {
Text("Pilih dari Galeri", fontWeight = FontWeight.Bold)
}
}
}
}
}
}
}





