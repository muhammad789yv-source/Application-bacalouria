package com.example.ui.screens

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.StudyVideo
import com.example.data.VideoAdminApi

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
    onSave: (VideoAdminApi.VideoEdit) -> Unit,
) {
    var title by remember(video.id) { mutableStateOf(video.title) }
    var subject by remember(video.id) { mutableStateOf(video.subject) }
    var videoUrl by remember(video.id) { mutableStateOf(video.videoUrl) }
    var thumbnailUrl by remember(video.id) { mutableStateOf(video.thumbnailUrl.orEmpty()) }
    var newSubjectOpen by remember { mutableStateOf(false) }
    var newSubjectText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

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

                OutlinedTextField(
                    value = thumbnailUrl,
                    onValueChange = { thumbnailUrl = it },
                    label = { Text("رابط الغلاف (اختياري)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_video_cover"),
                )
                if (youtubeFrame != null) {
                    OutlinedButton(
                        onClick = { thumbnailUrl = youtubeFrame },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استخدم صورة من الفيديو كغلاف")
                    }
                }
                Text(
                    text = "لو سبت الغلاف فاضي، التطبيق بيعرض غلاف الفيديو الافتراضي.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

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
                                ),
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
