package com.duitflow.pro

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class MalaysiaProvider(
    val id: String,
    val name: String,
    val type: String, // BANK, EWALLET
    val shortCode: String,
    val badgeBgHex: Long,
    val badgeFgHex: Long,
    val drawableName: String? = null,
    val isDefault: Boolean = false
)

object MalaysiaFinanceCatalog {
    val providers = listOf(
        // 4 Akaun Default Sahaja (Tanpa Cash) dengan Gambar Logo Sebenar
        MalaysiaProvider("mae", "MAE", "EWALLET", "MAE", 0xFFFFC800, 0xFF111827, drawableName = "logo_mae", isDefault = true),
        MalaysiaProvider("tng", "Touch 'n Go eWallet", "EWALLET", "TnG", 0xFF005EB8, 0xFFFFFFFF, drawableName = "logo_tng", isDefault = true),
        MalaysiaProvider("shopeepay", "ShopeePay", "EWALLET", "SPay", 0xFFEE4D2D, 0xFFFFFFFF, drawableName = "logo_spay", isDefault = true),
        MalaysiaProvider("samsung_wallet", "Samsung Wallet", "EWALLET", "SW", 0xFF1428A0, 0xFFFFFFFF, drawableName = "logo_wallet", isDefault = true),

        // Semua Bank di Malaysia
        MalaysiaProvider("maybank", "Maybank2u", "BANK", "MBB", 0xFFFFC800, 0xFF111827, drawableName = "logo_mae"),
        MalaysiaProvider("cimb", "CIMB Bank / OCTO", "BANK", "CIMB", 0xFFDC2626, 0xFFFFFFFF, drawableName = "logo_cimb"),
        MalaysiaProvider("public_bank", "Public Bank", "BANK", "PBB", 0xFFB91C1C, 0xFFFFFFFF),
        MalaysiaProvider("rhb", "RHB Bank", "BANK", "RHB", 0xFF0284C7, 0xFFFFFFFF),
        MalaysiaProvider("hlb", "Hong Leong Bank", "BANK", "HLB", 0xFF1D4ED8, 0xFFFFFFFF),
        MalaysiaProvider("ambank", "AmBank", "BANK", "AMB", 0xFFEA580C, 0xFFFFFFFF),
        MalaysiaProvider("bank_islam", "Bank Islam", "BANK", "BIMB", 0xFFBE123C, 0xFFFFFFFF),
        MalaysiaProvider("bank_rakyat", "Bank Rakyat", "BANK", "BR", 0xFF1E40AF, 0xFFFFFFFF),
        MalaysiaProvider("bsn", "BSN (Bank Simpanan Nasional)", "BANK", "BSN", 0xFF0D9488, 0xFFFFFFFF),
        MalaysiaProvider("affin", "Affin Bank", "BANK", "AFFIN", 0xFF2563EB, 0xFFFFFFFF),
        MalaysiaProvider("alliance", "Alliance Bank", "BANK", "ABMB", 0xFF1E3A8A, 0xFFFFFFFF),
        MalaysiaProvider("bank_muamalat", "Bank Muamalat", "BANK", "BMMB", 0xFF6D28D9, 0xFFFFFFFF),
        MalaysiaProvider("agrobank", "Agrobank", "BANK", "AGRO", 0xFF15803D, 0xFFFFFFFF),
        MalaysiaProvider("mbsb", "MBSB Bank", "BANK", "MBSB", 0xFF0369A1, 0xFFFFFFFF),
        MalaysiaProvider("uob", "UOB Malaysia", "BANK", "UOB", 0xFF1E3A8A, 0xFFFFFFFF),
        MalaysiaProvider("ocbc", "OCBC Bank", "BANK", "OCBC", 0xFFDC2626, 0xFFFFFFFF),
        MalaysiaProvider("hsbc", "HSBC Malaysia", "BANK", "HSBC", 0xFFB91C1C, 0xFFFFFFFF),
        MalaysiaProvider("scb", "Standard Chartered", "BANK", "SCB", 0xFF059669, 0xFFFFFFFF),
        MalaysiaProvider("gxbank", "GXBank (Digital Bank)", "BANK", "GX", 0xFF7C3AED, 0xFFFFFFFF),
        MalaysiaProvider("boost_bank", "Boost Bank", "BANK", "BB", 0xFFEF4444, 0xFFFFFFFF),
        MalaysiaProvider("aeon_bank", "AEON Bank", "BANK", "AEON", 0xFFC026D3, 0xFFFFFFFF),
        MalaysiaProvider("ryt_bank", "Ryt Bank", "BANK", "RYT", 0xFF0EA5E9, 0xFFFFFFFF),

        // E-Wallet Lain di Malaysia
        MalaysiaProvider("setel", "Setel", "EWALLET", "SETEL", 0xFF0284C7, 0xFFFFFFFF, drawableName = "logo_setel"),
        MalaysiaProvider("grabpay", "GrabPay", "EWALLET", "GRAB", 0xFF00B14F, 0xFFFFFFFF),
        MalaysiaProvider("boost", "Boost eWallet", "EWALLET", "BOOST", 0xFFEF4444, 0xFFFFFFFF),
        MalaysiaProvider("bigpay", "BigPay", "EWALLET", "BIG", 0xFF06B6D4, 0xFF042F2E),
        MalaysiaProvider("google_wallet", "Google Wallet", "EWALLET", "GPay", 0xFF3B82F6, 0xFFFFFFFF),
        MalaysiaProvider("apple_pay", "Apple Pay", "EWALLET", "APay", 0xFF334155, 0xFFFFFFFF),
        MalaysiaProvider("atome", "Atome", "EWALLET", "ATOME", 0xFFEAB308, 0xFF111827),
        MalaysiaProvider("wise", "Wise", "EWALLET", "WISE", 0xFF9FE870, 0xFF163300)
    )

    val defaultAccounts = providers.filter { it.isDefault }
}

@Composable
fun ProviderLogoBadge(providerId: String, name: String, sizeDp: Int = 40) {
    val context = LocalContext.current
    val matched = MalaysiaFinanceCatalog.providers.find {
        it.id.equals(providerId, ignoreCase = true) ||
        name.contains(it.name, ignoreCase = true) ||
        (it.id == "tng" && name.contains("tng", ignoreCase = true)) ||
        (it.id == "shopeepay" && name.contains("spay", ignoreCase = true)) ||
        (it.id == "samsung_wallet" && name.contains("samsung", ignoreCase = true))
    }

    val resId = remember(matched?.drawableName) {
        matched?.drawableName?.let { dName ->
            context.resources.getIdentifier(dName, "drawable", context.packageName)
        } ?: 0
    }

    if (resId != 0) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
        )
    } else {
        val bg = Color(matched?.badgeBgHex ?: 0xFF10B981)
        val fg = Color(matched?.badgeFgHex ?: 0xFF042F2E)
        val code = matched?.shortCode ?: name.take(3).uppercase()
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = code,
                color = fg,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (code.length >= 4) 10.sp else 12.sp
            )
        }
    }
}

@Composable
fun MalaysiaAccountPickerDialog(
    onDismiss: () -> Unit,
    onSelectAccount: (name: String, type: String, balance: Double, colorHex: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("ALL") }
    var customName by remember { mutableStateOf("") }
    var initialBalance by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf<MalaysiaProvider?>(null) }

    val filtered = MalaysiaFinanceCatalog.providers.filter { p ->
        val matchTab = selectedTab == "ALL" || p.type == selectedTab
        val matchQuery = searchQuery.isBlank() || p.name.contains(searchQuery, ignoreCase = true)
        matchTab && matchQuery
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141923),
        title = { Text("Pilih Bank / E-Wallet Malaysia", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari bank atau e-wallet...", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL" to "Semua", "BANK" to "Bank", "EWALLET" to "E-Wallet").forEach { (key, label) ->
                        FilterChip(
                            selected = selectedTab == key,
                            onClick = { selectedTab = key },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
                LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered) { item ->
val isSelected = selectedProvider?.id == item.id
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(12.dp))
.background(if (isSelected) Color(0xFF0E3326) else Color(0xFF1C2331))
.clickable {
selectedProvider = item
customName = item.name
}
.padding(10.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(10.dp)
) {
ProviderLogoBadge(item.id, item.name, 36)
Column(modifier = Modifier.weight(1f)) {
Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
Text(item.type, color = Color.Gray, fontSize = 10.sp)
}
if (isSelected) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.ExtraBold)
}
}
}
OutlinedTextField(
value = customName,
onValueChange = { customName = it; selectedProvider = null },
label = { Text("Nama Akaun (tulis sendiri jika tiada)", fontSize = 12.sp) },
singleLine = true,
modifier = Modifier.fillMaxWidth()
)
OutlinedTextField(
value = initialBalance,
onValueChange = { initialBalance = it },
label = { Text("Baki Semasa (RM)", fontSize = 12.sp) },
singleLine = true,
modifier = Modifier.fillMaxWidth()
)
}
},
confirmButton = {
Button(
onClick = {
val finalName = customName.trim()
if (finalName.isNotEmpty()) {
val accType = selectedProvider?.type ?: if (selectedTab == "BANK") "BANK" else "EWALLET"
val hexStr = selectedProvider?.let { String.format("#%06X", (0xFFFFFF and it.badgeBgHex.toInt())) } ?: "#10B981"
onSelectAccount(finalName, accType, initialBalance.toDoubleOrNull() ?: 0.0, hexStr)
onDismiss()
}
},
colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
) { Text("Tambah Akaun", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold) }
},
dismissButton = {
TextButton(onClick = onDismiss) { Text("Batal", color = Color.Gray) }
}
)
}
