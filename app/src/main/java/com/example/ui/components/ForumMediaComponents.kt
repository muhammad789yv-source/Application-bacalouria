package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.FileBlobRepository
import com.example.utils.CrashReporter
import com.example.data.MediaAttachment
import com.example.utils.ForumMediaLimits
import com.example.utils.VoiceNotePlayer
import com.example.utils.VoiceNoteRecorder
import com.example.utils.buildLinkAttachment
import com.example.utils.decodeBase64Bitmap
import com.example.utils.decodeSafeBitmapFromFile
import com.example.utils.encodeFileUriToAttachment
import com.example.utils.encodeImageUriToAttachment
import com.example.utils.formatDurationSeconds
import com.example.utils.openForumAttachmentAsync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Compact toolbar letting students attach a high-res image, file/PDF up to 50 MB (or HTTPS link),
 * or record a voice note up to 10 minutes via chunked cloud storage.
 */
@Composable
fun ForumAttachmentControls(
    pendingAttachment: MediaAttachment?,
    onAttachmentReady: (MediaAttachment?) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
    blobRepository: FileBlobRepository? = null,
    onOpenSettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember(context) { VoiceNoteRecorder(context) }

    var isProcessing by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableStateOf<Float?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var showFileOrLinkDialog by remember { mutableStateOf(false) }
    var micDeniedBanner by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) recorder.cancel() else recorder.release()
        }
    }

    LaunchedEffect(isRecording) {
        if (!isRecording) {
            recordingSeconds = 0L
            return@LaunchedEffect
        }
        while (isRecording && recordingSeconds < ForumMediaLimits.MAX_AUDIO_DURATION_SEC) {
            delay(1000L)
            if (isRecording) {
                recordingSeconds += 1L
                if (recordingSeconds >= ForumMediaLimits.MAX_AUDIO_DURATION_SEC) {
                    isRecording = false
                    isProcessing = true
                    uploadProgress = 0f
                    recorder.stopAndEncode(
                        blobRepository = blobRepository,
                        onProgress = { uploadProgress = it },
                    ).onSuccess { onAttachmentReady(it) }
                        .onFailure { onNotify(it.localizedMessage ?: "تعذر حفظ التسجيل الصوتي.") }
                    isProcessing = false
                    uploadProgress = null
                }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        CrashReporter.mark(context, "تم اختيار صورة")
        scope.launch {
            isProcessing = true
            uploadProgress = 0f
            encodeImageUriToAttachment(
                context = context,
                uri = uri,
                blobRepository = blobRepository,
                onProgress = { uploadProgress = it },
            ).onSuccess {
                CrashReporter.mark(context, "الصورة اتجهزت")
                onAttachmentReady(it)
            }
                .onFailure { onNotify(it.localizedMessage ?: "تعذر إرفاق الصورة.") }
            isProcessing = false
            uploadProgress = null
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        CrashReporter.mark(context, "تم اختيار ملف")
        scope.launch {
            isProcessing = true
            uploadProgress = 0f
            encodeFileUriToAttachment(
                context = context,
                uri = uri,
                blobRepository = blobRepository,
                onProgress = { uploadProgress = it },
            ).onSuccess {
                CrashReporter.mark(context, "الملف اتجهز")
                onAttachmentReady(it)
            }
                .onFailure { onNotify(it.localizedMessage ?: "تعذر إرفاق الملف.") }
            isProcessing = false
            uploadProgress = null
        }
    }

    val startRecording: () -> Unit = {
        micDeniedBanner = false
        CrashReporter.mark(context, "بدء التسجيل الصوتي")
        recorder.start()
            .onSuccess {
                CrashReporter.mark(context, "التسجيل بدأ")
                recordingSeconds = 0L
                isRecording = true
            }
            .onFailure {
                onNotify("تعذر تشغيل الميكروفون. تأكد من الصلاحية وأعد المحاولة.")
            }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startRecording()
        } else {
            micDeniedBanner = true
            onNotify("تم رفض إذن الميكروفون — افتح الإعدادات للسماح بالتسجيل الصوتي.")
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (micDeniedBanner) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "الميكروفون غير مسموح به حالياً.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    if (onOpenSettings != null) {
                        TextButton(
                            onClick = {
                                micDeniedBanner = false
                                onOpenSettings()
                            },
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("الإعدادات", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = { micDeniedBanner = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "إخفاء التنبيه", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (pendingAttachment != null) {
            PendingAttachmentPreview(
                attachment = pendingAttachment,
                blobRepository = blobRepository,
                onRemove = { onAttachmentReady(null) },
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        val shownUploadProgress = uploadProgress
        if (isProcessing && shownUploadProgress != null) {
            val pct = (shownUploadProgress * 100f).toInt().coerceIn(0, 100)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (pct in 1..99) "جاري رفع المرفق... $pct%" else "جاري تجهيز المرفق...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                LinearProgressIndicator(
                    progress = { shownUploadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (isRecording) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = "جاري التسجيل... ${formatDurationSeconds(recordingSeconds)} / 10:00",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            isRecording = false
                            recorder.cancel()
                        },
                        modifier = Modifier.testTag("cancel_voice_recording_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إلغاء التسجيل",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    IconButton(
                        onClick = {
                            isRecording = false
                            scope.launch {
                                isProcessing = true
                                uploadProgress = 0f
                                recorder.stopAndEncode(
                                    blobRepository = blobRepository,
                                    onProgress = { uploadProgress = it },
                                ).onSuccess { onAttachmentReady(it) }
                                    .onFailure { onNotify(it.localizedMessage ?: "تعذر حفظ التسجيل.") }
                                isProcessing = false
                                uploadProgress = null
                            }
                        },
                        modifier = Modifier.testTag("stop_voice_recording_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = "إيقاف وحفظ التسجيل",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    enabled = !isProcessing,
                    onClick = {
                        CrashReporter.mark(context, "فتح معرض الصور")
                        try {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        } catch (e: Exception) {
                            onNotify("تعذر فتح معرض الصور على الجهاز ده.")
                            CrashReporter.clearSteps(context)
                        }
                    },
                    modifier = Modifier.testTag("attach_image_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = "إرفاق صورة",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }

                IconButton(
                    enabled = !isProcessing,
                    onClick = { showFileOrLinkDialog = true },
                    modifier = Modifier.testTag("attach_file_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AttachFile,
                        contentDescription = "إرفاق ملف أو رابط PDF",
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }

                IconButton(
                    enabled = !isProcessing,
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            startRecording()
                        } else {
                            CrashReporter.mark(context, "طلب إذن الميكروفون")
                            try {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } catch (e: Exception) {
                                onNotify("تعذر طلب إذن الميكروفون.")
                                CrashReporter.clearSteps(context)
                            }
                        }
                    },
                    modifier = Modifier.testTag("record_voice_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = "تسجيل صوتي",
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                }

                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "جاري الرفع...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "صورة عالية الدقة • ملف حتى 50MB • صوت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (showFileOrLinkDialog) {
        AttachFileOrLinkDialog(
            onDismiss = { showFileOrLinkDialog = false },
            onPickDeviceFile = {
                showFileOrLinkDialog = false
                CrashReporter.mark(context, "فتح ملف من الجهاز")
                try {
                    filePicker.launch(arrayOf("application/pdf", "application/*", "text/*"))
                } catch (e: Exception) {
                    onNotify("تعذر فتح ملفات الجهاز.")
                    CrashReporter.clearSteps(context)
                }
            },
            onAttachLink = { title, url ->
                buildLinkAttachment(title, url)
                    .onSuccess {
                        onAttachmentReady(it)
                        showFileOrLinkDialog = false
                    }
                    .onFailure { onNotify(it.localizedMessage ?: "الرابط غير صالح.") }
            },
        )
    }
}

@Composable
private fun PendingAttachmentPreview(
    attachment: MediaAttachment,
    blobRepository: FileBlobRepository?,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    var thumb by remember(attachment.base64, attachment.blobId) {
        mutableStateOf(if (attachment.type == "IMAGE") decodeBase64Bitmap(attachment.base64) else null)
    }

    LaunchedEffect(attachment.blobId) {
        if (attachment.type == "IMAGE" && thumb == null && !attachment.blobId.isNullOrBlank() && blobRepository != null) {
            val file = blobRepository.downloadBlobToCache(context, attachment.blobId, attachment.name).getOrNull()
            if (file != null) {
                thumb = withContext(Dispatchers.IO) {
                    decodeSafeBitmapFromFile(file, maxDimension = 300)
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val previewBitmap = thumb
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "معاينة الصورة المرفقة",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
            } else {
                Icon(
                    imageVector = when (attachment.type) {
                        "AUDIO" -> Icons.Filled.Mic
                        "FILE" -> Icons.Filled.Description
                        else -> Icons.Filled.Image
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.name.ifBlank { "مرفق جاهز للإرسال" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sizeLabel = if (attachment.sizeBytes > 0L) " • ${FileBlobRepository.formatBytes(attachment.sizeBytes)}" else ""
                Text(
                    text = when (attachment.type) {
                        "IMAGE" -> "صورة جاهزة للإرسال$sizeLabel"
                        "AUDIO" -> "تسجيل صوتي • ${formatDurationSeconds(attachment.durationSec)}$sizeLabel"
                        else -> if (!attachment.url.isNullOrBlank()) "رابط خارجي مرفق" else "ملف مرفق جاهز$sizeLabel"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "إزالة المرفق",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun AttachFileOrLinkDialog(
    onDismiss: () -> Unit,
    onPickDeviceFile: () -> Unit,
    onAttachLink: (title: String, url: String) -> Unit,
) {
    var linkTitle by remember { mutableStateOf("") }
    var linkUrl by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إرفاق ملف أو رابط PDF", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onPickDeviceFile,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اختيار ملف من الهاتف (حتى 50 MB)")
                }
                Text(
                    text = "أو أرفق رابط Google Drive / PDF للملفات الأكبر:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = linkTitle,
                    onValueChange = { if (it.length <= 140) linkTitle = it },
                    label = { Text("اسم الملف أو الملخص") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { if (it.length <= 800) linkUrl = it },
                    label = { Text("الرابط (https://...)") },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = linkUrl.trim().startsWith("http"),
                onClick = { onAttachLink(linkTitle, linkUrl) },
            ) {
                Text("إرفاق الرابط")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
fun ForumAttachmentViewer(
    attachment: MediaAttachment,
    itemKey: String,
    playingAudioKey: String?,
    audioPlayer: VoiceNotePlayer,
    onPlayingAudioChanged: (String?) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
    blobRepository: FileBlobRepository? = null,
    autoDownloadMedia: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showFullImage by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }

    when (attachment.type) {
        "IMAGE" -> {
            var bitmap by remember(attachment.base64, attachment.blobId) {
                mutableStateOf(decodeBase64Bitmap(attachment.base64))
            }
            val needsBlobFetch = bitmap == null && !attachment.blobId.isNullOrBlank() && blobRepository != null
            var retryNonce by remember(attachment.blobId) { mutableStateOf(0) }

            LaunchedEffect(attachment.blobId, autoDownloadMedia, retryNonce) {
                if (!needsBlobFetch || (!autoDownloadMedia && retryNonce == 0)) return@LaunchedEffect
                isDownloading = true
                downloadProgress = 0f
                blobRepository.downloadBlobToCache(
                    context = context,
                    blobId = attachment.blobId,
                    fileNameHint = attachment.name,
                    onProgress = { done, total ->
                        downloadProgress = if (total > 0) done.toFloat() / total.toFloat() else 1f
                    },
                ).onSuccess { file ->
                    val decoded = withContext(Dispatchers.IO) {
                        decodeSafeBitmapFromFile(file, maxDimension = 1400)
                    }
                    if (decoded != null) {
                        bitmap = decoded
                    } else {
                        withContext(Dispatchers.IO) {
                            blobRepository.invalidateCachedBlob(context, attachment.blobId)
                        }
                        onNotify("تعذر قراءة الصورة المرفقة — اضغط للمحاولة مرة أخرى.")
                    }
                }.onFailure {
                    onNotify("تعذر تحميل الصورة المرفقة.")
                }
                isDownloading = false
                downloadProgress = null
            }

            val shownBitmap = bitmap
            if (shownBitmap != null) {
                Image(
                    bitmap = shownBitmap.asImageBitmap(),
                    contentDescription = attachment.name.ifBlank { "صورة مرفقة" },
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showFullImage = true },
                )
                if (showFullImage) {
                    Dialog(
                        onDismissRequest = { showFullImage = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.92f))
                                .clickable { showFullImage = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = shownBitmap.asImageBitmap(),
                                contentDescription = attachment.name.ifBlank { "معاينة الصورة" },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(16.dp),
                            )
                            IconButton(
                                onClick = { showFullImage = false },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(20.dp)
                                    .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "إغلاق الصورة",
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            } else if (needsBlobFetch) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isDownloading) { retryNonce += 1 },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Download, contentDescription = "تحميل الصورة", tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attachment.name.ifBlank { "صورة مرفقة" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sizeInfo = if (attachment.sizeBytes > 0L) FileBlobRepository.formatBytes(attachment.sizeBytes) else ""
                            Text(
                                text = if (isDownloading) {
                                    "جاري التحميل... ${((downloadProgress ?: 0f) * 100f).toInt()}%"
                                } else {
                                    "اضغط لتحميل الصورة $sizeInfo".trim()
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        "AUDIO" -> {
            val isPlaying = playingAudioKey == itemKey
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                border = BorderStroke(
                    1.dp,
                    if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        enabled = !isDownloading,
                        onClick = {
                            val b64 = attachment.base64
                            val blobId = attachment.blobId
                            if (!b64.isNullOrBlank()) {
                                audioPlayer.playOrStop(itemKey, b64, onPlayingAudioChanged)
                            } else if (!blobId.isNullOrBlank() && blobRepository != null) {
                                scope.launch {
                                    isDownloading = true
                                    blobRepository.downloadBlobToCache(
                                        context = context,
                                        blobId = blobId,
                                        fileNameHint = "voice_${blobId}.m4a",
                                        onProgress = { done, total ->
                                            downloadProgress = if (total > 0) done.toFloat() / total.toFloat() else 1f
                                        },
                                    ).onSuccess { file ->
                                        audioPlayer.playOrStopFile(itemKey, file, onPlayingAudioChanged)
                                    }.onFailure {
                                        onNotify("تعذر تحميل التسجيل الصوتي.")
                                    }
                                    isDownloading = false
                                    downloadProgress = null
                                }
                            } else {
                                onNotify("تعذر تشغيل التسجيل الصوتي.")
                            }
                        },
                        modifier = Modifier.testTag("play_voice_$itemKey"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف الصوت" else "تشغيل التسجيل الصوتي",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val heights = listOf(8, 16, 12, 20, 14, 18, 10, 16, 12, 8, 14, 18, 10)
                            heights.forEachIndexed { idx, h ->
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(h.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isPlaying && idx % 2 == 0) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                            },
                                        ),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        val sizeInfo = if (attachment.sizeBytes > 0L) " • ${FileBlobRepository.formatBytes(attachment.sizeBytes)}" else ""
                        Text(
                            text = "${if (isDownloading) "جاري التحميل..." else if (isPlaying) "جاري التشغيل" else "تسجيل صوتي"} • ${formatDurationSeconds(attachment.durationSec)}$sizeInfo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        "FILE" -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isDownloading) {
                        scope.launch {
                            isDownloading = true
                            downloadProgress = 0f
                            openForumAttachmentAsync(
                                context = context,
                                attachment = attachment,
                                blobRepository = blobRepository,
                                onProgress = { downloadProgress = it },
                            ).onFailure { err ->
                                onNotify(err.localizedMessage ?: "لا يوجد تطبيق مناسب لفتح هذا الملف على جهازك.")
                            }
                            isDownloading = false
                            downloadProgress = null
                        }
                    },
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attachment.name.ifBlank { "ملف مرفق" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sizeInfo = if (attachment.sizeBytes > 0L) " • ${FileBlobRepository.formatBytes(attachment.sizeBytes)}" else ""
                            Text(
                                text = when {
                                    isDownloading -> "جاري التنزيل... ${((downloadProgress ?: 0f) * 100f).toInt()}%"
                                    !attachment.url.isNullOrBlank() && attachment.blobId.isNullOrBlank() -> "اضغط لفتح الرابط / التنزيل"
                                    else -> "اضغط لفتح الملف المرفق$sizeInfo"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = "فتح الملف",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    val shownDownloadProgress = downloadProgress
                    if (isDownloading && shownDownloadProgress != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { shownDownloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
