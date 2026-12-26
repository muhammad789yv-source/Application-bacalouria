package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.StudyVideo
import com.example.data.VideoAdminApi
import com.example.utils.CoverImageEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * شيت «تعديل الفيديو»: بيعدّل بيانات الفيديو نفسه — الاسم، الرابط، والغلاف —
 * من غير ما يلمس باقي الحقول (الوصف، الصف، الترم، النشر، صاحب الفيديو).
 *
 * المادة بتتختار من نفس قايمة المواد اللي في فورم الإضافة، ومعاها «＋ مادة جديدة»
 * عشان لو المادة مش موجودة يضيفها من هنا على طول.
 *
 * الحفظ بيروح لـ VideoAdminApi.updateVideo، فالكتابة كلها في ملف واحد.
 */
@Composable
fun EditVideoDialog(
    video: StudyVideo,
    subjectOptions: List<String>,
    isSaving: Boolean,
    onAddSubject: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (VideoAdminApi.VideoEdit, CoverImageEncoder.EncodedCover?, Boolean) -> Unit,
) {
    var title by remember(video.id) { mutableStateOf(video.title) }
    var subject by remember(video.id) { mutableStateOf(video.subject) }
    var videoUrl by remember(video.id) { mutableStateOf(video.videoUrl) }
    var description by remember(video.id) { mutableStateOf(video.description) }
    var thumbnailUrl by remember(video.id) { mutableStateOf(video.thumbnailUrl.orEmpty()) }
    var newSubjectOpen by remember { mutableStateOf(false) }
    var newSubjectText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    // الغلاف: الخيار الأساسي صورة من الموبايل بتتصغّر وبتترفع، والرابط بقى خيار ثانوي.
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedCover by remember { mutableStateOf<CoverImageEncoder.EncodedCover?>(null) }
    var pickedPreview by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var coverBusy by remember { mutableStateOf(false) }
    var removeCover by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coverBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { CoverImageEncoder.encode(context, uri) }
            coverBusy = false
            result.onSuccess { encoded ->
                pickedCover = encoded
                pickedPreview = runCatching {
                    val bytes = android.util.Base64.decode(encoded.base64, android.util.Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
                removeCover = false
                errorText = null
            }.onFailure { errorText = it.localizedMessage ?: "مش قادرين نجهّز الصورة دي." }
        }
    }

    val youtubeFrame = remember(video.youtubeId, videoUrl) {
        youtubeCoverUrl(video.youtubeId ?: videoUrl)
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("تعديل الفيديو", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم الفيديو") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_video_title"),
                )

                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("رابط الفيديو (لينك)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_video_url"),
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("الوصف (اختياري)") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_video_description"),
                )

                Text(
                    text = "المادة",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjectOptions) { option ->
                        FilterChip(
                            selected = subject == option,
                            onClick = { subject = option },
                            label = { Text(option) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { newSubjectOpen = !newSubjectOpen },
                            label = { Text("＋ مادة جديدة") },
                        )
                    }
                }

                if (newSubjectOpen) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newSubjectText,
                            onValueChange = { newSubjectText = it },
                            label = { Text("اسم المادة") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val clean = newSubjectText.trim()
                                if (clean.isEmpty()) {
                                    errorText = "اكتب اسم المادة الأول."
                                } else {
                                    onAddSubject(clean)
                                    subject = clean
                                    newSubjectText = ""
                                    newSubjectOpen = false
                                    errorText = null
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ضيف")
                        }
                    }
                }

                Text(
                    text = "الغلاف",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                val previewBitmap = pickedPreview
                when {
                    previewBitmap != null -> Image(
                        bitmap = previewBitmap,
                        contentDescription = "الغلاف الجديد",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                    )
                    !removeCover && !video.thumbnailUrl.isNullOrBlank() -> AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = "الغلاف الحالي",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                    )
                    else -> Unit
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { coverPicker.launch("image/*") },
                        enabled = !coverBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("edit_video_pick_cover"),
                    ) {
                        if (coverBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("صورة من الجهاز")
                        }
                    }
                    if (previewBitmap != null || !video.thumbnailUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                pickedCover = null
                                pickedPreview = null
                                removeCover = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(46.dp),
                        ) {
                            Text("امسح")
                        }
                    }
                }
                Text(
                    text = "بنصغّر الصورة على الجهاز (أقصى 1280 بكسل، أقل من 400 كيلوبايت) قبل رفعها.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = thumbnailUrl,
                    onValueChange = { thumbnailUrl = it },
                    label = { Text("أو رابط غلاف (اختياري)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_video_cover"),
                )
                if (youtubeFrame != null) {
                    OutlinedButton(
                        onClick = {
                            thumbnailUrl = youtubeFrame
                            removeCover = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("استخدم صورة من الفيديو كغلاف")
                    }
                }

                errorText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanUrl = videoUrl.trim()
                    when {
                        cleanTitle.length < 2 -> errorText = "اسم الفيديو قصير جداً."
                        cleanUrl.isEmpty() && video.videoBlobId.isNullOrBlank() ->
                            errorText = "لازم رابط فيديو أو ملف مرفوع."
                        else -> {
                            errorText = null
                            onSave(
                                VideoAdminApi.VideoEdit(
                                    title = cleanTitle,
                                    subject = subject.ifBlank { "عام" },
                                    videoUrl = cleanUrl,
                                    thumbnailUrl = thumbnailUrl.trim().ifBlank { null },
                                    description = description.trim(),
                                ),
                                pickedCover,
                                removeCover && pickedCover == null,
                            )
                        }
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("edit_video_save"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("بنحفظ…")
                } else {
                    Text("حفظ التعديلات", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("إلغاء") }
        },
    )
}

/** غلاف يوتيوب الجاهز من معرّف الفيديو أو من الرابط. */
private fun youtubeCoverUrl(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val value = raw.trim()
    val id = when {
        value.matches(Regex("[A-Za-z0-9_-]{11}")) -> value
        value.contains("youtu.be/") -> value.substringAfter("youtu.be/").take(11)
        value.contains("v=") -> value.substringAfter("v=").take(11)
        value.contains("/embed/") -> value.substringAfter("/embed/").take(11)
        value.contains("/shorts/") -> value.substringAfter("/shorts/").take(11)
        else -> null
    }
    return id?.takeIf { it.length == 11 }?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
}
