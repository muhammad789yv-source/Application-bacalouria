package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Discount
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CourseCoupon
import com.example.data.CourseManualGrant
import com.example.data.UserProfile
import com.example.data.VideoCourse

private fun copyCouponText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

/**
 * بطاقة إدارة كوبونات الخصم داخل لوحة التحكم:
 * نسبة مئوية (حتى 100%) أو مبلغ ثابت بالجنيه، لكل الكورسات أو لكورس محدد.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseCouponsAdminCard(
    courses: List<VideoCourse>,
    coupons: List<CourseCoupon>,
    couponsError: String?,
    onCreateCoupon: (
        customCode: String,
        courseId: String,
        discountType: String,
        discountValue: Int,
        maxUses: Int,
        note: String,
    ) -> Unit,
    onToggleActive: (CourseCoupon) -> Unit,
    onDeleteCoupon: (CourseCoupon) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var discountType by remember { mutableStateOf("PERCENT") } // PERCENT or FIXED
    var discountDigits by remember { mutableStateOf("20") }
    var maxUsesDigits by remember { mutableStateOf("50") }
    var scopeCourseId by remember { mutableStateOf("ALL") }
    var noteInput by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().testTag("admin_coupons_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Discount,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "كوبونات الخصم",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "أنشئ خصم بنسبة % أو مبلغ ثابت بالجنيه (خصم 100% يفتح الكورس مجاناً فوراً)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Discount type
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = discountType == "PERCENT",
                    onClick = { discountType = "PERCENT" },
                    label = { Text("نسبة مئوية %") },
                    modifier = Modifier.weight(1f).testTag("coupon_type_percent"),
                )
                FilterChip(
                    selected = discountType == "FIXED",
                    onClick = { discountType = "FIXED" },
                    label = { Text("مبلغ ثابت (جنيه)") },
                    modifier = Modifier.weight(1f).testTag("coupon_type_fixed"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().replace(" ", "") },
                    label = { Text("اسم الكوبون (اتركه فارغاً للتوليد)") },
                    placeholder = { Text("مثال: SAVE20") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.3f).testTag("coupon_code_input"),
                )
                OutlinedTextField(
                    value = discountDigits,
                    onValueChange = { discountDigits = it.filter(Char::isDigit).take(5) },
                    label = { Text(if (discountType == "PERCENT") "النسبة %" else "المبلغ ج") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.7f).testTag("coupon_value_input"),
                )
            }

            // Quick percent/amount presets
            val presets = if (discountType == "PERCENT") listOf(10, 20, 30, 50, 100) else listOf(20, 50, 100, 150)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = discountDigits == preset.toString(),
                        onClick = { discountDigits = preset.toString() },
                        label = {
                            Text(if (discountType == "PERCENT") "$preset%" else "$preset ج")
                        },
                    )
                }
            }

            // Scope: All courses or specific course
            Text(
                text = "ينطبق على:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = scopeCourseId == "ALL",
                    onClick = { scopeCourseId = "ALL" },
                    label = { Text("كل الكورسات") },
                )
                courses.filter { it.paid }.forEach { c ->
                    FilterChip(
                        selected = scopeCourseId == c.id,
                        onClick = { scopeCourseId = c.id },
                        label = { Text(c.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = maxUsesDigits,
                    onValueChange = { maxUsesDigits = it.filter(Char::isDigit).take(4) },
                    label = { Text("حد الاستخدام") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.8f),
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("ملاحظة (اختياري)") },
                    placeholder = { Text("عرض البداية") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.2f),
                )
            }

            Button(
                onClick = {
                    val value = discountDigits.toIntOrNull() ?: 0
                    val maxUses = maxUsesDigits.toIntOrNull()?.coerceIn(1, 10000) ?: 50
                    if (value <= 0) {
                        onNotify("اكتب قيمة خصم أكبر من صفر.")
                        return@Button
                    }
                    if (discountType == "PERCENT" && value > 100) {
                        onNotify("نسبة الخصم لا يمكن أن تتجاوز 100%.")
                        return@Button
                    }
                    onCreateCoupon(codeInput.trim(), scopeCourseId, discountType, value, maxUses, noteInput.trim())
                    codeInput = ""
                    noteInput = ""
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_coupon_button"),
            ) {
                Icon(
                    imageVector = if (codeInput.isBlank()) Icons.Filled.AutoAwesome else Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (codeInput.isBlank()) "توليد كوبون خصم تلقائياً" else "إنشاء الكوبون المخصص",
                    fontWeight = FontWeight.Bold,
                )
            }

            if (!couponsError.isNullOrBlank()) {
                Text(
                    text = couponsError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (coupons.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "الكوبونات الحالية (${coupons.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                coupons.forEach { coupon ->
                    val badgeColor = when {
                        !coupon.active -> MaterialTheme.colorScheme.error
                        coupon.isExhausted -> Color(0xFF64748B)
                        else -> Color(0xFF059669)
                    }
                    val scopeLabel = if (coupon.isAllCourses) {
                        "كل الكورسات"
                    } else {
                        courses.firstOrNull { it.id == coupon.courseId }?.title ?: "كورس محدد"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = coupon.code,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            text = coupon.discountLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "$scopeLabel • ${coupon.usedCount}/${coupon.maxUses} • " +
                                        when {
                                            !coupon.active -> "موقوف"
                                            coupon.isExhausted -> "مكتمل"
                                            else -> "نشط"
                                        },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    copyCouponText(context, "كوبون خصم", coupon.code)
                                    onNotify("تم نسخ الكوبون ${coupon.code}.")
                                },
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الكوبون", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onToggleActive(coupon) }) {
                                Icon(
                                    imageVector = if (coupon.active) Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                                    contentDescription = if (coupon.active) "إيقاف الكوبون" else "تفعيل الكوبون",
                                    tint = if (coupon.active) Color(0xFFD97706) else Color(0xFF059669),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = { onDeleteCoupon(coupon) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "حذف الكوبون",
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

/**
 * بطاقة فتح الكورس يدوياً لأي طالب من غير كود (باختيار الطالب من قائمة المسجلين أو كتابة UID).
 */
@Composable
fun CourseManualGrantsAdminCard(
    course: VideoCourse,
    users: List<UserProfile>,
    grants: List<CourseManualGrant>,
    grantsError: String?,
    onGrantStudent: (userId: String, userName: String, userEmail: String, note: String) -> Unit,
    onRevokeGrant: (CourseManualGrant) -> Unit,
) {
    var search by remember(course.id) { mutableStateOf("") }
    var noteText by remember(course.id) { mutableStateOf("") }
    var manualUid by remember(course.id) { mutableStateOf("") }
    var inputMode by remember(course.id) { mutableIntStateOf(0) } // 0 = pick user, 1 = manual UID

    val grantedIds = remember(grants) { grants.map { it.userId }.toSet() }
    val filteredUsers = remember(users, search) {
        val q = search.trim()
        val list = if (q.isBlank()) users else users.filter { u ->
            u.displayName.contains(q, ignoreCase = true) ||
                u.email.orEmpty().contains(q, ignoreCase = true) ||
                u.userId.contains(q, ignoreCase = true)
        }
        list.take(12)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("course_manual_grants_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.LockOpen,
                    contentDescription = null,
                    tint = Color(0xFF059669),
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "فتح الكورس لطالب بدون كود",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "افتح الكورس مباشرة لأي طالب بدون الحاجة لكود تفعيل أو سحبه في أي وقت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = inputMode == 0,
                    onClick = { inputMode = 0 },
                    label = { Text("اختيار من الطلاب") },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = inputMode == 1,
                    onClick = { inputMode = 1 },
                    label = { Text("بمعرّف الحساب (UID)") },
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("ملاحظة سبب الفتح (اختياري)") },
                placeholder = { Text("مثال: دفع في السنتر أو منحة") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (inputMode == 0) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("ابحث بالاسم أو الإيميل") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("grant_student_search_input"),
                )
                if (filteredUsers.isEmpty()) {
                    Text(
                        text = if (users.isEmpty()) "لا توجد حسابات مسجلة محمّلة حالياً — يمكنك الفتح بكتابة UID." else "لا يوجد طالب مطابق للبحث.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    filteredUsers.forEach { user ->
                        val isGranted = user.userId in grantedIds
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.displayName.ifBlank { "طالب" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val userEmail = user.email.orEmpty()
                                    if (userEmail.isNotBlank()) {
                                        Text(
                                            text = userEmail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isGranted) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFF059669).copy(alpha = 0.14f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF059669),
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "مفتوح",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF059669),
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            onGrantStudent(user.userId, user.displayName, user.email.orEmpty(), noteText.trim())
                                            noteText = ""
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.height(48.dp).testTag("grant_user_button_${user.userId}"),
                                    ) {
                                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("فتح", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = manualUid,
                    onValueChange = { manualUid = it.trim() },
                    label = { Text("معرّف حساب الطالب (UID)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("grant_manual_uid_input"),
                )
                Button(
                    onClick = {
                        if (manualUid.isNotBlank()) {
                            onGrantStudent(manualUid.trim(), "", "", noteText.trim())
                            manualUid = ""
                            noteText = ""
                        }
                    },
                    enabled = manualUid.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("فتح الكورس لهذا الحساب بدون كود", fontWeight = FontWeight.Bold)
                }
            }

            if (!grantsError.isNullOrBlank()) {
                Text(
                    text = grantsError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (grants.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "المفتوح لهم يدوياً بدون كود (${grants.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF059669),
                )
                grants.forEach { grant ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF059669).copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = grant.userName.ifBlank { grant.userEmail.ifBlank { grant.userId } },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOfNotNull(
                                        grant.userEmail.takeIf { it.isNotBlank() && grant.userName.isNotBlank() },
                                        grant.note.takeIf { it.isNotBlank() },
                                    ).joinToString(" • ").ifBlank { "فتح يدوي من الإدارة" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onRevokeGrant(grant) },
                                modifier = Modifier.testTag("revoke_grant_button_${grant.userId}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonRemove,
                                    contentDescription = "إلغاء فتح الكورس",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
