package com.duitflow.pro.ui.components
import com.duitflow.pro.ui.components.WalletGroupStorage
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.data.model.AccountType
import com.duitflow.pro.data.model.CategoryItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ui.theme.BorderSubtle
import com.duitflow.pro.ui.theme.EmeraldPrimary
import com.duitflow.pro.ui.theme.EmeraldSoft
import com.duitflow.pro.ui.theme.SurfaceDark
import com.duitflow.pro.ui.theme.SurfaceElevated
import com.duitflow.pro.ui.theme.TextMuted
import com.duitflow.pro.ui.theme.TextPrimary
import com.duitflow.pro.ui.theme.TextSecondary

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
        MyBankProvider("cash", "Cash", AccountType.CASH, "RM", "#10B981"),
        MyBankProvider("mae", "MAE", AccountType.CASH, "MAE", "#FFC800", "logo_mae"),
        MyBankProvider("tng", "Touch 'n Go eWallet", AccountType.CASH, "TnG", "#005EB8", "logo_tng"),
        MyBankProvider("shopeepay", "ShopeePay", AccountType.CASH, "SPay", "#EE4D2D", "logo_spay"),
        MyBankProvider("samsung_pay", "Samsung Pay", AccountType.CASH, "SW", "#1428A0", "logo_wallet"),
        MyBankProvider("maybank", "Maybank2u", AccountType.BANK, "MBB", "#FFC800", "logo_mae"),
        MyBankProvider("cimb", "CIMB Bank / OCTO", AccountType.BANK, "CIMB", "#DC2626", "logo_cimb"),
        MyBankProvider("public_bank", "Public Bank", AccountType.BANK, "PBB", "#B91C1C", "logo_pbb"),
        MyBankProvider("rhb", "RHB Bank", AccountType.BANK, "RHB", "#0284C7", "logo_rhb"),
        MyBankProvider("hlb", "Hong Leong Bank", AccountType.BANK, "HLB", "#1D4ED8", "logo_hlb"),
        MyBankProvider("ambank", "AmBank", AccountType.BANK, "AMB", "#EA580C", "logo_ambank"),
        MyBankProvider("bank_islam", "Bank Islam", AccountType.BANK, "BIMB", "#BE123C", "logo_bimb"),
        MyBankProvider("bank_rakyat", "Bank Rakyat", AccountType.BANK, "BR", "#1E40AF", "logo_br"),
        MyBankProvider("bsn", "BSN", AccountType.BANK, "BSN", "#0D9488", "logo_bsn"),
        MyBankProvider("affin", "Affin Bank", AccountType.BANK, "AFFIN", "#2563EB", "logo_affin"),
        MyBankProvider("alliance", "Alliance Bank", AccountType.BANK, "ABMB", "#1E3A8A", "logo_alliance"),
        MyBankProvider("bank_muamalat", "Bank Muamalat", AccountType.BANK, "BMMB", "#6D28D9", "logo_muamalat"),
        MyBankProvider("agrobank", "Agrobank", AccountType.BANK, "AGRO", "#15803D", "logo_agro"),
        MyBankProvider("uob", "UOB Malaysia", AccountType.BANK, "UOB", "#1E3A8A", "logo_uob"),
        MyBankProvider("ocbc", "OCBC Bank", AccountType.BANK, "OCBC", "#DC2626", "logo_ocbc"),
        MyBankProvider("hsbc", "HSBC Malaysia", AccountType.BANK, "HSBC", "#B91C1C", "logo_hsbc"),
        MyBankProvider("scb", "Standard Chartered", AccountType.BANK, "SCB", "#059669", "logo_scb"),
        MyBankProvider("gxbank", "GXBank", AccountType.BANK, "GX", "#7C3AED", "logo_gx"),
        MyBankProvider("aeon_bank", "AEON Bank", AccountType.BANK, "AEON", "#C026D3", "logo_aeon"),
        MyBankProvider("ryt_bank", "Ryt Bank", AccountType.BANK, "RYT", "#0EA5E9", "logo_ryt"),
        MyBankProvider("setel", "Setel", AccountType.CASH, "SETEL", "#0284C7", "logo_setel"),
        MyBankProvider("grabpay", "GrabPay", AccountType.CASH, "GRAB", "#00B14F", "logo_grab"),
        MyBankProvider("boost", "Boost eWallet", AccountType.CASH, "BOOST", "#EF4444", "logo_boost"),
        MyBankProvider("bigpay", "BigPay", AccountType.CASH, "BIG", "#06B6D4", "logo_bigpay"),
        MyBankProvider("google_wallet", "Google Wallet", AccountType.CASH, "GPay", "#3B82F6", "logo_gpay"),
        MyBankProvider("apple_pay", "Apple Pay", AccountType.CASH, "APay", "#334155", "logo_apay"),
        MyBankProvider("atome", "Atome", AccountType.CASH, "ATOME", "#EAB308", "logo_atome"),
        MyBankProvider("wise", "Wise", AccountType.CASH, "WISE", "#9FE870", "logo_wise"),
        MyBankProvider("cc_maybank", "Maybank Credit Card", AccountType.CARD, "MBB CC", "#EAB308", "logo_mae"),
        MyBankProvider("cc_cimb", "CIMB Credit Card", AccountType.CARD, "CIMB CC", "#DC2626", "logo_cimb"),
        MyBankProvider("cc_pbb", "Public Bank Credit Card", AccountType.CARD, "PBB CC", "#B91C1C", "logo_pbb"),
        MyBankProvider("cc_rhb", "RHB Credit Card", AccountType.CARD, "RHB CC", "#0284C7", "logo_rhb"),
        MyBankProvider("cc_hlb", "Hong Leong Credit Card", AccountType.CARD, "HLB CC", "#1D4ED8", "logo_hlb"),
        MyBankProvider("cc_ambank", "AmBank Credit Card", AccountType.CARD, "AMB CC", "#EA580C", "logo_ambank"),
        MyBankProvider("cc_uob", "UOB Credit Card", AccountType.CARD, "UOB CC", "#1E3A8A", "logo_uob"),
        MyBankProvider("cc_hsbc", "HSBC Credit Card", AccountType.CARD, "HSBC CC", "#B91C1C", "logo_hsbc"),
        MyBankProvider("cc_scb", "Standard Chartered CC", AccountType.CARD, "SCB CC", "#059669", "logo_scb"),
        MyBankProvider("cc_aeon", "AEON Credit Card", AccountType.CARD, "AEON CC", "#C026D3", "logo_aeon"),
        MyBankProvider("cc_bimb", "Bank Islam Credit Card", AccountType.CARD, "BIMB CC", "#BE123C", "logo_bimb"),
    )
}

@Composable
fun MalaysiaAccountLogo(name: String, sizeDp: Int = 38) {
    val context = LocalContext.current
    if (name.trim().equals("Cash", ignoreCase = true)) { Box(modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF10B981)), contentAlignment = Alignment.Center) { Text("💵", fontSize = (sizeDp * 0.55).sp) }; return }; val matched = MalaysiaProviders.all.find {
        name.contains(it.name, ignoreCase = true) ||
        (it.id == "tng" && name.contains("tng", ignoreCase = true)) ||
        (it.id == "shopeepay" && name.contains("spay", ignoreCase = true)) ||
        (it.id == "samsung_pay" && name.contains("samsung", ignoreCase = true))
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var chosenId by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val list = MalaysiaProviders.all.filter {
        (filterTab == "ALL" || it.type.name == filterTab) &&
        (search.isBlank() || it.name.contains(search, ignoreCase = true) || it.code.contains(search, ignoreCase = true))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF111622),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF334155))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Tambah Kaedah Bayaran", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    Text("Pilih bank, e-wallet atau kad kredit anda", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = Color(0xFF94A3B8), fontWeight = FontWeight.SemiBold)
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("🔍 Cari bank, e-wallet atau kad...", fontSize = 13.sp, maxLines = 1) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 4 Pil Tab Selesa & Seimbang
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0B0E14))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "ALL" to "Semua",
                    "BANK" to "Bank",
                    "CASH" to "E-Wallet",
                    "CARD" to "Kad Kredit"
                ).forEach { (k, lbl) ->
                    val active = filterTab == k
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) Color(0xFF10B981) else Color.Transparent)
                            .clickable { filterTab = k }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            color = if (active) Color(0xFF042F2E) else Color(0xFFCBD5E1),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            // Grid 2 Kolum Moden dengan Logo Besar
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().height(270.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                gridItems(list) { item ->
                    val active = chosenId == item.id
                    val subTag = when (item.type) {
                        AccountType.BANK -> "Bank"
                        AccountType.CARD -> "Kad Kredit"
                        AccountType.CASH -> "E-Wallet"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) Color(0xFF0E3326) else Color(0xFF182030))
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) Color(0xFF10B981) else Color.White.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                chosenId = item.id
                                name = item.name
                            }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MalaysiaAccountLogo(item.name, 38)
                            if (active) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Color(0xFF10B981)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("✓", color = Color(0xFF042F2E), fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        }
                        Column {
                            Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            Text(subTag, color = Color(0xFF94A3B8), fontSize = 11.sp)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; chosenId = "" },
                label = { Text("Atau tulis nama kaedah bayaran sendiri", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val chosen = MalaysiaProviders.all.find { it.id == chosenId }
                        val fallbackType = when (filterTab) {
                            "BANK" -> AccountType.BANK
                            "CARD" -> AccountType.CARD
                            else -> AccountType.CASH
                        }
                        onSave(name.trim(), chosen?.type ?: fallbackType, initialBalance.toDoubleOrNull() ?: 0.0, chosen?.colorHex ?: "#10B981")
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
            ) {
                Text("✓ Tambah Kaedah Bayaran", color = Color(0xFF042F2E), fontWeight = FontWeight.Black, fontSize = 15.sp)
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
@Composable
fun PopupAccountAndCategoryRow(
    accounts: Array<Account>,
    selectedAccountId: String,
    categories: Array<CategoryItem>,
    selectedCategoryName: String,
    selectedSubcategoryName: String = "",
    onSelectAccount: (Account) -> Unit,
    onSelectCategory: (CategoryItem) -> Unit,
    onSelectSubcategory: (String) -> Unit = {},
    showAccountPicker: Boolean = true,
    totalAmount: Double = 0.0,
    firstPaymentDateLabel: String = "Today",
    installmentMonths: Int? = null,
    installmentFrequency: String = "Monthly",
    onUpdateInstallment: (months: Int?, frequency: String) -> Unit = { _, _ -> },
    currency: String = "RM"
) {
    val context = LocalContext.current
    val accList = accounts.toList()
    val catList = categories.toList()
    var showAccPop by remember { mutableStateOf(false) }
    var showCatPop by remember { mutableStateOf(false) }
    var showSubPop by remember { mutableStateOf(false) }
    var showInstallmentSheet by remember { mutableStateOf(false) }

    val curAcc = accList.find { it.id == selectedAccountId } ?: accList.firstOrNull()
    val curCat = catList.find { it.name == selectedCategoryName } ?: catList.firstOrNull()
    val subList = curCat?.subcategories ?: emptyList()
    val curSub = if (selectedSubcategoryName in subList) selectedSubcategoryName else (subList.firstOrNull() ?: "-")
    val isIncomeCat = curCat?.type == TransactionType.INCOME
    val curCatEmoji = SubcategoryIconResolver.resolveIcon(curCat?.name, "", isIncomeCat, context)
    val curSubEmoji = if (curSub != "-") SubcategoryIconResolver.resolveIcon(curCat?.name, curSub, isIncomeCat, context) else "🏷️"

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (showAccountPicker) {
            // BARIS 1: Payment Method (Kiri) + Butang Installment (Kanan)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .weight(1.35f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1C2331))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .clickable { showAccPop = true }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (curAcc != null) AccountLogoWithCustom(curAcc.name, 28)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PAYMENT METHOD", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(curAcc?.name ?: "Pilih", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                    }
                    Text("▾", color = Color(0xFF10B981), fontWeight = FontWeight.Black)
                }

                // Butang Installment di sebelah Payment Method
                val isInstActive = installmentMonths != null && installmentMonths > 1
                Row(
                    modifier = Modifier
                        .weight(0.95f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isInstActive) Color(0xFF0E3326) else Color(0xFF1C2331))
                        .border(1.dp, if (isInstActive) Color(0xFF10B981) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .clickable { showInstallmentSheet = true }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("INSTALLMENT", color = if (isInstActive) Color(0xFF10B981) else Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isInstActive) "🗓️ 1/$installmentMonths" else "🗓️ Off",
                            color = if (isInstActive) Color(0xFF10B981) else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // BARIS 2: Kategori (Kiri) & Sub-kategori (Kanan)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(SurfaceElevated).border(1.dp, BorderSubtle, RoundedCornerShape(14.dp)).clickable { showCatPop = true }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(curCatEmoji, fontSize = 18.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("KATEGORI", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(curCat?.name ?: "Pilih", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }
                Text("▾", color = EmeraldPrimary, fontWeight = FontWeight.Black)
            }

            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(SurfaceElevated).border(1.dp, BorderSubtle, RoundedCornerShape(14.dp)).clickable { if (subList.isNotEmpty()) showSubPop = true }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(curSubEmoji, fontSize = 18.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("SUB-KATEGORI", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(curSub, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }
                Text("▾", color = EmeraldPrimary, fontWeight = FontWeight.Black)
            }
        }
    }

    // POP-UP "Pay in instalments" (Gaya Gambar 3)
    if (showInstallmentSheet) {
        var tempMonths by remember { mutableIntStateOf(installmentMonths ?: 3) }
        var tempFreq by remember { mutableStateOf(installmentFrequency) }

        AlertDialog(
            onDismissRequest = { showInstallmentSheet = false },
            containerColor = Color(0xFF141923),
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Pay in instalments", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    if (installmentMonths != null) {
                        TextButton(onClick = { onUpdateInstallment(null, tempFreq); showInstallmentSheet = false }) {
                            Text("Turn off", color = Color(0xFFF43F5E), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (totalAmount <= 0.0) {
                        Text("Masukkan jumlah bayaran bulanan (RM) dahulu untuk lihat jumlah keseluruhan.", color = Color(0xFF94A3B8), fontSize = 13.sp)
                    } else {
                        val grandTotal = totalAmount * tempMonths.coerceAtLeast(1)
                        Box(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF1C2331)).padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "$tempMonths × RM${String.format("%.2f", totalAmount)}",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Total Bayar: RM${String.format("%.2f", grandTotal)}",
                                    color = Color(0xFF10B981),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }

                    // Baris "Payments" dengan butang - dan +
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Payments", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF1C2331)).clickable { if (tempMonths > 2) tempMonths-- },
                                contentAlignment = Alignment.Center
) { Text("−", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp) }
Text("$tempMonths", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
Box(
modifier = Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF1C2331)).clickable { if (tempMonths < 60) tempMonths++ },
contentAlignment = Alignment.Center
) { Text("+", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp) }
}
}
// Pil Pilihan Pantas: 3 | 6 | 12 | 24 | 36
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
listOf(3, 6, 12, 24, 36).forEach { m ->
val selected = tempMonths == m
Box(
modifier = Modifier
.weight(1f)
.clip(RoundedCornerShape(12.dp))
.background(if (selected) Color(0xFF1E293B) else Color(0xFF1C2331))
.border(if (selected) 1.5.dp else 0.dp, if (selected) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(12.dp))
.clickable { tempMonths = m }
.padding(vertical = 10.dp),
contentAlignment = Alignment.Center
) {
Text("$m", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}
}
}
// Bahagian "How often"
Text("How often", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
Row(
modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C2331)).padding(4.dp),
horizontalArrangement = Arrangement.spacedBy(4.dp)
) {
listOf("Monthly", "Every 2 weeks", "Weekly").forEach { freq ->
val selected = tempFreq == freq
Box(
modifier = Modifier
.weight(1f)
.clip(RoundedCornerShape(10.dp))
.background(if (selected) Color(0xFF1E293B) else Color.Transparent)
.border(if (selected) 1.dp else 0.dp, if (selected) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(10.dp))
.clickable { tempFreq = freq }
.padding(vertical = 8.dp),
contentAlignment = Alignment.Center
) {
Text(freq, color = if (selected) Color.White else Color(0xFF94A3B8), fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
}
}
}
// Baris "First payment"
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
Text("First payment", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
Text("$firstPaymentDateLabel >", color = Color(0xFF94A3B8), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
}
}
},
confirmButton = {
Button(
onClick = {
onUpdateInstallment(tempMonths, tempFreq)
showInstallmentSheet = false
},
modifier = Modifier.fillMaxWidth(),
shape = RoundedCornerShape(14.dp),
colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8))
) {
Text("Done", color = Color(0xFF041E2E), fontWeight = FontWeight.Black, fontSize = 15.sp)
}
}
)
}
    if (showAccPop) {
        Dialog(
            onDismissRequest = { showAccPop = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(22.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Pilih Payment Method", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(accList) { acc ->
                        val isSel = acc.id == selectedAccountId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) EmeraldSoft else SurfaceElevated)
                                .border(1.dp, if (isSel) EmeraldPrimary.copy(alpha = 0.5f) else BorderSubtle, RoundedCornerShape(14.dp))
                                .clickable { onSelectAccount(acc); showAccPop = false }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AccountLogoWithCustom(acc.name, 34)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(formatMoney(acc.balance, currency), color = TextSecondary, fontSize = 12.sp)
                            }
                            if (isSel) Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showAccPop = false }) {
                        Text("Tutup", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    if (showCatPop) {
        Dialog(
            onDismissRequest = { showCatPop = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(22.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Pilih Kategori", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(catList) { cat ->
                        val isSel = cat.name == selectedCategoryName
                        val isInc = cat.type == TransactionType.INCOME
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) EmeraldSoft else SurfaceElevated)
                                .border(1.dp, if (isSel) EmeraldPrimary.copy(alpha = 0.5f) else BorderSubtle, RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectCategory(cat)
                                    cat.subcategories.firstOrNull()?.let { onSelectSubcategory(it) }
                                    showCatPop = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategorySubcategoryIconBox(
                                category = cat.name,
                                subcategory = "",
                                isIncome = isInc,
                                sizeDp = 38
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                if (cat.subcategories.isNotEmpty()) {
                                    Text("${cat.subcategories.size} subkategori", color = TextSecondary, fontSize = 11.5.sp)
                                }
                            }
                            if (isSel) Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showCatPop = false }) {
                        Text("Tutup", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    if (showSubPop) {
        Dialog(
            onDismissRequest = { showSubPop = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(22.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (curCat != null) "Sub-Kategori • ${curCat.name}" else "Pilih Sub-Kategori",
                    color = TextPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(subList) { sub ->
                        val isSel = sub == curSub
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) EmeraldSoft else SurfaceElevated)
                                .border(1.dp, if (isSel) EmeraldPrimary.copy(alpha = 0.5f) else BorderSubtle, RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectSubcategory(sub)
                                    showSubPop = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategorySubcategoryIconBox(
                                category = curCat?.name,
                                subcategory = sub,
                                isIncome = isIncomeCat,
                                sizeDp = 36
                            )
                            Text(sub, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            if (isSel) Text("✓", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showSubPop = false }) {
                        Text("Tutup", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedMoneyText(
    targetAmount: Double,
    currency: String,
    color: Color,
    fontSizeSp: Int = 24,
    prefix: String = ""
) {
    val animatedVal by androidx.compose.animation.core.animateFloatAsState(
        targetValue = targetAmount.toFloat(),
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 550),
        label = "money_counter"
    )
    Text(
        text = "$prefix${formatMoney(animatedVal.toDouble(), currency)}",
        color = color,
        fontWeight = FontWeight.Black,
        fontSize = fontSizeSp.sp,
        maxLines = 1
    )
}









