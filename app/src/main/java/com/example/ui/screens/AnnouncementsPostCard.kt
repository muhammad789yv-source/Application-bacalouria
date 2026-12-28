package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AnnouncementCategory
import com.example.data.AnnouncementPost
import com.example.data.AnnouncementReaction
import com.example.data.FileBlobRepository
import com.example.data.MediaAttachment
import com.example.ui.components.AquaGlassCard
import com.example.ui.components.AquaGlassColors
import com.example.ui.components.AquaVerifiedBadge
import com.example.utils.SafeUrl
import com.example.utils.decodeBase64Bitmap
import com.example.utils.decodeSafeBitmapFromFile
import com.example.utils.openForumAttachmentAsync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun formatAnnouncementTime(date: Date?): String {
    if (date == null) return "الآن"
    val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        mins < 1 -> "الآن"
        mins < 60 -> "منذ $mins د"
        hours < 24 -> "منذ $hours س"
        days < 7 -> "منذ $days ي"
        else -> SimpleDateFormat("d MMM • hh:mm a", Locale("ar")).format(date)
    }
}

internal fun formatAnnouncementDateBucket(date: Date?): String {
    if (date == null) return "اليوم"
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { time = date }
    return when {
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "اليوم"
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 -> "أمس"
        else -> SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(date)
    }
}

internal fun categoryAccent(category: AnnouncementCategory, aqua: AquaGlassColors): Color = when (category) {
    AnnouncementCategory.UPDATE -> aqua.accentOcean
    AnnouncementCategory.IMPORTANT -> aqua.accentCoral
    AnnouncementCategory.ALERT -> aqua.accentGold
    AnnouncementCategory.CONTENT -> aqua.accentViolet
    AnnouncementCategory.GENERAL -> aqua.accentAqua
}

internal fun copyAnnouncementText(context: Context, post: AnnouncementPost, onNotify: (String) -> Unit) {
    val content = buildString {
        if (post.text.isNotBlank()) append(post.text.trim())
        val url = post.attachmentUrl?.takeIf { SafeUrl.isSafeHttpUrl(it) }
        if (!url.isNullOrBlank()) {
            if (isNotEmpty()) append("\n")
            append(url)
        }
    }
    if (content.isBlank()) {
        onNotify("لا يوجد نص للنسخ.")
        return
    }
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("إعلان رسمي", content))
    onNotify("تم نسخ نص الإعلان")
}

internal fun shareAnnouncement(context: Context, post: AnnouncementPost) {
    val body = buildString {
        append("قناة الإعلامات الرسمية الموثقة\n")
        if (post.categoryEnum != AnnouncementCategory.GENERAL) {
            append("${post.categoryEnum.labelAr}\n")
        }
        if (post.text.isNotBlank()) append("\n${post.text.trim()}\n")
        val url = post.attachmentUrl?.takeIf { SafeUrl.isSafeHttpUrl(it) }
        if (!url.isNullOrBlank()) append("\nالرابط: $url\n")
        append("\nتطبيق متراكم البكالوريا")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(intent, "مشاركة الإعلان").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnnouncementPostCard(
    post: AnnouncementPost,
    aqua: AquaGlassColors,
    currentUserId: String,
    isAdmin: Boolean,
    highlighted: Boolean = false,
    blobRepository: FileBlobRepository?,
    onToggleReaction: (AnnouncementReaction) -> Unit,
    onOpenComments: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onZoomImage: (Bitmap, String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showReactionPicker by remember(post.id) { mutableStateOf(false) }
    var menuExpanded by remember(post.id) { mutableStateOf(false) }
    var openingAttachment by remember(post.id) { mutableStateOf(false) }

    val category = post.categoryEnum
    val accent = categoryAccent(category, aqua)

    val rimColor by animateColorAsState(
        targetValue = when {
            highlighted -> aqua.accentSky
            post.pinned -> aqua.accentGold.copy(alpha = 0.72f)
            else -> aqua.glassRimStart
        },
        animationSpec = tween(420),
        label = "post_rim_glow",
    )

    val tintedFill = when {
        highlighted -> accent.copy(alpha = if (aqua.isDark) 0.24f else 0.14f)
        post.pinned -> if (aqua.isDark) Color(0xFF163244).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.80f)
        else -> aqua.glassFill
    }

    AquaGlassCard(
        colors = aqua,
        shape = RoundedCornerShape(26.dp),
        tintColor = tintedFill,
        rimColorOverride = if (highlighted || post.pinned) rimColor else null,
        borderWidth = if (highlighted) 1.8.dp else if (post.pinned) 1.3.dp else 1.dp,
        elevation = if (highlighted || post.pinned) 10.dp else 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("announcement_post_card_${post.id}"),
    ) {
        // Soft category water tint ribbon inside the glass card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = if (aqua.isDark) 0.12f else 0.08f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Verified Channel Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(aqua.accentOcean, aqua.accentAqua),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "الإعلامات",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = aqua.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AquaVerifiedBadge(size = 15.dp, tint = aqua.accentSky)
                        if (post.pinned) {
                            Spacer(Modifier.width(2.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = aqua.accentGold.copy(alpha = if (aqua.isDark) 0.22f else 0.14f),
                                border = BorderStroke(0.8.dp, aqua.accentGold.copy(alpha = 0.5f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.PushPin,
                                        contentDescription = "رسالة مثبتة",
                                        tint = aqua.accentGold,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = "مثبتة",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = aqua.accentGold,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = formatAnnouncementTime(post.createdAt?.toDate()),
                            style = MaterialTheme.typography.labelSmall,
                            color = aqua.inkMuted,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = if (aqua.isDark) 0.22f else 0.12f),
                            border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)),
                        ) {
                            Text(
                                text = category.labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                if (isAdmin) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("announcement_menu_${post.id}"),
                        ) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "خيارات المنشور",
                                tint = aqua.inkMuted,
                            )
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(if (post.pinned) "إلغاء التثبيت" else "تثبيت الرسالة") },
                                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onTogglePin()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("تعديل النص") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("نسخ النص") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    copyAnnouncementText(context, post, onNotify)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("حذف المنشور", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }

            // Crisp readable message text
            if (post.text.isNotBlank()) {
                Text(
                    text = post.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    color = aqua.inkPrimary,
                )
            }

            // Media Attachment (Image / File / Link)
            val attachment = remember(post) { post.toMediaAttachment() }
            if (attachment != null) {
                if (attachment.type == "IMAGE") {
                    AnnouncementImagePreview(
                        attachment = attachment,
                        aqua = aqua,
                        blobRepository = blobRepository,
                        onZoom = { bmp -> onZoomImage(bmp, attachment.name.ifBlank { "صورة الإعلان" }) },
                    )
                } else {
                    val isLink = !attachment.url.isNullOrBlank() && attachment.blobId.isNullOrBlank() && attachment.base64.isNullOrBlank()
                    Surface(
                        onClick = {
                            if (openingAttachment) return@Surface
                            openingAttachment = true
                            scope.launch {
                                val res = openForumAttachmentAsync(context, attachment, blobRepository)
                                openingAttachment = false
                                res.onFailure { onNotify(it.localizedMessage ?: "تعذر فتح المرفق.") }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = aqua.glassFillSubtle,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (openingAttachment) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = accent,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isLink) Icons.Filled.Link else Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachment.name.ifBlank { if (isLink) "رابط خارجي" else "مرفق الإعلان" },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = aqua.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isLink) "اضغط لفتح الرابط الآمن" else "اضغط لعرض أو حفظ الملف",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = aqua.inkMuted,
                                )
                            }
                        }
                    }
                }
            }

            // Frosted Reactions Strip
            val activeReactions = remember(post) {
                AnnouncementReaction.entries.filter { post.reactionsFor(it).isNotEmpty() }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                activeReactions.forEach { reaction ->
                    val users = post.reactionsFor(reaction)
                    val selected = currentUserId in users
                    Surface(
                        onClick = { onToggleReaction(reaction) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) {
                            aqua.accentOcean.copy(alpha = if (aqua.isDark) 0.30f else 0.16f)
                        } else {
                            aqua.glassFillSubtle
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) aqua.accentOcean.copy(alpha = 0.72f) else aqua.hairline,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("announcement_react_${post.id}_${reaction.name}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(text = reaction.emoji, fontSize = 14.sp)
                            Text(
                                text = users.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) aqua.accentOcean else aqua.inkSecondary,
                            )
                        }
                    }
                }

                Surface(
                    onClick = { showReactionPicker = !showReactionPicker },
                    shape = RoundedCornerShape(999.dp),
                    color = aqua.glassFillSubtle,
                    border = BorderStroke(1.dp, aqua.hairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("announcement_react_picker_toggle_${post.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Filled.AddReaction,
                            contentDescription = "تفاعل",
                            tint = aqua.inkMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        if (activeReactions.isEmpty()) {
                            Text(
                                text = "تفاعل",
                                style = MaterialTheme.typography.labelSmall,
                                color = aqua.inkSecondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Animated Frosted Glass Reaction Picker Bar
            AnimatedVisibility(
                visible = showReactionPicker,
                enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.92f),
                exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.92f),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = aqua.glassFillStrong,
                    border = BorderStroke(1.dp, aqua.glassRimStart.copy(alpha = 0.85f)),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnnouncementReaction.entries.forEach { reaction ->
                            val selected = currentUserId in post.reactionsFor(reaction)
                            IconButton(
                                onClick = {
                                    showReactionPicker = false
                                    onToggleReaction(reaction)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) aqua.accentOcean.copy(alpha = 0.18f) else Color.Transparent),
                            ) {
                                Text(text = reaction.emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = aqua.hairline)

            // Action Footer: Comments + Copy + Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onOpenComments,
                    shape = RoundedCornerShape(14.dp),
                    color = aqua.accentOcean.copy(alpha = if (aqua.isDark) 0.22f else 0.11f),
                    border = BorderStroke(0.9.dp, aqua.accentOcean.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("announcement_comments_button_${post.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            Icons.Filled.ChatBubbleOutline,
                            contentDescription = "التعليقات",
                            tint = aqua.accentOcean,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (post.commentCount > 0L) "التعليقات (${post.commentCount})" else "شارك رأيك",
                            style = MaterialTheme.typography.labelLarge,
                            color = aqua.accentOcean,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { copyAnnouncementText(context, post, onNotify) },
                        modifier = Modifier.testTag("announcement_copy_button_${post.id}"),
                    ) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = "نسخ نص الإعلان",
                            tint = aqua.inkMuted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(
                        onClick = { shareAnnouncement(context, post) },
                        modifier = Modifier.testTag("announcement_share_button_${post.id}"),
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "مشاركة الإعلان",
                            tint = aqua.inkMuted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementImagePreview(
    attachment: MediaAttachment,
    aqua: AquaGlassColors,
    blobRepository: FileBlobRepository?,
    onZoom: (Bitmap) -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember(attachment.blobId, attachment.base64) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(attachment.blobId, attachment.base64) { mutableStateOf(true) }

    LaunchedEffect(attachment.blobId, attachment.base64) {
        loading = true
        bitmap = withContext(Dispatchers.IO) {
            when {
                !attachment.base64.isNullOrBlank() -> decodeBase64Bitmap(attachment.base64, maxDimension = 1400)
                !attachment.blobId.isNullOrBlank() && blobRepository != null -> {
                    val file: File? = blobRepository.downloadBlobToCache(
                        context = context,
                        blobId = attachment.blobId,
                        fileNameHint = attachment.name.ifBlank { "announcement.jpg" },
                    ).getOrNull()
                    if (file != null) decodeSafeBitmapFromFile(file, maxDimension = 1400) else null
                }
                else -> null
            }
        }
        loading = false
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp, max = 360.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(aqua.glassFillSubtle)
            .clickable(enabled = bitmap != null) { bitmap?.let(onZoom) },
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        when {
            bmp != null -> {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = attachment.name.ifBlank { "صورة الإعلان" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                )
                // Sleek frosted zoom indicator
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.42f),
                    border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.38f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Filled.ZoomIn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "تكبير",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            loading -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    CircularProgressIndicator(
                        color = aqua.accentOcean,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = "جاري تحميل الصورة...",
                        style = MaterialTheme.typography.labelSmall,
                        color = aqua.inkMuted,
                    )
                }
            }
            else -> {
                Text(
                    text = "تعذر تحميل الصورة",
                    style = MaterialTheme.typography.labelSmall,
                    color = aqua.inkMuted,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}
