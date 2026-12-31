package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Exam
import com.example.data.HonorRollEntry
import com.example.data.HonorRollMode
import com.example.data.UiState
import com.example.data.defaultBadgeForRank
import com.example.ui.components.GlowingActionCircle
import com.example.ui.components.GlowingFilterChip
import com.example.ui.components.glowAura
import com.example.ui.viewmodel.ExamViewModel
import java.util.UUID
import kotlin.math.roundToInt

private val GoldBright = Color(0xFFFDE68A)
private val GoldCore = Color(0xFFF59E0B)
private val GoldDeep = Color(0xFFB45309)
private val SilverCore = Color(0xFFCBD5E1)
private val SilverDeep = Color(0xFF64748B)
private val BronzeCore = Color(0xFFFDBA74)
private val BronzeDeep = Color(0xFF9A3412)
private val HeroIndigo = Color(0xFF1E1B4B)
private val HeroRoyal = Color(0xFF312E81)

@Composable
fun HonorRollScreen(
    viewModel: ExamViewModel,
    isAdmin: Boolean,
    initialExamId: String? = null,
    onClose: () -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current

    val examsState by viewModel.examsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingHonorRoll.collectAsStateWithLifecycle()
    val allExams = (examsState as? UiState.Success)?.data.orEmpty()
    val visibleExams = remember(allExams, isAdmin) {
        if (isAdmin) allExams else allExams.filter { it.honorRollEnabled }
    }

    var selectedExamId by remember(initialExamId) {
        mutableStateOf(initialExamId?.takeIf { it.isNotBlank() } ?: "ALL")
    }
    val activeExam = remember(visibleExams, selectedExamId) {
        if (selectedExamId == "ALL") null else visibleExams.firstOrNull { it.id == selectedExamId }
    }

    var isEditMode by remember(selectedExamId) { mutableStateOf(false) }
    var draftEnabled by remember(activeExam?.id) { mutableStateOf(activeExam?.honorRollEnabled ?: true) }
    var draftTitle by remember(activeExam?.id) { mutableStateOf(activeExam?.honorRollTitle.orEmpty()) }
    var draftNote by remember(activeExam?.id) { mutableStateOf(activeExam?.honorRollNote.orEmpty()) }
    val draftEntries = remember(activeExam?.id) {
        mutableStateListOf<HonorRollEntry>().apply {
            addAll(activeExam?.honorRollEntries.orEmpty())
        }
    }
    var editingEntryIndex by remember { mutableStateOf<Int?>(null) }
    var showAddEntryDialog by remember { mutableStateOf(false) }
    var showReplaceConfirm by remember { mutableStateOf(false) }

    // Keep drafts synced when cloud data updates outside edit mode
    LaunchedEffect(activeExam?.honorRollUpdatedAtMs, activeExam?.id, isEditMode) {
        if (activeExam != null && !isEditMode) {
            draftEnabled = activeExam.honorRollEnabled
            draftTitle = activeExam.honorRollTitle
            draftNote = activeExam.honorRollNote
            draftEntries.clear()
            draftEntries.addAll(activeExam.honorRollEntries)
        }
    }

    // Automatically generate & publish honor roll on first owner open if exam is in AUTO mode and empty
    val autoSyncedIds = remember { mutableStateListOf<String>() }
    LaunchedEffect(activeExam?.id, isAdmin) {
        val target = activeExam ?: return@LaunchedEffect
        if (isAdmin &&
            target.honorRollEntries.isEmpty() &&
            target.honorRollModeEnum == HonorRollMode.AUTO &&
            target.id !in autoSyncedIds
        ) {
            autoSyncedIds.add(target.id)
            viewModel.generateAndSaveAutoHonorRoll(target, preserveManual = true, silent = true)
        }
    }

    // Build displayed entries (either active exam or global aggregated champions across all exams)
    val displayedEntries: List<HonorRollEntry> = remember(activeExam, visibleExams, isEditMode, draftEntries.toList()) {
        when {
            activeExam != null && isEditMode -> draftEntries.toList()
            activeExam != null -> activeExam.honorRollEntries
            else -> buildGlobalHonorRoll(visibleExams)
        }
    }

    val bannerTitle = when {
        activeExam != null && isEditMode -> draftTitle.ifBlank { "لوحة شرف: ${activeExam.title}" }
        activeExam != null -> activeExam.honorRollTitle.ifBlank { "لوحة شرف: ${activeExam.title}" }
        else -> "لوحة شرف الأبطال 🌟"
    }
    val bannerNote = when {
        activeExam != null && isEditMode -> draftNote
        activeExam != null -> activeExam.honorRollNote.ifBlank {
            "ألف مبروك للطلاب المتفوقين في امتحان ${activeExam.subject} — استمروا في التألق!"
        }
        else -> "تكريم أبطال المنصة الأعلى مجموعاً وتألقاً في جميع الامتحانات!"
    }

    fun shareHonorRoll() {
        if (displayedEntries.isEmpty()) {
            onNotify("لا يوجد طلاب في لوحة الشرف للمشاركة حالياً.")
            return
        }
        val text = buildString {
            appendLine("🏆 $bannerTitle")
            if (bannerNote.isNotBlank()) appendLine(bannerNote)
            appendLine("━━━━━━━━━━━━━━━")
            displayedEntries.take(10).forEachIndexed { idx, entry ->
                val medal = when (idx) {
                    0 -> "🥇"
                    1 -> "🥈"
                    2 -> "🥉"
                    else -> "${idx + 1}."
                }
                appendLine("$medal ${entry.studentName} — ${entry.score}/${entry.maxScore} (${entry.percentage}%)")
                if (entry.badge.isNotBlank()) appendLine("   ${entry.badge}")
            }
            appendLine("━━━━━━━━━━━━━━━")
            append("تم المشاركة من تطبيق البكالوريا ✨")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة لوحة الشرف"))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar
            item(key = "hr_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("honor_roll_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "لوحة الشرف",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = if (isAdmin) "تتحدث تلقائياً من النتائج ويمكنك تعديلها يدوياً" else "تكريم المتفوقين وأبطال الامتحانات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GlowingActionCircle(
                        icon = Icons.Filled.Share,
                        contentDescription = "مشاركة لوحة الشرف",
                        accent = GoldCore,
                        filled = true,
                        modifier = Modifier.testTag("honor_roll_share_button"),
                        onClick = ::shareHonorRoll,
                    )
                }
            }

            // Celebratory Hero Banner
            item(key = "hr_hero") {
                HonorRollHeroBanner(
                    title = bannerTitle,
                    note = bannerNote,
                    count = displayedEntries.size,
                    mode = activeExam?.honorRollModeEnum,
                    enabled = activeExam?.honorRollEnabled ?: true,
                )
            }

            // Exam Selector Filter Strip
            if (visibleExams.isNotEmpty()) {
                item(key = "hr_exam_selector") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlowingFilterChip(
                            label = "الأبطال العام",
                            selected = selectedExamId == "ALL",
                            icon = Icons.Filled.Star,
                            count = visibleExams.count { it.honorRollEntries.isNotEmpty() },
                            accent = GoldCore,
                            modifier = Modifier.testTag("honor_filter_all"),
                            onClick = {
                                isEditMode = false
                                selectedExamId = "ALL"
                            },
                        )
                        visibleExams.forEach { exam ->
                            GlowingFilterChip(
                                label = exam.title.take(22),
                                selected = selectedExamId == exam.id,
                                icon = Icons.Filled.EmojiEvents,
                                count = exam.honorRollEntries.size,
                                accent = if (exam.honorRollEnabled) GoldCore else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.testTag("honor_filter_${exam.id}"),
                                onClick = {
                                    isEditMode = false
                                    selectedExamId = exam.id
                                },
                            )
                        }
                    }
                }
            }

            // Owner / Admin Control Bar when a specific exam is selected
            if (isAdmin && activeExam != null) {
                item(key = "hr_admin_controls") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, GoldCore.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (activeExam.honorRollModeEnum == HonorRollMode.MANUAL) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        Color(0xFF059669).copy(alpha = 0.14f)
                                    },
                                ) {
                                    Text(
                                        text = if (activeExam.honorRollModeEnum == HonorRollMode.MANUAL) "✏️ وضع يدوي" else "⚡ وضع تلقائي",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeExam.honorRollModeEnum == HonorRollMode.MANUAL) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            Color(0xFF047857)
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                if (!activeExam.honorRollEnabled) {
                                    Text(
                                        text = "مخفية عن الطلاب",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledTonalButton(
                                    enabled = !isSaving,
                                    onClick = {
                                        if (activeExam.honorRollEntries.any { it.manual }) {
                                            showReplaceConfirm = true
                                        } else {
                                            viewModel.generateAndSaveAutoHonorRoll(activeExam, preserveManual = false)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("honor_auto_generate_button"),
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("تحديث تلقائي", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    enabled = !isSaving,
                                    onClick = {
                                        if (!isEditMode) {
                                            draftEnabled = activeExam.honorRollEnabled
                                            draftTitle = activeExam.honorRollTitle
                                            draftNote = activeExam.honorRollNote
                                            draftEntries.clear()
                                            draftEntries.addAll(activeExam.honorRollEntries)
                                            isEditMode = true
                                        } else {
                                            isEditMode = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isEditMode) MaterialTheme.colorScheme.surfaceVariant else GoldCore,
                                        contentColor = if (isEditMode) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF1F1600),
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("honor_manual_edit_toggle"),
                                ) {
                                    Icon(
                                        if (isEditMode) Icons.Filled.Check else Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isEditMode) "إنهاء التعديل" else "تعديل يدوي", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Inline Manual Editor Header (when edit mode is active)
            if (isAdmin && activeExam != null && isEditMode) {
                item(key = "hr_manual_editor_box") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (draftEnabled) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "إظهار لوحة الشرف للطلاب",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(checked = draftEnabled, onCheckedChange = { draftEnabled = it })
                            }
                            OutlinedTextField(
                                value = draftTitle,
                                onValueChange = { draftTitle = it.take(120) },
                                label = { Text("عنوان لوحة الشرف (مثال: أبطال شهر يناير 🏆)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("honor_title_input"),
                            )
                            OutlinedTextField(
                                value = draftNote,
                                onValueChange = { draftNote = it.take(360) },
                                label = { Text("رسالة التهنئة للطلاب (اختياري)") },
                                minLines = 2,
                                maxLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("honor_note_input"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { showAddEntryDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("honor_add_entry_button"),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إضافة طالب يدوياً", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    enabled = !isSaving,
                                    onClick = {
                                        val normalized = draftEntries.mapIndexed { idx, e ->
                                            e.copy(rank = idx + 1)
                                        }
                                        viewModel.saveHonorRoll(
                                            examId = activeExam.id,
                                            enabled = draftEnabled,
                                            title = draftTitle,
                                            note = draftNote,
                                            mode = HonorRollMode.MANUAL,
                                            entries = normalized,
                                            onSaved = { isEditMode = false },
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("honor_save_manual_button"),
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isSaving) "جارٍ الحفظ..." else "حفظ ونشر", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Empty state
            if (displayedEntries.isEmpty()) {
                item(key = "hr_empty") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, GoldCore.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(72.dp)
                                    .glowAura(GoldCore, alpha = 0.35f, radiusMultiplier = 0.85f)
                                    .background(GoldCore.copy(alpha = 0.14f), CircleShape),
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = GoldCore, modifier = Modifier.size(38.dp))
                            }
                            Text(
                                text = "لوحة الشرف جاهزة لتكريم الأبطال!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = when {
                                    activeExam != null && isAdmin -> "اضغط «تحديث تلقائي» لسحب أوائل النتائج، أو «تعديل يدوي» لإضافة الأبطال وتخصيص التهنئة."
                                    isAdmin -> "اختر امتحاناً من الأعلى لتوليد لوحة الشرف تلقائياً أو تعديلها يدوياً."
                                    else -> "سيظهر هنا أسماء الأوائل فور صدور وتحديث نتائج الامتحان."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            if (isAdmin && activeExam != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = !isSaving,
                                        onClick = { viewModel.generateAndSaveAutoHonorRoll(activeExam, preserveManual = true) },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("توليد تلقائي")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            isEditMode = true
                                            showAddEntryDialog = true
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("إضافة يدوياً")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Olympics Podium (Top 3) — shown in view mode
                if (!isEditMode) {
                    item(key = "hr_podium") {
                        HonorRollPodium(topThree = displayedEntries.take(3))
                    }
                }

                // Detailed ranked list
                val listEntries = if (isEditMode) displayedEntries else displayedEntries.drop(3)
                val rankOffset = if (isEditMode) 0 else 3
                if (listEntries.isNotEmpty()) {
                    item(key = "hr_list_label") {
                        Text(
                            text = if (isEditMode) "ترتيب الأبطال (${draftEntries.size}) — حرّك أو عدّل كما تريد" else "بقية الأبطال المتفوقين",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                        )
                    }
                    itemsIndexed(
                        items = listEntries,
                        key = { idx, item -> "${item.id}_${idx + rankOffset}" },
                    ) { localIdx, entry ->
                        val actualIdx = localIdx + rankOffset
                        HonorRollEntryRow(
                            rank = actualIdx + 1,
                            entry = entry,
                            editMode = isEditMode && activeExam != null,
                            canMoveUp = actualIdx > 0,
                            canMoveDown = actualIdx < draftEntries.lastIndex,
                            onMoveUp = {
                                if (actualIdx > 0) {
                                    val moved = draftEntries.removeAt(actualIdx)
                                    draftEntries.add(actualIdx - 1, moved)
                                }
                            },
                            onMoveDown = {
                                if (actualIdx < draftEntries.lastIndex) {
                                    val moved = draftEntries.removeAt(actualIdx)
                                    draftEntries.add(actualIdx + 1, moved)
                                }
                            },
                            onEdit = { editingEntryIndex = actualIdx },
                            onDelete = { draftEntries.removeAt(actualIdx) },
                        )
                    }
                }

                // Tip for admin when viewing global board
                if (isAdmin && activeExam == null) {
                    item(key = "hr_global_tip") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "💡 هذه اللوحة تجمع أفضل الأبطال تلقائياً من جميع الامتحانات. اختر امتحاناً محدداً من الشريط بالأعلى للتعديل اليدوي أو إعادة التوليد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // Confirm auto-refresh when manual entries exist
    if (showReplaceConfirm && activeExam != null) {
        AlertDialog(
            onDismissRequest = { showReplaceConfirm = false },
            title = { Text("تحديث لوحة الشرف تلقائياً", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "تحتوي هذه اللوحة على طلاب أضفتهم يدوياً. هل تريد دمج النتائج الجديدة مع الإبقاء على إضافاتك اليدوية، أم استبدال القائمة بالكامل بنتائج الامتحان؟",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReplaceConfirm = false
                        viewModel.generateAndSaveAutoHonorRoll(activeExam, preserveManual = true)
                    },
                ) { Text("دمج مع اليدوي") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showReplaceConfirm = false
                            viewModel.generateAndSaveAutoHonorRoll(activeExam, preserveManual = false)
                        },
                    ) { Text("استبدال الكل") }
                    TextButton(onClick = { showReplaceConfirm = false }) { Text("إلغاء") }
                }
            },
        )
    }

    // Add new manual entry dialog
    if (showAddEntryDialog && activeExam != null) {
        HonorRollEntryEditorDialog(
            initial = null,
            defaultMaxScore = activeExam.totalPoints.coerceAtLeast(1),
            onDismiss = { showAddEntryDialog = false },
            onSave = { entry ->
                draftEntries.add(entry.copy(id = "manual_${UUID.randomUUID().toString().take(8)}", manual = true))
                showAddEntryDialog = false
            },
        )
    }

    // Edit existing entry dialog
    val editIdx = editingEntryIndex
    if (editIdx != null && editIdx in draftEntries.indices && activeExam != null) {
        HonorRollEntryEditorDialog(
            initial = draftEntries[editIdx],
            defaultMaxScore = activeExam.totalPoints.coerceAtLeast(1),
            onDismiss = { editingEntryIndex = null },
            onSave = { updated ->
                draftEntries[editIdx] = updated.copy(manual = true)
                editingEntryIndex = null
            },
        )
    }
}

private fun buildGlobalHonorRoll(exams: List<Exam>): List<HonorRollEntry> {
    val combined = mutableListOf<HonorRollEntry>()
    exams.forEach { exam ->
        exam.honorRollEntries.forEach { entry ->
            combined.add(
                entry.copy(
                    badge = if (entry.badge.isNotBlank()) entry.badge else exam.subject,
                    note = if (entry.note.isNotBlank()) entry.note else "في امتحان: ${exam.title}",
                ),
            )
        }
    }
    if (combined.isEmpty()) return emptyList()
    return combined
        .groupBy { it.userId.ifBlank { it.studentName.trim().lowercase() } }
        .values
        .map { list ->
            list.maxWith(
                compareBy<HonorRollEntry> { it.percentage }
                    .thenBy { it.score }
                    .thenBy { -(it.elapsedSeconds.takeIf { s -> s > 0 } ?: Int.MAX_VALUE) },
            )
        }
        .sortedWith(
            compareByDescending<HonorRollEntry> { it.percentage }
                .thenByDescending { it.score }
                .thenBy { it.elapsedSeconds.takeIf { s -> s > 0 } ?: Int.MAX_VALUE },
        )
        .take(10)
        .mapIndexed { idx, entry ->
            val rank = idx + 1
            entry.copy(
                id = "global_${entry.id}_$rank",
                rank = rank,
                badge = defaultBadgeForRank(rank, entry.percentage),
            )
        }
}

@Composable
private fun HonorRollHeroBanner(
    title: String,
    note: String,
    count: Int,
    mode: HonorRollMode?,
    enabled: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(26.dp), ambientColor = GoldCore.copy(alpha = 0.45f), spotColor = GoldCore.copy(alpha = 0.4f))
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(HeroIndigo, HeroRoyal, Color(0xFF4C1D95)))),
    ) {
        // Static festive confetti dots & subtle golden halo (zero scroll lag)
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(GoldCore.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.15f),
                    radius = size.width * 0.55f,
                ),
            )
            val dots = listOf(
                Triple(0.12f, 0.22f, GoldBright),
                Triple(0.28f, 0.78f, Color(0xFF38BDF8)),
                Triple(0.72f, 0.20f, Color(0xFFF472B6)),
                Triple(0.88f, 0.72f, GoldCore),
                Triple(0.48f, 0.14f, Color(0xFF34D399)),
                Triple(0.62f, 0.84f, GoldBright),
            )
            dots.forEach { (fx, fy, c) ->
                drawCircle(
                    color = c.copy(alpha = 0.5f),
                    radius = 5.dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy),
                )
            }
        }
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            Brush.linearGradient(listOf(GoldBright, GoldCore)),
                            CircleShape,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFF451A03),
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$count بطل مكرّم" +
                            (if (mode != null) " • ${mode.labelAr}" else "") +
                            (if (!enabled) " • مخفية" else ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldBright,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (note.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HonorRollPodium(topThree: List<HonorRollEntry>) {
    val first = topThree.getOrNull(0)
    val second = topThree.getOrNull(1)
    val third = topThree.getOrNull(2)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, GoldCore.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // #3 Bronze
                Box(modifier = Modifier.weight(1f)) {
                    if (third != null) {
                        PodiumColumn(
                            rank = 3,
                            entry = third,
                            topColor = BronzeCore,
                            bottomColor = BronzeDeep,
                            pedestalHeight = 76.dp,
                            medal = "🥉",
                        )
                    }
                }
                // #1 Gold (Center & Tallest)
                Box(modifier = Modifier.weight(1.18f)) {
                    if (first != null) {
                        PodiumColumn(
                            rank = 1,
                            entry = first,
                            topColor = GoldBright,
                            bottomColor = GoldDeep,
                            pedestalHeight = 114.dp,
                            medal = "👑",
                            highlighted = true,
                        )
                    }
                }
                // #2 Silver
                Box(modifier = Modifier.weight(1f)) {
                    if (second != null) {
                        PodiumColumn(
                            rank = 2,
                            entry = second,
                            topColor = SilverCore,
                            bottomColor = SilverDeep,
                            pedestalHeight = 92.dp,
                            medal = "🥈",
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = first?.note?.isNotBlank() == true,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GoldCore.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "🎉 ${first?.studentName}: ${first?.note.orEmpty()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldDeep,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumColumn(
    rank: Int,
    entry: HonorRollEntry,
    topColor: Color,
    bottomColor: Color,
    pedestalHeight: androidx.compose.ui.unit.Dp,
    medal: String,
    highlighted: Boolean = false,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = medal, fontSize = if (highlighted) 26.sp else 20.sp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (highlighted) 58.dp else 46.dp)
                .then(
                    if (highlighted) {
                        Modifier.glowAura(GoldCore, alpha = 0.45f, radiusMultiplier = 0.88f)
                    } else {
                        Modifier
                    },
                )
                .background(Brush.linearGradient(listOf(topColor, bottomColor)), CircleShape),
        ) {
            Text(
                text = entry.studentName.trim().take(1).ifBlank { "★" },
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = if (highlighted) 22.sp else 18.sp,
            )
        }
        Text(
            text = entry.studentName,
            style = if (highlighted) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "${entry.percentage}%",
            style = MaterialTheme.typography.labelSmall,
            color = bottomColor,
            fontWeight = FontWeight.Black,
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(pedestalHeight)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                .background(Brush.verticalGradient(listOf(topColor, bottomColor))),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(4.dp),
            ) {
                Text(
                    text = "#$rank",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = if (highlighted) 24.sp else 19.sp,
                )
                Text(
                    text = "${entry.score}/${entry.maxScore}",
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (entry.studentTrack.isNotBlank()) {
                    Text(
                        text = entry.studentTrack,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HonorRollEntryRow(
    rank: Int,
    entry: HonorRollEntry,
    editMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = when (rank) {
        1 -> GoldCore
        2 -> SilverDeep
        3 -> BronzeDeep
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .background(accent.copy(alpha = 0.14f), CircleShape),
                ) {
                    Text(
                        text = when (rank) {
                            1 -> "🥇"
                            2 -> "🥈"
                            3 -> "🥉"
                            else -> "$rank"
                        },
                        fontWeight = FontWeight.Black,
                        color = accent,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = entry.studentName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (entry.manual) {
                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                                Text(
                                    text = "يدوي",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = entry.studentTrack.ifBlank { "بكالوريا" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (entry.elapsedSeconds > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = formatElapsedArabic(entry.elapsedSeconds),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${entry.percentage}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = accent,
                    )
                    Text(
                        text = "${entry.score}/${entry.maxScore}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { (entry.percentage / 100f).coerceIn(0f, 1f) },
                color = accent,
                trackColor = accent.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
            if (entry.badge.isNotBlank() || entry.note.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (entry.badge.isNotBlank()) {
                        Text(
                            text = entry.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (entry.note.isNotBlank()) {
                        Text(
                            text = entry.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (editMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(enabled = canMoveUp, onClick = onMoveUp) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "رفع الترتيب")
                    }
                    IconButton(enabled = canMoveDown, onClick = onMoveDown) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "خفض الترتيب")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "تعديل الطالب", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف من لوحة الشرف", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun HonorRollEntryEditorDialog(
    initial: HonorRollEntry?,
    defaultMaxScore: Int,
    onDismiss: () -> Unit,
    onSave: (HonorRollEntry) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.studentName.orEmpty()) }
    var track by remember { mutableStateOf(initial?.studentTrack ?: "علمي علوم") }
    var scoreText by remember { mutableStateOf((initial?.score ?: defaultMaxScore).toString()) }
    var maxScoreText by remember { mutableStateOf((initial?.maxScore ?: defaultMaxScore).toString()) }
    var badge by remember { mutableStateOf(initial?.badge.orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "إضافة بطل يدوياً" else "تعديل بيانات البطل",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("اسم الطالب") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("honor_entry_name_input"),
                )
                OutlinedTextField(
                    value = track,
                    onValueChange = { track = it.take(40) },
                    label = { Text("الشعبة (مثال: علمي علوم)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scoreText,
                        onValueChange = { scoreText = it.filter(Char::isDigit).take(4) },
                        label = { Text("الدرجة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = maxScoreText,
                        onValueChange = { maxScoreText = it.filter(Char::isDigit).take(4) },
                        label = { Text("من") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = badge,
                    onValueChange = { badge = it.take(60) },
                    label = { Text("اللقب / الوسام (اختياري)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(240) },
                    label = { Text("كلمة تهنئة للطالب (اختياري)") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().length >= 2,
                onClick = {
                    val safeMax = (maxScoreText.toIntOrNull() ?: defaultMaxScore).coerceIn(1, 6000)
                    val safeScore = (scoreText.toIntOrNull() ?: 0).coerceIn(0, safeMax)
                    val pct = ((safeScore.toFloat() / safeMax.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                    onSave(
                        (initial ?: HonorRollEntry()).copy(
                            studentName = name.trim(),
                            studentTrack = track.trim().ifBlank { "بكالوريا" },
                            score = safeScore,
                            maxScore = safeMax,
                            percentage = pct,
                            badge = badge.trim(),
                            note = note.trim(),
                            manual = true,
                        ),
                    )
                },
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

private fun formatElapsedArabic(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m > 0) "${m}د ${s}ث" else "${s}ث"
}
