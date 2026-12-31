package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Max decoded JPEG bytes for an inline question header image (keeps Base64 <= ~375 KB, safely below 520 KB rule & 1 MiB doc limit). */
private const val QUESTION_IMAGE_MAX_BYTES = 280_000
private const val QUESTION_IMAGE_MAX_DIMENSION = 1024

suspend fun encodeQuestionHeaderImage(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("تعذّر قراءة الصورة المختارة.")
        }
        var sample = 1
        while (bounds.outWidth / sample > QUESTION_IMAGE_MAX_DIMENSION * 2 ||
            bounds.outHeight / sample > QUESTION_IMAGE_MAX_DIMENSION * 2
        ) {
            sample *= 2
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("تعذّر فتح ملف الصورة.")

        var current = scaleBitmapToFit(decoded, QUESTION_IMAGE_MAX_DIMENSION)
        var quality = 78
        var bytes = compressJpeg(current, quality)
        while (bytes.size > QUESTION_IMAGE_MAX_BYTES) {
            when {
                quality > 35 -> {
                    quality -= 12
                    bytes = compressJpeg(current, quality)
                }
                maxOf(current.width, current.height) > 420 -> {
                    current = scaleBitmapToFit(current, (maxOf(current.width, current.height) * 3) / 4)
                    bytes = compressJpeg(current, quality)
                }
                else -> error("حجم الصورة كبير جداً حتى بعد الضغط، اختر صورة أصغر.")
            }
        }
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}

/**
 * Compact JPEG Base64 encoder for MCQ choice images, exam question photos, and student essay uploads.
 * Keeps individual images small (~60–90 KB decoded) so multi-image exams stay well below Firestore's 1 MiB limit.
 */
suspend fun encodeCompactExamImage(
    context: Context,
    uri: Uri,
    maxDimension: Int = 720,
    maxBytes: Int = 85_000,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("تعذّر قراءة الصورة المختارة.")
        }
        var sample = 1
        while (bounds.outWidth / sample > maxDimension * 2 || bounds.outHeight / sample > maxDimension * 2) {
            sample *= 2
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("تعذّر فتح ملف الصورة.")

        var current = scaleBitmapToFit(decoded, maxDimension)
        var quality = 72
        var bytes = compressJpeg(current, quality)
        while (bytes.size > maxBytes) {
            when {
                quality > 34 -> {
                    quality -= 12
                    bytes = compressJpeg(current, quality)
                }
                maxOf(current.width, current.height) > 320 -> {
                    current = scaleBitmapToFit(current, (maxOf(current.width, current.height) * 3) / 4)
                    bytes = compressJpeg(current, quality)
                }
                else -> error("حجم الصورة كبير جداً، اختر صورة أصغر.")
            }
        }
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}

private fun scaleBitmapToFit(source: Bitmap, maxDimension: Int): Bitmap {
    val longest = maxOf(source.width, source.height)
    if (longest <= maxDimension) return source
    val ratio = maxDimension.toFloat() / longest.toFloat()
    val width = (source.width * ratio).toInt().coerceAtLeast(1)
    val height = (source.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, width, height, true)
}

private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
    return output.toByteArray()
}

private fun decodeBase64ToImageBitmap(rawBase64: String): ImageBitmap? = runCatching {
    val cleaned = rawBase64.substringAfter("base64,", rawBase64).trim()
    if (cleaned.isEmpty()) return@runCatching null
    val bytes = Base64.decode(cleaned, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

/**
 * Displays a crisp, rounded question header image (supports inline Base64 JPEG or HTTPS URL).
 * Tapping opens a fullscreen zoom dialog so students can inspect diagrams, equations, or maps clearly.
 */
@Composable
fun QuestionHeaderImage(
    imageBase64: String,
    imageUrl: String = "",
    modifier: Modifier = Modifier,
    maxHeight: Dp = 220.dp,
    onDarkBackground: Boolean = false,
) {
    val hasBase64 = imageBase64.isNotBlank()
    val hasUrl = imageUrl.isNotBlank()
    if (!hasBase64 && !hasUrl) return

    val decodedBitmap = remember(imageBase64) {
        if (hasBase64) decodeBase64ToImageBitmap(imageBase64) else null
    }
    if (decodedBitmap == null && !hasUrl) return

    var showFullscreen by remember { mutableStateOf(false) }
    val borderColor = if (onDarkBackground) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.outlineVariant
    val containerColor = if (onDarkBackground) Color(0xFF0A1429) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = maxHeight)
            .clip(RoundedCornerShape(14.dp))
            .clickable { showFullscreen = true }
            .testTag("question_header_image"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (decodedBitmap != null) {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = "صورة رأس السؤال — اضغط للتكبير",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = maxHeight)
                        .align(Alignment.Center),
                )
            } else {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "صورة رأس السؤال — اضغط للتكبير",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = maxHeight)
                        .align(Alignment.Center),
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xAA000000),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.ZoomIn,
                        contentDescription = "تكبير الصورة",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEE050A14))
                    .clickable { showFullscreen = false },
            ) {
                if (decodedBitmap != null) {
                    Image(
                        bitmap = decodedBitmap,
                        contentDescription = "معاينة صورة السؤال بالحجم الكامل",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .align(Alignment.Center),
                    )
                } else {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = "معاينة صورة السؤال بالحجم الكامل",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .align(Alignment.Center),
                    )
                }
                IconButton(
                    onClick = { showFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color(0x99000000), CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "إغلاق المعاينة",
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * Zero-permission Photo Picker control for attaching an image to the question header.
 * Compresses automatically on-device to JPEG Base64 ready for Firestore.
 */
@Composable
fun QuestionImagePickerField(
    imageBase64: String,
    imageUrl: String = "",
    onDarkBackground: Boolean = false,
    accentColor: Color = if (onDarkBackground) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary,
    onImagePicked: (String) -> Unit,
    onRemoveImage: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isEncoding by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isEncoding = true
        scope.launch {
            encodeQuestionHeaderImage(context, uri)
                .onSuccess { b64 -> onImagePicked(b64) }
                .onFailure { err -> onError(err.localizedMessage ?: "تعذّر تجهيز الصورة.") }
            isEncoding = false
        }
    }

    val hasImage = imageBase64.isNotBlank() || imageUrl.isNotBlank()
    val textColor = if (onDarkBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val mutedColor = if (onDarkBackground) Color(0xFFB7C4DC) else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (onDarkBackground) accentColor.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasImage) {
            QuestionHeaderImage(
                imageBase64 = imageBase64,
                imageUrl = imageUrl,
                maxHeight = 160.dp,
                onDarkBackground = onDarkBackground,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !isEncoding,
                    border = BorderStroke(1.dp, borderColor),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("change_question_image_button"),
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تغيير الصورة", color = textColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = onRemoveImage,
                    enabled = !isEncoding,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444)),
                    modifier = Modifier.height(48.dp).testTag("remove_question_image_button"),
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف الصورة", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إزالة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            OutlinedButton(
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !isEncoding,
                border = BorderStroke(1.dp, borderColor),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_question_image_button"),
            ) {
                if (isEncoding) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accentColor)
                    Spacer(Modifier.width(8.dp))
                    Text("جاري ضغط الصورة...", color = mutedColor, style = MaterialTheme.typography.labelMedium)
                } else {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "رفع صورة في رأس السؤال (اختياري)",
                        color = textColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
