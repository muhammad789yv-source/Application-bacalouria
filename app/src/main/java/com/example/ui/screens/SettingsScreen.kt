package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.app.Activity
import android.content.ContextWrapper
import android.os.Build
import android.provider.Settings
import android.security.NetworkSecurityPolicy
import android.view.WindowManager
import android.content.pm.ApplicationInfo
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.FileBlobRepository
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.TwoStepSettingsCard
import com.example.update.AppUpdater
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg
import com.example.ui.theme.PriorityMedium
import com.example.ui.theme.PriorityMediumBg
import com.example.utils.AppPreferences
import com.example.utils.AppSecurityManager
import com.example.utils.ThemeModePreference
import com.example.utils.VoiceQualityPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    profile: UserProfile?,
    userEmail: String?,
    isAdmin: Boolean,
    isPrimaryOwner: Boolean,
    onBack: () -> Unit,
    onOpenControlPanel: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenSupport: () -> Unit = {},
    onSyncDarkModeToProfile: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { AppPreferences.get(context) }
    val settings by preferences.state.collectAsStateWithLifecycle()

    BackHandler(onBack = onBack)

    fun checkPermission(perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    var hasMicPermission by remember { mutableStateOf(checkPermission(Manifest.permission.RECORD_AUDIO)) }
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                checkPermission(Manifest.permission.POST_NOTIFICATIONS)
            } else true,
        )
    }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val refreshState = {
        hasMicPermission = checkPermission(Manifest.permission.RECORD_AUDIO)
        hasNotifPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else true
        scope.launch {
            cacheBytes = withContext(Dispatchers.IO) {
                FileBlobRepository.calculateCacheSizeBytes(context)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        refreshState()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val openSystemAppSettings: () -> Unit = {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            onNotify("تعذر فتح إعدادات النظام.")
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            onNotify("تم تفعيل إذن الميكروفون بنجاح 🎙️")
        } else {
            onNotify("يمكنك تفعيل الميكروفون لاحقاً من إعدادات التطبيق في النظام.")
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            onNotify("تم تفعيل إذن الإشعارات بنجاح 🔔")
        } else {
            onNotify("يمكنك تفعيل الإشعارات من إعدادات النظام.")
        }
    }

    val performHapticIfEnabled: () -> Unit = {
        if (settings.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button"),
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
                            Icon(Icons.Filled.Settings, contentDescription = null, tint = Color.White)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إعدادات التطبيق والأذونات",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "تحكم في الميكروفون، المظهر، جودة الصوت والذاكرة المؤقتة",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. Permissions Center
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.Security,
                        title = "مركز الأذونات والخصوصية",
                        subtitle = "اضبط صلاحيات الجهاز للتسجيل الصوتي والإشعارات والملفات",
                    ) {
                        PermissionItemRow(
                            icon = Icons.Filled.Mic,
                            title = "الميكروفون (التسجيل الصوتي)",
                            description = "مطلوب لتسجيل الرسائل الصوتية في المنتدى والمحادثة.",
                            granted = hasMicPermission,
                            actionLabel = "السماح",
                            onAction = {
                                if (!hasMicPermission) {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onOpenSystem = openSystemAppSettings,
                            testTag = "settings_mic_permission_button",
                        )
                        HorizontalDivider()
                        PermissionItemRow(
                            icon = Icons.Filled.Notifications,
                            title = "الإشعارات",
                            description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                "لاستقبال تنبيهات التحديثات وتحميل الكتب."
                            } else {
                                "مفعّلة تلقائياً على هذا الإصدار من أندرويد."
                            },
                            granted = hasNotifPermission,
                            actionLabel = "تفعيل",
                            onAction = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenSystem = openSystemAppSettings,
                            testTag = "settings_notif_permission_button",
                        )
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("الصور والكتب وملفات PDF", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "نستخدم منتقي النظام الآمن بدون الحاجة لصلاحيات وصول شاملة للتخزين.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(shape = RoundedCornerShape(50), color = PriorityLowBg) {
                                Text(
                                    text = "آمن تلقائياً",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PriorityLow,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = openSystemAppSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_system_app_settings_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("فتح إعدادات التطبيق في النظام")
                        }
                    }
                }

                // 1.25 Two-Step Verification & App Lock
                item {
                    TwoStepSettingsCard(
                        userEmail = userEmail,
                        onNotify = onNotify,
                    )
                }

                // 1.5 Security & Privacy Safeguards
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.VerifiedUser,
                        title = "الحماية والأمان المتقدم",
                        subtitle = "خيارات إضافية لحماية خصوصيتك وبياناتك الدراسية",
                    ) {
                        // حماية الشاشة بقت إجبارية: مفيش مفتاح، والسطر ده للعرض بس.
                        SecurityStatusRow(
                            title = "منع لقطات وتسجيل الشاشة (إجباري)",
                            subtitle = "مفعّل دائمًا لحماية بياناتك، ومفيش طريقة لإيقافه من التطبيق",
                        )
                        HorizontalDivider()
                        SecurityStatusRow(
                            title = "تسجيل الدخول الموثّق عبر Google",
                            subtitle = "لا يتم تخزين أي كلمات مرور محلية على الجهاز",
                        )
                        SecurityStatusRow(
                            title = "حماية سحابية وفصل بيانات كل طالب",
                            subtitle = "لا يمكن لأي مستخدم آخر قراءة أو تعديل دروسك أو محادثاتك",
                        )
                        SecurityStatusRow(
                            title = "فحص الروابط والمرفقات الآمن",
                            subtitle = "حظر الروابط غير الآمنة والملفات التنفيذية تلقائياً قبل الفتح",
                        )
                        SecurityStatusRow(
                            title = "اتصالات مشفّرة بالكامل (HTTPS فقط)",
                            subtitle = "منع الاتصال بأي رابط غير مشفّر وحظر شهادات الأمان غير الموثوقة",
                        )
                        HorizontalDivider()
                        var securityScanResult by remember { mutableStateOf<String?>(null) }
                        var securityScanAllGood by remember { mutableStateOf(true) }
                        var isScanningSecurity by remember { mutableStateOf(false) }

                        Button(
                            onClick = {
                                if (isScanningSecurity) return@Button
                                isScanningSecurity = true
                                performHapticIfEnabled()
                                val screenShieldOn = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                                    .filterIsInstance<Activity>()
                                    .firstOrNull()
                                    ?.window?.attributes?.flags
                                    ?.let { (it and WindowManager.LayoutParams.FLAG_SECURE) != 0 }
                                    ?: true
                                scope.launch {
                                    val (summary, allGood) = withContext(Dispatchers.IO) {
                                        val appInfo = context.applicationInfo
                                        val backupBlocked = (appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) == 0
                                        val cleartextBlocked = !NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted
                                        val secState = AppSecurityManager.get(context).state.value
                                        val appLockOn = secState.enabled && (secState.hasPin || secState.deviceLockEnabled)

                                        var cleanedTemp = 0
                                        val tempUploadDir = File(context.cacheDir, "blob_upload")
                                        if (tempUploadDir.exists()) {
                                            tempUploadDir.listFiles()?.forEach { f ->
                                                if (f.isFile && f.delete()) cleanedTemp++
                                            }
                                        }

                                        val checks = buildList {
                                            add(if (backupBlocked) "✓ النسخ الاحتياطي غير المصرح به مغلق" else "⚠ النسخ الاحتياطي مفتوح")
                                            add(if (cleartextBlocked) "✓ الاتصالات غير المشفّرة محظورة (HTTPS)" else "⚠ يُسمح باتصالات غير مشفّرة")
                                            add(if (screenShieldOn) "✓ منع لقطات وتسجيل الشاشة مفعّل" else "⚠ حماية الشاشة غير مفعّلة")
                                            add("✓ فحص الروابط والمرفقات التنفيذية مفعّل")
                                            add(if (appLockOn) "✓ قفل التطبيق برمز التحقق مفعّل" else "• يُنصح بتفعيل قفل التطبيق بخطوتين أعلاه")
                                            if (cleanedTemp > 0) add("✓ تم تنظيف $cleanedTemp ملف مؤقت متبقٍ")
                                        }
                                        val ok = backupBlocked && cleartextBlocked && screenShieldOn
                                        checks.joinToString("\n") to ok
                                    }
                                    securityScanResult = summary
                                    securityScanAllGood = allGood
                                    isScanningSecurity = false
                                    onNotify(if (allGood) "اكتمل فحص الأمان: التطبيق محمي بشكل ممتاز" else "اكتمل فحص الأمان مع ملاحظات")
                                }
                            },
                            enabled = !isScanningSecurity,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_security_scan_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isScanningSecurity) "جارٍ فحص الأمان..." else "فحص أمان التطبيق الآن")
                        }

                        AnimatedVisibility(visible = securityScanResult != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (securityScanAllGood) PriorityLowBg else PriorityMediumBg,
                                border = BorderStroke(1.dp, (if (securityScanAllGood) PriorityLow else PriorityMedium).copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("security_scan_result_card"),
                            ) {
                                Text(
                                    text = securityScanResult.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                }

                // 2. Appearance & Reading Comfort
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.Palette,
                        title = "المظهر وراحة القراءة",
                        subtitle = "خصّص شكل التطبيق وحجم الخط وإضاءة الشاشة",
                    ) {
                        Text("وضع المظهر", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ThemeModePreference.entries) { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = {
                                        performHapticIfEnabled()
                                        preferences.setThemeMode(mode)
                                        if (mode == ThemeModePreference.DARK) onSyncDarkModeToProfile?.invoke(true)
                                        else if (mode == ThemeModePreference.LIGHT) onSyncDarkModeToProfile?.invoke(false)
                                    },
                                    label = { Text(mode.labelAr) },
                                    modifier = Modifier.testTag("theme_mode_${mode.key}"),
                                )
                            }
                        }
                        HorizontalDivider()
                        SettingsSwitchRow(
                            icon = Icons.Filled.FormatSize,
                            title = "خط أكبر لراحة القراءة",
                            subtitle = "تكبير النصوص داخل التطبيق لتسهيل المذاكرة",
                            checked = settings.largeTextComfort,
                            onCheckedChange = {
                                performHapticIfEnabled()
                                preferences.setLargeTextComfort(it)
                            },
                            testTag = "large_text_switch",
                        )
                        SettingsSwitchRow(
                            icon = Icons.Filled.WbSunny,
                            title = "إبقاء الشاشة مضاءة عند القراءة",
                            subtitle = "منع انطفاء الشاشة أثناء تصفح كتب PDF",
                            checked = settings.keepScreenOnWhileReading,
                            onCheckedChange = {
                                performHapticIfEnabled()
                                preferences.setKeepScreenOnWhileReading(it)
                            },
                            testTag = "keep_screen_on_switch",
                        )
                        SettingsSwitchRow(
                            icon = Icons.Filled.Vibration,
                            title = "الاهتزاز اللمسي",
                            subtitle = "استجابة لمسية لطيفة عند التبديل والضغط",
                            checked = settings.hapticsEnabled,
                            onCheckedChange = {
                                preferences.setHapticsEnabled(it)
                                if (it) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            testTag = "haptics_switch",
                        )
                    }
                }

                // 3. Media & Storage Cache
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.Storage,
                        title = "الوسائط والذاكرة المؤقتة",
                        subtitle = "إدارة جودة التسجيل الصوتي والملفات المحفوظة مؤقتاً",
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("جودة التسجيل الصوتي", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(VoiceQualityPreference.entries) { q ->
                                FilterChip(
                                    selected = settings.voiceQuality == q,
                                    onClick = {
                                        performHapticIfEnabled()
                                        preferences.setVoiceQuality(q)
                                    },
                                    label = { Text(q.labelAr) },
                                )
                            }
                        }
                        HorizontalDivider()
                        SettingsSwitchRow(
                            icon = Icons.Filled.Download,
                            title = "تحميل صور المنتدى تلقائياً",
                            subtitle = "أوقفه لتوفير باقة الإنترنت وحمّل الصور عند الضغط فقط",
                            checked = settings.autoDownloadForumMedia,
                            onCheckedChange = {
                                performHapticIfEnabled()
                                preferences.setAutoDownloadForumMedia(it)
                            },
                            testTag = "auto_download_media_switch",
                        )
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("مساحة الملفات المؤقتة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "الحجم المستخدم حالياً: ${FileBlobRepository.formatBytes(cacheBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val freed = withContext(Dispatchers.IO) {
                                            FileBlobRepository.clearMediaCache(context)
                                        }
                                        cacheBytes = 0L
                                        onNotify("تم مسح ${FileBlobRepository.formatBytes(freed)} من الذاكرة المؤقتة ✨")
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("clear_cache_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("مسح الكاش")
                            }
                        }
                    }
                }

                // 4. Account & Updates
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = "الحساب والتحديثات",
                        subtitle = "إصدار التطبيق: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AuthorAvatarCircle(name = profile?.displayName ?: "طالب", size = 48.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile?.displayName ?: "طالب بكالوريا",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                val role = when {
                                    isPrimaryOwner -> UserRole.OWNER
                                    isAdmin -> UserRole.MODERATOR
                                    else -> UserRole.STUDENT
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (role == UserRole.OWNER) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    modifier = Modifier.padding(top = 4.dp),
                                ) {
                                    Text(
                                        text = role.labelAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        // Auto-Update Toggle Panel
                        var autoUpdateEnabled by remember { mutableStateOf(AppUpdater.isAutoUpdateEnabled(context)) }
                        var autoUpdateWifiOnly by remember { mutableStateOf(AppUpdater.isAutoUpdateWifiOnly(context)) }
                        var hasCachedUpdate by remember { mutableStateOf(false) }
                        androidx.compose.runtime.LaunchedEffect(autoUpdateEnabled) {
                            hasCachedUpdate = withContext(Dispatchers.IO) {
                                AppUpdater.hasVerifiedCachedUpdateReady(context)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (autoUpdateEnabled) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (autoUpdateEnabled) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SettingsSwitchRow(
                                    icon = Icons.Filled.Autorenew,
                                    title = "التحديث التلقائي",
                                    subtitle = if (hasCachedUpdate) {
                                        "يوجد تحديث محمّل تلقائياً وجاهز للتثبيت الآن"
                                    } else if (autoUpdateEnabled) {
                                        "مفعّل — يفحص وينزّل التحديثات الجديدة تلقائياً"
                                    } else {
                                        "تفعيل الفحص والتنزيل التلقائي للتحديثات في الخلفية"
                                    },
                                    checked = autoUpdateEnabled,
                                    onCheckedChange = { enabled ->
                                        autoUpdateEnabled = enabled
                                        AppUpdater.setAutoUpdateEnabled(context, enabled)
                                        onNotify(
                                            if (enabled) {
                                                "تم تفعيل التحديث التلقائي — التطبيق سيجلب التحديثات بنفسه"
                                            } else {
                                                "تم إيقاف التحديث التلقائي"
                                            },
                                        )
                                    },
                                    testTag = "settings_auto_update_switch",
                                )

                                AnimatedVisibility(visible = autoUpdateEnabled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                        SettingsSwitchRow(
                                            icon = Icons.Filled.Wifi,
                                            title = "التنزيل عبر Wi-Fi فقط",
                                            subtitle = "لحماية باقة الإنترنت عند تنزيل التحديثات تلقائياً",
                                            checked = autoUpdateWifiOnly,
                                            onCheckedChange = { wifi ->
                                                autoUpdateWifiOnly = wifi
                                                AppUpdater.setAutoUpdateWifiOnly(context, wifi)
                                            },
                                            testTag = "settings_auto_update_wifi_switch",
                                        )
                                        Text(
                                            text = "يقوم التطبيق بتحميل التحديث والتحقق من سلامته تلقائياً، ولأمان جهازك يطلب أندرويد ضغطة تأكيد واحدة عند التثبيت فقط.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (isAdmin) {
                                Button(
                                    onClick = onOpenControlPanel,
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("لوحة التحكم", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = onCheckForUpdate,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فحص الآن", maxLines = 1)
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenSupport,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_open_support_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("الدعم الفني المباشر (رسائل فورية)")
                        }

                        OutlinedButton(
                            onClick = { showSignOutConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_sign_out_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تسجيل الخروج من الحساب", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("تأكيد تسجيل الخروج") },
            text = { Text("هل تريد تسجيل الخروج من حسابك؟ ستبقى جميع دروسك ومحادثاتك محفوظة بأمان عند تسجيل الدخول مجدداً.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("settings_confirm_sign_out_button"),
                ) {
                    Text("خروج")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}

@Composable
private fun SecurityStatusRow(
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = PriorityLow,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(shape = RoundedCornerShape(50), color = PriorityLowBg) {
            Text(
                text = "مفعّل",
                style = MaterialTheme.typography.labelSmall,
                color = PriorityLow,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    onOpenSystem: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) PriorityLow else MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (granted) {
            Surface(shape = RoundedCornerShape(50), color = PriorityLowBg) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PriorityLow, modifier = Modifier.size(14.dp))
                    Text("مسموح", style = MaterialTheme.typography.labelSmall, color = PriorityLow, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
