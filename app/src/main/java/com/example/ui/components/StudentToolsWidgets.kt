package com.example.ui.components

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BacklogLesson
import com.example.utils.currentEpochDay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

data class DhikrPreset(
    val id: String,
    val label: String,
    val text: String,
    val target: Int,
)

private val DHIKR_PRESETS = listOf(
    DhikrPreset("salawat", "صلِّ على النبي ﷺ", "اللهم صلِّ وسلّم وبارك على نبينا محمد ﷺ", 100),
    DhikrPreset("subhan", "سبحان الله", "سبحان الله وبحمده", 33),
    DhikrPreset("hamd", "الحمد لله", "الحمد لله حمداً كثيراً طيباً مباركاً فيه", 33),
    DhikrPreset("akbar", "الله أكبر", "الله أكبر كبيراً", 33),
    DhikrPreset("istighfar", "أستغفر الله", "أستغفر الله العظيم وأتوب إليه", 100),
    DhikrPreset("hawqala", "لا حول ولا قوة", "لا حول ولا قوة إلا بالله العلي العظيم", 33),
)

private object TasbeehPrefs {
    private const val PREF_NAME = "tasbeeh_counter_prefs"
    private const val KEY_TOTAL_TODAY = "total_today"
    private const val KEY_DAY = "day_stamp"

    private fun todayStamp(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun getTodayTotal(context: Context): Int {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return if (sp.getString(KEY_DAY, "") == todayStamp()) sp.getInt(KEY_TOTAL_TODAY, 0) else 0
    }

    fun getPresetCount(context: Context, presetId: String): Int {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return if (sp.getString(KEY_DAY, "") == todayStamp()) sp.getInt("count_$presetId", 0) else 0
    }

    fun increment(context: Context, presetId: String): Pair<Int, Int> {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val today = todayStamp()
        val sameDay = sp.getString(KEY_DAY, "") == today
        val newPreset = (if (sameDay) sp.getInt("count_$presetId", 0) else 0) + 1
        val newTotal = (if (sameDay) sp.getInt(KEY_TOTAL_TODAY, 0) else 0) + 1
        sp.edit()
            .putString(KEY_DAY, today)
            .putInt("count_$presetId", newPreset)
            .putInt(KEY_TOTAL_TODAY, newTotal)
            .apply()
        return newPreset to newTotal
    }

    fun resetPreset(context: Context, presetId: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_DAY, todayStamp())
            .putInt("count_$presetId", 0)
            .apply()
    }
}

/**
 * Interactive Aquatic-Glass card on Home Dashboard opening the persistent Digital Tasbeeh & Adhkar sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTasbeehQuickCard(
    colors: AquaGlassColors,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showSheet by remember { mutableStateOf(false) }
    var todayTotal by remember { mutableIntStateOf(TasbeehPrefs.getTodayTotal(context)) }

    AquaGlassCard(
        colors = colors,
        shape = RoundedCornerShape(24.dp),
        rimColorOverride = colors.accentMint.copy(alpha = 0.50f),
        elevation = 5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { showSheet = true }
            .testTag("home_tasbeeh_card"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AquaGlassIconBox(
                icon = Icons.Filled.AutoAwesome,
                accent = colors.accentMint,
                size = 44.dp,
                iconSize = 21.dp,
                shape = CircleShape,
                solidGradient = true,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "المسبحة الرقمية وأذكار اليوم",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (todayTotal > 0) "ذكرت الله اليوم $todayTotal مرة — واصل واسترح قبل المذاكرة"
                    else "خذ دقيقة تسبيح وصلاة على النبي ﷺ لتبارك مذاكرتك",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.accentMint.copy(alpha = 0.16f),
            ) {
                Text(
                    text = "$todayTotal",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.accentMint,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var selectedIdx by remember { mutableIntStateOf(0) }
        val activePreset = DHIKR_PRESETS[selectedIdx]
        var count by remember(activePreset.id) {
            mutableIntStateOf(TasbeehPrefs.getPresetCount(context, activePreset.id))
        }
        val haptics = LocalHapticFeedback.current
        val animatedProgress by animateFloatAsState(
            targetValue = (count.toFloat() / activePreset.target.toFloat()).coerceIn(0f, 1f),
            label = "tasbeeh_progress",
        )

        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "المسبحة الرقمية",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "مجموع تسبيحك اليوم: $todayTotal",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(
                        onClick = {
                            TasbeehPrefs.resetPreset(context, activePreset.id)
                            count = 0
                        },
                        modifier = Modifier.testTag("tasbeeh_reset_button"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تصفير العداد الحالي")
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(DHIKR_PRESETS) { idx, preset ->
                        FilterChip(
                            selected = selectedIdx == idx,
                            onClick = { selectedIdx = idx },
                            label = { Text(preset.label, maxLines = 1) },
                        )
                    }
                }

                Text(
                    text = activePreset.text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )

                // Interactive circular counter tap target
                Box(
                    modifier = Modifier
                        .size(188.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF0F766E).copy(alpha = 0.14f),
                                    Color(0xFF0284C7).copy(alpha = 0.06f),
                                ),
                            ),
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val (newPreset, newTotal) = TasbeehPrefs.increment(context, activePreset.id)
                            count = newPreset
                            todayTotal = newTotal
                        }
                        .testTag("tasbeeh_tap_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    ProgressRing(
                        progress = animatedProgress,
                        size = 180.dp,
                        strokeWidth = 10.dp,
                        trackColor = Color(0xFF0F766E).copy(alpha = 0.16f),
                        progressColor = Color(0xFF0F766E),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F766E),
                            )
                            Text(
                                text = "الهدف: ${activePreset.target}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Filled.TouchApp,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "اضغط للذكر",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                if (count >= activePreset.target) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "ما شاء الله! أتممت ورد ${activePreset.label} بنجاح",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF047857),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                TextButton(onClick = { showSheet = false }) {
                    Text("إغلاق")
                }
            }
        }
    }
}

/**
 * Smart Backlog Payoff Calculator showing students exactly how many days and daily minutes
 * they need to finish all pending backlog lessons before their exam date.
 */
@Composable
fun BacklogPayoffCalculatorCard(
    pendingLessons: List<BacklogLesson>,
    dailyGoalMinutes: Long,
    examDateEpochDays: Long,
    onStartQuickestLesson: (BacklogLesson) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pendingLessons.isEmpty()) return

    val totalPendingMinutes = remember(pendingLessons) { pendingLessons.sumOf { it.estimatedMinutes } }
    val today = currentEpochDay()
    val daysToExam = if (examDateEpochDays > today) (examDateEpochDays - today) else 0L
    val safeGoal = max(30L, dailyGoalMinutes)
    val daysAtCurrentPace = ceil(totalPendingMinutes.toDouble() / safeGoal.toDouble()).toLong().coerceAtLeast(1L)
    val minutesPerDayForExam = if (daysToExam > 0L) {
        ceil(totalPendingMinutes.toDouble() / daysToExam.toDouble()).toLong().coerceAtLeast(1L)
    } else {
        totalPendingMinutes
    }
    val quickestLesson = remember(pendingLessons) {
        pendingLessons.minByOrNull { it.estimatedMinutes }
    }
    val onTrack = daysToExam == 0L || daysAtCurrentPace <= daysToExam
    val accent = if (onTrack) Color(0xFF0F766E) else Color(0xFFD97706)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("backlog_payoff_calculator"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حاسبة تصفير المتراكم الذكية",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (onTrack) "خطتك الحالية كافية لإنهاء المتراكم بأمان"
                        else "تحتاج زيادة الوقت اليومي قليلاً للحاق بالامتحان",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PayoffMetricPill(
                    value = "$daysAtCurrentPace يوم",
                    label = "بهدفك ($safeGoal د/يوم)",
                    accent = accent,
                    modifier = Modifier.weight(1f),
                )
                PayoffMetricPill(
                    value = if (daysToExam > 0L) "$minutesPerDayForExam د/يوم" else "—",
                    label = if (daysToExam > 0L) "لإنهائه قبل الامتحان" else "حدد تاريخ الامتحان",
                    accent = Color(0xFF0284C7),
                    modifier = Modifier.weight(1f),
                )
            }

            if (quickestLesson != null) {
                Button(
                    onClick = { onStartQuickestLesson(quickestLesson) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("backlog_start_quickest_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "ابدأ أسرع درس: ${quickestLesson.title} (${quickestLesson.estimatedMinutes} د)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PayoffMetricPill(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.08f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
