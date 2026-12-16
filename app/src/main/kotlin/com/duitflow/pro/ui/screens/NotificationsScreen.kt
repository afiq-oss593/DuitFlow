package com.duitflow.pro.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.duitflow.pro.service.DuitFlowNotificationHelper
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.bouncyTap
import com.duitflow.pro.ui.theme.*

@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPerm by remember { mutableStateOf(DuitFlowNotificationHelper.hasNotificationPermission(ctx)) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPerm = granted || DuitFlowNotificationHelper.hasNotificationPermission(ctx)
        if (hasPerm) {
            DuitFlowNotificationHelper.scheduleAllSummaries(ctx)
            feedbackIsError = false
            feedbackMsg = "Izin notifikasi diaktifkan!"
        } else {
            feedbackIsError = true
            feedbackMsg = "Izin belum dibenarkan. Buka tetapan aplikasi jika perlu."
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPerm = DuitFlowNotificationHelper.hasNotificationPermission(ctx)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var autoTrack by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(ctx, DuitFlowNotificationHelper.KEY_AUTOTRACK, true)) }
    var budgetAlert by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(ctx, DuitFlowNotificationHelper.KEY_BUDGET_ALERT, true)) }
    var logReminder by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(ctx, DuitFlowNotificationHelper.KEY_LOG_REMINDER, true)) }
    var billReminder by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(ctx, DuitFlowNotificationHelper.KEY_BILL_REMINDER, true)) }
    var dailySum by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(ctx, DuitFlowNotificationHelper.KEY_DAILY, true)) }
    var weeklySum by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(ctx, DuitFlowNotificationHelper.KEY_WEEKLY, true)) }
    var monthlySum by remember { mutableStateOf(DuitFlowNotificationHelper.isEnabled(ctx, DuitFlowNotificationHelper.KEY_MONTHLY, true)) }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPerm) {
            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        DuitFlowNotificationHelper.scheduleAllSummaries(ctx)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BackgroundDark),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(SurfaceDark)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Column {
                        Text("Notifications", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Black)
                        Text("Penjadualan automatik & amaran pintar", color = TextSecondary, fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (hasPerm) EmeraldSoft else RoseSoft)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (hasPerm) "Aktif" else "Disekat",
                        color = if (hasPerm) EmeraldPrimary else RoseExpense,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            AnimatedVisibility(
                visible = !hasPerm,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                DuitCard(containerColor = SurfaceElevated) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(RoseSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = RoseExpense, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Izin Notifikasi Tidak Aktif", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Aktifkan izin supaya amaran bajet, bil & ringkasan dapat dihantar.", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Button(
                                    onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                                ) {
                                    Text("Benarkan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                        data = Uri.fromParts("package", ctx.packageName, null)
                                    }
                                    runCatching { ctx.startActivity(intent) }.onFailure {
                                        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Tetapan Sistem", color = TextPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        val itemsList = listOf(
            Triple("Auto-Track Bank & E-Wallet", "Pengesahan segera apabila transaksi dikesan secara automatik", autoTrack to { v: Boolean -> autoTrack = v; DuitFlowNotificationHelper.setEnabled(ctx, DuitFlowNotificationHelper.KEY_AUTOTRACK, v) }),
            Triple("Amaran Bajet Harian (80% & 100%)", "Beritahu automatik apabila perbelanjaan hari ini menghampiri atau melebihi had", budgetAlert to { v: Boolean -> budgetAlert = v; DuitFlowNotificationHelper.setEnabled(ctx, DuitFlowNotificationHelper.KEY_BUDGET_ALERT, v) }),
            Triple("Peringatan Log Harian (12:00, 16:00, 22:00)", "Peringatan pintar mengikut status belanja semasa dengan butang + Log pantas", logReminder to { v: Boolean -> logReminder = v; DuitFlowNotificationHelper.setEnabled(ctx, DuitFlowNotificationHelper.KEY_LOG_REMINDER, v) }),
            Triple("Peringatan Bil Komitmen (09:00)", "Amaran automatik sehari sebelum dan pada tarikh bil komitmen bulanan", billReminder to { v: Boolean -> billReminder = v; DuitFlowNotificationHelper.setEnabled(ctx, DuitFlowNotificationHelper.KEY_BILL_REMINDER, v) }),
            Triple("Ringkasan Harian (21:30)", "Jumlah belanja hari ini dan baki had harian setiap malam", dailySum to { v: Boolean -> dailySum = v; DuitFlowNotificationHelper.setEnabled(ctx, DuitFlowNotificationHelper.KEY_DAILY, v) }),
            Triple("Ringkasan Mingguan (Ahad)", "Laporan aliran tunai dan kategori tertinggi setiap Ahad", weeklySum to { v: Boolean -> weeklySum = v; DuitFlowNotificationHelper.setEnabled(ctx, DuitFlowNotificationHelper.KEY_WEEKLY, v) }),
            Triple("Ringkasan Bulanan (Hujung Bulan)", "Rumusan penuh masuk, belanja dan bersih setiap hujung bulan", monthlySum to { v: Boolean -> monthlySum = v; DuitFlowNotificationHelper.setEnabled(ctx, DuitFlowNotificationHelper.KEY_MONTHLY, v) })
        )

        itemsList.forEach { (title, desc, pair) ->
            val (checked, onToggle) = pair
            item {
                DuitCard(containerColor = SurfaceDark, modifier = Modifier.bouncyTap(0.985f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onToggle(!checked) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(desc, color = TextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = checked,
                            onCheckedChange = onToggle,
                            colors = SwitchDefaults.colors(checkedThumbColor = BackgroundDark, checkedTrackColor = EmeraldPrimary)
                        )
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = feedbackMsg != null) {
                feedbackMsg?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (feedbackIsError) RoseSoft else EmeraldSoft)
                            .border(1.dp, if (feedbackIsError) RoseExpense.copy(alpha = 0.4f) else EmeraldPrimary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(msg, color = if (feedbackIsError) RoseExpense else EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    hasPerm = DuitFlowNotificationHelper.hasNotificationPermission(ctx)
                    if (!hasPerm) {
                        feedbackIsError = true
                        feedbackMsg = "Sila benarkan izin notifikasi dahulu."
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        val sent = DuitFlowNotificationHelper.triggerSummaryNow(ctx, forceAll = true)
                        feedbackIsError = !sent
                        feedbackMsg = if (sent) "Notifikasi ujian (Harian, Mingguan & Bulanan) sudah dihantar!" else "Gagal menghantar notifikasi."
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).bouncyTap(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Test Notification", fontWeight = FontWeight.Black, fontSize = 15.sp)
            }
        }
    }
}
