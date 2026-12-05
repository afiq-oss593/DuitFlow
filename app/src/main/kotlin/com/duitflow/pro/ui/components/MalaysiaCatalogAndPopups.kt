package com.duitflow.pro.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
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
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.data.model.AccountType
import com.duitflow.pro.data.model.CategoryItem

data class MyBankProvider(
    val id: String,
    val name: String,
    val type: AccountType,
    val code: String,
    val colorHex: String,
    val drawableName: String? = null
)

object MalaysiaProviders {
    val all = listOf(
        MyBankProvider("mae", "MAE", AccountType.CASH, "MAE", "#FFC800", "logo_mae"),
        MyBankProvider("tng", "Touch 'n Go eWallet", AccountType.CASH, "TnG", "#005EB8", "logo_tng"),
        MyBankProvider("shopeepay", "ShopeePay", AccountType.CASH, "SPay", "#EE4D2D", "logo_spay"),
        MyBankProvider("samsung_wallet", "Samsung Pay", AccountType.CASH, "SW", "#1428A0", "logo_wallet"),
        MyBankProvider("maybank", "Maybank2u", AccountType.BANK, "MBB", "#FFC800", "logo_mae"),
        MyBankProvider("cimb", "CIMB Bank / OCTO", AccountType.BANK, "CIMB", "#DC2626", "logo_cimb"),
        MyBankProvider("public_bank", "Public Bank", AccountType.BANK, "PBB", "#B91C1C"),
        MyBankProvider("rhb", "RHB Bank", AccountType.BANK, "RHB", "#0284C7"),
        MyBankProvider("hlb", "Hong Leong Bank", AccountType.BANK, "HLB", "#1D4ED8"),
        MyBankProvider("ambank", "AmBank", AccountType.BANK, "AMB", "#EA580C"),
        MyBankProvider("bank_islam", "Bank Islam", AccountType.BANK, "BIMB", "#BE123C"),
        MyBankProvider("bank_rakyat", "Bank Rakyat", AccountType.BANK, "BR", "#1E40AF"),
        MyBankProvider("bsn", "BSN", AccountType.BANK, "BSN", "#0D9488"),
        MyBankProvider("affin", "Affin Bank", AccountType.BANK, "AFFIN", "#2563EB"),
        MyBankProvider("alliance", "Alliance Bank", AccountType.BANK, "ABMB", "#1E3A8A"),
        MyBankProvider("bank_muamalat", "Bank Muamalat", AccountType.BANK, "BMMB", "#6D28D9"),
        MyBankProvider("agrobank", "Agrobank", AccountType.BANK, "AGRO", "#15803D"),
        MyBankProvider("uob", "UOB Malaysia", AccountType.BANK, "UOB", "#1E3A8A"),
        MyBankProvider("ocbc", "OCBC Bank", AccountType.BANK, "OCBC", "#DC2626"),
        MyBankProvider("hsbc", "HSBC Malaysia", AccountType.BANK, "HSBC", "#B91C1C"),
        MyBankProvider("scb", "Standard Chartered", AccountType.BANK, "SCB", "#059669"),
        MyBankProvider("gxbank", "GXBank", AccountType.BANK, "GX", "#7C3AED"),
        MyBankProvider("boost_bank", "Boost Bank", AccountType.BANK, "BB", "#EF4444"),
        MyBankProvider("aeon_bank", "AEON Bank", AccountType.BANK, "AEON", "#C026D3"),
        MyBankProvider("ryt_bank", "Ryt Bank", AccountType.BANK, "RYT", "#0EA5E9"),
        MyBankProvider("setel", "Setel", AccountType.CASH, "SETEL", "#0284C7", "logo_setel"),
        MyBankProvider("grabpay", "GrabPay", AccountType.CASH, "GRAB", "#00B14F"),
        MyBankProvider("boost", "Boost eWallet", AccountType.CASH, "BOOST", "#EF4444"),
        MyBankProvider("bigpay", "BigPay", AccountType.CASH, "BIG", "#06B6D4"),
        MyBankProvider("google_wallet", "Google Wallet", AccountType.CASH, "GPay", "#3B82F6"),
        MyBankProvider("apple_pay", "Apple Pay", AccountType.CASH, "APay", "#334155"),
        MyBankProvider("atome", "Atome", AccountType.CASH, "ATOME", "#EAB308"),
        MyBankProvider("wise", "Wise", AccountType.CASH, "WISE", "#9FE870")
    )
}

@Composable
fun MalaysiaAccountLogo(name: String, sizeDp: Int = 38) {
    val context = LocalContext.current
    val matched = MalaysiaProviders.all.find {
        name.contains(it.name, ignoreCase = true) ||
        (it.id == "tng" && name.contains("tng", ignoreCase = true)) ||
        (it.id == "shopeepay" && name.contains("spay", ignoreCase = true)) ||
        (it.id == "samsung_wallet" && name.contains("samsung", ignoreCase = true))
    }
    val resId = remember(matched?.drawableName) {
        matched?.drawableName?.let { context.resources.getIdentifier(it, "drawable", context.packageName) } ?: 0
    }
    if (resId != 0) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(11.dp)).border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(11.dp))
        )
    } else {
        val bg = parseColorHex(matched?.colorHex ?: "#10B981")
        Box(
            modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(11.dp)).background(bg),
            contentAlignment = Alignment.Center
        ) {
            Text(matched?.code ?: name.take(3).uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
        }
    }
}

@Composable
fun AnimatedAccountAppear(content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) + fadeIn() + scaleIn(initialScale = 0.9f)
    ) {
        content()
    }
}

@Composable
fun MalaysiaAccountSelectorDialog(
    initialName: String = "",
    initialBalance: String = "",
    onDismiss: () -> Unit,
    onSave: (name: String, type: AccountType, balance: Double, colorHex: String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("ALL") }
    var name by remember { mutableStateOf(initialName) }
    var balance by remember { mutableStateOf(initialBalance) }
    var chosenId by remember { mutableStateOf("") }

    val list = MalaysiaProviders.all.filter {
        (filterTab == "ALL" || it.type.name == filterTab) && (search.isBlank() || it.name.contains(search, ignoreCase = true))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141923),
        title = { Text("Pilih Bank / E-Wallet Malaysia", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = search, onValueChange = { search = it }, placeholder = { Text("Cari bank / e-wallet...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL" to "Semua", "BANK" to "Bank", "CASH" to "E-Wallet").forEach { (k, lbl) ->
                        FilterChip(selected = filterTab == k, onClick = { filterTab = k }, label = { Text(lbl, fontSize = 12.sp) })
                    }
                }
                LazyColumn(modifier = Modifier.height(190.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(list) { item ->
                        val active = chosenId == item.id
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (active) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable {
                                chosenId = item.id; name = item.name
                            }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MalaysiaAccountLogo(item.name, 34)
                            Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            if (active) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
                        }
                    }
                }
OutlinedTextField(value = name, onValueChange = { name = it; chosenId = "" }, label = { Text("Nama Akaun (tulis jika tiada)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

}
},
confirmButton = {
Button(onClick = {
if (name.isNotBlank()) {
val chosen = MalaysiaProviders.all.find { it.id == chosenId }
onSave(name.trim(), chosen?.type ?: if (filterTab == "BANK") AccountType.BANK else AccountType.CASH, balance.toDoubleOrNull() ?: 0.0, chosen?.colorHex ?: "#10B981")
}
}, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))) {
Text("Simpan", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
}
},
dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Color.Gray) } }
)
}

@Composable
fun PopupAccountAndCategoryRow(
    accounts: Iterable<Account>,
    selectedAccountId: String,
    categories: Iterable<CategoryItem>,
    selectedCategoryName: String,
    selectedSubcategoryName: String = "",
    onSelectAccount: (Account) -> Unit,
    onSelectCategory: (CategoryItem) -> Unit,
    onSelectSubcategory: (String) -> Unit = {},
    showAccountPicker: Boolean = true,
    showAccountPicker: Boolean = true
) {
    val accList = accounts.toList()
    val catList = categories.toList()
    var showAccPop by remember { mutableStateOf(false) }
    var showCatPop by remember { mutableStateOf(false) }
    var showSubPop by remember { mutableStateOf(false) }

    val curAcc = accList.find { it.id == selectedAccountId } ?: accList.firstOrNull()
    val curCat = catList.find { it.name == selectedCategoryName } ?: catList.firstOrNull()
    val subList = curCat?.subcategories ?: emptyList()
    val curSub = if (selectedSubcategoryName in subList) selectedSubcategoryName else (subList.firstOrNull() ?: "-")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (showAccountPicker) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C2331)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).clickable { showAccPop = true }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (curAcc != null) MalaysiaAccountLogo(curAcc.name, 30)
            Column(modifier = Modifier.weight(1f)) {
                Text("AKAUN / E-WALLET", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(curAcc?.name ?: "Pilih Akaun", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
            }
            Text("▾", color = Color(0xFF10B981), fontWeight = FontWeight.Black, fontSize = 16.sp)
        }

                }
                }
        // BARIS 2: Kategori (Kiri) & Sub-kategori (Kanan)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C2331)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).clickable { showCatPop = true }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("KATEGORI", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(curCat?.name ?: "Pilih", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }
                Text("▾", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
            }

            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C2331)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).clickable { if (subList.isNotEmpty()) showSubPop = true }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("SUB-KATEGORI", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(curSub, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }
                Text("▾", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
            }
        }
    }

    if (showAccPop) {
        AlertDialog(
            onDismissRequest = { showAccPop = false },
            containerColor = Color(0xFF141923),
            title = { Text("Pilih Akaun / E-Wallet", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accList) { acc ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (acc.id == selectedAccountId) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable { onSelectAccount(acc); showAccPop = false }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MalaysiaAccountLogo(acc.name, 32)
                            Text(acc.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (acc.id == selectedAccountId) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAccPop = false }) { Text("Tutup", color = Color.Gray) } }
        )
    }

    if (showCatPop) {
        AlertDialog(
            onDismissRequest = { showCatPop = false },
            containerColor = Color(0xFF141923),
            title = { Text("Pilih Kategori", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(250.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(catList) { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (cat.name == selectedCategoryName) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable {
                                onSelectCategory(cat)
                                cat.subcategories.firstOrNull()?.let { onSelectSubcategory(it) }
                                showCatPop = false
                            }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(cat.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (cat.name == selectedCategoryName) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCatPop = false }) { Text("Tutup", color = Color.Gray) } }
        )
    }

    if (showSubPop) {
        AlertDialog(
            onDismissRequest = { showSubPop = false },
            containerColor = Color(0xFF141923),
            title = { Text("Pilih Sub-Kategori", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subList) { sub ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (sub == curSub) Color(0xFF0E3326) else Color(0xFF1C2331)).clickable {
                                onSelectSubcategory(sub)
showSubPop = false
}.padding(12.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Text(sub, color = Color.White, fontWeight = FontWeight.Bold)
if (sub == curSub) Text("✓", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
}
}
}
},
confirmButton = { TextButton(onClick = { showSubPop = false }) { Text("Tutup", color = Color.Gray) } }
)
}
}




