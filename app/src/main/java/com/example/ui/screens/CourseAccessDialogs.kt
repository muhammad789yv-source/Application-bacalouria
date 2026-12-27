package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CourseAccessCode
import com.example.data.VideoCourse

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

@Composable
fun RedeemCourseCodeDialog(
    course: VideoCourse,
    onRedeem: (code: String, onDone: (Boolean, String?) -> Unit) -> Unit,
    onOpenSupport: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        icon = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF59E0B).copy(alpha = 0.16f),
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "كورس مدفوع",
                    tint = Color(0xFFD97706),
                    modifier = Modifier.padding(12.dp).size(28.dp),
                )
            }
        },
        title = {
            Text(
                text = "تفعيل الكورس بكود",
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (course.priceLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFEF3C7),
                    ) {
                        Text(
                            text = "السعر: ${course.priceLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                if (course.purchaseContact.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = course.purchaseContact,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { copyText(context, "بيانات شراء الكورس", course.purchaseContact) },
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = "نسخ بيانات التواصل",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = {
                        codeInput = it.uppercase().replace(" ", "")
                        errorMsg = null
                    },
                    label = { Text("كود التفعيل") },
                    placeholder = { Text("مثال: BAC-A1B2-C3D4") },
                    singleLine = true,
                    enabled = !submitting,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("redeem_code_input"),
                )
                if (!errorMsg.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                        )
                    }
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenSupport()
                    },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("مشكلة في الكود؟ تواصل مع الدعم الفني")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = codeInput.trim()
                    if (clean.length < 4) {
                        errorMsg = "اكتب كود التفعيل كاملاً الأول."
                        return@Button
                    }
                    submitting = true
                    errorMsg = null
                    onRedeem(clean) { ok, err ->
                        submitting = false
                        if (ok) onDismiss() else errorMsg = err ?: "الكود غير صالح."
                    }
                },
                enabled = !submitting && codeInput.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("redeem_code_submit_button"),
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (submitting) "جاري التفعيل..." else "تفعيل الكورس", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) { Text("إلغاء") }
        },
    )
}

@Composable
fun CourseAccessCodesAdminCard(
    course: VideoCourse,
    codes: List<CourseAccessCode>,
    codesError: String?,
    onSavePricing: (paid: Boolean, priceLabel: String, purchaseContact: String) -> Unit,
    onGenerateCodes: (count: Int, maxUses: Int, note: String, customCode: String) -> Unit,
    onToggleCodeActive: (CourseAccessCode) -> Unit,
    onDeleteCode: (CourseAccessCode) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var paid by remember(course.id, course.paid) { mutableStateOf(course.paid) }
    var priceLabel by remember(course.id, course.priceLabel) { mutableStateOf(course.priceLabel) }
    var purchaseContact by remember(course.id, course.purchaseContact) { mutableStateOf(course.purchaseContact) }

    var batchCount by remember { mutableIntStateOf(5) }
    var maxUsesText by remember { mutableStateOf("1") }
    var codeNote by remember { mutableStateOf("") }
    var customCode by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (paid) Color(0xFFF59E0B).copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (paid) Color(0xFFF59E0B).copy(alpha = 0.16f) else Color(0xFF10B981).copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = if (paid) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = null,
                        tint = if (paid) Color(0xFFD97706) else Color(0xFF059669),
                        modifier = Modifier.padding(9.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (paid) "كورس مدفوع بأكواد تفعيل" else "كورس مجاني للجميع",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (paid) "الطالب لازم يدخل كود صالح عشان يفتح الدروس" else "متاح لكل الطلاب بدون كود",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = paid,
                    onCheckedChange = { paid = it },
                    modifier = Modifier.testTag("course_paid_switch"),
                )
            }

            if (paid) {
                OutlinedTextField(
                    value = priceLabel,
                    onValueChange = { priceLabel = it },
                    label = { Text("السعر (اختياري)") },
                    placeholder = { Text("مثال: 150 جنيه") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = purchaseContact,
                    onValueChange = { purchaseContact = it },
                    label = { Text("طريقة الحصول على الكود (واتساب / تعليمات)") },
                    placeholder = { Text("مثال: تواصل واتساب 010xxxxxxxx للحصول على الكود") },
                    minLines = 1,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Button(
                onClick = { onSavePricing(paid, priceLabel.trim(), purchaseContact.trim()) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_course_pricing_button"),
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (paid) "حفظ إعدادات الكورس المدفوع" else "حفظ ككورس مجاني", fontWeight = FontWeight.Bold)
            }

            if (paid || codes.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "توليد وإدارة أكواد التفعيل",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(1, 5, 10, 25).forEach { count ->
                        FilterChip(
                            selected = batchCount == count && customCode.isBlank(),
                            onClick = {
                                batchCount = count
                                customCode = ""
                            },
                            label = { Text("$count") },
                        )
                    }
                    OutlinedTextField(
                        value = maxUsesText,
                        onValueChange = { maxUsesText = it.filter(Char::isDigit).take(4) },
                        label = { Text("مرات/كود") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = customCode,
                    onValueChange = { customCode = it.uppercase().replace(" ", "") },
                    label = { Text("كود مخصص (اختياري)") },
                    placeholder = { Text("مثل: RAMADAN2027") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = codeNote,
                    onValueChange = { codeNote = it },
                    label = { Text("ملاحظة للأكواد (اختياري)") },
                    placeholder = { Text("مثال: دفعة أكتوبر - مجموعة أ") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val maxUses = maxUsesText.toIntOrNull()?.coerceIn(1, 5000) ?: 1
                            onGenerateCodes(batchCount, maxUses, codeNote, customCode)
                            customCode = ""
                            codeNote = ""
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("generate_course_codes_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (customCode.isNotBlank()) "إنشاء الكود" else "توليد $batchCount كود", fontWeight = FontWeight.Bold)
                    }
                    val usableCodes = codes.filter { it.isUsable }
                    if (usableCodes.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                val text = buildString {
                                    appendLine("أكواد تفعيل كورس: ${course.title}")
                                    usableCodes.forEach { appendLine(it.code) }
                                }
                                shareText(context, "أكواد ${course.title}", text)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "مشاركة الأكواد المتاحة", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                val text = usableCodes.joinToString("\n") { it.code }
                                copyText(context, "أكواد الكورس", text)
                                onNotify("تم نسخ ${usableCodes.size} كود متاح.")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الأكواد المتاحة", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (!codesError.isNullOrBlank()) {
                    Text(
                        text = codesError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (codes.isEmpty()) {
                    Text(
                        text = "مفيش أكواد للكورس ده لسه. ولّد أكواد من فوق عشان توزعها على الطلاب.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val activeCount = codes.count { it.isUsable }
                    Text(
                        text = "الأكواد (${codes.size}) • المتاحة للاستخدام: $activeCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    codes.forEach { item ->
                        val badgeColor = when {
                            !item.active -> MaterialTheme.colorScheme.error
                            item.isExhausted -> Color(0xFF64748B)
                            else -> Color(0xFF059669)
                        }
                        val badgeLabel = when {
                            !item.active -> "موقوف"
                            item.isExhausted -> "مكتمل (${item.usedCount}/${item.maxUses})"
                            else -> "متاح (${item.usedCount}/${item.maxUses})"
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
                                    Text(
                                        text = item.code,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (item.note.isNotBlank()) {
                                            Text(
                                                text = "• ${item.note}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        copyText(context, "كود الكورس", item.code)
                                        onNotify("تم نسخ الكود ${item.code}.")
                                    },
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الكود", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onToggleCodeActive(item) }) {
                                    Icon(
                                        imageVector = if (item.active) Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                                        contentDescription = if (item.active) "إيقاف الكود" else "تفعيل الكود",
                                        tint = if (item.active) Color(0xFFD97706) else Color(0xFF059669),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(onClick = { onDeleteCode(item) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "حذف الكود",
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
