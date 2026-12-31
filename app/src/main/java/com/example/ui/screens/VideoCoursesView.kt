package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BaccalaureateDefaults
import com.example.data.CourseAttachment
import com.example.ui.components.StableCoverImage

/**
 * شكل الكورسات للطالب بتنظيم احترافي:
 * كارت كورس كامل الغلاف مع نسبة الإنجاز وعدد الوحدات والدروس + بانر رئيسي بزر ابدأ/أكمل +
 * وحدات مرقّمة بنسبة إتمام + صفوف دروس بحالة المشاهدة.
 */
@Composable
fun CourseCard(
    subject: String,
    lessonCount: Int,
    coverUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    coverData: String = "",
    coverKey: String = "",
    unitCount: Int = 0,
    teacherName: String = "",
    completedCount: Int = 0,
    gradeLabel: String = "",
    attachmentCount: Int = 0,
    isPaid: Boolean = false,
    isUnlocked: Boolean = true,
    priceLabel: String = "",
) {
    val accent = BaccalaureateDefaults.subjectColor(subtitle.ifBlank { subject })
    val completionFraction = if (lessonCount > 0) {
        (completedCount.toFloat() / lessonCount.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val completionPct = (completionFraction * 100f).toInt()
    val isDone = lessonCount > 0 && completedCount >= lessonCount

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("course_card_$coverKey"),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = if (isDone) 0.45f else 0.28f)),
    ) {
        Column {
            // Uncropped full-art cover over a rich cinema-tinted backdrop
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF0A1128),
                                accent.copy(alpha = 0.88f),
                                accent.copy(alpha = 0.56f),
                            ),
                        ),
                    ),
            ) {
                StableCoverImage(
                    coverKey = coverKey.ifBlank { subject },
                    coverUrl = coverUrl.orEmpty(),
                    coverData = coverData,
                    contentDescription = "غلاف كورس $subject",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    fallback = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.School,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.48f),
                                modifier = Modifier.size(64.dp),
                            )
                        }
                    },
                )
                // Soft bottom scrim only where metadata sits
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.06f),
                                0.48f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.56f),
                            ),
                        ),
                )
                // Top badges: Subject & Grade
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (subtitle.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.94f),
                        ) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (gradeLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.52f),
                        ) {
                            Text(
                                text = gradeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (isDone) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF10B981),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "مكتمل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else if (isPaid) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isUnlocked) Color(0xFF059669) else Color(0xFFD97706),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (isUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = when {
                                        isUnlocked -> "مفعّل"
                                        priceLabel.isNotBlank() -> "اشترك الآن • $priceLabel"
                                        else -> "اشترك الآن"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.92f),
                        ) {
                            Text(
                                text = "مجاني",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Crisp structured academy metadata below the cover (keeps artwork 100% readable!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = subject.ifBlank { "عام" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (teacherName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = teacherName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Unit & lesson pills + completion percentage
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (unitCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = if (unitCount == 1) "وحدة واحدة" else "$unitCount وحدات",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.14f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (lessonCount == 1) "درس واحد" else "$lessonCount درس",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (attachmentCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "$attachmentCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (lessonCount > 0 && completedCount > 0) "$completionPct% مكتمل" else "ابدأ الآن",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDone) Color(0xFF059669) else accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.12f),
                    ) {
                        Box(
                            modifier = Modifier.size(28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "فتح الكورس",
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Prominent Subscribe Now button for locked paid courses
                if (isPaid && !isUnlocked) {
                    Button(
                        onClick = onClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD97706),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("course_subscribe_button_$coverKey"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (priceLabel.isNotBlank()) "اشترك الآن • $priceLabel" else "اشترك الآن لفتح الكورس",
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else if (lessonCount > 0 && completedCount > 0) {
                    LinearProgressIndicator(
                        progress = { completionFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (isDone) Color(0xFF10B981) else accent,
                        trackColor = accent.copy(alpha = 0.14f),
                    )
                }
            }
        }
    }
}

/** شريط عنوان الكورس جوه شاشة المادة، وفيه رجوع لقايمة الكورسات. */
@Composable
fun CourseHeaderBar(
    subject: String,
    unitCount: Int,
    lessonCount: Int,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "رجوع للكورسات",
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = subject.ifBlank { "عام" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(if (unitCount == 1) "وحدة واحدة" else "$unitCount وحدات")
                    append(" • ")
                    append(if (lessonCount == 1) "فيديو واحد" else "$lessonCount فيديو")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** عنوان وحدة جوه الكورس. */
@Composable
fun UnitSectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        ) {
            Box(modifier = Modifier.height(20.dp).width(4.dp)) {}
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** بانر الكورس: غلاف كامل + الاسم + شريط التقدم + زر ابدأ/أكمل الدرس التالي. */
@Composable
fun CourseHeroBanner(
    title: String,
    subtitle: String,
    description: String,
    unitCount: Int,
    lessonCount: Int,
    coverUrl: String,
    coverData: String,
    coverKey: String,
    onBack: () -> Unit,
    completedCount: Int = 0,
    attachmentCount: Int = 0,
    nextLessonTitle: String? = null,
    onStartNext: (() -> Unit)? = null,
    isPaid: Boolean = false,
    priceLabel: String = "",
) {
    val accent = BaccalaureateDefaults.subjectColor(subtitle.ifBlank { title })
    val completionFraction = if (lessonCount > 0) {
        (completedCount.toFloat() / lessonCount.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val completionPct = (completionFraction * 100f).toInt()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadow(12.dp, RoundedCornerShape(28.dp), clip = false),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.28f)),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0A1128), accent.copy(alpha = 0.90f), Color(0xFF0E7490)),
                        ),
                    ),
            ) {
                StableCoverImage(
                    coverKey = coverKey,
                    coverUrl = coverUrl,
                    coverData = coverData,
                    contentDescription = "غلاف $title",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    fallback = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.School,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.42f),
                                modifier = Modifier.size(68.dp),
                            )
                        }
                    },
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.24f),
                                0.45f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.72f),
                            ),
                        ),
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .testTag("course_back_button"),
                ) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع للكورسات",
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(20.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (subtitle.isNotBlank()) {
                        HeroChip(subtitle)
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (description.isNotBlank()) {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Progress strip + Next-lesson CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MetaBadge(
                        text = if (unitCount == 1) "وحدة واحدة" else "$unitCount وحدات",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        bg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    )
                    MetaBadge(
                        text = if (lessonCount == 1) "درس واحد" else "$lessonCount درس",
                        color = accent,
                        bg = accent.copy(alpha = 0.12f),
                    )
                    if (attachmentCount > 0) {
                        MetaBadge(
                            text = if (attachmentCount == 1) "ملف واحد" else "$attachmentCount ملفات",
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            bg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        )
                    }
                    MetaBadge(
                        text = if (isPaid) (priceLabel.ifBlank { "مدفوع • مفعّل" }) else "مجاني",
                        color = if (isPaid) Color(0xFF92400E) else Color(0xFF047857),
                        bg = if (isPaid) Color(0xFFFEF3C7) else Color(0xFFD1FAE5),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (lessonCount > 0) "$completedCount / $lessonCount منجز ($completionPct%)" else "قريباً",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (lessonCount > 0 && completedCount >= lessonCount) Color(0xFF059669) else accent,
                    )
                }

                if (lessonCount > 0) {
                    LinearProgressIndicator(
                        progress = { completionFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (completedCount >= lessonCount) Color(0xFF10B981) else accent,
                        trackColor = accent.copy(alpha = 0.12f),
                    )
                }

                if (onStartNext != null) {
                    Button(
                        onClick = onStartNext,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("course_start_next_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                completedCount > 0 && !nextLessonTitle.isNullOrBlank() -> "أكمل: $nextLessonTitle"
                                !nextLessonTitle.isNullOrBlank() -> "ابدأ: $nextLessonTitle"
                                else -> "ابدأ مشاهدة الكورس"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun MetaBadge(text: String, color: Color, bg: Color) {
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** كارت المدرس/المرشد مع شارة التوثيق. */
@Composable
fun InstructorCard(name: String, bio: String, verified: Boolean = true) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = name.trim().take(1).ifBlank { "م" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (verified) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "مدرس معتمد",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = bio.ifBlank { "متابعة الكورس والرد على أسئلة الطلاب" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                Text(
                    text = "محاضر",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** شريط تنقل أقسام الكورس (المنهج / الامتحانات / الملفات / عن الكورس) على شكل segmented control. */
@Composable
fun CourseSectionNav(
    selected: Int,
    onSelect: (Int) -> Unit,
    filesCount: Int = 0,
    examsCount: Int = 0,
) {
    val labels = listOf(
        Triple("المنهج", Icons.Filled.PlayCircle, 0),
        Triple(if (examsCount > 0) "امتحانات ($examsCount)" else "الامتحانات", Icons.Filled.Quiz, 3),
        Triple(if (filesCount > 0) "الملفات ($filesCount)" else "الملفات", Icons.Filled.AttachFile, 1),
        Triple("عن الكورس", Icons.Filled.Info, 2),
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEach { (label, icon, index) ->
                val active = index == selected
                Surface(
                    onClick = { onSelect(index) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shadowElevation = if (active) 3.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("course_tab_$index"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** كارت ملف أو ملزمة أو رابط قناة رسمية داخل الكورس مع زرار قراءة/فتح وتحميل. */
@Composable
fun CourseAttachmentCard(
    attachment: CourseAttachment,
    isBusy: Boolean = false,
    onOpen: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val iconBg = when {
        attachment.isPdf -> Color(0xFFDC2626).copy(alpha = 0.14f)
        attachment.isYouTubeChannelOrLink -> Color(0xFFEA580C).copy(alpha = 0.14f)
        attachment.isUploadedFile -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
    }
    val iconTint = when {
        attachment.isPdf -> Color(0xFFDC2626)
        attachment.isYouTubeChannelOrLink -> Color(0xFFEA580C)
        attachment.isUploadedFile -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val iconVector = when {
        attachment.isPdf -> Icons.Filled.PictureAsPdf
        attachment.isUploadedFile -> Icons.Filled.AttachFile
        else -> Icons.Filled.Link
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = iconBg,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = attachment.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MetaBadge(
                            text = when {
                                attachment.isPdf -> "PDF"
                                attachment.isYouTubeChannelOrLink -> "قناة / رابط يوتيوب"
                                attachment.isUploadedFile -> "ملف مرفوع"
                                else -> "رابط مباشر"
                            },
                            color = iconTint,
                            bg = iconBg,
                        )
                        if (attachment.sizeLabel.isNotBlank()) {
                            Text(
                                text = attachment.sizeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "حذف الملف",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onOpen,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Icon(
                        imageVector = if (attachment.isPdf) Icons.Filled.PictureAsPdf else Icons.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isBusy) "جاري الفتح..." else if (attachment.isPdf) "قراءة PDF" else "فتح",
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (onDownload != null && (attachment.isUploadedFile || !attachment.isYouTubeChannelOrLink)) {
                    Surface(
                        onClick = { if (!isBusy) onDownload() },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.height(46.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "تحميل الملف",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = "تحميل",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** رأس وحدة بشكل أكورديون مع رقم الوحدة ونسبة الإتمام. */
@Composable
fun UnitAccordionHeader(
    title: String,
    count: Int,
    expanded: Boolean,
    onClick: () -> Unit,
    completedCount: Int = 0,
    unitIndex: Int = 0,
) {
    val allDone = count > 0 && completedCount >= count
    val fraction = if (count > 0) (completedCount.toFloat() / count.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                allDone -> Color(0xFF10B981).copy(alpha = 0.45f)
                expanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            when {
                                allDone -> Color(0xFF10B981)
                                expanded -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            },
                            RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (allDone) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "وحدة مكتملة",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    } else if (unitIndex > 0) {
                        Text(
                            text = "$unitIndex",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (expanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            tint = if (expanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (unitIndex > 0) {
                        Text(
                            text = "الوحدة $unitIndex",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (allDone) Color(0xFF059669) else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            count == 0 -> "لسه مفيش دروس"
                            completedCount > 0 -> "$completedCount من $count درس منجز"
                            count == 1 -> "درس واحد"
                            else -> "$count درس"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ) {
                    Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (expanded) "اقفل الوحدة" else "افتح الوحدة",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(if (expanded) 180f else 0f),
                        )
                    }
                }
            }
            if (count > 0 && completedCount > 0) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (allDone) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}

/** صف درس: رقم أو علامة إتمام + اسم + مدة + شريط تقدم + أيقونة تشغيل. */
@Composable
fun LessonListRow(
    index: Int,
    title: String,
    durationLabel: String,
    progressLabel: String,
    onClick: () -> Unit,
    isCompleted: Boolean = false,
    progressFraction: Float = 0f,
    isUpNext: Boolean = false,
    isLocked: Boolean = false,
    onDelete: (() -> Unit)? = null,
) {
    val activeAccent = when {
        isLocked -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        isCompleted -> Color(0xFF10B981)
        isUpNext -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = when {
            isLocked -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
            isUpNext && !isCompleted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isUpNext || isCompleted) 1.2.dp else 1.dp,
            color = activeAccent.copy(alpha = if (isUpNext || isCompleted) 0.55f else 1f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            when {
                                isLocked -> MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                                isCompleted -> Color(0xFF10B981).copy(alpha = 0.14f)
                                isUpNext -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            },
                            RoundedCornerShape(10.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isLocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "درس مقفول",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    } else if (isCompleted) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "تمت المشاهدة",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Text(
                            text = "$index",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isUpNext) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isUpNext && !isCompleted) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    text = "التالي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (durationLabel.isNotBlank()) {
                            Text(
                                text = durationLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isLocked) {
                            Text(
                                text = "أكمل المحاضرة السابقة أولاً",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else if (isCompleted) {
                            Text(
                                text = "تمت المشاهدة",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF059669),
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else if (progressLabel.isNotBlank()) {
                            Text(
                                text = progressLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "حذف الدرس",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            when {
                                isLocked -> MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                                isCompleted -> Color(0xFF10B981).copy(alpha = 0.12f)
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            },
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.PlayCircle,
                        contentDescription = if (isLocked) "مقفول" else "تشغيل الدرس",
                        tint = when {
                            isLocked -> MaterialTheme.colorScheme.onSurfaceVariant
                            isCompleted -> Color(0xFF059669)
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (!isCompleted && progressFraction in 0.02f..0.98f) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                )
            }
        }
    }
}
