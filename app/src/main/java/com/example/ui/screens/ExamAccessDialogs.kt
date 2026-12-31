package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ExamAccessStatus
import com.example.data.formatExamDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.Calendar

private const val EXAM_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private val examCodeRandom = SecureRandom()

fun generateRandomExamCode(length: Int = 6): String = buildString(length) {
    repeat(length) {
        append(EXAM_CODE_ALPHABET[examCodeRandom.nextInt(EXAM_CODE_ALPHABET.length)])
    }
}

fun decodeCompactBase64Bitmap(base64: String): Bitmap? {
    if (base64.isBlank()) return null
    return runCatching {
        val clean = base64.substringAfter("base64,", base64)
        val bytes = Base64.decode(clean, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

@Composable
fun rememberDecodedBase64Bitmap(base64: String?): Bitmap? {
    var bitmap by remember(base64) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(base64) {
        bitmap = if (base64.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { decodeCompactBase64Bitmap(base64) }
        }
    }
    return bitmap
}

@Composable
fun ExamCoverImageBanner(
    coverBase64: String,
    title: String,
    modifier: Modifier = Modifier,
    height: Dp = 148.dp,
    cornerRadius: Dp = 16.dp,
    badgeText: String? = null,
    badgeColor: Color = Color(0xFF059669),
) {
    val bitmap = rememberDecodedBase64Bitmap(coverBase64)
    if (bitmap == null) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(cornerRadius)),
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "غلاف امتحان $title",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.08f),
                            Color.Black.copy(alpha = 0.56f),
                        ),
                    ),
                ),
        )
        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun ExamAccessCodeDialog(
    examTitle: String,
    onDismiss: () -> Unit,
    onVerify: (String) -> Boolean,
) {
    var codeInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "أدخل كود الدخول",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "هذا الامتحان «$examTitle» محمي بكود. أدخل الكود الذي حصلت عليه من المدرس للبدء.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = {
                        codeInput = it.take(32)
                        errorMsg = null
                    },
                    label = { Text("كود الامتحان") },
                    singleLine = true,
                    isError = errorMsg != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exam_access_code_input"),
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = codeInput.trim().isNotEmpty(),
                onClick = {
                    val ok = onVerify(codeInput.trim())
                    if (!ok) {
                        errorMsg = "الكود غير صحيح، تأكد من الحروف والأرقام وأعد المحاولة."
                    }
                },
                modifier = Modifier.testTag("exam_access_code_confirm"),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("دخول للامتحان")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
fun ExamSchedulePickerField(
    label: String,
    epochMs: Long,
    onPick: (Long) -> Unit,
    onClear: () -> Unit,
    testTag: String,
) {
    val context = LocalContext.current

    fun openPicker() {
        val cal = Calendar.getInstance().apply {
            if (epochMs > 0L) timeInMillis = epochMs
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val pickedCal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    set(Calendar.HOUR_OF_DAY, cal.get(Calendar.HOUR_OF_DAY))
                    set(Calendar.MINUTE, cal.get(Calendar.MINUTE))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        pickedCal.set(Calendar.HOUR_OF_DAY, hourOfDay)
                        pickedCal.set(Calendar.MINUTE, minute)
                        onPick(pickedCal.timeInMillis)
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false,
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (epochMs > 0L) formatExamDateTime(epochMs) else "بدون موعد محدد",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (epochMs > 0L) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = ::openPicker,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag(testTag),
            ) {
                Text(if (epochMs > 0L) "تعديل" else "اختيار", style = MaterialTheme.typography.labelSmall)
            }
            if (epochMs > 0L) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "مسح $label",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

fun examStatusColor(status: ExamAccessStatus): Color = when (status) {
    ExamAccessStatus.OPEN -> Color(0xFF059669)
    ExamAccessStatus.CLOSED -> Color(0xFFDC2626)
    ExamAccessStatus.NOT_STARTED -> Color(0xFFD97706)
    ExamAccessStatus.ENDED -> Color(0xFF64748B)
}
