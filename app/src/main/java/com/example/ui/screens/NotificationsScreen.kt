package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.utils.StudyNotifCategory
import com.example.utils.StudyNotificationItem
import com.example.utils.StudyNotificationManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onNavigateToTabName: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    BackHandler(onBack = onBack)

    StudyNotificationManager.ensureInitialized(context)
    val inbox by StudyNotificationManager.inbox.collectAsStateWithLifecycle()
    val prefs by StudyNotificationManager.prefs.collectAsStateWithLifecycle()
    val digest by StudyNotificationManager.digest.collectAsStateWithLifecycle()
    val diagnostics by StudyNotificationManager.diagnostics.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Inbox, 1 = Settings
    var selectedCategory by remember { mutableStateOf<StudyNotifCategory?>(null) }
    var hasPermission by remember { mutableStateOf(StudyNotificationManager.hasNotificationPermission(context)) }
    var ignoringBattery by remember { mutableStateOf(StudyNotificationManager.isIgnoringBatteryOptimizations(context)) }
    val filteredInbox = remember(inbox, selectedCategory) {
        if (selectedCategory == null) inbox else inbox.filter { it.category == selectedCategory }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = StudyNotificationManager.hasNotificationPermission(context)
                ignoringBattery = StudyNotificationManager.isIgnoringBatteryOptimizations(context)
                StudyNotificationManager.refreshDiagnostics(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted || StudyNotificationManager.hasNotificationPermission(context)
        if (hasPermission) {
            StudyNotificationManager.schedulePeriodicReminders(context, forceReschedule = true)
            StudyNotificationManager.refreshDiagnostics(context)
            onNotify("تم تفعيل إشعارات المهام اليومية وإعادة الجدولة بنجاح!")
        } else {
            StudyNotificationManager.refreshDiagnostics(context)
            onNotify("يمكنك تفعيل إذن الإشعارات لاحقاً من إعدادات الهاتف.")
        }
    }

    val unreadCount = inbox.count { !it.isRead }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
        ) {
            // Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                        ),
                    )
                    .padding(horizontal = 10.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("notifications_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "العودة",
                            tint = Color.White,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = Color.White)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إشعارات وتذكيرات المذاكرة",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (unreadCount > 0) "$unreadCount إشعار غير مقروء • تنبيهات يومية ذكية" else "تنبيهات يومية للمهام والجدول والتركيز",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                    if (selectedTab == 0 && unreadCount > 0) {
                        IconButton(
                            onClick = { StudyNotificationManager.markAllRead(context) },
                            modifier = Modifier.testTag("notifications_mark_all_read"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = "تحديد الكل كمقروء",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }

            // Segmented Pill Tabs
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NotifTabPill(
                        label = if (unreadCount > 0) "التنبيهات ($unreadCount)" else "التنبيهات",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f).testTag("notifications_tab_inbox"),
                    )
                    NotifTabPill(
                        label = "إعدادات التذكير",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f).testTag("notifications_tab_settings"),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Permission Warning Banner on Android 13+
                if (!hasPermission) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(
                                        text = "إشعارات الهاتف متوقفة حالياً",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                                Text(
                                    text = "فعّل الإذن ليصلك تذكير المهام اليومية ومواعيد الجدول والعد التنازلي للامتحان حتى عند إغلاق التطبيق.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                StudyNotificationManager.openAppNotificationSettings(context)
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("notifications_enable_permission_button"),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Text("تفعيل الآن", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { StudyNotificationManager.openAppNotificationSettings(context) },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("notifications_system_settings_button"),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Text("إعدادات الهاتف", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Diagnostics Status Banner
                item(key = "notif_diagnostics_card") {
                    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale("ar")) }
                    val allHealthy = hasPermission && diagnostics.channelsEnabled && diagnostics.jobScheduled
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (allHealthy) {
                            Color(0xFF0F766E).copy(alpha = 0.08f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (allHealthy) Color(0xFF0F766E).copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (allHealthy) Icons.Filled.NotificationsActive else Icons.Filled.Alarm,
                                    contentDescription = null,
                                    tint = if (allHealthy) Color(0xFF0F766E) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (allHealthy) "نظام الإشعارات جاهز ونشط" else "فحص حالة الإشعارات في الخلفية",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                DiagPill(
                                    label = if (hasPermission) "الإذن: ✓" else "الإذن: موقوف",
                                    ok = hasPermission,
                                    modifier = Modifier.weight(1f),
                                )
                                DiagPill(
                                    label = if (diagnostics.channelsEnabled) "القنوات: ✓" else "قناة مكتومة",
                                    ok = diagnostics.channelsEnabled,
                                    modifier = Modifier.weight(1f),
                                )
                                DiagPill(
                                    label = if (ignoringBattery) "البطارية: ✓" else "مقيّدة",
                                    ok = ignoringBattery,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            val detailLine = buildString {
                                if (diagnostics.nextPeriodicAtMs > System.currentTimeMillis()) {
                                    append("القادم: ${timeFmt.format(Date(diagnostics.nextPeriodicAtMs))}")
                                } else {
                                    append("الجدول الدوري جاهز")
                                }
                                if (diagnostics.lastSentAtMs > 0L) {
                                    append(" • آخر وصول: ${timeFmt.format(Date(diagnostics.lastSentAtMs))}")
                                }
                            }
                            Text(
                                text = detailLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (diagnostics.disabledChannelNames.isNotEmpty()) {
                                Text(
                                    text = "قنوات مكتومة: ${diagnostics.disabledChannelNames.joinToString("، ")} — افتح إعدادات الهاتف لتفعيلها.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else if (diagnostics.lastFailureReason.isNotBlank()) {
                                Text(
                                    text = "آخر ملاحظة: ${diagnostics.lastFailureReason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        StudyNotificationManager.schedulePeriodicReminders(context, forceReschedule = true)
                                        onNotify("تمت إعادة جدولة كل التذكيرات بنجاح!")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("notifications_reschedule_all_button"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("إعادة جدولة", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            return@Button
                                        }
                                        val ok = StudyNotificationManager.scheduleQuickTestAlarm(context, delaySeconds = 10)
                                        onNotify(
                                            if (ok) "اقفل التطبيق الآن — هيوصلك إشعار الخلفية خلال 10 ثواني!"
                                            else "تعذر جدولة اختبار الخلفية. تحقق من إعدادات الهاتف.",
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .height(48.dp)
                                        .testTag("notifications_quick_bg_test_button"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("اختبر بعد 10 ثواني", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Compact Today Digest Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            DigestStat("${digest.pendingCount}", "متراكم", MaterialTheme.colorScheme.primary)
                            DigestStat("${digest.highPriorityCount}", "أولوية عالية", MaterialTheme.colorScheme.error)
                            DigestStat("${digest.todaySessionsCount}", "حصص اليوم", MaterialTheme.colorScheme.secondary)
                            DigestStat("${digest.examDaysLeft} ي", "للامتحان", MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }

                if (selectedTab == 0) {
                    // Quick Actions Row
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    val sent = StudyNotificationManager.sendTodaySummaryNow(context)
                                    onNotify(
                                        if (sent) "تم إرسال ملخص مهام اليوم في شريط الإشعارات!"
                                        else "تمت إضافة الملخص للقائمة (فعّل إذن الإشعارات ليظهر في شريط الهاتف).",
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("notifications_send_summary_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ملخص مهام اليوم", maxLines = 1)
                            }
                            if (inbox.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { StudyNotificationManager.clearInbox(context) },
                                    modifier = Modifier.height(48.dp).testTag("notifications_clear_inbox_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مسح الكل")
                                }
                            }
                        }
                    }

                    // Schedule Summary Chip
                    item {
                        val evening12 = if (prefs.eveningHour > 12) "${prefs.eveningHour - 12}:00 م" else "${prefs.eveningHour}:00"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Filled.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = buildString {
                                        append("الجدولة النشطة: ")
                                        val parts = mutableListOf<String>()
                                        if (prefs.dailyEnabled) parts += "صباحاً ${prefs.morningHour}:00 ص"
                                        if (prefs.eveningEnabled) parts += "مساءً $evening12"
                                        if (prefs.dhikrEnabled || prefs.motivationEnabled) {
                                            val everyLabel = when (prefs.periodicIntervalMinutes) {
                                                30 -> "كل 30 د"
                                                60 -> "كل ساعة"
                                                120 -> "كل ساعتين"
                                                180 -> "كل 3 ساعات"
                                                else -> "كل ${prefs.periodicIntervalMinutes} د"
                                            }
                                            parts += "أذكار وتحفيز ($everyLabel)"
                                        }
                                        append(if (parts.isEmpty()) "التذكير التلقائي متوقف" else parts.joinToString(" • "))
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }

                    // Category Filter Chips
                    if (inbox.isNotEmpty()) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { selectedCategory = null },
                                        label = { Text("الكل (${inbox.size})", style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                                items(StudyNotifCategory.entries) { cat ->
                                    val count = inbox.count { it.category == cat }
                                    if (count > 0) {
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                            label = { Text("${cat.labelAr} ($count)", style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredInbox.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Notifications,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Text(
                                        text = if (selectedCategory == null) "لا توجد إشعارات حالياً" else "لا توجد إشعارات في هذا التصنيف",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "اضغط «ملخص مهام اليوم» أو فعّل التذكيرات التلقائية من تبويب «إعدادات التذكير».",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredInbox, key = { it.id }) { item ->
                            NotificationInboxCard(
                                item = item,
                                onClick = {
                                    StudyNotificationManager.markRead(context, item.id)
                                    onNavigateToTabName(item.targetTabName)
                                },
                                onDelete = {
                                    StudyNotificationManager.removeItem(context, item.id)
                                },
                            )
                        }
                    }
                } else {
                    // Settings Tab
                    if (!hasPermission || !ignoringBattery) {
                        item(key = "bg_reliability_card") {
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "ضمان وصول الإشعارات والمؤقت في الخلفية",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "لو كانت الإشعارات أو المؤقت بتتأخر وأنت قافل التطبيق، فعّل الإذن واستثنِ التطبيق من قيود البطارية في الهاتف.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (!hasPermission) {
                                            Button(
                                                onClick = {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        StudyNotificationManager.openAppNotificationSettings(context)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).height(48.dp).testTag("notifications_grant_perm_button"),
                                                shape = RoundedCornerShape(14.dp),
                                            ) {
                                                Text("تفعيل الإشعارات", maxLines = 1, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (!ignoringBattery) {
                                            OutlinedButton(
                                                onClick = { StudyNotificationManager.openBatteryOptimizationSettings(context) },
                                                modifier = Modifier.weight(1f).height(48.dp).testTag("notifications_battery_opt_button"),
                                                shape = RoundedCornerShape(14.dp),
                                            ) {
                                                Text("إلغاء قيود البطارية", maxLines = 1, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.2.dp, Color(0xFF0F766E).copy(alpha = 0.4f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF0F766E).copy(alpha = 0.14f),
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color(0xFF0F766E),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "أذكار وصلِّ على النبي ﷺ وتحفيز",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "تعمل باستمرار في الخلفية حتى عند إغلاق التطبيق",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF0F766E),
                                        )
                                    }
                                }
                                NotifToggleRow(
                                    icon = Icons.Filled.AutoAwesome,
                                    title = "أذكار وصلاة على النبي ﷺ",
                                    subtitle = "رسائل متنوعة من الأذكار وأدعية المذاكرة والصلاة على الحبيب ﷺ",
                                    checked = prefs.dhikrEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(dhikrEnabled = enabled) }
                                    },
                                )
                                NotifToggleRow(
                                    icon = Icons.Filled.Lightbulb,
                                    title = "رسائل تحفيزية متنوعة",
                                    subtitle = "تشجيع مستمر لبداية الجلسة وتصفية المتراكم وتحقيق هدفك",
                                    checked = prefs.motivationEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(motivationEnabled = enabled) }
                                    },
                                )
                                if (prefs.dhikrEnabled || prefs.motivationEnabled) {
                                    Text(
                                        text = "معدل الإرسال الدوري:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(
                                            listOf(
                                                30 to "كل 30 د",
                                                60 to "كل ساعة",
                                                120 to "كل ساعتين",
                                                180 to "كل 3 ساعات",
                                            ),
                                        ) { (mins, label) ->
                                            FilterChip(
                                                selected = prefs.periodicIntervalMinutes == mins,
                                                onClick = {
                                                    StudyNotificationManager.updatePrefs(context) {
                                                        it.copy(periodicIntervalMinutes = mins)
                                                    }
                                                },
                                                label = { Text(label) },
                                            )
                                        }
                                    }
                                    NotifToggleRow(
                                        icon = Icons.Filled.NightsStay,
                                        title = "وضع الهدوء ليلاً (12 ص – 6 ص)",
                                        subtitle = "إيقاف الإشعارات الدورية أثناء النوم تلقائياً",
                                        checked = prefs.quietHoursEnabled,
                                        onCheckedChange = { enabled ->
                                            StudyNotificationManager.updatePrefs(context) { it.copy(quietHoursEnabled = enabled) }
                                        },
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                return@OutlinedButton
                                            }
                                            val ok = StudyNotificationManager.sendDhikrOrMotivationNow(context)
                                            onNotify(
                                                if (ok) "تم إرسال تذكير الآن في شريط الإشعارات!"
                                                else "تمت إضافة التذكير للقائمة (فعّل إذن الإشعارات).",
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("جرّب إشعار أذكار / تحفيز الآن", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "تذكيرات المذاكرة اليومية",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                NotifToggleRow(
                                    icon = Icons.Filled.WbSunny,
                                    title = "تذكير الصباح بالمهام اليومية",
                                    subtitle = "ملخص الدروس المتراكمة وحصص اليوم",
                                    checked = prefs.dailyEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(dailyEnabled = enabled) }
                                    },
                                )
                                if (prefs.dailyEnabled) {
                                    Text("وقت تذكير الصباح:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(listOf(6, 7, 8, 9, 10)) { hour ->
                                            FilterChip(
                                                selected = prefs.morningHour == hour,
                                                onClick = { StudyNotificationManager.updatePrefs(context) { it.copy(morningHour = hour) } },
                                                label = { Text("$hour:00 ص") },
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider()
                                NotifToggleRow(
                                    icon = Icons.Filled.NightsStay,
                                    title = "مراجعة المساء وتنبيه الهدف اليومي",
                                    subtitle = "تذكير بالدقائق المتبقية لتحقيق هدفك اليومي",
                                    checked = prefs.eveningEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(eveningEnabled = enabled) }
                                    },
                                )
                                if (prefs.eveningEnabled) {
                                    Text("وقت مراجعة المساء:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(listOf(18, 19, 20, 21, 22)) { hour ->
                                            val h12 = hour - 12
                                            FilterChip(
                                                selected = prefs.eveningHour == hour,
                                                onClick = { StudyNotificationManager.updatePrefs(context) { it.copy(eveningHour = hour) } },
                                                label = { Text("$h12:00 م") },
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider()
                                NotifToggleRow(
                                    icon = Icons.Filled.Assignment,
                                    title = "تنبيه الدروس ذات الأولوية العالية",
                                    subtitle = "يركّز على أهم دروس المتراكم التي يجب إنهاؤها",
                                    checked = prefs.backlogEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(backlogEnabled = enabled) }
                                    },
                                )
                                NotifToggleRow(
                                    icon = Icons.Filled.Schedule,
                                    title = "تذكير حصص الجدول الدراسي",
                                    subtitle = "ينبهك بعدد الحصص المجدولة يومياً",
                                    checked = prefs.scheduleEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(scheduleEnabled = enabled) }
                                    },
                                )
                                NotifToggleRow(
                                    icon = Icons.Filled.LocalFireDepartment,
                                    title = "حماية سلسلة المذاكرة (Streak)",
                                    subtitle = "ينبهك مساءً للحفاظ على أيام الاستمرار",
                                    checked = prefs.streakEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(streakEnabled = enabled) }
                                    },
                                )
                                NotifToggleRow(
                                    icon = Icons.Filled.School,
                                    title = "العد التنازلي للامتحان",
                                    subtitle = "تنبيه خاص عند 100 و60 و30 و14 و7 و3 ويوم واحد",
                                    checked = prefs.examCountdownEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(examCountdownEnabled = enabled) }
                                    },
                                )
                                NotifToggleRow(
                                    icon = Icons.Filled.Timer,
                                    title = "إشعار انتهاء جلسة التركيز",
                                    subtitle = "يُنبّهك عند اكتمال مؤقت بومودورو",
                                    checked = prefs.focusCompleteEnabled,
                                    onCheckedChange = { enabled ->
                                        StudyNotificationManager.updatePrefs(context) { it.copy(focusCompleteEnabled = enabled) }
                                    },
                                )
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    return@Button
                                }
                                val ok = StudyNotificationManager.sendTestNotification(context)
                                onNotify(
                                    if (ok) "تم إرسال إشعار تجريبي إلى شريط الهاتف!"
                                    else "تحقق من تفعيل الإشعارات في إعدادات النظام.",
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("notifications_send_test_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إرسال إشعار تجريبي الآن", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagPill(
    label: String,
    ok: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (ok) Color(0xFF0F766E).copy(alpha = 0.14f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
    val fg = if (ok) Color(0xFF0F766E) else MaterialTheme.colorScheme.onErrorContainer
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun NotifTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DigestStat(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NotificationInboxCard(
    item: StudyNotificationItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val (icon, tint) = when (item.category) {
        StudyNotifCategory.DHIKR -> Icons.Filled.AutoAwesome to Color(0xFF0F766E)
        StudyNotifCategory.MOTIVATION -> Icons.Filled.Lightbulb to Color(0xFFD97706)
        StudyNotifCategory.TASK -> Icons.Filled.Assignment to MaterialTheme.colorScheme.primary
        StudyNotifCategory.SCHEDULE -> Icons.Filled.Event to MaterialTheme.colorScheme.secondary
        StudyNotifCategory.EXAM -> Icons.Filled.School to MaterialTheme.colorScheme.error
        StudyNotifCategory.FOCUS -> Icons.Filled.Timer to Color(0xFF7C3AED)
        StudyNotifCategory.STREAK -> Icons.Filled.LocalFireDepartment to Color(0xFFEA580C)
        StudyNotifCategory.SYSTEM -> Icons.Filled.NotificationsActive to Color(0xFF0F766E)
    }
    val timeLabel = remember(item.timestampMs) {
        SimpleDateFormat("dd/MM • hh:mm a", Locale("ar")).format(Date(item.timestampMs))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (item.isRead) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        },
        border = BorderStroke(
            width = if (item.isRead) 0.8.dp else 1.2.dp,
            color = if (item.isRead) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = tint.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!item.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${item.category.labelAr} • $timeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                    Text(
                        text = "فتح",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "حذف الإشعار",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun NotifToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
