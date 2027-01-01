package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DirectoryUser
import com.example.data.FriendRequest
import com.example.data.PremiumThemePreset
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.PremiumNameRow

data class MemberProfileTarget(
    val userId: String,
    val displayName: String,
    val studentTrack: String = "",
    val spaceRoleLabel: String = "",
    val username: String = "",
    val isVerified: Boolean = false,
    val isOwnerAccount: Boolean = false,
    val statusEmoji: String = "",
    val premiumTheme: String = "",
)

enum class FriendshipUiState {
    NONE,
    FRIEND,
    INCOMING_PENDING,
    OUTGOING_PENDING,
}

@Composable
fun SocialMemberProfileDialog(
    target: MemberProfileTarget,
    directoryUser: DirectoryUser?,
    friendRequest: FriendRequest?,
    currentUserId: String,
    isAppAdmin: Boolean,
    isBlocked: Boolean,
    onDismiss: () -> Unit,
    onStartDirectChat: () -> Unit,
    onSendFriendRequest: () -> Unit,
    onRespondFriendRequest: (requestId: String, accept: Boolean) -> Unit,
    onRemoveFriendship: (requestId: String) -> Unit,
    onToggleBlock: (block: Boolean) -> Unit,
    onReport: () -> Unit,
    isSpaceModerationEnabled: Boolean = false,
    isMemberMutedInSpace: Boolean = false,
    isMemberBannedInSpace: Boolean = false,
    isOwnerTarget: Boolean = false,
    onToggleMuteInSpace: (() -> Unit)? = null,
    onToggleBanInSpace: (() -> Unit)? = null,
    onLockAccountGlobally: ((lock: Boolean) -> Unit)? = null,
) {
    val effectiveName = directoryUser?.displayName?.ifBlank { target.displayName } ?: target.displayName
    val effectiveTrack = directoryUser?.studentTrack?.ifBlank { target.studentTrack } ?: target.studentTrack.ifBlank { "طالب بكالوريا" }
    val effectiveHandle = directoryUser?.username?.ifBlank { target.username } ?: target.username
    val effectiveBio = directoryUser?.bio.orEmpty().trim()
    val effectiveOwner = directoryUser?.isOwnerAccount == true || target.isOwnerAccount
    val effectiveVerified = directoryUser?.isVerifiedActive() == true || target.isVerified || effectiveOwner
    val effectiveEmoji = directoryUser?.effectiveStatusEmoji?.ifBlank { target.statusEmoji } ?: target.statusEmoji
    val themeKey = directoryUser?.premiumTheme?.ifBlank { target.premiumTheme } ?: target.premiumTheme
    val accentColor = if (effectiveVerified) {
        Color(PremiumThemePreset.fromKey(themeKey).accentHex)
    } else {
        MaterialTheme.colorScheme.primary
    }

    val isPrivate = directoryUser?.allowDirectMessages == false
    val friendship = when {
        friendRequest == null -> FriendshipUiState.NONE
        friendRequest.isAccepted -> FriendshipUiState.FRIEND
        friendRequest.isPending && friendRequest.toUserId == currentUserId -> FriendshipUiState.INCOMING_PENDING
        friendRequest.isPending && friendRequest.fromUserId == currentUserId -> FriendshipUiState.OUTGOING_PENDING
        else -> FriendshipUiState.NONE
    }
    val canDirectMessage = !isBlocked && (isAppAdmin || !isPrivate || friendship == FriendshipUiState.FRIEND)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier.testTag("member_profile_dialog"),
        title = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accentColor.copy(alpha = if (effectiveVerified) 0.22f else 0.12f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(vertical = 12.dp, horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AuthorAvatarCircle(name = effectiveName, size = 68.dp)
                PremiumNameRow(
                    name = effectiveName,
                    isOwner = effectiveOwner,
                    isVerified = effectiveVerified,
                    statusEmoji = effectiveEmoji,
                    textColor = if (effectiveOwner) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurface,
                    badgeSize = 18.dp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (effectiveHandle.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Filled.AlternateEmail,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    effectiveHandle,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    if (target.spaceRoleLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accentColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                target.spaceRoleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Filled.School,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        effectiveTrack,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (effectiveBio.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            effectiveBio,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                // Privacy Status Pill
                val privacyColor = if (isPrivate) Color(0xFFD97706) else Color(0xFF059669)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = privacyColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, privacyColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isPrivate) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = null,
                            tint = privacyColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = when {
                                isBlocked -> "هذا المستخدم محظور لديك حالياً."
                                isPrivate && friendship == FriendshipUiState.FRIEND -> "حساب خاص — أنتما أصدقاء ويمكنكما المراسلة الخاصة."
                                isPrivate -> "حساب خاص • لا يستقبل رسائل خاصة إلا من الأصدقاء."
                                else -> "الحساب مفتوح • يقبل الرسائل الخاصة من الجميع."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = privacyColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Primary Action Buttons
                if (!isBlocked) {
                    if (canDirectMessage) {
                        Button(
                            onClick = {
                                onDismiss()
                                onStartDirectChat()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A896)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("member_profile_message_button"),
                        ) {
                            Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("مراسلة خاصة", fontWeight = FontWeight.Bold)
                        }
                    }

                    when (friendship) {
                        FriendshipUiState.FRIEND -> {
                            OutlinedButton(
                                onClick = {
                                    friendRequest?.id?.let { onRemoveFriendship(it) }
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("أنتما أصدقاء • إزالة الصداقة", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        FriendshipUiState.INCOMING_PENDING -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        friendRequest?.id?.let { onRespondFriendRequest(it, true) }
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("قبول الطلب", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        friendRequest?.id?.let { onRespondFriendRequest(it, false) }
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("رفض")
                                }
                            }
                        }

                        FriendshipUiState.OUTGOING_PENDING -> {
                            OutlinedButton(
                                onClick = {
                                    friendRequest?.id?.let { onRemoveFriendship(it) }
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text("تم إرسال طلب الصداقة • إلغاء الطلب", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        FriendshipUiState.NONE -> {
                            val modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("member_profile_add_friend_button")
                            if (canDirectMessage) {
                                OutlinedButton(
                                    onClick = {
                                        onSendFriendRequest()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = modifier,
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("إضافة صديق", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        onSendFriendRequest()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                    modifier = modifier,
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("إرسال طلب صداقة للمراسلة", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Admin Moderation Panel (Mute / Ban in Space + Global Account Lock)
                val showModPanel = !effectiveOwner && !isOwnerTarget && target.userId != currentUserId &&
                    ((isSpaceModerationEnabled && (onToggleMuteInSpace != null || onToggleBanInSpace != null)) ||
                        (isAppAdmin && onLockAccountGlobally != null))
                if (showModPanel) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "إدارة الحساب وقفل الصلاحيات",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            if (isSpaceModerationEnabled && (onToggleMuteInSpace != null || onToggleBanInSpace != null)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (onToggleMuteInSpace != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onToggleMuteInSpace()
                                                onDismiss()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isMemberMutedInSpace) Color(0xFF059669) else Color(0xFFD97706),
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("member_profile_mute_button"),
                                        ) {
                                            Icon(
                                                if (isMemberMutedInSpace) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                                contentDescription = null,
                                                tint = if (isMemberMutedInSpace) Color(0xFF059669) else Color(0xFFD97706),
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (isMemberMutedInSpace) "فتح الإرسال" else "كتم بالمساحة",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isMemberMutedInSpace) Color(0xFF059669) else Color(0xFFD97706),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    if (onToggleBanInSpace != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onToggleBanInSpace()
                                                onDismiss()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isMemberBannedInSpace) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("member_profile_ban_button"),
                                        ) {
                                            Icon(
                                                if (isMemberBannedInSpace) Icons.Filled.LockOpen else Icons.Filled.Block,
                                                contentDescription = null,
                                                tint = if (isMemberBannedInSpace) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (isMemberBannedInSpace) "فك الحظر" else "حظر وطرد",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isMemberBannedInSpace) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                            if (isAppAdmin && onLockAccountGlobally != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            onLockAccountGlobally(true)
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("member_profile_global_lock_button"),
                                    ) {
                                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "قفل الحساب",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onLockAccountGlobally(false)
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, Color(0xFF059669)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("member_profile_global_unlock_button"),
                                    ) {
                                        Icon(Icons.Filled.LockOpen, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "فتح الحساب",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF059669),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Safety row: Block / Unblock & Report
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = {
                            onToggleBlock(!isBlocked)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(
                            if (isBlocked) Icons.Filled.LockOpen else Icons.Filled.Block,
                            contentDescription = null,
                            tint = if (isBlocked) Color(0xFF059669) else Color(0xFFB45309),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (isBlocked) "فك الحظر" else "حظر",
                            color = if (isBlocked) Color(0xFF059669) else Color(0xFFB45309),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    TextButton(
                        onClick = {
                            onDismiss()
                            onReport()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(
                            Icons.Filled.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("إبلاغ", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp),
            ) {
                Text("إغلاق")
            }
        },
    )
}
