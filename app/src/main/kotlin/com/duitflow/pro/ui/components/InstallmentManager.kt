package com.duitflow.pro.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.ui.theme.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

data class InstallmentPlan(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val walletId: String,
    val walletName: String,
    val monthlyAmount: Double,
    val startDate: String,
    val totalMonths: Int,
    val paidMonths: Int
) {
    val isCompleted: Boolean get() = paidMonths >= totalMonths
    val progressRatio: Float get() = if (totalMonths > 0) (paidMonths.toFloat() / totalMonths.toFloat()).coerceIn(0f, 1f) else 1f
}

object InstallmentStorage {
    private const val PREF_NAME = "duitflow_installments_pref"
    private const val KEY_LIST = "installment_plans_json"

    fun load(context: Context): List<InstallmentPlan> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_LIST, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                InstallmentPlan(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    walletId = o.optString("walletId"),
                    walletName = o.optString("walletName"),
                    monthlyAmount = o.optDouble("monthlyAmount", 0.0),
                    startDate = o.optString("startDate", LocalDate.now().toString()),
                    totalMonths = o.optInt("totalMonths", 3),
                    paidMonths = o.optInt("paidMonths", 0)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, list: List<InstallmentPlan>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("walletId", p.walletId)
                put("walletName", p.walletName)
                put("monthlyAmount", p.monthlyAmount)
                put("startDate", p.startDate)
                put("totalMonths", p.totalMonths)
                put("paidMonths", p.paidMonths)
            })
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putString(KEY_LIST, arr.toString()).apply()
    }
}

@Composable
fun InstallmentsSubTab(
    accounts: Iterable<Account>,
    currency: String,
    onLogInstallmentExpense: (title: String, amount: Double, walletId: String, walletName: String, date: String) -> Unit
) {
    val context = LocalContext.current
    var plans by remember { mutableStateOf(InstallmentStorage.load(context)) }
    var showAddDialog by remember { mutableStateOf(false) }

    fun updatePlans(newList: List<InstallmentPlan>) {
        plans = newList
        InstallmentStorage.save(context, newList)
    }

    if (showAddDialog) {
        AddInstallmentDialog(
            accounts = accounts,
            currency = currency,
            onDismiss = { showAddDialog = false },
            onSave = { newPlan ->
                updatePlans(listOf(newPlan) + plans)
                // Jika bulan sudah dibayar >= 1 semasa mula cipta, rekodkan bayaran pertama terus ke transaksi
                if (newPlan.paidMonths > 0) {
                    onLogInstallmentExpense(
                        "${newPlan.title} (${newPlan.paidMonths}/${newPlan.totalMonths})",
                        newPlan.monthlyAmount,
                        newPlan.walletId,
                        newPlan.walletName,
                        newPlan.startDate
                    )
                }
                showAddDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val activePlans = plans.filter { !it.isCompleted }
            val totalMonthly = activePlans.sumOf { it.monthlyAmount }
            DuitCard(containerColor = SurfaceElevated) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("KOMITMEN ANSURAN BULANAN", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(formatMoney(totalMonthly, currency), style = MaterialTheme.typography.headlineSmall, color = AmberWarning, fontWeight = FontWeight.Black)
                        Text("${activePlans.size} pelan aktif", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Installment", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (plans.isEmpty()) {
            item {
                DuitCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Tiada rekod installment lagi", color = TextPrimary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text("Tekan + Installment untuk rekod SPayLater, Atome atau ansuran barang.", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            items(plans, key = { it.id }) { plan ->
                DuitCard(containerColor = if (plan.isCompleted) SurfaceDark else SurfaceElevated) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MalaysiaAccountLogo(name = plan.walletName, sizeDp = 38)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plan.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(plan.walletName, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (plan.isCompleted) EmeraldSoft else Color(0xFF1E293B))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "🗓️ ${plan.paidMonths}/${plan.totalMonths}",
                                            color = if (plan.isCompleted) EmeraldPrimary else Color(0xFF38BDF8),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text("• ${plan.startDate}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatMoney(plan.monthlyAmount, currency), color = RoseExpense, fontWeight = FontWeight.Bold)
                                Text("/ bulan", color = TextMuted, fontSize = 10.sp)
                            }
                        }

                        LinearProgressIndicator(
progress = { plan.progressRatio },
modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
color = if (plan.isCompleted) EmeraldPrimary else Color(0xFF38BDF8),
trackColor = BackgroundDark,
strokeCap = StrokeCap.Round
)
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
if (plan.isCompleted) {
Text("✓ Habis Bayar (Selesai)", color = EmeraldPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
} else {
val nextMonth = plan.paidMonths + 1
Button(
onClick = {
val updated = plan.copy(paidMonths = nextMonth)
updatePlans(plans.map { if (it.id == plan.id) updated else it })
onLogInstallmentExpense(
"${plan.title} ($nextMonth/${plan.totalMonths})",
plan.monthlyAmount,
plan.walletId,
plan.walletName,
LocalDate.now().toString()
)
},
shape = RoundedCornerShape(10.dp),
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark),
contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
) {
Text("Bayar Bulan ($nextMonth/${plan.totalMonths})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
}
}
IconButton(onClick = { updatePlans(plans.filter { it.id != plan.id }) }) {
Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = TextMuted)
}
}
}
}
}
}
}
}
@Composable
private fun AddInstallmentDialog(
accounts: Iterable<Account>,
currency: String,
onDismiss: () -> Unit,
onSave: (InstallmentPlan) -> Unit
) {
var title by remember { mutableStateOf("") }
var monthlyText by remember { mutableStateOf("") }
var totalMonthsText by remember { mutableStateOf("3") }
var paidMonthsText by remember { mutableStateOf("1") }
var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
val accItems = accounts.toList(); var selectedAcc by remember { mutableStateOf(accItems.firstOrNull()) }
var showWalletDropdown by remember { mutableStateOf(false) }
AlertDialog(
onDismissRequest = onDismiss,
containerColor = SurfaceDark,
title = { Text("Tambah Installment / Ansuran", color = TextPrimary, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
OutlinedTextField(
value = title,
onValueChange = { title = it },
label = { Text("Nama Ansuran (cth: SPayLater, Phone)") },
singleLine = true,
modifier = Modifier.fillMaxWidth()
)
// Pilih Wallet dari senarai dompet sendiri
Box {
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(12.dp))
.background(SurfaceElevated)
.border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
.clickable { showWalletDropdown = true }
.padding(12.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(10.dp)
) {
if (selectedAcc != null) MalaysiaAccountLogo(selectedAcc!!.name, 26)
Column(modifier = Modifier.weight(1f)) {
Text("BAYAR GUNA WALLET", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
Text(selectedAcc?.name ?: "Pilih Wallet", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}
Text("▾", color = EmeraldPrimary, fontWeight = FontWeight.Black)
}
DropdownMenu(expanded = showWalletDropdown, onDismissRequest = { showWalletDropdown = false }) {
accItems.forEach { acc ->
DropdownMenuItem(
text = { Text(acc.name) },
onClick = { selectedAcc = acc; showWalletDropdown = false }
)
}
}
}
OutlinedTextField(
value = monthlyText,
onValueChange = { monthlyText = it },
label = { Text("Bayaran Bulanan ($currency)") },
singleLine = true,
keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
modifier = Modifier.fillMaxWidth()
)
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
OutlinedTextField(
value = totalMonthsText,
onValueChange = { totalMonthsText = it },
label = { Text("Tempoh (Bulan)") },
singleLine = true,
keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
modifier = Modifier.weight(1f)
)
OutlinedTextField(
value = paidMonthsText,
onValueChange = { paidMonthsText = it },
label = { Text("Sudah Dibayar") },
singleLine = true,
keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
modifier = Modifier.weight(1f)
)
}
OutlinedTextField(
value = dateText,
onValueChange = { dateText = it },
label = { Text("Tarikh (YYYY-MM-DD)") },
singleLine = true,
modifier = Modifier.fillMaxWidth()
)
}
},
confirmButton = {
val mAmt = monthlyText.toDoubleOrNull()
val tMonths = totalMonthsText.toIntOrNull() ?: 3
val pMonths = (paidMonthsText.toIntOrNull() ?: 0).coerceIn(0, tMonths)
Button(
enabled = title.isNotBlank() && mAmt != null && mAmt > 0,
onClick = {
onSave(
InstallmentPlan(
title = title.trim(),
walletId = selectedAcc?.id ?: "",
walletName = selectedAcc?.name ?: "Wallet",
monthlyAmount = mAmt!!,
startDate = dateText.trim().ifBlank { LocalDate.now().toString() },
totalMonths = tMonths,
paidMonths = pMonths
)
)
},
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
) { Text("Simpan", fontWeight = FontWeight.Bold) }
},
dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = TextMuted) } }
)
}

