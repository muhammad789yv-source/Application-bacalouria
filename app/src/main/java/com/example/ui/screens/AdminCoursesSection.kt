package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CourseAccessCode
import com.example.data.CourseCoupon
import com.example.data.CourseManualGrant
import com.example.data.StudyVideo
import com.example.data.UserProfile
import com.example.data.VideoCourse
import com.example.data.VideoUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCoursesSection(
    courses: List<VideoCourse>,
    units: List<VideoUnit>,
    videos: List<StudyVideo>,
    subjects: List<String>,
    courseCodes: List<CourseAccessCode>,
    codesError: String?,
    coursesLoadError: String?,
    onReloadCourses: () -> Unit,
    onObserveCourseCodes: (String) -> Unit,
    onAddCourseWithPricing: (
        title: String,
        subject: String,
        coverUrl: String?,
        description: String?,
        teacherName: String?,
        teacherBio: String?,
        paid: Boolean,
        priceLabel: String,
        purchaseContact: String,
    ) -> Unit,
    onUpdateCoursePricing: (VideoCourse, Boolean, String, String) -> Unit,
    onToggleSequentialLock: (VideoCourse, Boolean) -> Unit = { _, _ -> },
    onGenerateCourseCodes: (String, Int, Int, String, String) -> Unit,
    onToggleCodeActive: (CourseAccessCode) -> Unit,
    onDeleteCourseCode: (CourseAccessCode) -> Unit,
    onDeleteCourse: (VideoCourse) -> Unit,
    onOpenUnitsManager: () -> Unit,
    onNotify: (String) -> Unit,
    allUsers: List<UserProfile> = emptyList(),
    coupons: List<CourseCoupon> = emptyList(),
    couponsError: String? = null,
    onObserveCoupons: () -> Unit = {},
    onCreateCoupon: (String, String, String, Int, Int, String) -> Unit = { _, _, _, _, _, _ -> },
    onToggleCouponActive: (CourseCoupon) -> Unit = {},
    onDeleteCoupon: (CourseCoupon) -> Unit = {},
    manualGrants: List<CourseManualGrant> = emptyList(),
    grantsError: String? = null,
    onObserveManualGrants: (String) -> Unit = {},
    onGrantCourseWithoutCode: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onRevokeManualGrant: (CourseManualGrant) -> Unit = {},
) {
    var filter by remember { mutableStateOf("ALL") } // ALL, PAID, FREE
    var selectedCourseId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showCouponsPanel by remember { mutableStateOf(false) }
    var pendingDeleteCourse by remember { mutableStateOf<VideoCourse?>(null) }

    LaunchedEffect(Unit) { onObserveCoupons() }

    LaunchedEffect(selectedCourseId) {
        val id = selectedCourseId ?: return@LaunchedEffect
        onObserveCourseCodes(id)
        onObserveManualGrants(id)
    }

    val filtered = remember(courses, filter) {
        when (filter) {
            "PAID" -> courses.filter { it.paid }
            "FREE" -> courses.filter { !it.paid }
            else -> courses
        }
    }

    val paidCount = remember(courses) { courses.count { it.paid } }
    val freeCount = courses.size - paidCount

    if (showCreateDialog) {
        CreateCourseWithPricingDialog(
            subjects = subjects,
            onDismiss = { showCreateDialog = false },
            onCreate = { title, subject, teacher, desc, paid, priceLabel, paymentInfo ->
                onAddCourseWithPricing(
                    title,
                    subject,
                    null,
                    desc.ifBlank { null },
                    teacher.ifBlank { null },
                    null,
                    paid,
                    priceLabel,
                    paymentInfo,
                )
                showCreateDialog = false
            },
        )
    }

    pendingDeleteCourse?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCourse = null },
            shape = RoundedCornerShape(22.dp),
            title = { Text("حذف الكورس؟", fontWeight = FontWeight.Bold) },
            text = {
                Text("سيتم حذف «${target.title}» من قائمة الكورسات. هل أنت متأكد؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedCourseId == target.id) selectedCourseId = null
                        onDeleteCourse(target)
                        pendingDeleteCourse = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("حذف نهائي") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCourse = null }) { Text("إلغاء") }
            },
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().testTag("admin_courses_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "إدارة الكورسات والدفع والأكواد",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "حدّد السعر وطريقة الدفع، وأنشئ أكواد مخصصة أو ولّد أكواد تلقائياً",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onReloadCourses,
                modifier = Modifier.testTag("admin_courses_reload_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "تحديث الكورسات")
            }
        }

        // KPI pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CourseStatPill(
                label = "الكل",
                value = "${courses.size}",
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            CourseStatPill(
                label = "مدفوعة",
                value = "$paidCount",
                accent = Color(0xFFD97706),
                modifier = Modifier.weight(1f),
            )
            CourseStatPill(
                label = "مجانية",
                value = "$freeCount",
                accent = Color(0xFF059669),
                modifier = Modifier.weight(1f),
            )
        }

        // Action Buttons Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_create_course_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("كورس جديد", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onOpenUnitsManager,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_open_units_manager_button"),
            ) {
                Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("الوحدات والدروس", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Filter chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = filter == "ALL",
                onClick = { filter = "ALL" },
                label = { Text("الكل (${courses.size})") },
            )
            FilterChip(
                selected = filter == "PAID",
                onClick = { filter = "PAID" },
                label = { Text("مدفوعة ($paidCount)") },
            )
            FilterChip(
                selected = filter == "FREE",
                onClick = { filter = "FREE" },
                label = { Text("مجانية ($freeCount)") },
            )
            FilterChip(
                selected = showCouponsPanel,
                onClick = { showCouponsPanel = !showCouponsPanel },
                label = { Text("كوبونات الخصم (${coupons.size})") },
                modifier = Modifier.testTag("toggle_coupons_panel_chip"),
            )
        }

        if (showCouponsPanel) {
            CourseCouponsAdminCard(
                courses = courses,
                coupons = coupons,
                couponsError = couponsError,
                onCreateCoupon = onCreateCoupon,
                onToggleActive = onToggleCouponActive,
                onDeleteCoupon = onDeleteCoupon,
                onNotify = onNotify,
            )
        }

        if (!coursesLoadError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = coursesLoadError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = if (courses.isEmpty()) "لا توجد كورسات بعد" else "لا توجد كورسات في هذا التصنيف",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "اضغط «كورس جديد» لإضافة كورس وتحديد سعره وطريقة الدفع وتوليد أكواده فوراً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            filtered.forEach { course ->
                val isExpanded = selectedCourseId == course.id
                val courseUnitIds = units.filter { it.courseId == course.id }.map { it.id }.toSet()
                val courseUnitsCount = courseUnitIds.size
                val courseLessonsCount = videos.count { it.unitId in courseUnitIds }
                val accent = if (course.paid) Color(0xFFD97706) else Color(0xFF059669)

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isExpanded) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                    ),
                    border = BorderStroke(
                        width = if (isExpanded) 1.5.dp else 1.dp,
                        color = if (isExpanded) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = {
                                selectedCourseId = if (isExpanded) null else course.id
                            },
                            color = Color.Transparent,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_course_row_${course.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (course.paid) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = course.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = accent.copy(alpha = 0.16f),
                                        ) {
                                            Text(
                                                text = if (course.paid) {
                                                    course.priceLabel.ifBlank { "مدفوع" }
                                                } else {
                                                    "مجاني"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (course.paid) Color(0xFFB45309) else Color(0xFF047857),
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (course.subject.isNotBlank()) {
                                            Text(
                                                text = course.subject,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "$courseUnitsCount وحدة • $courseLessonsCount درس" +
                                            if (course.teacherName.isNotBlank()) " • ${course.teacherName}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (course.paid && course.purchaseContact.isNotBlank() && !isExpanded) {
                                        Text(
                                            text = "الدفع: ${course.purchaseContact}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFB45309),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (isExpanded) "إخفاء الإدارة" else "إدارة السعر والأكواد",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (isExpanded) {
                            HorizontalDivider()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (course.sequentialLock) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                        contentDescription = null,
                                        tint = if (course.sequentialLock) Color(0xFF4F46E5) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "قفل الفيديوهات بالتسلسل",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "لازم الطالب يكمّل المحاضرة السابقة قبل ما يفتح الدرس التالي",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = course.sequentialLock,
                                        onCheckedChange = { locked -> onToggleSequentialLock(course, locked) },
                                        modifier = Modifier.testTag("course_seq_lock_switch_${course.id}"),
                                    )
                                }
                            }
                            CourseAccessCodesAdminCard(
                                course = course,
                                codes = courseCodes.filter { it.courseId == course.id },
                                codesError = codesError,
                                onSavePricing = { paid, priceLabel, paymentInfo ->
                                    onUpdateCoursePricing(course, paid, priceLabel, paymentInfo)
                                },
                                onGenerateCodes = { count, maxUses, note, customCode ->
                                    onGenerateCourseCodes(course.id, count, maxUses, note, customCode)
                                },
                                onToggleCodeActive = onToggleCodeActive,
                                onDeleteCode = onDeleteCourseCode,
                                onNotify = onNotify,
                            )
                            CourseManualGrantsAdminCard(
                                course = course,
                                users = allUsers,
                                grants = manualGrants.filter { it.courseId == course.id },
                                grantsError = grantsError,
                                onGrantStudent = { uid, name, email, note ->
                                    onGrantCourseWithoutCode(course.id, uid, name, email, note)
                                },
                                onRevokeGrant = onRevokeManualGrant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onOpenUnitsManager,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إدارة الدروس والملفات", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { pendingDeleteCourse = course },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "حذف الكورس",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCourseWithPricingDialog(
    subjects: List<String>,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        subject: String,
        teacher: String,
        description: String,
        paid: Boolean,
        priceLabel: String,
        paymentInfo: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(subjects.firstOrNull().orEmpty()) }
    var teacher by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf(false) }
    var priceDigits by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("فودافون كاش") }
    var paymentDetails by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val paymentPresets = listOf("فودافون كاش", "إنستاباي", "أورنج كاش", "تحويل بنكي", "كاش / سنتر")

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Filled.Payments,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(10.dp).size(24.dp),
                )
            }
        },
        title = { Text("إنشاء كورس جديد", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("اسم الكورس") },
                    placeholder = { Text("مثال: مراجعة الفيزياء 2027") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("new_course_title_input"),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; errorMsg = null },
                    label = { Text("المادة") },
                    placeholder = { Text("مثال: الفيزياء") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (subjects.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjects.take(6).forEach { s ->
                            FilterChip(
                                selected = subject == s,
                                onClick = { subject = s },
                                label = { Text(s, maxLines = 1) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("اسم المدرس (اختياري)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    minLines = 1,
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                // Free / Paid toggle pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !paid,
                        onClick = { paid = false },
                        label = { Text("مجاني للجميع") },
                        leadingIcon = { Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = paid,
                        onClick = { paid = true },
                        label = { Text("مدفوع بكود") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (paid) {
                    OutlinedTextField(
                        value = priceDigits,
                        onValueChange = { priceDigits = it.filter(Char::isDigit).take(6) },
                        label = { Text("السعر (جنيه مصري)") },
                        placeholder = { Text("مثال: 150") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("new_course_price_input"),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        paymentPresets.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(method, maxLines = 1) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = paymentDetails,
                        onValueChange = { paymentDetails = it },
                        label = { Text("رقم المحفظة / تعليمات الدفع") },
                        placeholder = { Text("مثال: 010xxxxxxxx ثم أرسل الإيصال للدعم") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("new_course_payment_input"),
                    )
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        errorMsg = "اكتب اسم الكورس الأول."
                        return@Button
                    }
                    val finalSubject = subject.trim().ifBlank { "عام" }
                    val finalPrice = if (paid && priceDigits.isNotBlank()) "${priceDigits.trim()} جنيه" else ""
                    val finalPayment = if (paid) {
                        buildString {
                            if (paymentMethod.isNotBlank()) append(paymentMethod)
                            if (paymentDetails.isNotBlank()) {
                                if (isNotEmpty()) append(": ")
                                append(paymentDetails.trim())
                            }
                        }
                    } else ""
                    onCreate(title.trim(), finalSubject, teacher.trim(), description.trim(), paid, finalPrice, finalPayment)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_create_course_button"),
            ) { Text("إنشاء الكورس", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
