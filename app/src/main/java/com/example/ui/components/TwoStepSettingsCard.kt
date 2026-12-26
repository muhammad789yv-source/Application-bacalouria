package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg
import com.example.utils.AppPreferences
import com.example.utils.AppSecurityManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TwoStepSettingsCard(
    userEmail: String?,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val security = remember(context) { AppSecurityManager.get(context) }
    val secState by security.state.collectAsStateWithLifecycle()
    val preferences = remember(context) { AppPreferences.get(context) }
    val appSettings by preferences.state.collectAsStateWithLifecycle()
    val deviceLockAvailable = remember(context) { security.isDeviceCredentialAvailable(context) }

    var showPinDialog by remember { mutableStateOf(false) }
    var selectedPinLength by remember { mutableStateOf(6) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var generatedCodes by remember { mutableStateOf<List<String>?>(null) }

    val timeoutChoices = remember {
        listOf(
            0 to "فوراً",
            60 to "دقيقة",
            300 to "5 دقائق",
            900 to "15 دقيقة",
        )
    }

    val lastUnlockText = remember(secState.lastUnlockTimeMs, secState.lastUnlockMethod) {
        if (secState.lastUnlockTimeMs <= 0L) {
            null
        } else {
            val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
            val method = secState.lastUnlockMethod.ifBlank { "التحقق بخطوتين" }
            "آخر فتح: ${fmt.format(Date(secState.lastUnlockTimeMs))} ($method)"
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (secState.enabled) PriorityLow.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        shadowElevation = 2.dp,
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
                    shape = RoundedCornerShape(14.dp),
                    color = if (secState.enabled) PriorityLowBg else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = if (secState.enabled) PriorityLow else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مركز الأمان والتحقق بخطوتين",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (secState.enabled) "مفعّل — حماية متعددة الطبقات" else "غير مفعّل — أضف PIN أو البصمة",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (secState.enabled) PriorityLow else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = secState.enabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            if (!secState.hasPin && !secState.deviceLockEnabled) {
                                showPinDialog = true
                                onNotify("أنشئ رمز PIN أولاً لتفعيل التحقق بخطوتين.")
                            } else {
                                security.setEnabled(true)
                                onNotify("تم تفعيل التحقق بخطوتين بنجاح.")
                            }
                        } else {
                            security.setEnabled(false)
                            onNotify("تم إيقاف قفل التحقق بخطوتين.")
                        }
                    },
                    modifier = Modifier.testTag("two_step_enable_switch"),
                )
            }

            if (secState.pausedForUserChoice) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "تم إيقاف التحقق بخطوتين مؤقتاً بعد الإصلاح",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "تم إصلاح عرض عدد أرقام الرمز (6 أو 4 أرقام). يمكنك الآن ترك القفل متوقفاً أو إعادة تفعيله باختيارك.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { security.dismissPausedBanner() }) {
                                Text("إبقاء متوقفاً")
                            }
                            TextButton(onClick = {
                                selectedPinLength = if (secState.pinLength == 4) 4 else 6
                                newPin = ""
                                confirmPin = ""
                                pinError = null
                                showPinDialog = true
                            }) {
                                Text("إعادة التعيين والتفعيل", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Step 1 Badge + Activity Log
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PriorityLow, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الخطوة الأولى: حساب Google موثّق", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = userEmail ?: "متصل بأمان عبر Credential Manager",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (lastUnlockText != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                            Text(
                                text = lastUnlockText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // Step 2: PIN
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        val pinTitle = when (secState.pinLength) {
                            6 -> "رمز PIN للتطبيق (6 أرقام)"
                            5 -> "رمز PIN للتطبيق (5 أرقام)"
                            4 -> "رمز PIN للتطبيق (4 أرقام)"
                            else -> "رمز PIN للتطبيق (4 أو 6 أرقام)"
                        }
                        Text(pinTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (secState.hasPin) "محمي بتشفير PBKDF2-SHA256 مع حظر تصاعدي للمحاولات" else "غير مُعيّن بعد — اختياري تماماً",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            selectedPinLength = if (secState.pinLength == 4) 4 else 6
                            newPin = ""
                            confirmPin = ""
                            pinError = null
                            showPinDialog = true
                        },
                        modifier = Modifier.testTag("two_step_set_pin_button"),
                    ) {
                        Text(if (secState.hasPin) "تغيير" else "تعيين")
                    }
                }
                if (secState.hasPin) {
                    TextButton(
                        onClick = {
                            security.clearPinAndDisable()
                            onNotify("تم حذف رمز الحماية وإيقاف التحقق بخطوتين.")
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("إلغاء وحذف الرمز نهائياً", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Step 2: Device Biometric / Screen Lock
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("البصمة / قفل الجهاز", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (deviceLockAvailable) {
                            "استخدم بصمة الإصبع أو الوجه أو نمط الهاتف"
                        } else {
                            "فعّل قفل شاشة في إعدادات هاتفك أولاً"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = secState.deviceLockEnabled,
                    enabled = deviceLockAvailable,
                    onCheckedChange = { enabled ->
                        security.setDeviceLockEnabled(enabled)
                        if (enabled && !secState.enabled) {
                            security.setEnabled(true)
                        }
                        onNotify(
                            if (enabled) "تم تفعيل التحقق بالبصمة / قفل الجهاز."
                            else "تم إيقاف التحقق بقفل الجهاز.",
                        )
                    },
                    modifier = Modifier.testTag("two_step_device_lock_switch"),
                )
            }

            // Screen Privacy (FLAG_SECURE)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.ScreenshotMonitor, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("منع لقطات وتسجيل الشاشة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "إجباري لحماية بياناتك — بيمنع لقطات الشاشة وتسجيلها، لكنه مايمنعش كاميرا مصوّبة على الشاشة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // إجبارية: مفيش Switch، بس شارة «إجباري». العلَم بيتحط على مستوى التطبيق
                // في MainActivity، ومفيش أي مسار بيشيله.
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("two_step_screen_privacy_badge"),
                ) {
                    Text(
                        text = "إجباري",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            // Auto-lock on background toggle + timeout selector
            if (secState.enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("إعادة القفل عند مغادرة التطبيق", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "يطلب التحقق مجدداً عند العودة بعد المهلة المحددة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = secState.relockOnBackground,
                            onCheckedChange = { security.setRelockOnBackground(it) },
                        )
                    }
                    if (secState.relockOnBackground) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(timeoutChoices) { (sec, label) ->
                                FilterChip(
                                    selected = secState.autoLockTimeoutSeconds == sec,
                                    onClick = { security.setAutoLockTimeoutSeconds(sec) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }

            // Immediate Lock / Test Button when enabled
            if (secState.enabled && (secState.hasPin || secState.deviceLockEnabled)) {
                Button(
                    onClick = {
                        if (security.lockNow()) {
                            onNotify("تم قفل التطبيق فعلياً — أدخل رمزك أو البصمة لفتحه.")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("two_step_lock_now_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("قفل التطبيق الآن واختبار الحماية", fontWeight = FontWeight.Bold)
                }
            }

            // Recovery Backup Codes Button
            OutlinedButton(
                onClick = {
                    val codes = security.generateBackupCodes()
                    generatedCodes = codes
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("two_step_backup_codes_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (secState.backupCodesRemaining > 0) {
                        "تجديد رموز الاسترداد (متبقي ${secState.backupCodesRemaining})"
                    } else {
                        "توليد رموز استرداد للطوارئ"
                    },
                )
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (secState.hasPin) "تغيير رمز PIN" else "تعيين رمز PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "اختر طول رمز الحماية:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6 to "6 أرقام (موصى به)", 4 to "4 أرقام").forEach { (len, label) ->
                            FilterChip(
                                selected = selectedPinLength == len,
                                onClick = {
                                    selectedPinLength = len
                                    if (newPin.length > len) newPin = newPin.take(len)
                                    if (confirmPin.length > len) confirmPin = confirmPin.take(len)
                                    pinError = null
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = {
                            if (it.length <= selectedPinLength) {
                                newPin = it.filter { c -> c.isDigit() }
                                pinError = null
                            }
                        },
                        label = { Text("الرمز الجديد ($selectedPinLength أرقام)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("two_step_new_pin_input"),
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = {
                            if (it.length <= selectedPinLength) {
                                confirmPin = it.filter { c -> c.isDigit() }
                                pinError = null
                            }
                        },
                        label = { Text("تأكيد الرمز ($selectedPinLength أرقام)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("two_step_confirm_pin_input"),
                    )
                    pinError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            newPin.length != selectedPinLength -> pinError = "يجب أن يتكون الرمز من $selectedPinLength أرقام بالضبط."
                            newPin != confirmPin -> pinError = "الرمزان غير متطابقين."
                            else -> {
                                security.setPin(newPin)
                                security.setEnabled(true)
                                showPinDialog = false
                                onNotify("تم حفظ رمز PIN ($selectedPinLength أرقام) وتفعيل التحقق بخطوتين.")
                            }
                        }
                    },
                    modifier = Modifier.testTag("two_step_save_pin_button"),
                ) {
                    Text("حفظ وتفعيل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("إلغاء") }
            },
        )
    }

    generatedCodes?.let { codes ->
        val joined = codes.joinToString("\n")
        AlertDialog(
            onDismissRequest = { generatedCodes = null },
            title = { Text("رموز الاسترداد (احفظها الآن)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "احتفظ بهذه الرموز في مكان آمن. كل رمز يعمل مرة واحدة فقط ولن يظهر مجدداً:",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = joined,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("Recovery Codes", joined))
                            onNotify("تم نسخ رموز الاسترداد.")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("نسخ الرموز")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { generatedCodes = null }) { Text("حفظتها") }
            },
        )
    }
}
