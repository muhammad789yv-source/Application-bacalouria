package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.MediaAttachment
import com.example.utils.ForumMediaLimits
import com.example.utils.VoiceNotePlayer
import com.example.utils.VoiceNoteRecorder
import com.example.utils.buildLinkAttachment
import com.example.utils.decodeBase64Bitmap
import com.example.utils.encodeFileUriToAttachment
import com.example.utils.encodeImageUriToAttachment
import com.example.utils.formatDurationSeconds
import com.example.utils.openForumAttachment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Compact toolbar letting students attach an image, file/PDF (or HTTPS link), or record a voice note.
 * Handles PickVisualMedia (zero-permission), OpenDocument (zero-permission), and RECORD_AUDIO runtime flow.
 */
@Composable
fun ForumAttachmentControls(
    pendingAttachment: MediaAttachment?,
    onAttachmentReady: (MediaAttachment?) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember(context) { VoiceNoteRecorder(context) }

    var isProcessing by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var showFileOrLinkDialog by remember { mutableStateOf(false) }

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
                    recorder.stopAndEncode()
                        .onSuccess { onAttachmentReady(it) }
                        .onFailure { onNotify(it.localizedMessage ?: "تعذر حفظ التسجيل الصوتي.") }
                    isProcessing = false
                }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            encodeImageUriToAttachment(context, uri)
                .onSuccess { onAttachmentReady(it) }
                .onFailure { onNotify(it.localizedMessage ?: "تعذر إرفاق الصورة.") }
            isProcessing = false
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessing = true
            encodeFileUriToAttachment(context, uri)
                .onSuccess { onAttachmentReady(it) }
                .onFailure { onNotify(it.localizedMessage ?: "تعذر إرفاق الملف.") }
            isProcessing = false
        }
    }

    val startRecording: () -> Unit = {
        recorder.start()
            .onSuccess {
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
            onNotify("تم رفض إذن الميكروفون — اسمح به من إعدادات التطبيق لإرسال تسجيل صوتي.")
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (pendingAttachment != null) {
            PendingAttachmentPreview(
                attachment = pendingAttachment,
                onRemove = { onAttachmentReady(null) },
            )
            Spacer(modifier = Modifier.height(6.dp))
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
                        text = "جاري التسجيل... ${formatDurationSeconds(recordingSeconds)} / 0:30",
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
                                recorder.stopAndEncode()
                                    .onSuccess { onAttachmentReady(it) }
                                    .onFailure { onNotify(it.localizedMessage ?: "تعذر حفظ التسجيل.") }
                                isProcessing = false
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
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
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
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                        text = "جاري تجهيز المرفق...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "صورة • ملف/رابط • صوت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                filePicker.launch(arrayOf("application/pdf", "application/*", "text/*"))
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
    onRemove: () -> Unit,
) {
    val thumb = remember(attachment.base64) {
        if (attachment.type == "IMAGE") decodeBase64Bitmap(attachment.base64) else null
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
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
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
                Text(
                    text = when (attachment.type) {
                        "IMAGE" -> "صورة مضغوطة جاهزة للإرسال"
                        "AUDIO" -> "تسجيل صوتي • ${formatDurationSeconds(attachment.durationSec)}"
                        else -> if (!attachment.url.isNullOrBlank()) "رابط خارجي مرفق" else "ملف مرفق جاهز"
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
                    Text("اختيار ملف من الهاتف (حتى 250KB)")
                }
                Text(
                    text = "أو أرفق رابط Google Drive / PDF للملفات الكبيرة:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = linkTitle,
                    onValueChange = { if (it.length <= 120) linkTitle = it },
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
) {
    val context = LocalContext.current
    var showFullImage by remember { mutableStateOf(false) }

    when (attachment.type) {
        "IMAGE" -> {
            val bitmap = remember(attachment.base64) { decodeBase64Bitmap(attachment.base64) }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = attachment.name.ifBlank { "صورة مرفقة" },
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 220.dp)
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
                                bitmap = bitmap.asImageBitmap(),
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
                        onClick = {
                            val b64 = attachment.base64
                            if (b64.isNullOrBlank()) {
                                onNotify("تعذر تشغيل التسجيل الصوتي.")
                            } else {
                                audioPlayer.playOrStop(itemKey, b64, onPlayingAudioChanged)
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
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "إيقاف الصوت" else "تشغيل التسجيل الصوتي",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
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
                        Text(
                            text = "${if (isPlaying) "جاري التشغيل" else "تسجيل صوتي"} • ${formatDurationSeconds(attachment.durationSec)}",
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
                    .clickable {
                        openForumAttachment(context, attachment)
                            .onFailure { onNotify("لا يوجد تطبيق مناسب لفتح هذا الملف على جهازك.") }
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.name.ifBlank { "ملف مرفق" },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (!attachment.url.isNullOrBlank()) "اضغط لفتح الرابط / التنزيل" else "اضغط لفتح الملف المرفق",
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
            }
        }
    }
}
