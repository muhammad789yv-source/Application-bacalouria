package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BaccalaureateDefaults
import com.example.data.LiveAppConfig
import com.example.data.PublicResource
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.DeveloperSponsorCard
import com.example.ui.components.LiveCloudBadge
import com.example.ui.components.SubjectChipBadge
import java.time.LocalDate
import kotlin.math.max

@Composable
fun ControlPanelScreen(
    profileState: UiState<UserProfile?>,
    liveConfigState: UiState<LiveAppConfig>,
    resourcesState: UiState<List<PublicResource>>,
    isAdmin: Boolean,
    isDarkMode: Boolean,
    isDemoMode: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit,
    onSaveProfile: (name: String, track: String, goalMinutes: Long, examEpochDays: Long, school: String?, darkMode: Boolean) -> Unit,
    onPublishLiveConfig: (title: String, msg: String, quote: String, changelog: String, aiEnabled: Boolean, pomoEnabled: Boolean, maintenance: Boolean, nextVersion: Long) -> Unit,
    onPublishResource: (subject: String, title: String, summary: String, url: String?, published: Boolean) -> Unit,
    onDeleteResource: (String) -> Unit,
    onShareReport: () -> Unit = {},
    onSignOut: () -> Unit,
) {
    val profile = (profileState as? UiState.Success)?.data
    val liveConfig = (liveConfigState as? UiState.Success)?.data ?: LiveAppConfig()
    val resources = (resourcesState as? UiState.Success)?.data.orEmpty()

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "طالب بكالوريا") }
    var track by remember(profile?.studentTrack) { mutableStateOf(profile?.studentTrack ?: BaccalaureateDefaults.tracks.first()) }
    var dailyGoalText by remember(profile?.dailyGoalMinutes) { mutableStateOf((profile?.dailyGoalMinutes ?: 180L).toString()) }
    var schoolName by remember(profile?.schoolName) { mutableStateOf(profile?.schoolName ?: "") }
    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    val initialDaysLeft = remember(profile?.examDateEpochDays) {
        if ((profile?.examDateEpochDays ?: 0L) > 0L) {
            max(1L, (profile?.examDateEpochDays ?: todayEpoch) - todayEpoch)
        } else {
            150L
        }
    }
    var daysUntilExamText by remember(initialDaysLeft) { mutableStateOf(initialDaysLeft.toString()) }

    // Admin live OTA config editor state
    var bannerTitle by remember(liveConfig.bannerTitle) { mutableStateOf(liveConfig.bannerTitle) }
    var bannerMessage by remember(liveConfig.bannerMessage) { mutableStateOf(liveConfig.bannerMessage) }
    var dailyQuote by remember(liveConfig.dailyQuote) { mutableStateOf(liveConfig.dailyQuote) }
    var changelogNote by remember(liveConfig.changelogNote) { mutableStateOf(liveConfig.changelogNote) }
    var aiTutorEnabled by remember(liveConfig.aiTutorEnabled) { mutableStateOf(liveConfig.aiTutorEnabled) }
    var pomodoroEnabled by remember(liveConfig.pomodoroEnabled) { mutableStateOf(liveConfig.pomodoroEnabled) }
    var maintenanceMode by remember(liveConfig.maintenanceMode) { mutableStateOf(liveConfig.maintenanceMode) }

    // Admin new resource state
    var resSubject by remember { mutableStateOf(BaccalaureateDefaults.subjects.first()) }
    var resTitle by remember { mutableStateOf("") }
    var resSummary by remember { mutableStateOf("") }
    var resUrl by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "لوحة التحكم والإعدادات",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "تحكم في حسابك والتحديثات السحابية المباشرة دون إعادة التثبيت",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LiveCloudBadge(configVersion = liveConfig.configVersion)
                }
            }

            // Live Version & OTA Update Info Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "نسخة التطبيق ${BaccalaureateDefaults.APP_CLIENT_VERSION} • التحديث السحابي v${liveConfig.configVersion}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = liveConfig.changelogNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "تحديثات المحتوى والإعلانات والميزات تصل تلقائياً على نفس النسخة. وعند ترقية التطبيق مستقبلاً يتم التثبيت فوق نفس النسخة دون حذف بياناتك.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Student Profile & Preferences
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("بيانات الطالب وأهداف المذاكرة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("الاسم") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(BaccalaureateDefaults.tracks) { t ->
                                FilterChip(selected = track == t, onClick = { track = t }, label = { Text(t) })
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = dailyGoalText,
                                onValueChange = { dailyGoalText = it.filter(Char::isDigit).take(3) },
                                label = { Text("الهدف اليومي (د)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            )
                            OutlinedTextField(
                                value = daysUntilExamText,
                                onValueChange = { daysUntilExamText = it.filter(Char::isDigit).take(3) },
                                label = { Text("أيام للامتحان") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            )
                        }

                        OutlinedTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it },
                            label = { Text("المدرسة / الأكاديمية (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text("الوضع الليلي", style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = isDarkMode,
                                onCheckedChange = onToggleDarkMode,
                                modifier = Modifier.testTag("dark_mode_switch"),
                            )
                        }

                        Button(
                            onClick = {
                                val goal = dailyGoalText.toLongOrNull()?.coerceIn(15L, 720L) ?: 180L
                                val days = daysUntilExamText.toLongOrNull()?.coerceIn(1L, 730L) ?: 150L
                                onSaveProfile(
                                    displayName,
                                    track,
                                    goal,
                                    todayEpoch + days,
                                    schoolName.ifBlank { null },
                                    isDarkMode,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_profile_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("حفظ الإعدادات")
                        }
                    }
                }
            }

            // Admin Live Remote Control Panel (Push updates to all students with ZERO APK reinstall!)
            if (isAdmin) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Column {
                                    Text(
                                        text = if (isDemoMode) {
                                            "معاينة محلية للوحة تحكم المشرف"
                                        } else {
                                            "لوحة تحكم المشرف (التحديث الفوري)"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = if (isDemoMode) {
                                            "التغييرات هنا تظهر فوراً في الحساب التجريبي فقط"
                                        } else {
                                            "أي تغيير هنا ينعكس فوراً لدى جميع الطلاب على نفس النسخة"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = bannerTitle,
                                onValueChange = { bannerTitle = it },
                                label = { Text("عنوان الإعلان المباشر") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            OutlinedTextField(
                                value = bannerMessage,
                                onValueChange = { bannerMessage = it },
                                label = { Text("نص الإعلان لجميع الطلاب") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            OutlinedTextField(
                                value = dailyQuote,
                                onValueChange = { dailyQuote = it },
                                label = { Text("رسالة التحفيز اليومية") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            OutlinedTextField(
                                value = changelogNote,
                                onValueChange = { changelogNote = it },
                                label = { Text("ملاحظات التحديث السحابي") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("تفعيل المعلم الذكي AI", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = aiTutorEnabled, onCheckedChange = { aiTutorEnabled = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("تفعيل مؤقت التركيز بومودورو", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = pomodoroEnabled, onCheckedChange = { pomodoroEnabled = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("إظهار تنبيه الصيانة", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                            }

                            Button(
                                onClick = {
                                    onPublishLiveConfig(
                                        bannerTitle,
                                        bannerMessage,
                                        dailyQuote,
                                        changelogNote,
                                        aiTutorEnabled,
                                        pomodoroEnabled,
                                        maintenanceMode,
                                        liveConfig.configVersion + 1L,
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("publish_live_config_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("نشر التحديث المباشر (v${liveConfig.configVersion + 1})")
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                            Text("نشر نصيحة / مصدر جديد للطلاب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(BaccalaureateDefaults.subjects) { subj ->
                                    FilterChip(selected = resSubject == subj, onClick = { resSubject = subj }, label = { Text(subj) })
                                }
                            }
                            OutlinedTextField(
                                value = resTitle,
                                onValueChange = { resTitle = it },
                                label = { Text("عنوان المصدر أو الملخص") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            OutlinedTextField(
                                value = resSummary,
                                onValueChange = { resSummary = it },
                                label = { Text("نص النصيحة أو الوصف") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            OutlinedTextField(
                                value = resUrl,
                                onValueChange = { resUrl = it },
                                label = { Text("رابط خارجي (اختياري)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            OutlinedButton(
                                onClick = {
                                    if (resTitle.isNotBlank() && resSummary.isNotBlank()) {
                                        onPublishResource(resSubject, resTitle, resSummary, resUrl.ifBlank { null }, true)
                                        resTitle = ""
                                        resSummary = ""
                                        resUrl = ""
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("publish_resource_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("نشر المصدر للطلاب")
                            }
                        }
                    }
                }
            }

            // Live Curated Resources Feed (visible to all signed-in students)
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.LibraryBooks, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("مكتبة النصائح والتحديثات السحابية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (resources.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "ستظهر هنا الملخصات والنصائح المنشورة مباشرة من لوحة التحكم السحابية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            } else {
                items(resources, key = { it.id }) { resource ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                SubjectChipBadge(subject = resource.subject)
                                Text(resource.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    resource.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!resource.url.isNullOrBlank()) {
                                    Text(
                                        resource.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            if (isAdmin) {
                                IconButton(onClick = { onDeleteResource(resource.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المصدر", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Share Report, Sponsor Card & Sign Out / Switch to Cloud
            item {
                OutlinedButton(
                    onClick = onShareReport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("share_report_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("مشاركة تقرير المذاكرة والمتراكم")
                }
                Spacer(modifier = Modifier.height(10.dp))
                DeveloperSponsorCard()
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = if (isDemoMode) Icons.Filled.CloudDone else Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isDemoMode) {
                            "تسجيل الدخول بحساب Google للمزامنة السحابية"
                        } else {
                            "تسجيل الخروج من الحساب"
                        },
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
