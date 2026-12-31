package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

const val QUALITY_MODE_MAX = "MAX"
const val QUALITY_MODE_AUTO = "AUTO"

/**
 * Represents a real, selectable video track or quality level reported by either
 * Media3 ExoPlayer (`Tracks`) or the YouTube IFrame Player API (`getAvailableQualityLevels`).
 */
data class VideoQualityOption(
    val id: String,
    val label: String,
    val detail: String = "",
    val height: Int = 0,
    val bitrateBps: Int = 0,
    val youtubeKey: String? = null,
    val groupIndex: Int = -1,
    val trackIndex: Int = -1,
) {
    val isHdOrHigher: Boolean get() = height >= 720
    val isUhd: Boolean get() = height >= 1440
}

object VideoQualityHelper {
    private val youtubeQualityOrder = listOf(
        "highres",
        "hd2160",
        "hd1440",
        "hd1080",
        "hd720",
        "large",
        "medium",
        "small",
        "tiny",
    )

    fun youtubeRank(key: String): Int {
        val idx = youtubeQualityOrder.indexOf(key.lowercase().trim())
        return if (idx >= 0) idx else youtubeQualityOrder.size
    }

    fun youtubeHeight(key: String): Int = when (key.lowercase().trim()) {
        "highres" -> 4320
        "hd2160" -> 2160
        "hd1440" -> 1440
        "hd1080" -> 1080
        "hd720" -> 720
        "large" -> 480
        "medium" -> 360
        "small" -> 240
        "tiny" -> 144
        else -> 0
    }

    fun youtubeLabel(key: String): String = when (key.lowercase().trim()) {
        "highres" -> "8K Ultra"
        "hd2160" -> "2160p 4K"
        "hd1440" -> "1440p 2K"
        "hd1080" -> "1080p HD"
        "hd720" -> "720p HD"
        "large" -> "480p"
        "medium" -> "360p"
        "small" -> "240p"
        "tiny" -> "144p"
        "auto", "default" -> "تلقائي"
        else -> key.uppercase()
    }

    fun youtubeShortBadge(key: String): String = when (key.lowercase().trim()) {
        "highres" -> "8K"
        "hd2160" -> "4K"
        "hd1440" -> "2K"
        "hd1080" -> "1080p"
        "hd720" -> "720p"
        "large" -> "480p"
        "medium" -> "360p"
        "small" -> "240p"
        "tiny" -> "144p"
        else -> ""
    }

    fun formatResolutionLabel(height: Int, width: Int = 0): String = when {
        height >= 2160 -> "2160p 4K"
        height >= 1440 -> "1440p 2K"
        height >= 1080 -> "1080p HD"
        height >= 720 -> "720p HD"
        height >= 480 -> "480p"
        height >= 360 -> "360p"
        height >= 240 -> "240p"
        height > 0 -> "${height}p"
        width >= 3840 -> "4K"
        width >= 1920 -> "1080p HD"
        width >= 1280 -> "720p HD"
        else -> ""
    }

    fun formatShortBadge(height: Int): String = when {
        height >= 2160 -> "4K"
        height >= 1440 -> "2K"
        height >= 1080 -> "1080p"
        height >= 720 -> "720p"
        height >= 480 -> "480p"
        height >= 360 -> "360p"
        height >= 240 -> "240p"
        height > 0 -> "${height}p"
        else -> ""
    }

    fun formatBitrate(bps: Int): String = when {
        bps >= 1_000_000 -> String.format("%.1f Mbps", bps / 1_000_000f)
        bps >= 1_000 -> "${bps / 1_000} kbps"
        else -> ""
    }

    fun buildYoutubeOptions(rawKeys: List<String>): List<VideoQualityOption> {
        return rawKeys
            .map { it.lowercase().trim() }
            .filter { it.isNotBlank() && it != "auto" && it != "default" }
            .distinct()
            .sortedBy { youtubeRank(it) }
            .map { key ->
                val height = youtubeHeight(key)
                VideoQualityOption(
                    id = "yt_$key",
                    label = youtubeLabel(key),
                    detail = when {
                        height >= 1440 -> "دقة فائقة من YouTube"
                        height >= 720 -> "دقة عالية HD من YouTube"
                        height >= 480 -> "دقة قياسية واضحة"
                        height > 0 -> "توفير استهلاك البيانات"
                        else -> "مسار YouTube"
                    },
                    height = height,
                    youtubeKey = key,
                )
            }
    }

    fun resolveYoutubeTargetKey(selectedQualityId: String, availableKeys: List<String>): String {
        val cleaned = availableKeys
            .map { it.lowercase().trim() }
            .filter { it.isNotBlank() && it != "auto" && it != "default" }
            .sortedBy { youtubeRank(it) }
        return when {
            selectedQualityId == QUALITY_MODE_AUTO -> "default"
            selectedQualityId == QUALITY_MODE_MAX -> cleaned.firstOrNull() ?: "hd1080"
            selectedQualityId.startsWith("yt_") -> {
                val explicit = selectedQualityId.removePrefix("yt_").lowercase()
                if (cleaned.isEmpty() || explicit in cleaned) explicit else (cleaned.firstOrNull() ?: explicit)
            }
            else -> cleaned.firstOrNull() ?: "hd1080"
        }
    }

    fun shortPillLabel(
        selectedQualityId: String,
        activeQualityLabel: String,
        availableOptions: List<VideoQualityOption>,
    ): String {
        val activeShort = activeQualityLabel
            .substringBefore(" ")
            .trim()
            .takeIf { it.isNotBlank() }

        return when {
            selectedQualityId.startsWith("yt_") -> {
                val explicit = youtubeShortBadge(selectedQualityId.removePrefix("yt_"))
                explicit.ifBlank { activeShort ?: "HD" }
            }
            selectedQualityId.startsWith("exo_") -> {
                val match = availableOptions.firstOrNull { it.id == selectedQualityId }
                val matchShort = match?.let { formatShortBadge(it.height) }.orEmpty()
                matchShort.ifBlank { activeShort ?: "HD" }
            }
            selectedQualityId == QUALITY_MODE_AUTO -> activeShort?.let { "تلقائي $it" } ?: "تلقائي"
            else -> activeShort?.ifBlank { "أعلى جودة" } ?: "أعلى جودة"
        }
    }
}

/**
 * Cinema-grade modal for inspecting real stream resolutions and switching video quality.
 * Never fabricates resolutions: displays only tracks reported by Media3 or YouTube.
 */
@Composable
fun VideoQualitySheetDialog(
    sourceType: String,
    selectedQualityId: String,
    activeQualityLabel: String,
    availableOptions: List<VideoQualityOption>,
    onSelectQuality: (String) -> Unit,
    onRefreshLevels: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val isYouTube = sourceType == "YOUTUBE"
    val singleTrackOnly = availableOptions.size == 1
    val accentCyan = Color(0xFF38BDF8)
    val surfaceDark = Color(0xFF0F172A)
    val cardDark = Color(0xFF172136)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = surfaceDark,
            border = BorderStroke(1.dp, accentCyan.copy(alpha = 0.28f)),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("video_quality_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(
                                Brush.linearGradient(listOf(accentCyan, Color(0xFF6366F1))),
                                RoundedCornerShape(13.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HighQuality,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "جودة تشغيل الفيديو",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Text(
                            text = if (activeQualityLabel.isNotBlank()) {
                                "قيد التشغيل الآن: $activeQualityLabel"
                            } else {
                                "اختر الدقة المناسبة من مسارات المصدر"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeQualityLabel.isNotBlank()) accentCyan else Color(0xFF94A3B8),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("video_quality_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق قائمة الجودة",
                            tint = Color(0xFFCBD5E1),
                        )
                    }
                }

                // Real-time stream status pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardDark,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = accentCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = when {
                                isYouTube -> "يتم طلب أعلى دقة متاحة من YouTube تلقائياً. قد يغيّر YouTube الجودة الفعلية حسب سرعة الشبكة وحجم الشاشة."
                                singleTrackOnly -> "هذا الملف يحتوي على جودة واحدة فقط من المصدر؛ المشغل مضبوط بالفعل على أقصى بت ريت ووضوح متاح."
                                availableOptions.isEmpty() -> "جاري قراءة الجودات الحقيقية من مصدر الفيديو... يبدأ التشغيل تلقائياً بأعلى جودة متاحة."
                                else -> "تم اكتشاف ${availableOptions.size} جودات حقيقية من البث. اختيار «أعلى جودة ممكنة» يجبر المشغل على أفضل مسار متاح."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1),
                        )
                    }
                }

                // Mode 1: Force highest real quality available (default)
                QualityOptionRow(
                    title = "أعلى جودة متاحة (افتراضي)",
                    subtitle = if (availableOptions.isNotEmpty()) {
                        "يجبر المشغل على ${availableOptions.first().label} دائماً حتى مع الشبكة الضعيفة"
                    } else {
                        "يختار تلقائياً أعلى دقة ومعدل بت حقيقي يدعمه المصدر"
                    },
                    badge = "MAX",
                    badgeColor = accentCyan,
                    selected = selectedQualityId == QUALITY_MODE_MAX,
                    leadingIcon = Icons.Filled.AutoAwesome,
                    cardColor = cardDark,
                    accent = accentCyan,
                    onClick = {
                        onSelectQuality(QUALITY_MODE_MAX)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("quality_option_max"),
                )

                // Mode 2: Adaptive auto quality
                QualityOptionRow(
                    title = "تلقائي (حسب سرعة الإنترنت)",
                    subtitle = "يبدّل بين الجودات بسلاسة لتفادي التقطيع",
                    badge = "AUTO",
                    badgeColor = Color(0xFF10B981),
                    selected = selectedQualityId == QUALITY_MODE_AUTO,
                    leadingIcon = Icons.Filled.Speed,
                    cardColor = cardDark,
                    accent = Color(0xFF10B981),
                    onClick = {
                        onSelectQuality(QUALITY_MODE_AUTO)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("quality_option_auto"),
                )

                if (availableOptions.isNotEmpty()) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Text(
                        text = if (singleTrackOnly) "جودة المصدر الفعلية" else "الجودات المتوفرة من المصدر (${availableOptions.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF94A3B8),
                        fontWeight = FontWeight.Bold,
                    )
                    availableOptions.forEach { option ->
                        val isSelected = selectedQualityId == option.id
                        val isCurrentlyPlaying = activeQualityLabel.isNotBlank() &&
                            (activeQualityLabel == option.label ||
                                (option.height > 0 && activeQualityLabel.startsWith("${option.height}p")))
                        QualityOptionRow(
                            title = option.label,
                            subtitle = buildString {
                                if (option.detail.isNotBlank()) append(option.detail)
                                if (isCurrentlyPlaying) {
                                    if (isNotEmpty()) append(" • ")
                                    append("قيد التشغيل الآن")
                                }
                            }.ifBlank { "مسار فيديو أصلي" },
                            badge = when {
                                option.isUhd -> "4K/2K"
                                option.isHdOrHigher -> "HD"
                                else -> "SD"
                            },
                            badgeColor = when {
                                option.isUhd -> Color(0xFFA855F7)
                                option.isHdOrHigher -> accentCyan
                                else -> Color(0xFF94A3B8)
                            },
                            selected = isSelected || (selectedQualityId == QUALITY_MODE_MAX && singleTrackOnly),
                            leadingIcon = Icons.Filled.HighQuality,
                            cardColor = cardDark,
                            accent = accentCyan,
                            ltrTitle = true,
                            onClick = {
                                onSelectQuality(option.id)
                                onDismiss()
                            },
                            modifier = Modifier.testTag("quality_option_${option.id}"),
                        )
                    }
                }

                if (onRefreshLevels != null && isYouTube) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        TextButton(
                            onClick = onRefreshLevels,
                            modifier = Modifier.testTag("quality_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = accentCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "تحديث الدقات المتاحة",
                                color = accentCyan,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityOptionRow(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    selected: Boolean,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    cardColor: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ltrTitle: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else cardColor,
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) accent else Color(0xFFCBD5E1),
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = if (ltrTitle) {
                            MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Ltr)
                        } else {
                            MaterialTheme.typography.titleSmall
                        },
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.48f)),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
                            fontWeight = FontWeight.ExtraBold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = if (selected) "مختار" else null,
                tint = if (selected) accent else Color(0xFF64748B),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
