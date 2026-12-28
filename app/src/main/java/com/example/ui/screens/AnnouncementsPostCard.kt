package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.utils.SafeUrl
import com.example.utils.decodeBase64Bitmap
import com.example.utils.decodeSafeBitmapFromFile
import com.example.utils.openForumAttachmentAsync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val ChannelVerifiedBlue = Color(0xFF38BDF8)
internal val ChannelEmerald = Color(0xFF0F766E)
internal val ChannelEmeraldDark = Color(0xFF0B3B36)
internal val ChannelEmeraldLight = Color(0xFF14B8A6)
internal val ChannelPinAmber = Color(0xFFD97706)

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

internal fun shareAnnouncement(context: Context, post: AnnouncementPost) {
    val body = buildString {
        append("📢 قناة الإعلامات الرسمية الموثقة\n")
        if (post.categoryEnum != AnnouncementCategory.GENERAL) {
            append("${post.categoryEnum.emoji} ${post.categoryEnum.labelAr}\n")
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
    currentUserId: String,
    isAdmin: Boolean,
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
    val (catBg, catFg) = when (category) {
        AnnouncementCategory.UPDATE -> Color(0xFF0EA5E9).copy(alpha = 0.14f) to Color(0xFF0284C7)
        AnnouncementCategory.IMPORTANT -> Color(0xFFEF4444).copy(alpha = 0.14f) to Color(0xFFDC2626)
        AnnouncementCategory.ALERT -> Color(0xFFF59E0B).copy(alpha = 0.16f) to Color(0xFFB45309)
        AnnouncementCategory.CONTENT -> Color(0xFF8B5CF6).copy(alpha = 0.14f) to Color(0xFF7C3AED)
        AnnouncementCategory.GENERAL -> ChannelEmerald.copy(alpha = 0.12f) to ChannelEmerald
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (post.pinned) 1.5.dp else 1.dp,
            color = if (post.pinned) ChannelPinAmber.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (post.pinned) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("announcement_post_card_${post.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Verified channel author header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ChannelEmerald),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "الإعلامات",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "قناة رسمية موثقة",
                            tint = ChannelVerifiedBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        if (post.pinned) {
                            Spacer(Modifier.width(2.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ChannelPinAmber.copy(alpha = 0.16f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.PushPin,
                                        contentDescription = "رسالة مثبتة",
                                        tint = ChannelPinAmber,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = "مثبتة",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ChannelPinAmber,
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = catBg,
                        ) {
                            Text(
                                text = "${category.emoji} ${category.labelAr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = catFg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

            // Message text
            if (post.text.isNotBlank()) {
                Text(
                    text = post.text,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Rich attachment (Image / File / Link)
            val attachment = remember(post) { post.toMediaAttachment() }
            if (attachment != null) {
                if (attachment.type == "IMAGE") {
                    AnnouncementImagePreview(
                        attachment = attachment,
                        blobRepository = blobRepository,
                        onZoom = { bmp -> onZoomImage(bmp, attachment.name.ifBlank { "صورة الإعلان" }) },
                    )
                } else {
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
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ChannelEmerald.copy(alpha = 0.14f),
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (openingAttachment) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = if (!attachment.url.isNullOrBlank() && attachment.blobId.isNullOrBlank() && attachment.base64.isNullOrBlank()) {
                                                Icons.Filled.Link
                                            } else {
                                                Icons.Filled.Description
                                            },
                                            contentDescription = null,
                                            tint = ChannelEmerald,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachment.name.ifBlank { "مرفق الإعلان" },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (!attachment.url.isNullOrBlank() && attachment.blobId.isNullOrBlank() && attachment.base64.isNullOrBlank()) {
                                        "اضغط لفتح الرابط"
                                    } else {
                                        "اضغط لفتح أو تحميل الملف"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Active WhatsApp-style emoji reactions strip + quick reaction button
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
                        color = if (selected) ChannelEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) ChannelEmerald else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier.testTag("announcement_react_${post.id}_${reaction.name}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(text = reaction.emoji, fontSize = 14.sp)
                            Text(
                                text = users.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) ChannelEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Surface(
                    onClick = { showReactionPicker = !showReactionPicker },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("announcement_react_picker_toggle_${post.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Filled.AddReaction,
                            contentDescription = "تفاعل",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        if (activeReactions.isEmpty()) {
                            Text(
                                text = "تفاعل",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showReactionPicker) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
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
                                    .background(if (selected) ChannelEmerald.copy(alpha = 0.18f) else Color.Transparent),
                            ) {
                                Text(text = reaction.emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Footer: Comments & Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onOpenComments,
                    shape = RoundedCornerShape(12.dp),
                    color = ChannelEmerald.copy(alpha = 0.08f),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("announcement_comments_button_${post.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Filled.ChatBubbleOutline,
                            contentDescription = "التعليقات",
                            tint = ChannelEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (post.commentCount > 0L) "التعليقات (${post.commentCount})" else "علّق برأيك",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChannelEmerald,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                IconButton(
                    onClick = { shareAnnouncement(context, post) },
                    modifier = Modifier.testTag("announcement_share_button_${post.id}"),
                ) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = "مشاركة الإعلان",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnnouncementImagePreview(
    attachment: MediaAttachment,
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
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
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
            }
            loading -> {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
            else -> {
                Text(
                    text = "تعذر تحميل الصورة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}
