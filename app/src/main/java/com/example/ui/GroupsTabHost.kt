package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AccountStatus
import com.example.data.FileBlobRepository
import com.example.data.SocialConstants
import com.example.data.UserRole
import com.example.ui.screens.SocialHubTab
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SocialViewModel

/**
 * Isolated composable host for [SocialHubTab] so AppRoot's AnimatedContent
 * lambda stays compact (avoiding JVM's 64KB method bytecode limit) and recomposes
 * independently when chat/group streams emit.
 */
@Composable
fun GroupsTabHost(
    currentUserId: String,
    myName: String,
    myTrack: String,
    callerRole: UserRole,
    isAdmin: Boolean,
    fileBlobRepository: FileBlobRepository,
    autoDownloadForumMedia: Boolean,
    initialJoinCode: String?,
    paymentInstructions: String,
    socialViewModel: SocialViewModel,
    communityViewModel: CommunityViewModel,
    mainViewModel: MainViewModel,
    onConsumeJoinCode: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGlobalSpamBot: () -> Unit,
) {
    val myDirectory by socialViewModel.myDirectory.collectAsStateWithLifecycle()
    val directoryState by socialViewModel.directoryState.collectAsStateWithLifecycle()
    val blockedUsersState by socialViewModel.blockedUsersState.collectAsStateWithLifecycle()
    val friendRequestsState by socialViewModel.friendRequestsState.collectAsStateWithLifecycle()
    val directChatsState by socialViewModel.directChatsState.collectAsStateWithLifecycle()
    val mySpacesState by socialViewModel.mySpacesState.collectAsStateWithLifecycle()
    val publicChannelsState by socialViewModel.publicChannelsState.collectAsStateWithLifecycle()
    val allSpacesAdminState by socialViewModel.allSpacesAdminState.collectAsStateWithLifecycle()
    val activeDirectChat by socialViewModel.activeDirectChatLive.collectAsStateWithLifecycle()
    val activeDirectMessagesState by socialViewModel.activeDirectMessagesState.collectAsStateWithLifecycle()
    val activeSpaceId by socialViewModel.activeSpaceId.collectAsStateWithLifecycle()
    val activeSpaceMessagesState by socialViewModel.activeSpaceMessagesState.collectAsStateWithLifecycle()
    val inviteLookupState by socialViewModel.inviteLookupState.collectAsStateWithLifecycle()
    val friendLookupState by socialViewModel.friendLookupState.collectAsStateWithLifecycle()
    val usernameLookupState by socialViewModel.usernameLookupState.collectAsStateWithLifecycle()
    val myVerificationRequestsState by socialViewModel.myVerificationRequestsState.collectAsStateWithLifecycle()
    val allVerificationRequestsState by socialViewModel.allVerificationRequestsState.collectAsStateWithLifecycle()
    val activeSpaceAppealsState by socialViewModel.activeSpaceAppealsState.collectAsStateWithLifecycle()

    SocialHubTab(
        currentUserId = currentUserId,
        myName = myName,
        myTrack = myTrack,
        myRole = callerRole,
        isAdmin = isAdmin,
        blobRepository = fileBlobRepository,
        autoDownloadMedia = autoDownloadForumMedia,
        onOpenSettings = onOpenSettings,
        onOpenGlobalSpamBot = onOpenGlobalSpamBot,
        myDirectory = myDirectory,
        directoryState = directoryState,
        blockedUsersState = blockedUsersState,
        friendRequestsState = friendRequestsState,
        directChatsState = directChatsState,
        mySpacesState = mySpacesState,
        publicChannelsState = publicChannelsState,
        allSpacesAdminState = allSpacesAdminState,
        activeDirectChat = activeDirectChat,
        activeDirectMessagesState = activeDirectMessagesState,
        activeSpaceId = activeSpaceId,
        activeSpaceMessagesState = activeSpaceMessagesState,
        inviteLookupState = inviteLookupState,
        friendLookupState = friendLookupState,
        usernameLookupState = usernameLookupState,
        initialJoinCode = initialJoinCode,
        onConsumeInitialJoinCode = onConsumeJoinCode,
        onClaimUsername = { handle -> socialViewModel.claimUsername(handle, myName, myTrack) },
        onSavePrivacy = { allowSearch, allowDm, bio -> socialViewModel.updatePrivacy(allowSearch, allowDm, bio) },
        onLookupUsername = { socialViewModel.lookupUsername(it) },
        onClearUsernameLookup = { socialViewModel.clearUsernameLookup() },
        onBlockUser = { uid, name, uname, track -> socialViewModel.blockUser(uid, name, uname, track) },
        onUnblockUser = { uid, name -> socialViewModel.unblockUser(uid, name) },
        onReport = { type, id, parentSpaceId, authorId, authorName, snippet, reason ->
            communityViewModel.submitReport(
                reporterName = myName,
                targetType = type,
                targetId = id,
                parentPostId = parentSpaceId,
                targetAuthorId = authorId,
                targetAuthorName = authorName,
                targetSnippet = snippet,
                reason = reason,
            )
        },
        onOpenDirectChat = { socialViewModel.openDirectChat(it) },
        onStartDirectChat = { otherUid, otherName, otherTrack ->
            socialViewModel.startDirectChat(myName, myTrack, otherUid, otherName, otherTrack)
        },
        onSendDirectMessage = { chat, text, replyTo, attachment ->
            socialViewModel.sendDirectMessage(chat, myName, text, replyTo, attachment)
        },
        onSendDirectSticker = { chat, sticker, replyTo ->
            socialViewModel.sendDirectSticker(chat, myName, sticker, replyTo)
        },
        onToggleDirectReaction = { chatId, msgId, emoji ->
            socialViewModel.toggleDirectReaction(chatId, msgId, emoji)
        },
        onMarkDirectChatDelivered = { chatId, atMs ->
            socialViewModel.markDirectChatDelivered(chatId, atMs)
        },
        onMarkDirectChatRead = { chatId, atMs ->
            socialViewModel.markDirectChatRead(chatId, atMs)
        },
        onEditDirectMessage = { chatId, msgId, newText ->
            socialViewModel.editDirectMessage(chatId, msgId, newText)
        },
        onDeleteDirectMessage = { chatId, msgId ->
            socialViewModel.deleteDirectMessage(chatId, msgId)
        },
        onOpenSpace = { socialViewModel.openSpace(it) },
        onCreateSpace = { kind, name, desc, subject, username, publicSpace, onlyAdminsPost, slowModeSeconds ->
            socialViewModel.createSpace(
                kind = kind,
                name = name,
                description = desc,
                subject = subject,
                username = username,
                publicSpace = publicSpace,
                onlyAdminsPost = onlyAdminsPost,
                slowModeSeconds = slowModeSeconds,
                ownerName = myName,
            )
        },
        onLookupInvite = { socialViewModel.lookupInvite(it) },
        onClearInviteLookup = { socialViewModel.clearInviteLookup() },
        onJoinByInvite = { socialViewModel.joinSpaceByInvite(it, myName) },
        onJoinPublicSpace = { socialViewModel.joinPublicSpace(it, myName) },
        onLeaveSpace = { socialViewModel.leaveSpace(it) },
        onUpdateSpaceSettings = { space, name, desc, username, onlyAdminsPost, inviteEnabled, publicSpace, slowModeSeconds ->
            socialViewModel.updateSpaceSettings(space, name, desc, username, onlyAdminsPost, inviteEnabled, publicSpace, slowModeSeconds)
        },
        onPromoteSpaceAdmin = { space, uid, name -> socialViewModel.promoteSpaceAdmin(space, uid, name) },
        onDemoteSpaceAdmin = { space, uid, name -> socialViewModel.demoteSpaceAdmin(space, uid, name) },
        onKickSpaceMember = { space, uid, name -> socialViewModel.kickMemberFromSpace(space, uid, name) },
        onBanSpaceMember = { space, uid, name -> socialViewModel.banMemberFromSpace(space, uid, name) },
        onUnbanSpaceMember = { space, uid -> socialViewModel.unbanMemberFromSpace(space, uid) },
        onMuteSpaceMember = { space, uid, name -> socialViewModel.muteMemberInSpace(space, uid, name) },
        onUnmuteSpaceMember = { space, uid, name -> socialViewModel.unmuteMemberInSpace(space, uid, name) },
        onLockAccountGlobally = if (isAdmin) {
            { uid, name, lock ->
                mainViewModel.updateUserAccountStatus(
                    uid,
                    if (lock) AccountStatus.BANNED else AccountStatus.ACTIVE,
                )
                mainViewModel.showMessage(
                    if (lock) "تم قفل حساب $name في الجروبات والتطبيق بالكامل 🔒"
                    else "تم إعادة فتح حساب $name بنجاح ✅",
                )
            }
        } else null,
        onToggleSpaceSuspended = { spaceId, suspended -> socialViewModel.setSpaceSuspended(spaceId, suspended) },
        onRegenerateInvite = { socialViewModel.regenerateInviteCode(it) },
        onDeleteSpace = { socialViewModel.deleteSpace(it) },
        onSendSpaceMessage = { space, text, replyTo, attachment ->
            socialViewModel.sendSpaceMessage(space, myName, myTrack, callerRole, text, replyTo, attachment)
        },
        onCreatePoll = { space, question, options ->
            socialViewModel.sendSpacePoll(space, myName, myTrack, callerRole, question, options)
        },
        onVotePoll = { spaceId, msgId, idx -> socialViewModel.voteInPoll(spaceId, msgId, idx) },
        onToggleReaction = { spaceId, msg, emoji -> socialViewModel.toggleSpaceReaction(spaceId, msg, emoji) },
        onToggleSpaceLike = { _, msg ->
            val sid = activeSpaceId ?: return@SocialHubTab
            socialViewModel.toggleSpaceMessageLike(sid, msg)
        },
        onToggleSpacePin = { _, msg ->
            val sid = activeSpaceId ?: return@SocialHubTab
            socialViewModel.toggleSpaceMessagePin(sid, msg)
        },
        onEditSpaceMessage = { spaceId, msgId, newText -> socialViewModel.editSpaceMessage(spaceId, msgId, newText) },
        onDeleteSpaceMessage = { spaceId, msgId ->
            socialViewModel.deleteSpaceMessage(spaceId, msgId)
        },
        onMarkMessageViewed = { spaceId, msgId -> socialViewModel.markMessageViewed(spaceId, msgId) },
        onLookupFriendCode = { socialViewModel.lookupFriendCode(it) },
        onClearFriendLookup = { socialViewModel.clearFriendLookup() },
        onSendFriendRequest = { toUid, toName, toTrack ->
            socialViewModel.sendFriendRequest(myName, myTrack, toUid, toName, toTrack)
        },
        onRespondFriendRequest = { reqId, accept ->
            socialViewModel.respondToFriendRequest(reqId, accept)
        },
        onRemoveFriendship = { socialViewModel.removeFriendship(it) },
        onRetryAll = { socialViewModel.retryAll() },
        onNotify = { mainViewModel.showMessage(it) },
        myVerificationRequestsState = myVerificationRequestsState,
        allVerificationRequestsState = allVerificationRequestsState,
        activeSpaceAppealsState = activeSpaceAppealsState,
        paymentInstructions = paymentInstructions.ifBlank { SocialConstants.DEFAULT_PAYMENT_INFO },
        onSavePremiumStyle = { themeKey, statusEmoji ->
            socialViewModel.updateMyPremiumStyle(themeKey, statusEmoji)
        },
        onSubmitVerification = { targetType, targetId, targetName, plan, method, ref, receipt, notes ->
            socialViewModel.submitVerificationRequest(myName, targetType, targetId, targetName, plan, method, ref, receipt, notes)
        },
        onResolveVerification = { req, approve ->
            socialViewModel.resolveVerificationRequest(req, approve)
        },
        onGrantManualVerification = { targetType, targetId, days, label, emoji ->
            socialViewModel.grantManualVerification(targetType, targetId, days, label, emoji)
        },
        onRevokeVerification = { targetType, targetId, suspendSpace ->
            socialViewModel.revokeVerification(targetType, targetId, suspendSpace)
        },
        onEnforceExpiredSpaces = { spaces -> socialViewModel.enforceExpiredSpaces(spaces) },
        onToggleSpamBot = { spaceId, enabled -> socialViewModel.toggleSpaceSpamBot(spaceId, enabled) },
        onSendBotMessage = { space, text -> socialViewModel.sendSpaceBotMessage(space, myName, myTrack, callerRole, text) },
        onSubmitSpamBotAppeal = { space, type, reason -> socialViewModel.submitSpamBotAppeal(space, myName, type, reason) },
        onResolveSpamBotAppeal = { appeal, space, approve -> socialViewModel.resolveSpamBotAppeal(appeal, space, approve, myName) },
        onRestoreAllBanned = { space, appeals -> socialViewModel.restoreAllBannedAccounts(space, appeals, myName, myTrack, callerRole) },
    )
}
