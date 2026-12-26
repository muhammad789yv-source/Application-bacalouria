package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.example.utils.FocusTimerStore
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BaccalaureateDefaults
import com.example.data.StudySession
import com.example.data.UiState
import com.example.ui.components.ProgressRing
import com.example.ui.components.SubjectChipBadge
import kotlinx.coroutines.delay

@Composable
fun FocusTimerScreen(
    sessionsState: UiState<List<StudySession>>,
    pomodoroEnabled: Boolean,
    initialSubject: String?,
    initialLessonTitle: String?,
    onCompleteSession: (subject: String, minutes: Long, lessonTitle: String?) -> Unit,
) {
    val presetMinutes = listOf(15, 25, 45, 60)
    var selectedMinutes by remember { mutableIntStateOf(25) }
    var remainingSeconds by remember(selectedMinutes) { mutableIntStateOf(selectedMinutes * 60) }
    var isRunning by remember { mutableStateOf(false) }
    // وقت النهاية المطلق: هو المصدر الوحيد للحقيقة، والعدّاد بيتحسب منه.
    var endAtMs by remember { mutableLongStateOf(0L) }
    val timerContext = LocalContext.current
    var selectedSubject by remember(initialSubject) {
        mutableStateOf(initialSubject ?: BaccalaureateDefaults.subjects.first())
    }
    var lessonTitle by remember(initialLessonTitle) { mutableStateOf(initialLessonTitle.orEmpty()) }

    // استرجاع المؤقت بعد ما التطبيق يتقفل أو يرجع من الخلفية.
    LaunchedEffect(Unit) {
        val saved = FocusTimerStore.load(timerContext) ?: return@LaunchedEffect
        selectedMinutes = saved.minutes
        if (saved.subject.isNotBlank()) selectedSubject = saved.subject
        if (saved.lesson.isNotBlank()) lessonTitle = saved.lesson
        if (saved.running) {
            val left = ((saved.endAtMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
            endAtMs = saved.endAtMs
            remainingSeconds = left.toInt()
            isRunning = left > 0L
            if (left == 0L) {
                FocusTimerStore.clear(timerContext)
                remainingSeconds = saved.minutes * 60
            }
        }
    }

    // العدّاد بيتحسب من endAtMs كل نص ثانية، مش من عدّاد جوه الجلسة.
    // أي تغيير في المادة أو الدرس أو المدة أثناء التشغيل بيتحفظ فورًا.
    LaunchedEffect(selectedSubject, lessonTitle, selectedMinutes) {
        if (!isRunning || endAtMs <= 0L) return@LaunchedEffect
        FocusTimerStore.save(
            timerContext,
            FocusTimerStore.State(
                endAtMs = endAtMs,
                minutes = selectedMinutes,
                running = true,
                subject = selectedSubject,
                lesson = lessonTitle,
            ),
        )
    }

    LaunchedEffect(isRunning, endAtMs) {
        if (!isRunning) return@LaunchedEffect
        while (isRunning) {
            val left = ((endAtMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
            remainingSeconds = left.toInt()
            if (left <= 0L) {
                isRunning = false
                FocusTimerStore.clear(timerContext)
                onCompleteSession(selectedSubject, selectedMinutes.toLong(), lessonTitle.ifBlank { null })
                remainingSeconds = selectedMinutes * 60
                break
            }
            delay(500L)
        }
    }

    val totalSeconds = (selectedMinutes * 60).coerceAtLeast(1)
    val progress = 1f - (remainingSeconds.toFloat() / totalSeconds.toFloat())
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()

    if (!pomodoroEnabled) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("مؤقت التركيز متوقف مؤقتاً من لوحة التحكم السحابية.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "مؤقت التركيز (بومودورو)",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "اربط جلسة تركيز بأي مادة وسيتم تسجيل دقائقك تلقائياً في السحابة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (lessonTitle.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "الدرس: $lessonTitle",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }

                        ProgressRing(
                            progress = progress,
                            size = 210.dp,
                            strokeWidth = 14.dp,
                            progressColor = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (isRunning) "ركّز الآن..." else "جاهز للانطلاق",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            presetMinutes.forEach { preset ->
                                FilterChip(
                                    selected = selectedMinutes == preset,
                                    onClick = {
                                        isRunning = false
                                        FocusTimerStore.clear(timerContext)
                                        selectedMinutes = preset
                                        remainingSeconds = preset * 60
                                    },
                                    label = { Text("$preset د") },
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(BaccalaureateDefaults.subjects) { subj ->
                                FilterChip(
                                    selected = selectedSubject == subj,
                                    onClick = { selectedSubject = subj },
                                    label = { Text(subj) },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (isRunning) {
                                        isRunning = false
                                        FocusTimerStore.save(
                                            timerContext,
                                            FocusTimerStore.State(
                                                endAtMs = endAtMs,
                                                minutes = selectedMinutes,
                                                running = false,
                                                subject = selectedSubject,
                                                lesson = lessonTitle,
                                            ),
                                        )
                                    } else {
                                        val start = System.currentTimeMillis() +
                                            remainingSeconds.coerceAtLeast(1) * 1000L
                                        endAtMs = start
                                        isRunning = true
                                        FocusTimerStore.save(
                                            timerContext,
                                            FocusTimerStore.State(
                                                endAtMs = start,
                                                minutes = selectedMinutes,
                                                running = true,
                                                subject = selectedSubject,
                                                lesson = lessonTitle,
                                            ),
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("timer_play_pause_button"),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRunning) "إيقاف مؤقت" else "ابدأ التركيز")
                            }
                            OutlinedButton(
                                onClick = {
                                    isRunning = false
                                    FocusTimerStore.clear(timerContext)
                                    remainingSeconds = selectedMinutes * 60
                                },
                                modifier = Modifier.height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "إعادة تعيين")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val elapsedMins = ((totalSeconds - remainingSeconds) / 60).coerceAtLeast(1)
                                isRunning = false
                                remainingSeconds = selectedMinutes * 60
                                onCompleteSession(selectedSubject, elapsedMins.toLong(), lessonTitle.ifBlank { null })
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("log_focus_session_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إنهاء وحفظ الجلسة الآن")
                        }
                    }
                }
            }

            item {
                Text(
                    text = "سجل جلسات التركيز الأخيرة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (sessions.isEmpty()) {
                item {
                    Text(
                        text = "لم تسجّل جلسات تركيز بعد. ابدأ أول جلسة الآن!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(sessions.take(10), key = { it.id }) { session ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                SubjectChipBadge(subject = session.subject)
                                if (!session.lessonTitle.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(session.lessonTitle, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                text = "+${session.durationMinutes} دقيقة",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
