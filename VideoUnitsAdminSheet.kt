package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.StudyVideo
import com.example.data.VideoUnit

/**
 * إدارة وحدات الكورس ودروسه من لوحة التحكم.
 *
 * بتحكم في: إضافة وحدة، تعديل اسمها، ترتيب الوحدات، ترتيب الدروس جوه الوحدة،
 * ونقل درس من وحدة لوحدة (أو لوحدة فاضية = «من غير وحدة»).
 * كل الكتابة بتروح للـ ViewModel، والترتيب بيتحفظ في حقل order على الوحدة والدرس.
 */
@Composable
fun VideoUnitsAdminSheet(
    subjects: List<String>,
    initialSubject: String,
    units: List<VideoUnit>,
    videos: List<StudyVideo>,
    onAddUnit: (subject: String, title: String) -> Unit,
    onRenameUnit: (VideoUnit, String) -> Unit,
    onDeleteUnit: (VideoUnit) -> Unit,
    onMoveUnit: (VideoUnit, Boolean) -> Unit,
    onMoveLesson: (StudyVideo, Boolean) -> Unit,
    onMoveLessonToUnit: (StudyVideo, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var newUnitTitle by remember { mutableStateOf("") }
    var editingUnitId by remember { mutableStateOf<String?>(null) }
    var editingTitle by remember { mutableStateOf("") }
    var expandedUnitId by remember { mutableStateOf<String?>(null) }

    val subjectUnits = units.filter { it.subject == subject }.sortedBy { it.order }
    val subjectVideos = videos.filter { it.subject.ifBlank { "عام" } == subject }
    val looseLessons = subjectVideos
        .filter { v -> subjectUnits.none { it.id == v.unitId } }
        .sortedWith(compareBy({ it.order }, { it.title }))

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = 640.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "وحدات الكورس",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${subjectUnits.size} وحدة • ${subjectVideos.size} فيديو",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(subjects) { item ->
                        FilterChip(
                            selected = subject == item,
                            onClick = { subject = item },
                            label = { Text(item) },
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newUnitTitle,
                        onValueChange = { newUnitTitle = it },
                        label = { Text("وحدة جديدة") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onAddUnit(subject, newUnitTitle)
                            newUnitTitle = ""
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ضيف")
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(subjectUnits, key = { it.id }) { unit ->
                        val expanded = expandedUnitId == unit.id
                        val lessons = subjectVideos
                            .filter { it.unitId == unit.id }
                            .sortedWith(compareBy({ it.order }, { it.title }))
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (editingUnitId == unit.id) {
                                        OutlinedTextField(
                                            value = editingTitle,
                                            onValueChange = { editingTitle = it },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = {
                                            onRenameUnit(unit, editingTitle)
                                            editingUnitId = null
                                        }) { Text("حفظ") }
                                    } else {
                                        Text(
                                            text = unit.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        IconButton(onClick = { onMoveUnit(unit, true) }) {
                                            Icon(Icons.Filled.ArrowUpward, contentDescription = "لأعلى", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onMoveUnit(unit, false) }) {
                                            Icon(Icons.Filled.ArrowDownward, contentDescription = "لأسفل", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            editingUnitId = unit.id
                                            editingTitle = unit.title
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "تعديل الاسم", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteUnit(unit) }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "حذف الوحدة",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                TextButton(onClick = { expandedUnitId = if (expanded) null else unit.id }) {
                                    Text(if (expanded) "إخفاء الدروس (${lessons.size})" else "عرض الدروس (${lessons.size})")
                                }
                                if (expanded) {
                                    lessons.forEach { lesson ->
                                        LessonAdminRow(
                                            lesson = lesson,
                                            units = subjectUnits,
                                            onMove = { up -> onMoveLesson(lesson, up) },
                                            onMoveToUnit = { target -> onMoveLessonToUnit(lesson, target) },
                                        )
                                    }
                                    if (lessons.isEmpty()) {
                                        Text(
                                            text = "مفيش دروس في الوحدة دي لسه.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (looseLessons.isNotEmpty()) {
                        item(key = "loose_header") {
                            Text(
                                text = "دروس من غير وحدة (${looseLessons.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(looseLessons, key = { it.id }) { lesson ->
                            LessonAdminRow(
                                lesson = lesson,
                                units = subjectUnits,
                                onMove = { up -> onMoveLesson(lesson, up) },
                                onMoveToUnit = { target -> onMoveLessonToUnit(lesson, target) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonAdminRow(
    lesson: StudyVideo,
    units: List<VideoUnit>,
    onMove: (Boolean) -> Unit,
    onMoveToUnit: (String?) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = lesson.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onMove(true) }) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = "لأعلى", modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = { onMove(false) }) {
            Icon(Icons.Filled.ArrowDownward, contentDescription = "لأسفل", modifier = Modifier.size(16.dp))
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "نقل الدرس", modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                units.forEach { unit ->
                    DropdownMenuItem(
                        text = { Text("نقل إلى: ${unit.title}") },
                        onClick = {
                            menuOpen = false
                            onMoveToUnit(unit.id)
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("نقل إلى: من غير وحدة") },
                    onClick = {
                        menuOpen = false
                        onMoveToUnit(null)
                    },
                )
            }
        }
    }
}
