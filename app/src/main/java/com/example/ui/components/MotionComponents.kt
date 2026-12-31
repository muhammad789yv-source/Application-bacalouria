package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lightweight GPU-only press-scale feedback (zero recomposition overhead).
 */
fun Modifier.pressScale(pressedScale: Float = 0.95f): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "press_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Soft static radial glow halo behind hero/selected buttons and icons (zero infinite loop!).
 */
fun Modifier.glowAura(
    color: Color,
    alpha: Float = 0.38f,
    radiusMultiplier: Float = 0.72f,
): Modifier = this.drawBehind {
    val r = maxOf(size.width, size.height) * radiusMultiplier
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.25f), Color.Transparent),
            center = center,
            radius = r,
        ),
        radius = r,
        center = center,
    )
}

/**
 * Luminous circular icon button with soft glow halo and spring bounce on press.
 */
@Composable
fun GlowingActionCircle(
    icon: ImageVector,
    contentDescription: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 21.dp,
    badgeCount: Int = 0,
    filled: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glow_circle_scale",
    )
    Box(
        modifier = modifier
            .size(size)
            .glowAura(accent, alpha = if (filled) 0.45f else 0.28f, radiusMultiplier = 0.7f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                if (filled) Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.78f)))
                else Brush.linearGradient(listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.14f))),
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (filled) Color.White else Color.White,
            modifier = Modifier.size(iconSize),
        )
        if (badgeCount > 0) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFEF4444),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp),
            ) {
                Text(
                    text = badgeCount.coerceAtMost(99).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/**
 * Animated glowing selection chip for Telegram-style folder tabs and filters.
 */
@Composable
fun GlowingFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    count: Int = 0,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.93f
            selected -> 1.03f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glow_chip_scale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.surface,
        animationSpec = tween(180),
        label = "glow_chip_bg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "glow_chip_fg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.9f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "glow_chip_border",
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        shadowElevation = if (selected) 6.dp else 1.dp,
        border = BorderStroke(if (selected) 1.4.dp else 1.dp, borderColor),
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (selected) Modifier.shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = accent, spotColor = accent)
                else Modifier,
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
            )
            if (count > 0) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) Color.White.copy(alpha = 0.25f) else accent.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = count.coerceAtMost(99).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (selected) Color.White else accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

/**
 * Cached static geometric chat wallpaper (drawn once, zero infinite loop -> silky 60fps scrolling).
 */
@Composable
fun Modifier.chatWallpaperBackground(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.3f
    val baseStart = if (isDark) Color(0xFF0A0F22) else Color(0xFFEEF1FB)
    val baseEnd = if (isDark) Color(0xFF101933) else Color(0xFFE7F5F4)
    val patternColor = if (isDark) {
        scheme.primary.copy(alpha = 0.085f)
    } else {
        scheme.primary.copy(alpha = 0.065f)
    }
    val dotColor = if (isDark) {
        scheme.secondary.copy(alpha = 0.09f)
    } else {
        scheme.secondary.copy(alpha = 0.075f)
    }

    return this.drawBehind {
        drawRect(
            brush = Brush.verticalGradient(listOf(baseStart, baseEnd)),
        )
        val step = 54.dp.toPx()
        val half = step * 0.5f
        val diamondR = 9.dp.toPx()
        val stroke = Stroke(width = 1.dp.toPx())
        val path = Path()
        var row = 0
        var y = 0f
        while (y < size.height + step) {
            val offsetX = if (row % 2 == 0) 0f else half
            var x = -half + offsetX
            while (x < size.width + step) {
                path.reset()
                path.moveTo(x, y - diamondR)
                path.lineTo(x + diamondR, y)
                path.lineTo(x, y + diamondR)
                path.lineTo(x - diamondR, y)
                path.close()
                drawPath(path = path, color = patternColor, style = stroke)
                drawCircle(
                    color = dotColor,
                    radius = 2.dp.toPx(),
                    center = Offset(x + half, y + half),
                )
                x += step
            }
            y += step
            row++
        }
    }
}

data class FloatingNavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val showBadge: Boolean = false,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Animated glowing floating pill bottom navigation bar with spring active pill,
 * luminous aura halo on selected item, and an integrated glowing Quick Tools menu button.
 */
@Composable
fun FloatingPillNavBar(
    items: List<FloatingNavItem>,
    onOpenQuickMenu: () -> Unit,
    quickMenuBadge: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.3f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = if (isDark) scheme.surface.copy(alpha = 0.97f) else scheme.surface.copy(alpha = 0.99f),
            shadowElevation = if (isDark) 16.dp else 12.dp,
            border = BorderStroke(
                width = 1.dp,
                color = if (isDark) scheme.primary.copy(alpha = 0.35f) else scheme.primary.copy(alpha = 0.14f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDark) 18.dp else 10.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = scheme.primary.copy(alpha = 0.35f),
                    spotColor = scheme.secondary.copy(alpha = 0.35f),
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                items.forEach { item ->
                    val pillColor by animateColorAsState(
                        targetValue = if (item.selected) scheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(durationMillis = 190),
                        label = "nav_pill_color",
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (item.selected) scheme.primary else scheme.onSurfaceVariant,
                        animationSpec = tween(durationMillis = 170),
                        label = "nav_icon_tint",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (item.selected) 1.18f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "nav_icon_scale",
                    )
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (item.selected) 20.dp else 0.dp,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "nav_indicator_w",
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .then(
                                if (item.selected) Modifier.glowAura(scheme.primary, alpha = 0.24f, radiusMultiplier = 0.62f)
                                else Modifier,
                            )
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillColor)
                            .clickable(onClick = item.onClick)
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                                )
                                if (item.showBadge) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444)),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (item.selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = iconTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.selected) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .width(indicatorWidth)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            Brush.horizontalGradient(listOf(scheme.primary, scheme.secondary)),
                                        ),
                                )
                            }
                        }
                    }
                }

                // Integrated glowing Quick Tools menu button
                Spacer(modifier = Modifier.width(3.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(10.dp, CircleShape, ambientColor = scheme.primary, spotColor = scheme.secondary)
                        .glowAura(scheme.secondary, alpha = 0.4f, radiusMultiplier = 0.72f)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(scheme.primary, scheme.secondary),
                            ),
                        )
                        .clickable(onClick = onOpenQuickMenu)
                        .testTag("nav_quick_menu_btn"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.GridView,
                        contentDescription = "قائمة الأدوات السريعة",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    if (quickMenuBadge) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(7.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFCD34D)),
                        )
                    }
                }
            }
        }
    }
}

data class QuickToolEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val badgeCount: Int = 0,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Modern animated glowing grid launcher sheet so every study/social/admin section is 1 tap away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickToolsLauncherSheet(
    entries: List<QuickToolEntry>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "قائمة الأدوات السريعة",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "تنقّل بلمسة واحدة بين كل أقسام التطبيق",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(10.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary, spotColor = MaterialTheme.colorScheme.secondary)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.GridView, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(entries, key = { it.id }) { entry ->
                    Surface(
                        onClick = {
                            onDismiss()
                            entry.onClick()
                        },
                        shape = RoundedCornerShape(22.dp),
                        color = entry.accent.copy(alpha = 0.09f),
                        border = BorderStroke(1.2.dp, entry.accent.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressScale(0.94f)
                            .testTag(entry.testTag),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = RoundedCornerShape(16.dp),
                                            ambientColor = entry.accent,
                                            spotColor = entry.accent,
                                        )
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(entry.accent, entry.accent.copy(alpha = 0.72f)),
                                            ),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = entry.icon,
                                        contentDescription = entry.title,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                if (entry.badgeCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFEF4444),
                                    ) {
                                        Text(
                                            text = entry.badgeCount.coerceAtMost(99).toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = entry.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
