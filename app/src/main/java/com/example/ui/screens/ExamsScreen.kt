package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Grading
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Exam
import com.example.data.ExamAccessStatus
import com.example.data.ExamGradingStatus
import com.example.data.ExamKind
import com.example.data.ExamQuestion
import com.example.data.ExamSubmission
import com.example.data.StudentExamResult
import com.example.data.UiState
import com.example.data.VideoCourse
import com.example.data.formatExamDateTime
import com.example.ui.viewmodel.ExamViewModel

private data class ExamReviewSnapshot(
    val exam: Exam,
    val selectedOptions: Map<String, Int>,
    val essayTexts: Map<String, String>,
    val essayImages: Map<String, String>,
    val scoreSummary: String,
)

@Composable
fun ExamsScreen(
    viewModel: ExamViewModel,
    courses: List<VideoCourse>,
    currentUserName: String,
    currentUserTrack: String,
    isAdmin: Boolean,
    initialCourseFilterId: String? = null,
    onClose: () -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler { onClose() }

    val examsState by viewModel.examsState.collectAsStateWithLifecycle()
    val myResultsState by viewModel.myResultsState.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val aiGenerationStatus by viewModel.aiGenerationStatus.collectAsStateWithLifecycle()
    val aiGenerationProgress by viewModel.aiGenerationProgress.collectAsStateWithLifecycle()
    val isGradingAi by viewModel.isGradingAi.collectAsStateWithLifecycle()

    var kindFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var courseFilterId by remember(initialCourseFilterId) { mutableStateOf(initialCourseFilterId) }
    var runningExam by remember { mutableStateOf<Exam?>(null) }
    var reviewSnapshot by remember { mutableStateOf<ExamReviewSnapshot?>(null) }
    var editingExam by remember { mutableStateOf<Exam?>(null) }
    var showCreateEditor by remember { mutableStateOf(false) }
    var prefillQuestions by remember { mutableStateOf<List<ExamQuestion>>(emptyList()) }
    var prefillTitle by remember { mutableStateOf("") }
    var prefillSubject by remember { mutableStateOf("") }
    var showAiGenerator by remember { mutableStateOf(false) }
    var gradingExam by remember { mutableStateOf<Exam?>(null) }
    var honorRollExamId by remember { mutableStateOf<String?>(null) }
    var showHonorRoll by remember { mutableStateOf(false) }
    var codePromptExam by remember { mutableStateOf<Exam?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val myResults = (myResultsState as? UiState.Success)?.data.orEmpty()
    val allExams = (examsState as? UiState.Success)?.data.orEmpty()
    val latestResultByExam = remember(myResults) {
        myResults.groupBy { it.examId }.mapValues { (_, list) ->
            list.maxByOrNull { it.submittedAt?.seconds ?: 0L }
        }
    }
    val attemptsCountByExam = remember(myResults) {
        myResults.groupingBy { it.examId }.eachCount()
    }
    val solvedExamIds = remember(myResults) { myResults.map { it.examId }.toSet() }
    val avgScorePct = remember(myResults) {
        if (myResults.isEmpty()) 0 else myResults.map { it.percentage }.average().toInt()
    }
    val bestScorePct = remember(myResults) {
        myResults.maxOfOrNull { it.percentage } ?: 0
    }
    val remainingOpenCount = remember(allExams, solvedExamIds, nowMs) {
        allExams.count { it.accessStatus(nowMs) == ExamAccessStatus.OPEN && it.id !in solvedExamIds }
    }

    val filteredExams = remember(allExams, kindFilter, courseFilterId, searchQuery, solvedExamIds) {
        val q = searchQuery.trim().lowercase()
        allExams.filter { exam ->
            val matchesKind = when (kindFilter) {
                "MCQ" -> exam.kindEnum == ExamKind.MCQ_ONLY
                "ESSAY" -> exam.kindEnum == ExamKind.ESSAY_ONLY
                "MIXED" -> exam.kindEnum == ExamKind.MIXED
                "COURSE" -> exam.courseId.isNotBlank()
                "UNSOLVED" -> exam.id !in solvedExamIds
                "SOLVED" -> exam.id in solvedExamIds
                else -> true
            }
            val matchesCourse = courseFilterId.isNullOrBlank() || exam.courseId == courseFilterId
            val matchesSearch = q.isEmpty() ||
                exam.title.lowercase().contains(q) ||
                exam.subject.lowercase().contains(q) ||
                exam.courseTitle.lowercase().contains(q)
            matchesKind && matchesCourse && matchesSearch
        }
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
            item(key = "exams_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("exams_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "منصة الامتحانات",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = if (isAdmin) {
                                "إنشاء يدوي، توليد من الملفات بالـ AI، وتصحيح المقالي يدوياً أو بالـ AI"
                            } else {
                                "امتحانات اختياري ومقالي مرتبطة بالكورسات مع تصحيح فوري وذكي"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Hero card
            item(key = "exams_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0F766E), Color(0xFF0284C7), Color(0xFF4F46E5)),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Quiz, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "اختياري + مقالي بتصحيح ذكي",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "صفحات كاملة سريعة ومريحة للحل والتصحيح",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                )
                            }
                        }
                        val openCount = remember(allExams, nowMs) {
                            allExams.count { it.accessStatus(nowMs) == ExamAccessStatus.OPEN }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HeroStatPill("${allExams.size}", "إجمالي", Modifier.weight(1f))
                            HeroStatPill("$openCount", "مفتوح الآن", Modifier.weight(1f))
                            HeroStatPill("$remainingOpenCount", "لم يُحل", Modifier.weight(1f))
                        }
                        if (myResults.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroStatPill("${myResults.size}", "محاولاتي", Modifier.weight(1f))
                                HeroStatPill("$avgScorePct%", "متوسطي", Modifier.weight(1f))
                                HeroStatPill("$bestScorePct%", "أعلى درجة", Modifier.weight(1f))
                            }
                        }
                        Button(
                            onClick = {
                                honorRollExamId = "ALL"
                                showHonorRoll = true
                            },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF59E0B),
                                contentColor = Color(0xFF1F1600),
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("exams_open_honor_roll_button"),
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "لوحة شرف الأبطال 🏆",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { showAiGenerator = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).testTag("exams_ai_generate_button"),
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("توليد من ملف بالـ AI", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        editingExam = null
                                        prefillQuestions = emptyList()
                                        prefillTitle = ""
                                        prefillSubject = ""
                                        showCreateEditor = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).testTag("exams_create_manual_button"),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("امتحان يدوي", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Search + Filter Chips
            item(key = "exams_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("ابحث عن امتحان أو مادة أو كورس...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("exams_search_input"),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "ALL" to "الكل",
                            "UNSOLVED" to "لم تُحل بعد",
                            "SOLVED" to "المكتملة",
                            "MCQ" to "اختياري",
                            "ESSAY" to "مقالي",
                            "MIXED" to "مختلط",
                            "COURSE" to "داخل الكورسات",
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = kindFilter == key,
                                onClick = { kindFilter = key },
                                label = { Text(label) },
                            )
                        }
                    }
                    if (!courseFilterId.isNullOrBlank()) {
                        val courseTitle = courses.firstOrNull { it.id == courseFilterId }?.title ?: "كورس محدد"
                        FilterChip(
                            selected = true,
                            onClick = { courseFilterId = null },
                            label = { Text("الكورس: $courseTitle ✕") },
                        )
                    }
                }
            }

            when (val st = examsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = st.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredExams.isEmpty()) {
                        item(key = "exams_empty") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Filled.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Text("لا توجد امتحانات مطابقة حالياً", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (isAdmin) "ابدأ برفع ملف للذكاء الاصطناعي أو إنشاء امتحان يدوي." else "سيتم نشر الامتحانات الجديدة قريباً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredExams, key = { it.id }) { exam ->
                            val latest = latestResultByExam[exam.id]
                            val attemptsUsed = attemptsCountByExam[exam.id] ?: 0
                            val accessStatus = exam.accessStatus(nowMs)
                            ExamCard(
                                exam = exam,
                                accessStatus = accessStatus,
                                latestResult = latest,
                                attemptsUsed = attemptsUsed,
                                isAdmin = isAdmin,
                                onStart = {
                                    if (!isAdmin) {
                                        when (accessStatus) {
                                            ExamAccessStatus.CLOSED -> {
                                                onNotify("هذا الامتحان مغلق حالياً من قِبل الإدارة.")
                                                return@ExamCard
                                            }
                                            ExamAccessStatus.NOT_STARTED -> {
                                                onNotify("سيُفتح هذا الامتحان في: ${formatExamDateTime(exam.startsAtMs)}")
                                                return@ExamCard
                                            }
                                            ExamAccessStatus.ENDED -> {
                                                onNotify("انتهى موعد هذا الامتحان.")
                                                return@ExamCard
                                            }
                                            ExamAccessStatus.OPEN -> Unit
                                        }
                                        if (exam.isExhausted(attemptsUsed)) {
                                            val limit = exam.effectiveMaxAttempts
                                            onNotify(
                                                if (limit == 1) {
                                                    "لقد أدّيت هذا الامتحان بالفعل ولا يُسمح بالدخول مرة أخرى نهائياً (1/1)."
                                                } else {
                                                    "لقد استنفدت عدد المحاولات المسموحة لهذا الامتحان ($attemptsUsed/$limit)."
                                                },
                                            )
                                            return@ExamCard
                                        }
                                        viewModel.verifyCanStartExam(exam, attemptsUsed) {
                                            if (exam.requiresAccessCode) {
                                                codePromptExam = exam
                                            } else {
                                                runningExam = exam
                                            }
                                        }
                                        return@ExamCard
                                    }
                                    runningExam = exam
                                },
                                onOpenGrading = {
                                    gradingExam = exam
                                    viewModel.observeSubmissions(exam.id)
                                },
                                onOpenHonorRoll = {
                                    honorRollExamId = exam.id
                                    showHonorRoll = true
                                },
                                onEdit = {
                                    editingExam = exam
                                    prefillQuestions = exam.questions
                                    prefillTitle = exam.title
                                    prefillSubject = exam.subject
                                    showCreateEditor = true
                                },
                                onDuplicate = {
                                    editingExam = null
                                    prefillQuestions = exam.questions
                                    prefillTitle = "${exam.title} (نسخة)"
                                    prefillSubject = exam.subject
                                    showCreateEditor = true
                                },
                                onTogglePublish = { viewModel.togglePublished(exam) },
                                onToggleClosed = { viewModel.toggleClosed(exam) },
                                onDelete = { viewModel.deleteExam(exam.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    runningExam?.let { exam ->
        ExamRunnerScreen(
            exam = exam,
            isSubmitting = isSaving,
            isGradingAi = isGradingAi,
            onDismiss = { runningExam = null },
            onSubmit = { selectedOpts, essays, essayImgs, elapsedSec, autoAi, leaveCount ->
                viewModel.submitExam(
                    exam = exam,
                    userName = currentUserName,
                    studentTrack = currentUserTrack,
                    selectedOptions = selectedOpts,
                    essayTexts = essays,
                    essayImages = essayImgs,
                    elapsedSeconds = elapsedSec,
                    autoGradeEssaysWithAi = autoAi,
                    leaveCount = leaveCount,
                    onSubmitted = { res ->
                        runningExam = null
                        reviewSnapshot = ExamReviewSnapshot(
                            exam = exam,
                            selectedOptions = selectedOpts,
                            essayTexts = essays,
                            essayImages = essayImgs,
                            scoreSummary = "درجتك: ${res.totalScore}/${res.maxScore} (${res.percentage}%) • ${res.statusEnum.labelAr}",
                        )
                    },
                )
            },
        )
    }

    reviewSnapshot?.let { snap ->
        ExamAnswerReviewScreen(
            exam = snap.exam,
            selectedOptions = snap.selectedOptions,
            essayTexts = snap.essayTexts,
            essayImages = snap.essayImages,
            scoreSummary = snap.scoreSummary,
            onDismiss = { reviewSnapshot = null },
        )
    }

    if (showAiGenerator) {
        AiExamGeneratorScreen(
            courses = courses,
            initialCourseId = courseFilterId.orEmpty(),
            isGenerating = isGenerating,
            generationStatus = aiGenerationStatus,
            generationProgress = aiGenerationProgress,
            onDismiss = { showAiGenerator = false },
            onGenerate = { subject, title, mcqCount, essayCount, text, bytes, mime, bitmap, _, difficulty, fastMode, topicHint ->
                viewModel.generateExamWithAi(
                    subject = subject,
                    examTitle = title,
                    mcqCount = mcqCount,
                    essayCount = essayCount,
                    textContent = text,
                    fileBytes = bytes,
                    mimeType = mime,
                    bitmap = bitmap,
                    difficulty = difficulty,
                    fastMode = fastMode,
                    topicHint = topicHint,
                    onResult = { generated ->
                        showAiGenerator = false
                        editingExam = null
                        prefillTitle = title.ifBlank {
                            if (topicHint.isNotBlank()) "امتحان: ${topicHint.take(40)}" else "امتحان $subject"
                        }
                        prefillSubject = subject
                        prefillQuestions = generated
                        showCreateEditor = true
                    },
                )
            },
        )
    }

    if (showCreateEditor) {
        ExamEditorScreen(
            existing = editingExam,
            initialTitle = prefillTitle,
            initialSubject = prefillSubject,
            initialQuestions = prefillQuestions,
            initialCourseId = editingExam?.courseId ?: courseFilterId.orEmpty(),
            courses = courses,
            isSaving = isSaving,
            onDismiss = { showCreateEditor = false },
            onSave = { title, subject, desc, cId, cTitle, minutes, passPct, allowRetake, maxAttempts, shuffleQ, shuffleOpts, showAns, published, isClosed, accessCode, startsAtMs, endsAtMs, coverBase64, qs ->
                viewModel.saveExam(
                    examId = editingExam?.id,
                    title = title,
                    subject = subject,
                    description = desc,
                    courseId = cId,
                    courseTitle = cTitle,
                    timeLimitMinutes = minutes,
                    passingPercent = passPct,
                    allowRetake = allowRetake,
                    maxAttempts = maxAttempts,
                    shuffleQuestions = shuffleQ,
                    shuffleOptions = shuffleOpts,
                    showAnswersAfterSubmit = showAns,
                    published = published,
                    isClosed = isClosed,
                    accessCode = accessCode,
                    startsAtMs = startsAtMs,
                    endsAtMs = endsAtMs,
                    coverBase64 = coverBase64,
                    questions = qs,
                    authorName = currentUserName,
                    onSaved = { showCreateEditor = false },
                )
            },
        )
    }

    codePromptExam?.let { target ->
        ExamAccessCodeDialog(
            examTitle = target.title,
            onDismiss = { codePromptExam = null },
            onVerify = { input ->
                if (target.matchesAccessCode(input)) {
                    codePromptExam = null
                    runningExam = target
                    true
                } else {
                    false
                }
            },
        )
    }

    gradingExam?.let { exam ->
        ExamSubmissionsGradingScreen(
            exam = exam,
            submissionsState = submissionsState,
            isSaving = isSaving,
            isGradingAi = isGradingAi,
            onDismiss = {
                viewModel.stopObservingSubmissions()
                gradingExam = null
            },
            onGradeSingleEssayAi = { ans, cb -> viewModel.gradeSingleEssayWithAi(ans, cb) },
            onGradeAllAi = { sub -> viewModel.gradeAllEssaysWithAiAndSave(sub) },
            onSaveManual = { sub, updated, overall ->
                viewModel.saveManualGrades(sub, updated, overall, ExamGradingStatus.MANUAL_GRADED)
            },
            onDeleteAndReset = { sub ->
                viewModel.deleteSubmissionAndResetAttempt(sub)
            },
        )
    }

    if (showHonorRoll) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showHonorRoll = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            HonorRollScreen(
                viewModel = viewModel,
                isAdmin = isAdmin,
                initialExamId = honorRollExamId,
                onClose = { showHonorRoll = false },
                onNotify = onNotify,
            )
        }
    }
}

@Composable
fun ExamCard(
    exam: Exam,
    accessStatus: ExamAccessStatus = exam.accessStatus(),
    latestResult: StudentExamResult?,
    attemptsUsed: Int = 0,
    isAdmin: Boolean,
    onStart: () -> Unit,
    onOpenGrading: () -> Unit,
    onOpenHonorRoll: () -> Unit = {},
    onEdit: () -> Unit,
    onDuplicate: () -> Unit = {},
    onTogglePublish: () -> Unit,
    onToggleClosed: () -> Unit = {},
    onDelete: () -> Unit,
) {
    val accent = when (exam.kindEnum) {
        ExamKind.MCQ_ONLY -> Color(0xFF0284C7)
        ExamKind.ESSAY_ONLY -> Color(0xFF7C3AED)
        ExamKind.MIXED -> Color(0xFF0F766E)
    }
    val statusColor = examStatusColor(accessStatus)
    val isAttemptsExhausted = !isAdmin && exam.isExhausted(attemptsUsed)
    val lockedForStudent = !isAdmin && (accessStatus != ExamAccessStatus.OPEN || isAttemptsExhausted)
    val attemptColor = when {
        isAttemptsExhausted -> Color(0xFFDC2626)
        exam.isSingleAttemptOnly -> Color(0xFFD97706)
        exam.effectiveMaxAttempts > 1 -> Color(0xFF4F46E5)
        else -> Color(0xFF059669)
    }
    val remainingAttempts = exam.remainingAttempts(attemptsUsed)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isAttemptsExhausted) Color(0xFFDC2626).copy(alpha = 0.35f) else accent.copy(alpha = 0.25f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            if (exam.coverBase64.isNotBlank()) {
                ExamCoverImageBanner(
                    coverBase64 = exam.coverBase64,
                    title = exam.title,
                    height = 148.dp,
                    cornerRadius = 0.dp,
                    badgeText = if (isAttemptsExhausted) "تم التأدية 🔒" else accessStatus.labelAr,
                    badgeColor = if (isAttemptsExhausted) Color(0xFFDC2626) else statusColor,
                )
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = (if (isAttemptsExhausted) Color(0xFFDC2626) else accent).copy(alpha = 0.14f),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (lockedForStudent) Icons.Filled.Lock else if (exam.hasEssay) Icons.Filled.FactCheck else Icons.Filled.Quiz,
                                contentDescription = null,
                                tint = when {
                                    isAttemptsExhausted -> Color(0xFFDC2626)
                                    lockedForStudent -> statusColor
                                    else -> accent
                                },
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = exam.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!exam.published) {
                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.errorContainer) {
                                    Text(
                                        text = "مخفي",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ExamMetaChip(accessStatus.labelAr, statusColor)
                            ExamMetaChip(exam.attemptsBadgeLabel(if (isAdmin) 0 else attemptsUsed), attemptColor)
                            if (exam.requiresAccessCode) {
                                ExamMetaChip("بكود دخول", Color(0xFF9333EA))
                            }
                            ExamMetaChip(exam.subject.ifBlank { "عام" }, accent)
                            ExamMetaChip(exam.kindEnum.labelAr, accent)
                            ExamMetaChip("${exam.timeLimitMinutes} د", Color(0xFFD97706))
                            ExamMetaChip("${exam.totalPoints} درجة", Color(0xFF059669))
                            if (exam.courseTitle.isNotBlank()) {
                                ExamMetaChip(exam.courseTitle, Color(0xFF4F46E5))
                            }
                        }
                        Text(
                            text = "اختياري: ${exam.mcqCount} • مقالي: ${exam.essayCount}" +
                                if (isAdmin && exam.requiresAccessCode) " • الكود: ${exam.accessCode}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (exam.hasScheduleWindow) {
                            val scheduleLabel = buildString {
                                if (exam.startsAtMs > 0L) append("يبدأ: ${formatExamDateTime(exam.startsAtMs)}")
                                if (exam.startsAtMs > 0L && exam.endsAtMs > 0L) append(" • ")
                                if (exam.endsAtMs > 0L) append("ينتهي: ${formatExamDateTime(exam.endsAtMs)}")
                            }
                            Text(
                                text = scheduleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                if (latestResult != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (latestResult.statusEnum == ExamGradingStatus.PENDING_REVIEW) {
                            Color(0xFFD97706).copy(alpha = 0.12f)
                        } else {
                            Color(0xFF059669).copy(alpha = 0.12f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (latestResult.statusEnum == ExamGradingStatus.PENDING_REVIEW) Color(0xFFD97706) else Color(0xFF059669),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "آخر نتيجة: ${latestResult.totalScore}/${latestResult.maxScore} (${latestResult.percentage}%) • ${latestResult.statusEnum.labelAr}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                if (isAttemptsExhausted) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (exam.isSingleAttemptOnly) {
                                    "هذا الامتحان لمحاولة واحدة فقط وقد أدّيته بالفعل — لا يمكن الدخول مرة أخرى."
                                } else {
                                    "تم استنفاد جميع المحاولات المسموحة ($attemptsUsed/${exam.effectiveMaxAttempts}). تواصل مع الإدارة لإعادة الإتاحة."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB91C1C),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onStart,
                        enabled = !lockedForStudent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("exam_start_${exam.id}"),
                    ) {
                        val btnLabel = when {
                            isAdmin -> "معاينة / حل الامتحان"
                            isAttemptsExhausted && exam.isSingleAttemptOnly -> "تم تأدية الامتحان ✓"
                            isAttemptsExhausted -> "انتهت المحاولات"
                            accessStatus == ExamAccessStatus.CLOSED -> "الامتحان مغلق"
                            accessStatus == ExamAccessStatus.NOT_STARTED -> "لم يبدأ بعد"
                            accessStatus == ExamAccessStatus.ENDED -> "انتهى الوقت"
                            exam.requiresAccessCode -> "دخول بالكود"
                            latestResult != null && remainingAttempts != null && remainingAttempts > 0 -> "إعادة الامتحان (متبقي $remainingAttempts)"
                            latestResult != null -> "إعادة الامتحان"
                            else -> "ابدأ الامتحان"
                        }
                        if (exam.requiresAccessCode && !lockedForStudent && !isAdmin) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        } else if (lockedForStudent) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(btnLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (exam.honorRollEnabled || isAdmin) {
                        OutlinedButton(
                            onClick = onOpenHonorRoll,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("exam_honor_roll_${exam.id}"),
                        ) {
                            Icon(
                                Icons.Filled.EmojiEvents,
                                contentDescription = "لوحة الشرف",
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(18.dp),
                            )
                            if (exam.honorRollEntries.isNotEmpty()) {
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${exam.honorRollEntries.size}",
                                    color = Color(0xFFD97706),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (isAdmin) {
                        FilledTonalButton(
                            onClick = onOpenGrading,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Grading, contentDescription = "التصحيح", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("التصحيح", maxLines = 1)
                        }
                    }
                }
                if (isAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onToggleClosed,
                            modifier = Modifier.testTag("exam_toggle_closed_${exam.id}"),
                        ) {
                            Icon(
                                if (exam.isClosed) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = if (exam.isClosed) "فتح الامتحان" else "إغلاق الامتحان",
                                tint = if (exam.isClosed) Color(0xFFDC2626) else Color(0xFF059669),
                            )
                        }
                        IconButton(onClick = onDuplicate) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الامتحان")
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Filled.Edit, contentDescription = "تعديل الامتحان")
                        }
                        IconButton(onClick = onTogglePublish) {
                            Icon(
                                if (exam.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (exam.published) "إخفاء الامتحان" else "نشر الامتحان",
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "حذف الامتحان", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = Color.White)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f), maxLines = 1)
        }
    }
}

@Composable
private fun ExamMetaChip(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.12f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

/** Compact section embedded inside a Course's 4th "الامتحانات" tab. */
@Composable
fun CourseExamsSection(
    course: VideoCourse,
    exams: List<Exam>,
    myResults: List<StudentExamResult>,
    isAdmin: Boolean,
    onOpenExamsHub: () -> Unit,
    onStartExam: (Exam) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("امتحانات الكورس", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${exams.size} امتحان اختياري ومقالي مرتبط بكورس ${course.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onOpenExamsHub,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (isAdmin) "إدارة / AI" else "الكل", maxLines = 1)
                }
            }
        }
        if (exams.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("مفيش امتحانات مربوطة بالكورس ده لسه", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    if (isAdmin) {
                        Button(onClick = onOpenExamsHub, shape = RoundedCornerShape(12.dp)) {
                            Text("أضف امتحان أو ولّده بالـ AI")
                        }
                    }
                }
            }
        } else {
            exams.forEach { exam ->
                val examResults = myResults.filter { it.examId == exam.id }
                val latest = examResults.maxByOrNull { it.submittedAt?.seconds ?: 0L }
                val attemptsUsed = examResults.size
                val exhausted = !isAdmin && exam.isExhausted(attemptsUsed)
                val st = exam.accessStatus()
                val stColor = if (exhausted) Color(0xFFDC2626) else examStatusColor(st)
                val locked = !isAdmin && (st != ExamAccessStatus.OPEN || exhausted)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (exhausted) Color(0xFFDC2626).copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onStartExam(exam) },
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            if (locked) Icons.Filled.Lock else Icons.Filled.FactCheck,
                            contentDescription = null,
                            tint = if (locked) stColor else MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(exam.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${st.labelAr} • ${exam.attemptsBadgeLabel(if (isAdmin) 0 else attemptsUsed)}" +
                                    (if (exam.requiresAccessCode) " • بكود" else "") +
                                    " • ${exam.kindEnum.labelAr} • ${exam.questions.size} سؤال • ${exam.timeLimitMinutes} دقيقة" +
                                    if (latest != null) " • آخر درجة: ${latest.totalScore}/${latest.maxScore}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (locked) stColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = { onStartExam(exam) },
                            shape = RoundedCornerShape(10.dp),
                            colors = if (exhausted) {
                                androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFFDC2626).copy(alpha = 0.12f),
                                    contentColor = Color(0xFFDC2626),
                                )
                            } else {
                                androidx.compose.material3.ButtonDefaults.filledTonalButtonColors()
                            },
                        ) {
                            Text(
                                text = when {
                                    isAdmin -> "فتح"
                                    exhausted && exam.isSingleAttemptOnly -> "تم التأدية"
                                    exhausted -> "انتهت"
                                    st != ExamAccessStatus.OPEN -> st.labelAr
                                    exam.requiresAccessCode -> "بكود"
                                    else -> "ابدأ"
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
