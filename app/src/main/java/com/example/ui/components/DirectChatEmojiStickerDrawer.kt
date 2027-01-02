package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.utils.EmojiCatalog
import com.example.utils.SoundSticker
import com.example.utils.SoundStickerCatalog
import com.example.utils.StickerAnimType
import com.example.utils.StickerSoundPlayer

enum class ReceiptStatus {
    SENT,
    DELIVERED,
    SEEN,
}

@Composable
fun ReadReceiptTicks(
    status: ReceiptStatus,
    onDarkBackground: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
) {
    val tint = when (status) {
        ReceiptStatus.SEEN -> if (onDarkBackground) Color(0xFF7DD3FC) else Color(0xFF0284C7)
        ReceiptStatus.DELIVERED -> if (onDarkBackground) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
        ReceiptStatus.SENT -> if (onDarkBackground) Color.White.copy(alpha = 0.62f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    }
    val icon = if (status == ReceiptStatus.SENT) Icons.Filled.Done else Icons.Filled.DoneAll
    val label = when (status) {
        ReceiptStatus.SEEN -> "تمت المشاهدة"
        ReceiptStatus.DELIVERED -> "تم الاستلام"
        ReceiptStatus.SENT -> "تم الإرسال"
    }
    Icon(
        imageVector = icon,
        contentDescription = label,
        tint = tint,
        modifier = modifier.size(size),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessageReactionsStrip(
    reactions: Map<String, List<String>>,
    currentUserId: String,
    isMineBubble: Boolean,
    onToggleReaction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = remember(reactions) {
        reactions.entries
            .filter { it.value.isNotEmpty() }
            .sortedByDescending { it.value.size }
    }
    if (entries.isEmpty()) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        entries.forEach { (emoji, uids) ->
            val mineReacted = currentUserId in uids
            Surface(
                onClick = { onToggleReaction(emoji) },
                shape = RoundedCornerShape(14.dp),
                color = when {
                    mineReacted -> Color(0xFF0284C7).copy(alpha = 0.18f)
                    isMineBubble -> MaterialTheme.colorScheme.surface
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(
                    width = if (mineReacted) 1.4.dp else 0.8.dp,
                    color = if (mineReacted) Color(0xFF0284C7) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                ),
                shadowElevation = if (mineReacted) 2.dp else 1.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = emoji,
                        fontSize = if (emoji.length > 3) 12.sp else 14.sp,
                    )
                    Text(
                        text = "${uids.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (mineReacted) Color(0xFF0284C7) else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedSoundStickerBubble(
    emoji: String,
    label: String,
    soundId: String,
    colorStartHex: Long,
    colorEndHex: Long,
    animType: StickerAnimType,
    playNonce: Int,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val startColor = remember(colorStartHex) { Color(if (colorStartHex != 0L) colorStartHex else 0xFF0D9488) }
    val endColor = remember(colorEndHex) { Color(if (colorEndHex != 0L) colorEndHex else 0xFF0284C7) }

    val scale = remember { Animatable(1f) }
    val rotation = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val offsetX = remember { Animatable(0f) }

    LaunchedEffect(playNonce) {
        if (playNonce <= 0) return@LaunchedEffect
        scale.snapTo(0.85f)
        rotation.snapTo(0f)
        offsetY.snapTo(0f)
        offsetX.snapTo(0f)
        when (animType) {
            StickerAnimType.BOUNCE -> {
                scale.animateTo(1.22f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
                scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
            }
            StickerAnimType.SHAKE -> {
                scale.animateTo(1.12f, tween(80))
                repeat(3) {
                    offsetX.animateTo(12f, tween(55, easing = FastOutSlowInEasing))
                    offsetX.animateTo(-12f, tween(55, easing = FastOutSlowInEasing))
                }
                offsetX.animateTo(0f, tween(60))
                scale.animateTo(1f, spring(dampingRatio = 0.6f))
            }
            StickerAnimType.PULSE -> {
                repeat(2) {
                    scale.animateTo(1.18f, tween(160, easing = FastOutSlowInEasing))
                    scale.animateTo(0.95f, tween(140, easing = FastOutSlowInEasing))
                }
                scale.animateTo(1f, spring(dampingRatio = 0.6f))
            }
            StickerAnimType.FLOAT -> {
                scale.animateTo(1.08f, tween(150))
                offsetY.animateTo(-18f, tween(220, easing = FastOutSlowInEasing))
                offsetY.animateTo(6f, tween(180))
                offsetY.animateTo(0f, spring(dampingRatio = 0.5f))
                scale.animateTo(1f, tween(150))
            }
            StickerAnimType.SPIN -> {
                scale.animateTo(1.15f, tween(120))
                rotation.animateTo(360f, tween(480, easing = FastOutSlowInEasing))
                rotation.snapTo(0f)
                scale.animateTo(1f, spring(dampingRatio = 0.55f))
            }
            StickerAnimType.POP -> {
                scale.animateTo(1.28f, spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMediumLow))
                scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
            }
        }
    }

    Surface(
        onClick = onReplay,
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        shadowElevation = 6.dp,
        modifier = modifier.testTag("sticker_bubble_$soundId"),
    ) {
        Box(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(startColor, endColor)))
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = emoji,
                    fontSize = 54.sp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        rotationZ = rotation.value
                        translationY = offsetY.value
                        translationX = offsetX.value
                    },
                )
                if (label.isNotBlank()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.22f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "تشغيل صوت الملصق",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "اضغط لإعادة الصوت",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmojiStickerPickerDrawer(
    initialTab: Int, // 0 = Emoji (5000+), 1 = Sound Stickers
    autoSoundEnabled: Boolean,
    onEmojiSelected: (String) -> Unit,
    onBackspace: () -> Unit,
    onStickerSelected: (SoundSticker) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(EmojiCatalog.CAT_SMILEYS) }
    var selectedStickerCat by remember { mutableStateOf(SoundStickerCatalog.CAT_ALL) }
    var recentEmojis by remember { mutableStateOf(EmojiCatalog.loadRecent(context)) }
    var isLoadingCatalog by remember { mutableStateOf(true) }
    var totalEmojiCount by remember { mutableIntStateOf(5200) }

    LaunchedEffect(Unit) {
        val loaded = EmojiCatalog.ensureLoaded()
        totalEmojiCount = loaded[EmojiCatalog.CAT_ALL]?.size ?: 5200
        isLoadingCatalog = false
    }

    val displayedEmojis = remember(searchQuery, selectedCategory, recentEmojis, isLoadingCatalog) {
        if (isLoadingCatalog) emptyList()
        else EmojiCatalog.search(searchQuery, selectedCategory, recentEmojis)
    }

    var stickerSearch by remember { mutableStateOf("") }
    val totalStickerCount = remember { SoundStickerCatalog.ALL_STICKERS.size }
    val displayedStickers = remember(selectedStickerCat, stickerSearch) {
        SoundStickerCatalog.search(stickerSearch, selectedStickerCat)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Mode Switch Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = { activeTab = 0 },
                    shape = RoundedCornerShape(14.dp),
                    color = if (activeTab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f).testTag("drawer_tab_emoji"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.EmojiEmotions,
                            contentDescription = null,
                            tint = if (activeTab == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "إيموجي (+${totalEmojiCount})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (activeTab == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    onClick = { activeTab = 1 },
                    shape = RoundedCornerShape(14.dp),
                    color = if (activeTab == 1) Color(0xFF7C3AED) else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f).testTag("drawer_tab_stickers"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = if (activeTab == 1) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "ملصقات (+$totalStickerCount)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (activeTab == 1) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق اللوحة")
                }
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                modifier = Modifier.weight(1f),
                label = "drawer_mode",
            ) { tab ->
                if (tab == 0) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Search + Backspace
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("ابحث بالعربي أو الإنجليزي (حب، ضحك، نار...)", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).testTag("emoji_search_input"),
                            )
                            IconButton(
                                onClick = onBackspace,
                                modifier = Modifier.testTag("emoji_backspace_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "حذف آخر حرف")
                            }
                        }

                        // Categories Strip
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(EmojiCatalog.CATEGORIES, key = { it.id }) { cat ->
                                val selected = selectedCategory == cat.id && searchQuery.isBlank()
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        searchQuery = ""
                                        selectedCategory = cat.id
                                    },
                                    label = {
                                        Text("${cat.icon} ${cat.labelAr}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                )
                            }
                        }

                        if (isLoadingCatalog) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        } else if (displayedEmojis.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Text("لا توجد إيموجي مطابقة لبحثك", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 48.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                items(displayedEmojis, key = { it }) { emoji ->
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                recentEmojis = EmojiCatalog.recordRecent(context, emoji)
                                                onEmojiSelected(emoji)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = emoji,
                                            fontSize = when {
                                                emoji.length >= 6 -> 16.sp
                                                emoji.length >= 4 -> 19.sp
                                                else -> 24.sp
                                            },
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Sound stickers status + pack tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (autoSoundEnabled) "🔊 الصوت التلقائي مفعّل — اضغط للإرسال والتشغيل" else "🔇 الصوت التلقائي مكتوم (اضغط أيقونة السماعة للمعاينة)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (autoSoundEnabled) Color(0xFF7C3AED) else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = stickerSearch,
                                onValueChange = { stickerSearch = it },
                                placeholder = { Text("ابحث في $totalStickerCount ملصق صوتي...", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = if (stickerSearch.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { stickerSearch = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = "مسح البحث", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                } else null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sticker_search_input"),
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(SoundStickerCatalog.CATEGORIES, key = { it.id }) { cat ->
                                FilterChip(
                                    selected = selectedStickerCat == cat.id,
                                    onClick = { selectedStickerCat = cat.id },
                                    label = { Text("${cat.icon} ${cat.labelAr}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                                )
                            }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(displayedStickers, key = { it.id }) { sticker ->
                                Surface(
                                    onClick = { onStickerSelected(sticker) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.Transparent,
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.testTag("picker_sticker_${sticker.id}"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(sticker.colorStartHex), Color(sticker.colorEndHex)),
                                                ),
                                            )
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(text = sticker.emoji, fontSize = 32.sp)
                                            Text(
                                                text = sticker.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                        // Preview sound badge in corner
                                        Surface(
                                            onClick = { StickerSoundPlayer.play(sticker.soundId, minCooldownMs = 80L) },
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.28f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .minimumInteractiveComponentSize()
                                                .size(24.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = "معاينة صوت ${sticker.label}",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullEmojiReactionDialog(
    onSelectEmoji: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(EmojiCatalog.CAT_SMILEYS) }
    var recentEmojis by remember { mutableStateOf(EmojiCatalog.loadRecent(context)) }
    var isLoading by remember { mutableStateOf(true) }
    var totalCount by remember { mutableIntStateOf(5200) }

    LaunchedEffect(Unit) {
        val loaded = EmojiCatalog.ensureLoaded()
        totalCount = loaded[EmojiCatalog.CAT_ALL]?.size ?: 5200
        isLoading = false
    }

    val emojis = remember(searchQuery, selectedCategory, recentEmojis, isLoading) {
        if (isLoading) emptyList()
        else EmojiCatalog.search(searchQuery, selectedCategory, recentEmojis)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.72f)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("اختر تفاعلاً من +$totalCount إيموجي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                            Text("اضغط على أي إيموجي لإضافته كتفاعل فوري", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("بحث: قلب، ضحك، نار، مبروك، علم...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(EmojiCatalog.CATEGORIES, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat.id && searchQuery.isBlank(),
                                onClick = {
                                    searchQuery = ""
                                    selectedCategory = cat.id
                                },
                                label = { Text("${cat.icon} ${cat.labelAr}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                            )
                        }
                    }
                    if (isLoading) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 48.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(emojis, key = { it }) { emoji ->
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            recentEmojis = EmojiCatalog.recordRecent(context, emoji)
                                            onSelectEmoji(emoji)
                                            onDismiss()
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = when {
                                            emoji.length >= 6 -> 16.sp
                                            emoji.length >= 4 -> 19.sp
                                            else -> 24.sp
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
    }
}
