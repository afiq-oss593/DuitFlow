package com.duitflow.pro.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.data.model.CategoryItem
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ocr.ReceiptOcrParser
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
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    initial: TransactionItem?,
    accounts: List<Account>,
    categories: List<CategoryItem>,
    currency: String,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (TransactionItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember { mutableStateOf(initial?.type ?: TransactionType.EXPENSE) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amountText by remember {
        mutableStateOf(
            if (initial != null) {
                if (initial.amount % 1.0 == 0.0) initial.amount.toInt().toString() else initial.amount.toString()
            } else ""
        )
    }
    val matchingCategories = categories.filter { it.type == type }
    var selectedCategory by remember(type) {
        mutableStateOf(
            initial?.takeIf { it.type == type }?.category
                ?: matchingCategories.firstOrNull()?.name
                ?: if (type == TransactionType.EXPENSE) "General" else "Salary"
        )
    }
    val currentCategoryObj = matchingCategories.firstOrNull { it.name == selectedCategory }
    var selectedSubcategory by remember(selectedCategory) {
        mutableStateOf(
            initial?.takeIf { it.category == selectedCategory }?.subcategory
                ?: currentCategoryObj?.subcategories?.firstOrNull()
                ?: ""
        )
    }
    var selectedAccountId by remember {
        mutableStateOf(initial?.accountId ?: accounts.firstOrNull()?.id)
    }
    var selectedDate by remember {
        mutableStateOf(
            initial?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: defaultDate
        )
    }
    var selectedIcon by remember(selectedCategory) {
        mutableStateOf(initial?.icon ?: currentCategoryObj?.icon ?: "receipt")
    }
    var showDatePicker by remember { mutableStateOf(false) }

    // On-device Receipt OCR state
    var showCameraScanner by remember { mutableStateOf(false) }
    var isScanningOcr by remember { mutableStateOf(false) }
    var ocrStatusText by remember { mutableStateOf<String?>(null) }
    var ocrIsError by remember { mutableStateOf(false) }

    fun processReceiptUri(uri: Uri) {
        scope.launch {
            isScanningOcr = true
            ocrStatusText = "Reading receipt on-device with ML Kit..."
            ocrIsError = false
            ReceiptOcrParser.scanUri(context, uri)
                .onSuccess { parsed ->
                    var matchedFields = 0
                    if (!parsed.merchant.isNullOrBlank()) {
                        title = parsed.merchant
                        matchedFields++
                    }
                    if (parsed.amount != null && parsed.amount > 0.0) {
                        amountText = if (parsed.amount % 1.0 == 0.0) {
                            parsed.amount.toInt().toString()
                        } else {
                            String.format(java.util.Locale.US, "%.2f", parsed.amount)
                        }
                        matchedFields++
                    }
                    if (parsed.date != null) {
                        selectedDate = parsed.date
                        matchedFields++
                    }
                    type = TransactionType.EXPENSE
                    if (matchedFields == 0) {
                        ocrIsError = true
                        ocrStatusText = "Could not detect amount or merchant. Try a clearer receipt photo."
                    } else {
                        ocrIsError = false
                        ocrStatusText = "Scanned receipt ($matchedFields fields pre-filled). Verify before saving."
                    }
                }
                .onFailure { err ->
                    ocrIsError = true
                    ocrStatusText = "OCR failed: ${err.message}"
                }
            isScanningOcr = false
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showCameraScanner = true
        } else {
            ocrIsError = true
            ocrStatusText = "Camera permission is required to snap a receipt."
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processReceiptUri(uri)
        }
    }

    if (showCameraScanner) {
        CameraReceiptCaptureDialog(
            onDismiss = { showCameraScanner = false },
            onCapturedUri = { uri ->
                showCameraScanner = false
                processReceiptUri(uri)
            },
            onError = { msg ->
                showCameraScanner = false
                ocrIsError = true
                ocrStatusText = msg
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK", color = EmeraldPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel", color = TextMuted) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initial == null) "New Transaction" else "Edit Transaction",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )

            // On-Device Receipt Scanner (CameraX + Gallery Photo Picker + ML Kit OCR)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                    Text("On-Device Receipt Scanner", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    if (isScanningOcr) {
                        Spacer(Modifier.weight(1f))
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = EmeraldPrimary, strokeWidth = 2.dp)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val hasCam = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCam) showCameraScanner = true
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        enabled = !isScanningOcr,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Snap Photo", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isScanningOcr,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery", color = TextPrimary)
                    }
                }
                ocrStatusText?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ocrIsError) RoseExpense else EmeraldPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (ocrIsError) RoseSoft else EmeraldSoft)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Expense / Income Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceElevated)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransactionType.entries.forEach { option ->
                    val selected = type == option
                    val pillColor = if (option == TransactionType.EXPENSE) RoseExpense else EmeraldPrimary
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) pillColor else SurfaceElevated)
                            .clickable { type = option }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.label,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) BackgroundDark else TextSecondary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title / Merchant") },
                placeholder = { Text("e.g. Nasi Lemak, Grab, Salary") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount ($currency)") },
                placeholder = { Text("0.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            // Date selector row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { selectedDate = selectedDate.minusDays(1) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous day", tint = TextSecondary)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                    Text(
                        selectedDate.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")),
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
                IconButton(onClick = { selectedDate = selectedDate.plusDays(1) }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next day", tint = TextSecondary)
                }
            }

            // Account chips
            if (accounts.isNotEmpty()) {
                Text("Account", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { acc ->
                        val isSelected = selectedAccountId == acc.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = EmeraldPrimary
                            )
                        )
                    }
                }
            }

            // Category chips
            Text("Category", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                matchingCategories.forEach { cat ->
                    val isSelected = selectedCategory == cat.name
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedCategory = cat.name
                            selectedSubcategory = cat.subcategories.firstOrNull() ?: ""
                            selectedIcon = cat.icon
                        },
                        leadingIcon = {
                            Icon(IconRegistry.resolve(cat.icon), contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(cat.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldPrimary,
                            selectedLeadingIconColor = EmeraldPrimary
                        )
                    )
                }
            }

            // Subcategory chips
            val subs = currentCategoryObj?.subcategories.orEmpty()
            if (subs.isNotEmpty()) {
                Text("Subcategory", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    subs.forEach { sub ->
                        FilterChip(
                            selected = selectedSubcategory == sub,
                            onClick = { selectedSubcategory = sub },
                            label = { Text(sub) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SurfaceElevated,
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                }
            }

            // Icon selector
            Text("Icon", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconRegistry.allIcons.take(12).forEach { (key, vec) ->
                    val active = selectedIcon == key
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (active) EmeraldPrimary.copy(alpha = 0.2f) else SurfaceElevated)
                            .border(
                                width = 1.dp,
                                color = if (active) EmeraldPrimary else BorderSubtle,
                                shape = CircleShape
                            )
                            .clickable { selectedIcon = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(vec, contentDescription = key, tint = if (active) EmeraldPrimary else TextSecondary, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            val parsedAmount = amountText.toDoubleOrNull()
            val canSave = parsedAmount != null && parsedAmount > 0.0
            Button(
                onClick = {
                    val amt = parsedAmount ?: return@Button
                    val account = accounts.firstOrNull { it.id == selectedAccountId }
                    onSave(
                        TransactionItem(
                            id = initial?.id ?: "",
                            title = title.ifBlank { selectedSubcategory.ifBlank { selectedCategory } },
                            amount = amt,
                            type = type,
                            category = selectedCategory,
                            subcategory = selectedSubcategory,
                            accountId = account?.id,
                            accountName = account?.name ?: "",
                            date = selectedDate.toString(),
                            icon = selectedIcon
                        )
                    )
                    onDismiss()
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (type == TransactionType.EXPENSE) RoseExpense else EmeraldPrimary,
                    contentColor = TextPrimary
                )
            ) {
                Text(
                    text = if (initial == null) "Add ${type.label}" else "Save Changes",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
