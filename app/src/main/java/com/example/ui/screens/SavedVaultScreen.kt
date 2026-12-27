package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.BaccalaureateDefaults
import com.example.data.FileBlobRepository
import com.example.data.SavedNote
import com.example.data.UiState
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.utils.AppPreferences
import com.example.utils.VoiceNotePlayer
import com.example.utils.decodeSafeBitmapFromFile
import com.example.utils.decodeSafeBitmapFromUri
import com.example.utils.formatDurationSeconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class VaultFilter(val labelAr: String) {
    ALL("الكل"),
    PINNED("مثبتة"),
    TEXT("نصوص"),
    IMAGE("صور"),
    VOICE("صوتيات"),
}

@Suppress("DEPRECATION")
@Composable
fun SavedVaultScreen(
    notesState: UiState<List<SavedNote>>,
    isSaving: Boolean,
    uploadProgress: Float?,
    blobRepository: FileBlobRepository,
    onRetry: () -> Unit,
    onAddTextNote: (title: String, body: String, subject: String, onDone: (Boolean) -> Unit) -> Unit,
    onAddImageNote: (context: Context, uri: Uri, title: String, body: String, subject: String, onDone: (Boolean) -> Unit) -> Unit,
    onAddVoiceNote: (context: Context, file: File, durationSec: Long, title: String, body: String, subject: String, onDone: (Boolean) -> Unit) -> Unit,
    onUpdateNote: (noteId: String, title: String, body: String, subject: String, pinned: Boolean, onDone: (Boolean) -> Unit) -> Unit,
    onTogglePin: (SavedNote) -> Unit,
    onDeleteNote: (SavedNote) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val voicePlayer = remember(context) { VoiceNotePlayer(context) }
    var playingNoteId by remember { mutableStateOf<String?>(null) }
    var loadingAudioId by remember { mutableStateOf<String?>(null) }
    DisposableEffect(voicePlayer) {
        onDispose { voicePlayer.release() }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(VaultFilter.ALL) }
    var addDialogMode by remember { mutableStateOf<String?>(null) } // "TEXT" | "IMAGE" | "VOICE"
    var editingNote by remember { mutableStateOf<SavedNote?>(null) }
    var previewImageBitmap by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }
    var pendingDeleteNote by remember { mutableStateOf<SavedNote?>(null) }

    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val textCount = allNotes.count { it.isText }
    val imageCount = allNotes.count { it.isImage }
    val voiceCount = allNotes.count { it.isVoice }

    val filtered = remember(allNotes, searchQuery, selectedFilter) {
        val q = searchQuery.trim()
        allNotes.filter { n ->
            val matchesFilter = when (selectedFilter) {
                VaultFilter.ALL -> true
                VaultFilter.PINNED -> n.pinned
                VaultFilter.TEXT -> n.isText
                VaultFilter.IMAGE -> n.isImage
                VaultFilter.VOICE -> n.isVoice
            }
            val matchesQuery = q.isEmpty() ||
                n.title.contains(q, ignoreCase = true) ||
                n.body.contains(q, ignoreCase = true) ||
                n.subject.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero Header + Quick Save Dock (Text / Image / Voice)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "محفوظاتي وملاحظاتي",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "خزنتك السحابية الخاصة للنصوص والصور والتسجيلات الصوتية",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                )
                            }
                        }

                        // Mini KPI stats strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VaultStatChip("الإجمالي", allNotes.size, Modifier.weight(1f))
                            VaultStatChip("نصوص", textCount, Modifier.weight(1f))
                            VaultStatChip("صور", imageCount, Modifier.weight(1f))
                            VaultStatChip("صوت", voiceCount, Modifier.weight(1f))
                        }

                        // Quick Add Buttons (Text, Image, Voice)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VaultQuickAddButton(
                                icon = Icons.Filled.Notes,
                                label = "نص",
                                onClick = { addDialogMode = "TEXT" },
                                modifier = Modifier.weight(1f).testTag("vault_add_text_button"),
                            )
                            VaultQuickAddButton(
                                icon = Icons.Filled.AddPhotoAlternate,
                                label = "صورة",
                                onClick = { addDialogMode = "IMAGE" },
                                modifier = Modifier.weight(1f).testTag("vault_add_image_button"),
                            )
                            VaultQuickAddButton(
                                icon = Icons.Filled.Mic,
                                label = "فويس",
                                onClick = { addDialogMode = "VOICE" },
                                modifier = Modifier.weight(1f).testTag("vault_add_voice_button"),
                            )
                        }
                    }
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث في محفوظاتك وملاحظاتك...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("vault_search_input"),
                )
            }

            // Filter Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(VaultFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.labelAr) },
                        )
                    }
                }
            }

            when (notesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = notesState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center,
                                )
                                Button(onClick = onRetry) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إعادة المحاولة")
                                }
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Text(
                                        text = if (allNotes.isEmpty()) "محفوظاتك فارغة حالياً" else "لا توجد نتائج مطابقة",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "احفظ ملخصاتك النصية، صور السبورة، أو ملاحظاتك الصوتية وستبقى محفوظة ومربوطة بحسابك سحابياً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Button(onClick = { addDialogMode = "TEXT" }) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("أضف أول ملاحظة")
                                    }
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { note ->
                            SavedNoteCard(
                                note = note,
                                blobRepository = blobRepository,
                                isPlaying = playingNoteId == note.id,
                                isLoadingAudio = loadingAudioId == note.id,
                                onTogglePin = { onTogglePin(note) },
                                onEdit = { editingNote = note },
                                onCopy = {
                                    val copyText = buildString {
                                        if (note.title.isNotBlank()) appendLine(note.title)
                                        if (note.body.isNotBlank()) append(note.body)
                                    }.trim()
                                    if (copyText.isNotEmpty()) {
                                        clipboard.setText(AnnotatedString(copyText))
                                        onNotify("تم نسخ الملاحظة.")
                                    }
                                },
                                onShare = {
                                    val shareBody = buildString {
                                        if (note.title.isNotBlank()) appendLine(note.title)
                                        if (note.body.isNotBlank()) appendLine(note.body)
                                        append("\nمن محفوظاتي • تطبيق متراكم البكالوريا")
                                    }.trim()
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(
                                                Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, shareBody)
                                                },
                                                "مشاركة الملاحظة",
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                },
                                onPreviewImage = { bmp -> previewImageBitmap = note.title.ifBlank { "صورة محفوظة" } to bmp },
                                onTogglePlayVoice = {
                                    val blobId = note.mediaBlobId ?: return@SavedNoteCard
                                    if (playingNoteId == note.id) {
                                        voicePlayer.stop { playingNoteId = it }
                                        return@SavedNoteCard
                                    }
                                    loadingAudioId = note.id
                                    scope.launch {
                                        val res = blobRepository.downloadBlobToCache(
                                            context = context,
                                            blobId = blobId,
                                            fileNameHint = note.mediaName ?: "${note.id}.m4a",
                                        )
                                        loadingAudioId = null
                                        res.onSuccess { file ->
                                            voicePlayer.playOrStopFile(note.id, file) { activeKey ->
                                                playingNoteId = activeKey
                                            }
                                        }.onFailure { err ->
                                            onNotify(err.localizedMessage ?: "تعذر تشغيل التسجيل الصوتي.")
                                        }
                                    }
                                },
                                onRequestDelete = { pendingDeleteNote = note },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // Add Dialog (Text / Image / Voice)
    addDialogMode?.let { mode ->
        AddVaultNoteDialog(
            initialMode = mode,
            isSaving = isSaving,
            uploadProgress = uploadProgress,
            onDismiss = { if (!isSaving) addDialogMode = null },
            onSaveText = { title, body, subject ->
                onAddTextNote(title, body, subject) { ok -> if (ok) addDialogMode = null }
            },
            onSaveImage = { uri, title, body, subject ->
                onAddImageNote(context, uri, title, body, subject) { ok -> if (ok) addDialogMode = null }
            },
            onSaveVoice = { file, dur, title, body, subject ->
                onAddVoiceNote(context, file, dur, title, body, subject) { ok -> if (ok) addDialogMode = null }
            },
            onNotify = onNotify,
        )
    }

    // Edit Dialog
    editingNote?.let { target ->
        EditVaultNoteDialog(
            note = target,
            isSaving = isSaving,
            onDismiss = { if (!isSaving) editingNote = null },
            onSave = { title, body, subject ->
                onUpdateNote(target.id, title, body, subject, target.pinned) { ok ->
                    if (ok) editingNote = null
                }
            },
        )
    }

    // Full-screen Image Preview Dialog
    previewImageBitmap?.let { (label, bmp) ->
        Dialog(
            onDismissRequest = { previewImageBitmap = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { previewImageBitmap = null },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                )
                IconButton(
                    onClick = { previewImageBitmap = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق المعاينة", tint = Color.White)
                }
            }
        }
    }

    // Delete Confirmation
    pendingDeleteNote?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteNote = null },
            title = { Text("حذف من محفوظاتي") },
            text = { Text("هل تريد حذف «${target.title.ifBlank { "هذا العنصر" }}» نهائياً من حسابك السحابي؟") },
            confirmButton = {
                Button(
                    onClick = {
                        if (playingNoteId == target.id) voicePlayer.stop { playingNoteId = it }
                        onDeleteNote(target)
                        pendingDeleteNote = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteNote = null }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun VaultStatChip(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun VaultQuickAddButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SavedNoteCard(
    note: SavedNote,
    blobRepository: FileBlobRepository,
    isPlaying: Boolean,
    isLoadingAudio: Boolean,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onPreviewImage: (Bitmap) -> Unit,
    onTogglePlayVoice: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val subjectColor = BaccalaureateDefaults.subjectColor(note.subject)
    val dateLabel = remember(note.updatedAt) {
        val ms = note.updatedAt?.toDate()?.time ?: note.createdAt?.toDate()?.time
        if (ms != null) SimpleDateFormat("d MMM • h:mm a", Locale("ar")).format(Date(ms)) else "الآن"
    }

    var imageBitmap by remember(note.id, note.mediaBlobId) { mutableStateOf<Bitmap?>(null) }
    var imageLoading by remember(note.id, note.mediaBlobId) { mutableStateOf(note.isImage && !note.mediaBlobId.isNullOrBlank()) }
    LaunchedEffect(note.id, note.mediaBlobId) {
        if (note.isImage && !note.mediaBlobId.isNullOrBlank()) {
            imageLoading = true
            val file = blobRepository.downloadBlobToCache(
                context = context,
                blobId = note.mediaBlobId,
                fileNameHint = note.mediaName ?: "${note.id}.jpg",
            ).getOrNull()
            imageBitmap = file?.let {
                withContext(Dispatchers.IO) { decodeSafeBitmapFromFile(it, maxDimension = 1280) }
            }
            imageLoading = false
        }
    }

    Card(
        modifier = modifier.fillMaxWidth().testTag("vault_note_card_${note.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (note.pinned) 1.5.dp else 1.dp,
            color = if (note.pinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = subjectColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = note.subject,
                            color = subjectColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = when (note.type) {
                                "IMAGE" -> "صورة"
                                "VOICE" -> "تسجيل صوتي"
                                else -> "ملاحظة نصية"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (note.title.isNotBlank()) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Type-specific content
            if (note.isImage) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0F172A))
                        .clickable(enabled = imageBitmap != null) {
                            imageBitmap?.let(onPreviewImage)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        imageLoading -> CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                        imageBitmap != null -> Image(
                            bitmap = imageBitmap!!.asImageBitmap(),
                            contentDescription = note.title.ifBlank { "صورة محفوظة" },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                            Text("تعذر عرض الصورة", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else if (note.isVoice) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = onTogglePlayVoice,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                when {
                                    isLoadingAudio -> CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    isPlaying -> Icon(
                                        Icons.Filled.Pause,
                                        contentDescription = "إيقاف الصوت",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    else -> Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = "تشغيل الصوت",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPlaying) "جاري التشغيل الآن..." else "اضغط للاستماع",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "المدة: ${formatDurationSeconds(note.mediaDurationSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Action toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (note.pinned) "إلغاء التثبيت" else "تثبيت",
                            tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (note.body.isNotBlank() || note.title.isNotBlank()) {
                        IconButton(onClick = onCopy) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onShare) {
                            Icon(Icons.Filled.Share, contentDescription = "مشاركة", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                IconButton(onClick = onRequestDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AddVaultNoteDialog(
    initialMode: String,
    isSaving: Boolean,
    uploadProgress: Float?,
    onDismiss: () -> Unit,
    onSaveText: (title: String, body: String, subject: String) -> Unit,
    onSaveImage: (uri: Uri, title: String, body: String, subject: String) -> Unit,
    onSaveVoice: (file: File, durationSec: Long, title: String, body: String, subject: String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("عام") }
    val subjects = remember { listOf("عام") + BaccalaureateDefaults.subjects }

    // Image picker (zero-permission Android Photo Picker)
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            previewBmp = decodeSafeBitmapFromUri(context, uri, maxDimension = 1000)
        }
    }

    // Voice recorder with runtime RECORD_AUDIO permission flow
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedFile by remember { mutableStateOf<File?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordedDurationSec by remember { mutableLongStateOf(0L) }
    var recordingTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingTick = 0
            while (isRecording) {
                delay(1000L)
                recordingTick++
            }
        }
    }

    fun startVoiceRecording() {
        runCatching {
            val quality = AppPreferences.get(context).state.value.voiceQuality
            val dir = FileBlobRepository.forumMediaCacheDir(context)
            val file = File(dir, "vault_voice_${UUID.randomUUID()}.m4a")
            recordedFile?.delete()
            recordedFile = file
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else {
                @Suppress("DEPRECATION") MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(quality.bitRate)
                setAudioSamplingRate(quality.sampleRate)
                setMaxDuration(600_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            recordedDurationSec = 0L
            isRecording = true
        }.onFailure {
            isRecording = false
            onNotify("تعذر بدء التسجيل الصوتي.")
        }
    }

    fun stopVoiceRecording() {
        val rec = recorder ?: return
        runCatching { rec.stop() }
        runCatching { rec.release() }
        recorder = null
        isRecording = false
        recordedDurationSec = recordingTick.toLong().coerceAtLeast(1L)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) startVoiceRecording() else onNotify("يرجى منح إذن الميكروفون لتسجيل الملاحظة الصوتية.")
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            recorder = null
        }
    }

    val micBg by animateColorAsState(
        targetValue = if (isRecording) Color(0xFFE11D48) else MaterialTheme.colorScheme.primary,
        label = "micBg",
    )

    val canSave = !isSaving && !isRecording && when (mode) {
        "TEXT" -> title.isNotBlank() || body.isNotBlank()
        "IMAGE" -> pickedUri != null
        "VOICE" -> recordedFile != null && (recordedFile?.exists() == true) && recordedDurationSec > 0L
        else -> false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة إلى محفوظاتي", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("TEXT" to "نص", "IMAGE" to "صورة", "VOICE" to "فويس").forEach { (key, label) ->
                        FilterChip(
                            selected = mode == key,
                            onClick = { if (!isSaving && !isRecording) mode = key },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("العنوان (اختياري للصور/الصوت)") },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth().testTag("vault_dialog_title_input"),
                )

                Text("المادة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjects) { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = { subject = s },
                            label = { Text(s) },
                            enabled = !isSaving,
                        )
                    }
                }

                when (mode) {
                    "TEXT" -> OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("اكتب ملاحظتك أو ملخصك...") },
                        minLines = 4,
                        maxLines = 8,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth().testTag("vault_dialog_body_input"),
                    )

                    "IMAGE" -> {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (pickedUri != null) "تغيير الصورة" else "اختيار صورة من الجهاز")
                        }
                        previewBmp?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "معاينة الصورة",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0F172A)),
                            )
                        }
                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text("تعليق أو شرح للصورة (اختياري)") },
                            minLines = 2,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    "VOICE" -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    onClick = {
                                        if (isRecording) {
                                            stopVoiceRecording()
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context, Manifest.permission.RECORD_AUDIO,
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) startVoiceRecording()
                                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = micBg,
                                    modifier = Modifier.size(64.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                            contentDescription = if (isRecording) "إيقاف التسجيل" else "بدء التسجيل",
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = when {
                                        isRecording -> "جاري التسجيل... ${formatDurationSeconds(recordingTick.toLong())}"
                                        recordedDurationSec > 0L -> "تم التسجيل (${formatDurationSeconds(recordedDurationSec)}) — اضغط الحفظ"
                                        else -> "اضغط لبدء تسجيل ملاحظة صوتية"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text("وصف مختصر للتسجيل (اختياري)") },
                            minLines = 2,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (isSaving) {
                    if (uploadProgress != null) {
                        LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    when (mode) {
                        "TEXT" -> onSaveText(title, body, subject)
                        "IMAGE" -> pickedUri?.let { onSaveImage(it, title, body, subject) }
                        "VOICE" -> recordedFile?.let { onSaveVoice(it, recordedDurationSec, title, body, subject) }
                    }
                },
                modifier = Modifier.testTag("vault_dialog_save_button"),
            ) {
                Text(if (isSaving) "جاري الحفظ..." else "حفظ سحابياً")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = {
                if (isRecording) stopVoiceRecording()
                onDismiss()
            }) { Text("إلغاء") }
        },
    )
}

@Composable
private fun EditVaultNoteDialog(
    note: SavedNote,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, body: String, subject: String) -> Unit,
) {
    var title by remember(note.id) { mutableStateOf(note.title) }
    var body by remember(note.id) { mutableStateOf(note.body) }
    var subject by remember(note.id) { mutableStateOf(note.subject) }
    val subjects = remember { listOf("عام") + BaccalaureateDefaults.subjects }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل الملاحظة", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("العنوان") },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjects) { s ->
                        FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(if (note.isText) "النص" else "التعليق") },
                    minLines = 3,
                    maxLines = 8,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(enabled = !isSaving, onClick = { onSave(title, body, subject) }) {
                Text(if (isSaving) "جاري الحفظ..." else "حفظ التعديل")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
