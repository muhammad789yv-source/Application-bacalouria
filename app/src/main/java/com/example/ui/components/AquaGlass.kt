package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Clean, luminous aquatic glassmorphic palette that adapts cleanly to light and dark themes.
 */
data class AquaGlassColors(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasMid: Color,
    val canvasBottom: Color,
    val orbCyan: Color,
    val orbSapphire: Color,
    val orbAqua: Color,
    val orbPearl: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassFillSubtle: Color,
    val glassRimStart: Color,
    val glassRimEnd: Color,
    val glassShadow: Color,
    val accentOcean: Color,
    val accentAqua: Color,
    val accentDeep: Color,
    val accentSky: Color,
    val accentGold: Color,
    val accentCoral: Color,
    val accentViolet: Color,
    val accentMint: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairline: Color,
)

@Composable
fun rememberAquaGlassColors(): AquaGlassColors {
    val bgLum = MaterialTheme.colorScheme.background.luminance()
    val isDark = bgLum < 0.35f || isSystemInDarkTheme() && bgLum < 0.5f
    return remember(isDark) {
        if (isDark) {
            AquaGlassColors(
                isDark = true,
                canvasTop = Color(0xFF041320),
                canvasMid = Color(0xFF072133),
                canvasBottom = Color(0xFF051A26),
                orbCyan = Color(0xFF0EA5E9).copy(alpha = 0.24f),
                orbSapphire = Color(0xFF2563EB).copy(alpha = 0.22f),
                orbAqua = Color(0xFF14B8A6).copy(alpha = 0.20f),
                orbPearl = Color(0xFFBAE6FD).copy(alpha = 0.08f),
                glassFill = Color(0xFF0C2A3E).copy(alpha = 0.58f),
                glassFillStrong = Color(0xFF10344C).copy(alpha = 0.78f),
                glassFillSubtle = Color(0xFF0A2233).copy(alpha = 0.42f),
                glassRimStart = Color(0xFFBAE6FD).copy(alpha = 0.34f),
                glassRimEnd = Color(0xFF38BDF8).copy(alpha = 0.08f),
                glassShadow = Color(0xFF010810).copy(alpha = 0.45f),
                accentOcean = Color(0xFF38BDF8),
                accentAqua = Color(0xFF2DD4BF),
                accentDeep = Color(0xFF0284C7),
                accentSky = Color(0xFF7DD3FC),
                accentGold = Color(0xFFFCD34D),
                accentCoral = Color(0xFFFB7185),
                accentViolet = Color(0xFFA78BFA),
                accentMint = Color(0xFF34D399),
                inkPrimary = Color(0xFFF0F9FF),
                inkSecondary = Color(0xFFBAE6FD).copy(alpha = 0.88f),
                inkMuted = Color(0xFF94B8CE),
                hairline = Color(0xFF7DD3FC).copy(alpha = 0.16f),
            )
        } else {
            AquaGlassColors(
                isDark = false,
                canvasTop = Color(0xFFE6F4FB),
                canvasMid = Color(0xFFF2FAFD),
                canvasBottom = Color(0xFFEAF7F8),
                orbCyan = Color(0xFF38BDF8).copy(alpha = 0.28f),
                orbSapphire = Color(0xFF60A5FA).copy(alpha = 0.20f),
                orbAqua = Color(0xFF2DD4BF).copy(alpha = 0.24f),
                orbPearl = Color(0xFFFFFFFF).copy(alpha = 0.72f),
                glassFill = Color.White.copy(alpha = 0.66f),
                glassFillStrong = Color.White.copy(alpha = 0.84f),
                glassFillSubtle = Color.White.copy(alpha = 0.46f),
                glassRimStart = Color.White.copy(alpha = 0.94f),
                glassRimEnd = Color(0xFF7DD3FC).copy(alpha = 0.42f),
                glassShadow = Color(0xFF0C4A6E).copy(alpha = 0.09f),
                accentOcean = Color(0xFF0284C7),
                accentAqua = Color(0xFF0D9488),
                accentDeep = Color(0xFF075985),
                accentSky = Color(0xFF38BDF8),
                accentGold = Color(0xFFD97706),
                accentCoral = Color(0xFFE11D48),
                accentViolet = Color(0xFF6366F1),
                accentMint = Color(0xFF059669),
                inkPrimary = Color(0xFF0B2538),
                inkSecondary = Color(0xFF264B63),
                inkMuted = Color(0xFF5D7B91),
                hairline = Color(0xFF0284C7).copy(alpha = 0.14f),
            )
        }
    }
}

/**
 * Full-bleed translucent aquatic aurora canvas backdrop with ultra-smooth drifting caustic light orbs.
 */
@Composable
fun AquaAmbientBackdrop(
    colors: AquaGlassColors,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "aqua_ambient")
    val drift by if (animated) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "aqua_drift",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.15f) }
    }

    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.canvasTop, colors.canvasMid, colors.canvasBottom),
                ),
            )
            .drawBehind {
                val angle = drift * 2f * PI.toFloat()
                val w = size.width
                val h = size.height

                // Top-right cerulean light pool
                val c1 = Offset(
                    x = w * (0.86f + 0.06f * cos(angle)),
                    y = h * (0.09f + 0.03f * sin(angle)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.orbCyan, Color.Transparent),
                        center = c1,
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = c1,
                )

                // Mid-left sea-glass aqua pool
                val c2 = Offset(
                    x = w * (0.10f + 0.07f * sin(angle)),
                    y = h * (0.34f + 0.05f * cos(angle)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.orbAqua, Color.Transparent),
                        center = c2,
                        radius = w * 0.68f,
                    ),
                    radius = w * 0.68f,
                    center = c2,
                )

                // Lower sapphire mist pool
                val c3 = Offset(
                    x = w * (0.78f - 0.08f * cos(angle * 0.5f)),
                    y = h * (0.76f + 0.04f * sin(angle)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.orbSapphire, Color.Transparent),
                        center = c3,
                        radius = w * 0.75f,
                    ),
                    radius = w * 0.75f,
                    center = c3,
                )

                // Subtle pearl lens caustic highlight
                val c4 = Offset(
                    x = w * (0.28f + 0.05f * cos(angle)),
                    y = h * (0.12f + 0.02f * sin(angle)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.orbPearl, Color.Transparent),
                        center = c4,
                        radius = w * 0.45f,
                    ),
                    radius = w * 0.45f,
                    center = c4,
                )

                // Whisper-thin water caustic wave arcs near the top
                val wavePath = Path().apply {
                    moveTo(0f, h * 0.16f)
                    cubicTo(
                        w * 0.30f, h * (0.12f + 0.015f * sin(angle)),
                        w * 0.66f, h * (0.21f - 0.015f * cos(angle)),
                        w, h * 0.15f,
                    )
                }
                drawPath(
                    path = wavePath,
                    color = if (colors.isDark) Color(0xFF7DD3FC).copy(alpha = 0.08f) else Color.White.copy(alpha = 0.55f),
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
            },
        content = content,
    )
}

/**
 * Multi-layered frosted liquid-glass surface with diagonal specular rim lighting and top sheen.
 */
@Composable
fun AquaGlassCard(
    colors: AquaGlassColors,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color? = null,
    strong: Boolean = false,
    elevation: Dp = 8.dp,
    borderWidth: Dp = 1.1.dp,
    rimColorOverride: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val fillBase = when {
        tintColor != null -> tintColor
        strong -> colors.glassFillStrong
        else -> colors.glassFill
    }
    val rimBrush = if (rimColorOverride != null) {
        Brush.linearGradient(
            colors = listOf(rimColorOverride, rimColorOverride.copy(alpha = 0.25f)),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(colors.glassRimStart, colors.glassRimEnd, colors.glassRimStart.copy(alpha = 0.35f)),
            start = Offset.Zero,
            end = Offset(600f, 600f),
        )
    }
    val sheenColor = if (colors.isDark) Color(0xFFBAE6FD).copy(alpha = 0.07f) else Color.White.copy(alpha = 0.45f)
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = colors.accentOcean.copy(alpha = 0.22f)),
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation = elevation,
                        shape = shape,
                        ambientColor = colors.glassShadow,
                        spotColor = colors.glassShadow,
                        clip = false,
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        fillBase.copy(alpha = (fillBase.alpha + 0.08f).coerceAtMost(0.95f)),
                        fillBase,
                    ),
                ),
            )
            .drawBehind {
                // Soft top specular water sheen reflection
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(sheenColor, Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.42f,
                    ),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                )
            }
            .border(width = borderWidth, brush = rimBrush, shape = shape)
            .then(clickModifier),
        content = content,
    )
}

/**
 * Luminous jewel-glass icon container with subtle vertical refraction sheen.
 */
@Composable
fun AquaGlassIconBox(
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    shape: Shape = RoundedCornerShape(15.dp),
    solidGradient: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                if (solidGradient) {
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.92f),
                            accent.copy(alpha = 0.72f),
                        ),
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.22f),
                            accent.copy(alpha = 0.10f),
                        ),
                    )
                },
            )
            .border(
                width = 1.dp,
                color = if (solidGradient) Color.White.copy(alpha = 0.45f) else accent.copy(alpha = 0.35f),
                shape = shape,
            )
            .drawBehind {
                // Top specular highlight droplet
                drawCircle(
                    color = Color.White.copy(alpha = if (solidGradient) 0.22f else 0.35f),
                    radius = this.size.minDimension * 0.45f,
                    center = Offset(this.size.width * 0.22f, this.size.height * 0.15f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (solidGradient) Color.White else accent,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Sleek translucent verified channel badge with soft halo glow.
 */
@Composable
fun AquaVerifiedBadge(
    modifier: Modifier = Modifier,
    size: Dp = 19.dp,
    tint: Color = Color(0xFF0EA5E9),
) {
    Box(
        modifier = modifier
            .size(size + 5.dp)
            .background(tint.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = "قناة رسمية موثقة",
            tint = tint,
            modifier = Modifier.size(size),
        )
    }
}

/**
 * Decorative animated caustic wave ribbon rendered inside deep ocean hero decks.
 */
@Composable
fun AquaHeroWaveOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "hero_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_wave_phase",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shift = (phase - 0.5f) * h * 0.16f

        // Soft glowing aqua sphere top-start
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.36f), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.14f + shift * 0.4f),
                radius = w * 0.52f,
            ),
            radius = w * 0.52f,
            center = Offset(w * 0.12f, h * 0.14f + shift * 0.4f),
        )

        // Secondary teal glow bottom-end
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF2DD4BF).copy(alpha = 0.28f), Color.Transparent),
                center = Offset(w * 0.90f, h * 0.88f - shift * 0.5f),
                radius = w * 0.48f,
            ),
            radius = w * 0.48f,
            center = Offset(w * 0.90f, h * 0.88f - shift * 0.5f),
        )

        // Translucent liquid wave sheet 1
        val wave1 = Path().apply {
            moveTo(0f, h * 0.72f + shift)
            cubicTo(
                w * 0.28f, h * 0.56f - shift,
                w * 0.68f, h * 0.88f + shift,
                w, h * 0.62f - shift * 0.6f,
            )
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(wave1, color = Color.White.copy(alpha = 0.08f))

        // Translucent liquid wave sheet 2
        val wave2 = Path().apply {
            moveTo(0f, h * 0.84f - shift * 0.5f)
            cubicTo(
                w * 0.34f, h * 0.70f + shift,
                w * 0.64f, h * 0.96f - shift,
                w, h * 0.78f + shift * 0.5f,
            )
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(wave2, color = Color(0xFF7DD3FC).copy(alpha = 0.11f))

        // Crisp water rim line
        val rimLine = Path().apply {
            moveTo(0f, h * 0.72f + shift)
            cubicTo(
                w * 0.28f, h * 0.56f - shift,
                w * 0.68f, h * 0.88f + shift,
                w, h * 0.62f - shift * 0.6f,
            )
        }
        drawPath(
            rimLine,
            color = Color.White.copy(alpha = 0.24f),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/**
 * Translucent glass pill button / badge wrapper.
 */
@Composable
fun AquaGlassChip(
    colors: AquaGlassColors,
    selected: Boolean,
    accent: Color = colors.accentOcean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) {
            accent.copy(alpha = if (colors.isDark) 0.30f else 0.16f)
        } else {
            colors.glassFillSubtle
        },
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.9.dp,
            color = if (selected) accent.copy(alpha = 0.85f) else colors.glassRimStart.copy(alpha = 0.65f),
        ),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            content()
        }
    }
}
