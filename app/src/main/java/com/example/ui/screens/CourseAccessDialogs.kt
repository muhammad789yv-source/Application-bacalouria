package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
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

private val PAYMENT_METHOD_PRESETS = listOf(
    "فودافون كاش",
    "إنستاباي",
    "أورنج كاش",
    "اتصالات كاش",
    "تحويل بنكي",
    "كاش / سنتر",
)

private val QUICK_PRICE_PRESETS = listOf(50, 100, 150, 200, 300, 500)

private fun extractDigitsFromPrice(label: String): String =
    label.filter { it.isDigit() }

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
    var copiedHint by remember { mutableStateOf(false) }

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
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (course.priceLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Payments,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "سعر الكورس: ${course.priceLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E),
                            )
                        }
                    }
                }
                if (course.purchaseContact.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "طريقة الدفع للحصول على الكود:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = course.purchaseContact,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        copyText(context, "بيانات دفع الكورس", course.purchaseContact)
                                        copiedHint = true
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (copiedHint) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                                        contentDescription = "نسخ بيانات الدفع",
                                        tint = if (copiedHint) Color(0xFF059669) else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (copiedHint) {
                                Text(
                                    text = "تم نسخ بيانات الدفع بنجاح.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF059669),
                                    fontWeight = FontWeight.Bold,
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
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSupport()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("أرسل إيصال الدفع للدعم المباشر", maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@OptIn(ExperimentalLayoutApi::class)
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
    var priceText by remember(course.id, course.priceLabel) {
        mutableStateOf(course.priceLabel)
    }
    var purchaseContact by remember(course.id, course.purchaseContact) {
        mutableStateOf(course.purchaseContact)
    }
    var selectedMethod by remember(course.id, course.purchaseContact) {
        mutableStateOf(PAYMENT_METHOD_PRESETS.firstOrNull { course.purchaseContact.contains(it) }.orEmpty())
    }

    // 0 = auto-generate batch, 1 = create custom code
    var codeMode by remember(course.id) { mutableIntStateOf(0) }
    var batchCount by remember { mutableIntStateOf(5) }
    var maxUsesText by remember { mutableStateOf("1") }
    var codeNote by remember { mutableStateOf("") }
    var customCode by remember { mutableStateOf("") }

    val numericPrice = extractDigitsFromPrice(priceText)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (paid) Color(0xFFF59E0B).copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Free vs Paid Segmented Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !paid,
                    onClick = { paid = false },
                    label = { Text("مجاني للجميع", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("course_free_chip"),
                )
                FilterChip(
                    selected = paid,
                    onClick = { paid = true },
                    label = { Text("مدفوع بفلوس", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("course_paid_switch"),
                )
            }

            if (paid) {
                // Price section
                Text(
                    text = "سعر الكورس",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB45309),
                )
                OutlinedTextField(
                    value = numericPrice,
                    onValueChange = { digits ->
                        val clean = digits.filter(Char::isDigit).take(6)
                        priceText = if (clean.isNotBlank()) "$clean جنيه" else ""
                    },
                    label = { Text("السعر بالجنيه المصري (ج.م)") },
                    placeholder = { Text("مثال: 150") },
                    leadingIcon = { Icon(Icons.Filled.Payments, contentDescription = null) },
                    suffix = { Text("جنيه", fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("course_price_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    QUICK_PRICE_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = numericPrice == preset.toString(),
                            onClick = { priceText = "$preset جنيه" },
                            label = { Text("$preset ج") },
                        )
                    }
                }

                // Payment method presets & details
                Text(
                    text = "طريقة الدفع واستلام الكود",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PAYMENT_METHOD_PRESETS.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = {
                                selectedMethod = method
                                val stripped = PAYMENT_METHOD_PRESETS.fold(purchaseContact) { acc, preset ->
                                    acc.removePrefix("$preset:").removePrefix(preset).trim()
                                }
                                purchaseContact = if (stripped.isNotBlank()) {
                                    "$method: $stripped"
                                } else {
                                    "$method: "
                                }
                            },
                            label = { Text(method, maxLines = 1) },
                        )
                    }
                }
                OutlinedTextField(
                    value = purchaseContact,
                    onValueChange = { purchaseContact = it },
                    label = { Text("رقم المحفظة / الحساب وتعليمات الدفع") },
                    placeholder = { Text("مثال: فودافون كاش 010xxxxxxxx ثم أرسل إيصال التحويل في الدعم المباشر") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("course_payment_info_input"),
                )

                // Student preview
                if (priceText.isNotBlank() || purchaseContact.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFEF3C7).copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "معاينة ما يراه الطالب:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E),
                            )
                            Text(
                                text = listOfNotNull(
                                    priceText.takeIf { it.isNotBlank() }?.let { "السعر: $it" },
                                    purchaseContact.takeIf { it.isNotBlank() },
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F),
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onSavePricing(paid, priceText.trim(), purchaseContact.trim()) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_course_pricing_button"),
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (paid) "حفظ السعر وطريقة الدفع" else "حفظ ككورس مجاني", fontWeight = FontWeight.Bold)
            }

            if (paid || codes.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "أكواد تفعيل الكورس",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                // Mode switch: Auto-generate vs Custom code
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = codeMode == 0,
                        onClick = { codeMode = 0 },
                        label = { Text("توليد تلقائي", maxLines = 1) },
                        leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f).testTag("code_mode_auto_chip"),
                    )
                    FilterChip(
                        selected = codeMode == 1,
                        onClick = { codeMode = 1 },
                        label = { Text("إنشاء كود مخصص", maxLines = 1) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f).testTag("code_mode_custom_chip"),
                    )
                }

                if (codeMode == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(1, 5, 10, 25).forEach { count ->
                            FilterChip(
                                selected = batchCount == count,
                                onClick = { batchCount = count },
                                label = { Text("$count") },
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = customCode,
                        onValueChange = { customCode = it.uppercase().replace(" ", "") },
                        label = { Text("اكتب الكود المخصص") },
                        placeholder = { Text("مثال: ARABIC2027") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("custom_course_code_input"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = maxUsesText,
                        onValueChange = { maxUsesText = it.filter(Char::isDigit).take(4) },
                        label = { Text("عدد الطلاب لكل كود") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = codeNote,
                        onValueChange = { codeNote = it },
                        label = { Text("ملاحظة (اختياري)") },
                        placeholder = { Text("مجموعة أ") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val maxUses = maxUsesText.toIntOrNull()?.coerceIn(1, 5000) ?: 1
                            if (codeMode == 1) {
                                val clean = customCode.trim()
                                if (clean.length < 4) {
                                    onNotify("اكتب كود مخصص لا يقل عن 4 حروف أو أرقام.")
                                    return@Button
                                }
                                onGenerateCodes(1, maxUses, codeNote, clean)
                                customCode = ""
                                codeNote = ""
                            } else {
                                onGenerateCodes(batchCount, maxUses, codeNote, "")
                                codeNote = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("generate_course_codes_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (codeMode == 1) "إنشاء الكود المخصص" else "توليد $batchCount كود تلقائياً",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                        text = "لا توجد أكواد لهذا الكورس بعد. أنشئ كوداً مخصصاً أو ولّد أكواداً تلقائياً.",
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
