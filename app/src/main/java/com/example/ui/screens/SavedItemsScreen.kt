package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.utils.SavedItem
import com.example.utils.SavedItemKind
import com.example.utils.SavedItemsStore
import com.example.utils.SavedNoteRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * «محفوظاتي»: مكان واحد للملاحظات النصية والصور والتسجيلات الصوتية.
 *
 * كل حاجة بتتخزن على جهاز الطالب نفسه (SavedItemsStore)، فالقسم شغال من غير إنترنت
 * ومن غير ما يحتاج أي حساب أو صلاحية تخزين — بس صلاحية الميكروفون للتسجيل.
 */
@Composable
fun SavedItemsScreen(
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<SavedItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<SavedItemKind?>(null) }

    var noteEditorOpen by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var noteEditingId by remember { mutableStateOf<String?>(null) }

    var playingId by remember { mutableStateOf<String?>(null) }
    var viewingImage by remember { mutableStateOf<SavedItem?>(null) }
    var pendingDelete by remember { mutableStateOf<SavedItem?>(null) }

    var recording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recordId by remember { mutableStateOf<String?>(null) }

    val recorder = remember { SavedNoteRecorder(context) }
    val player = remember { MediaPlayer() }

    fun persist(next: List<SavedItem>) {
        val sorted = next.sortedByDescending { it.createdAt }
        items = sorted
        SavedItemsStore.save(context, sorted)
    }

    fun startRecording() {
        if (recording) return
        val id = SavedItemsStore.newId()
        val file = recorder.start(id)
        if (file == null) {
            onNotify("مش قادرين نبدأ التسجيل. اتأكد إن الميكروفون مش مستخدم في تطبيق تاني.")
            return
        }
        recordId = id
        recordSeconds = 0
        recording = true
    }

    fun stopRecording(save: Boolean) {
        if (!recording) return
        val id = recordId
        val result = if (save) recorder.stop() else null
        if (!save) recorder.cancel()
        recording = false
        recordId = null
        recordSeconds = 0
        if (!save) return
        if (result == null) {
            onNotify("التسجيل ده قصير جدًا أو حصلت مشكلة، جرّب تاني.")
            return
        }
        val (file, duration) = result
        persist(
            items + SavedItem(
                id = id ?: SavedItemsStore.newId(),
                kind = SavedItemKind.AUDIO,
                title = "تسجيل صوتي",
                filePath = file.absolutePath,
                durationMs = duration,
                createdAt = System.currentTimeMillis(),
            ),
        )
        onNotify("اتحفظ التسجيل في محفوظاتي.")
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val id = SavedItemsStore.newId()
            val path = withContext(Dispatchers.IO) { SavedItemsStore.importImage(context, uri, id) }
            if (path == null) {
                onNotify("مش قادرين نحفظ الصورة دي.")
                return@launch
            }
            persist(
                items + SavedItem(
                    id = id,
                    kind = SavedItemKind.IMAGE,
                    title = "صورة",
                    filePath = path,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            onNotify("اتحفظت الصورة في محفوظاتي.")
        }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startRecording()
        } else {
            onNotify("من غير صلاحية الميكروفون مش هنقدر نسجّل.")
        }
    }

    fun requestRecord() {
        val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            startRecording()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun saveNote() {
        val title = noteTitle.trim()
        val body = noteBody.trim()
        if (title.isEmpty() && body.isEmpty()) {
            onNotify("اكتب حاجة الأول.")
            return
        }
        val finalTitle = title.ifBlank {
            body.lineSequence().firstOrNull()?.trim()?.take(40).orEmpty().ifBlank { "ملاحظة" }
        }
        val editing = noteEditingId
        if (editing != null) {
            persist(items.map { if (it.id == editing) it.copy(title = finalTitle, body = body) else it })
            onNotify("اتحدّثت الملاحظة.")
        } else {
            persist(
                items + SavedItem(
                    id = SavedItemsStore.newId(),
                    kind = SavedItemKind.TEXT,
                    title = finalTitle,
                    body = body,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            onNotify("اتحفظت الملاحظة.")
        }
        noteEditorOpen = false
        noteEditingId = null
        noteTitle = ""
        noteBody = ""
    }

    fun togglePlay(item: SavedItem) {
        if (playingId == item.id) {
            runCatching { player.stop() }
            playingId = null
            return
        }
        runCatching {
            player.reset()
            player.setDataSource(item.filePath)
            player.prepare()
            player.start()
        }.onSuccess {
            playingId = item.id
            player.setOnCompletionListener { playingId = null }
        }.onFailure {
            playingId = null
            onNotify("مش قادرين نشغّل التسجيل ده.")
        }
    }

    fun deleteItem(item: SavedItem) {
        if (playingId == item.id) {
            runCatching { player.stop() }
            playingId = null
        }
        SavedItemsStore.deleteFile(item)
        persist(items.filterNot { it.id == item.id })
        onNotify("اتحذفت من محفوظاتي.")
    }

    LaunchedEffect(Unit) {
        items = withContext(Dispatchers.IO) { SavedItemsStore.load(context) }
    }

    LaunchedEffect(recording) {
        while (recording) {
            delay(1_000L)
            recordSeconds += 1
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { player.release() }
            recorder.cancel()
        }
    }

    val visible = remember(items, query, filter) {
        val q = query.trim()
        items.filter { item ->
            val matchKind = filter == null || item.kind == filter
            val matchQuery = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.body.contains(q, ignoreCase = true)
            matchKind && matchQuery
        }
    }

    BackHandler(onBack = onBack)

    fun shareNote(item: SavedItem) {
        val text = buildString {
            if (item.title.isNotBlank()) appendLine(item.title)
            if (item.body.isNotBlank()) append(item.body)
        }.trim()
        if (text.isEmpty()) {
            onNotify("الملاحظة فارغة.")
            return
        }
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, item.title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(sendIntent, "مشاركة الملاحظة"))
        }.onFailure {
            onNotify("تعذر فتح نافذة المشاركة.")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // التطبيق شغال edge-to-edge، فلازم نحترم شريط الحالة وشريط الإيماءات،
            // وإلا شريط الأزرار اللي تحت بيتقص تحت شريط النظام.
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "محفوظاتي",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (items.isEmpty()) {
                        "ملاحظاتك وصورك وتسجيلاتك، محفوظة على جهازك"
                    } else {
                        "${items.size} حاجة محفوظة على جهازك"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("ابحث في محفوظاتك...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = filter == null,
                    onClick = { filter = null },
                    label = { Text("الكل (${items.size})") },
                )
            }
            items(SavedItemKind.entries.toList()) { kind ->
                val count = items.count { it.kind == kind }
                FilterChip(
                    selected = filter == kind,
                    onClick = { filter = if (filter == kind) null else kind },
                    label = { Text("${kind.labelAr} ($count)") },
                )
            }
        }

        if (recording) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.error, modifier = Modifier.size(10.dp)) {}
                    Text(
                        text = "بنسجّل… ${formatClock(recordSeconds)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { stopRecording(save = false) }) {
                        Text("إلغاء", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    Button(onClick = { stopRecording(save = true) }, modifier = Modifier.height(40.dp)) {
                        Text("حفظ")
                    }
                }
            }
        }

        if (visible.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Bookmark,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    modifier = Modifier.size(54.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (items.isEmpty()) "لسه مفيش حاجة محفوظة" else "مفيش حاجة مطابقة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (items.isEmpty()) {
                        "احفظ ملاحظة، صورة من معرضك، أو تسجيل صوتي — وكلهم هيفضلوا هنا على جهازك."
                    } else {
                        "جرّب كلمة تانية في البحث أو اختار «الكل»."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(visible, key = { it.id }) { item ->
                    SavedItemCard(
                        item = item,
                        isPlaying = playingId == item.id,
                        onEditText = {
                            noteEditingId = item.id
                            noteTitle = item.title
                            noteBody = item.body
                            noteEditorOpen = true
                        },
                        onOpenImage = { viewingImage = item },
                        onPlay = { togglePlay(item) },
                        onShare = { shareNote(item) },
                        onDelete = { pendingDelete = item },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    noteEditingId = null
                    noteTitle = ""
                    noteBody = ""
                    noteEditorOpen = true
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("ملاحظة", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { imagePicker.launch("image/*") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("صورة", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { if (recording) stopRecording(save = true) else requestRecord() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(
                    imageVector = if (recording) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (recording) "إيقاف" else "تسجيل", fontWeight = FontWeight.Bold)
            }
        }
    }

    // عارض عائم: pinch zoom + دبل تاتش + سحب، وزرار إغلاق واضح.
    viewingImage?.let { item ->
        ImageZoomViewer(
            imagePath = item.filePath,
            title = formatSavedDate(item.createdAt).ifBlank { "صورة" },
            onClose = { viewingImage = null },
            onDelete = {
                deleteItem(item)
                viewingImage = null
            },
        )
    }
    }

    if (noteEditorOpen) {
        AlertDialog(
            onDismissRequest = { noteEditorOpen = false },
            title = { Text(if (noteEditingId == null) "ملاحظة جديدة" else "تعديل الملاحظة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        label = { Text("العنوان") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it },
                        label = { Text("الملاحظة") },
                        shape = RoundedCornerShape(14.dp),
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { saveNote() }) { Text("حفظ", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { noteEditorOpen = false }) { Text("إلغاء") }
            },
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("تحذف «${item.title}»؟") },
            text = { Text("الحذف نهائي، ومش هينفع نرجّعه.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteItem(item)
                        pendingDelete = null
                    },
                ) {
                    Text("احذف", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("إلغاء") }
            },
        )
    }


}

@Composable
private fun SavedItemCard(
    item: SavedItem,
    isPlaying: Boolean,
    onEditText: () -> Unit,
    onOpenImage: () -> Unit,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SavedKindBadge(item.kind)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "حذف",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            when (item.kind) {
                SavedItemKind.TEXT -> {
                    if (item.body.isNotBlank()) {
                        Text(
                            text = item.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatSavedDate(item.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onShare,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "مشاركة الملاحظة",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        TextButton(onClick = onEditText) { Text("تعديل") }
                    }
                }

                SavedItemKind.IMAGE -> {
                    val file = File(item.filePath)
                    // الصورة كاملة بنسبتها الطبيعية، من غير قص ولا تأثير عائم.
                    // الطويلة جدًا بنحدد أقصى ارتفاع، ويفتحها بلمسة على الشاشة الكاملة.
                    AsyncImage(
                        model = file,
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onOpenImage),
                    )
                    Text(
                        text = "${formatSavedDate(item.createdAt)} • ${SavedItemsStore.readableSize(file.length())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SavedItemKind.AUDIO -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(46.dp)
                                .clickable(onClick = onPlay),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPlaying) "بيتشغّل دلوقتي…" else "اضغط للتشغيل",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${formatClock((item.durationMs / 1000L).toInt())} • ${formatSavedDate(item.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedKindBadge(kind: SavedItemKind) {
    val icon = when (kind) {
        SavedItemKind.TEXT -> Icons.Filled.Edit
        SavedItemKind.IMAGE -> Icons.Filled.Image
        SavedItemKind.AUDIO -> Icons.Filled.Mic
    }
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
        Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = kind.labelAr,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** كارت الدخول لـ«محفوظاتي» من الشاشة الرئيسية. */
@Composable
fun SavedItemsHomeCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var count by remember { mutableStateOf(0) }
    // العدد بيتقرأ من الفهرس على الجهاز، فالكارت بيفضل صح بعد أي إضافة أو حذف.
    LaunchedEffect(Unit) {
        count = withContext(Dispatchers.IO) { SavedItemsStore.load(context).size }
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "محفوظاتي",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (count == 0) {
                        "احفظ ملاحظة أو صورة أو تسجيل صوتي"
                    } else {
                        "$count حاجة محفوظة على جهازك"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "افتح",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun formatSavedDate(ms: Long): String {
    if (ms <= 0L) return ""
    return runCatching {
        SimpleDateFormat("d MMM yyyy - h:mm a", Locale("ar", "EG")).format(Date(ms))
    }.getOrDefault("")
}

private fun formatClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val minutes = safe / 60
    val rest = safe % 60
    return String.format(Locale.US, "%d:%02d", minutes, rest)
}
