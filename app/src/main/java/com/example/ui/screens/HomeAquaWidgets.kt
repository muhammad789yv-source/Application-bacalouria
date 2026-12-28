package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.components.AquaGlassCard
import com.example.ui.components.AquaGlassColors
import com.example.ui.components.AquaGlassIconBox
import com.example.ui.components.AquaVerifiedBadge
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom luminous radial mastery gauge with inner orbital ticks and glowing gradient sweep.
 */
@Composable
internal fun AquaMasteryGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 108.dp,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow, dampingRatio = 0.8f),
        label = "aqua_mastery_gauge",
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            // Inner orbital dial ticks
            val tickOuter = this.size.minDimension / 2f - strokePx - 8.dp.toPx()
            val tickInner = tickOuter - 4.dp.toPx()
            for (i in 0 until 24) {
                val rad = (i * 15.0 - 90.0) * PI / 180.0
                val isLit = (i / 24f) <= animated
                drawLine(
                    color = if (isLit) Color(0xFF7DD3FC).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.16f),
                    start = Offset(cx + cos(rad).toFloat() * tickInner, cy + sin(rad).toFloat() * tickInner),
                    end = Offset(cx + cos(rad).toFloat() * tickOuter, cy + sin(rad).toFloat() * tickOuter),
                    strokeWidth = if (i % 6 == 0) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Frosted ring track
            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Soft outer glow halo behind progress arc
            if (animated > 0.01f) {
                drawArc(
                    color = Color(0xFF38BDF8).copy(alpha = 0.28f),
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + 6.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFF5EEAD4),
                            Color(0xFF38BDF8),
                            Color(0xFFFCD34D),
                            Color(0xFF5EEAD4),
                        ),
                    ),
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${(animated * 100).toInt()}%",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
            Text(
                text = "منجز",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

/**
 * Translucent quick launch pod inside the overlapping Home glass dock.
 */
@Composable
internal fun AquaDockPod(
    icon: ImageVector,
    label: String,
    accent: Color,
    aqua: AquaGlassColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = accent.copy(alpha = 0.2f)),
                onClick = onClick,
            )
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AquaGlassIconBox(
            icon = icon,
            accent = accent,
            size = 46.dp,
            iconSize = 22.dp,
            shape = RoundedCornerShape(16.dp),
            solidGradient = false,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = aqua.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Dual spotlight glass cards for Announcements Channel & Direct Support.
 */
@Composable
internal fun AquaSpotlightPulseRow(
    aqua: AquaGlassColors,
    unreadAnnouncementsCount: Int,
    latestAnnouncementPreview: String?,
    unreadSupportCount: Int,
    onGoToAnnouncements: () -> Unit,
    onGoToSupport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Verified Announcements Channel Glass Card
        val hasAnn = unreadAnnouncementsCount > 0
        AquaGlassCard(
            colors = aqua,
            shape = RoundedCornerShape(24.dp),
            rimColorOverride = if (hasAnn) aqua.accentSky else aqua.accentOcean.copy(alpha = 0.38f),
            borderWidth = if (hasAnn) 1.4.dp else 1.dp,
            onClick = onGoToAnnouncements,
            modifier = Modifier
                .weight(1f)
                .testTag("home_announcements_channel_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                aqua.accentOcean.copy(alpha = if (aqua.isDark) 0.18f else 0.10f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    if (hasAnn) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = aqua.accentCoral,
                                    contentColor = Color.White,
                                ) {
                                    Text(unreadAnnouncementsCount.coerceAtMost(99).toString())
                                }
                            },
                        ) {
                            AquaGlassIconBox(
                                icon = Icons.Filled.Campaign,
                                accent = aqua.accentOcean,
                                size = 42.dp,
                                iconSize = 21.dp,
                                shape = RoundedCornerShape(14.dp),
                            )
                        }
                    } else {
                        AquaGlassIconBox(
                            icon = Icons.Filled.Campaign,
                            accent = aqua.accentOcean,
                            size = 42.dp,
                            iconSize = 21.dp,
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                    AquaVerifiedBadge(size = 17.dp, tint = aqua.accentSky)
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "الإعلامات",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = aqua.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = latestAnnouncementPreview?.takeIf { it.isNotBlank() }
                            ?: "أحدث التحديثات الرسمية",
                        style = MaterialTheme.typography.labelSmall,
                        color = aqua.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        minLines = 2,
                    )
                }
            }
        }

        // Direct Support Glass Card
        val hasSupport = unreadSupportCount > 0
        val supportAccent = if (hasSupport) aqua.accentGold else aqua.accentAqua
        AquaGlassCard(
            colors = aqua,
            shape = RoundedCornerShape(24.dp),
            rimColorOverride = if (hasSupport) aqua.accentGold else aqua.accentAqua.copy(alpha = 0.35f),
            borderWidth = if (hasSupport) 1.4.dp else 1.dp,
            onClick = onGoToSupport,
            modifier = Modifier
                .weight(1f)
                .testTag("home_direct_support_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                supportAccent.copy(alpha = if (aqua.isDark) 0.18f else 0.10f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    if (hasSupport) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = aqua.accentGold,
                                    contentColor = Color.White,
                                ) {
                                    Text(unreadSupportCount.coerceAtMost(9).toString())
                                }
                            },
                        ) {
                            AquaGlassIconBox(
                                icon = Icons.Filled.SupportAgent,
                                accent = supportAccent,
                                size = 42.dp,
                                iconSize = 21.dp,
                                shape = RoundedCornerShape(14.dp),
                            )
                        }
                    } else {
                        AquaGlassIconBox(
                            icon = Icons.Filled.SupportAgent,
                            accent = supportAccent,
                            size = 42.dp,
                            iconSize = 21.dp,
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = supportAccent.copy(alpha = if (aqua.isDark) 0.25f else 0.14f),
                    ) {
                        Text(
                            text = if (hasSupport) "رد جديد" else "مباشر",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = supportAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "الدعم الفني",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = aqua.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (hasSupport) {
                            "لديك رد من الفريق — افتح الآن"
                        } else {
                            "رسائل فورية مع الدعم"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = aqua.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        minLines = 2,
                    )
                }
            }
        }
    }
}

/**
 * Clean translucent glass metric tile with optional mini gradient progress bar.
 */
@Composable
internal fun AquaMetricGlassTile(
    aqua: AquaGlassColors,
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    progress: Float? = null,
    subtext: String? = null,
    modifier: Modifier = Modifier,
) {
    AquaGlassCard(
        colors = aqua,
        shape = RoundedCornerShape(24.dp),
        elevation = 6.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (aqua.isDark) 0.12f else 0.06f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = aqua.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = aqua.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (progress != null) {
                AquaProgressCapsule(
                    progress = progress,
                    startColor = accent,
                    endColor = aqua.accentSky,
                    trackColor = accent.copy(alpha = 0.14f),
                    height = 6.dp,
                )
            }
            if (!subtext.isNullOrBlank()) {
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.labelSmall,
                    color = aqua.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Rounded liquid-gradient capsule progress bar.
 */
@Composable
internal fun AquaProgressCapsule(
    progress: Float,
    startColor: Color,
    endColor: Color,
    trackColor: Color,
    height: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "aqua_progress_capsule",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor),
    ) {
        if (animated > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .height(height)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(startColor, endColor))),
            )
        }
    }
}

/**
 * Clean translucent glass hub tile for Learning Hub grid.
 */
@Composable
internal fun AquaHubGlassTile(
    aqua: AquaGlassColors,
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    AquaGlassCard(
        colors = aqua,
        shape = RoundedCornerShape(24.dp),
        elevation = 6.dp,
        onClick = onClick,
        modifier = modifier.testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (aqua.isDark) 0.14f else 0.08f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AquaGlassIconBox(
                    icon = icon,
                    accent = accent,
                    size = 44.dp,
                    iconSize = 22.dp,
                    shape = RoundedCornerShape(15.dp),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = aqua.inkMuted.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = aqua.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = aqua.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Circular frosted icon button for Home top bar.
 */
@Composable
internal fun AquaTopIconButton(
    icon: ImageVector,
    contentDescription: String,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (badgeCount > 0) {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = Color(0xFFFB7185),
                            contentColor = Color.White,
                        ) {
                            Text(badgeCount.coerceAtMost(9).toString())
                        }
                    },
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
