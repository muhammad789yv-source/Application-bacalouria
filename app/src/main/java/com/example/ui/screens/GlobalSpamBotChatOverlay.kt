package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DirectoryUser
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.ui.components.chatWallpaperBackground
import com.example.ui.components.glowAura

private data class BotChatLine(
    val id: String,
    val fromBot: Boolean,
    val text: String,
    val isWarning: Boolean = false,
    val timeLabel: String = "الآن",
)

private val BotHeaderStart = Color(0xFF0284C7)
private val BotHeaderEnd = Color(0xFF5B4CFF)

/**
 * Global Telegram-style private chat with «بوت سبام 🤖» accessible to EVERY user.
 * Provides instant account status, spam/link scanning, ban appeals, and owner bulk-restore.
 */
@Composable
fun GlobalSpamBotChatOverlay(
    currentUserId: String,
    myName: String,
    myUsername: String,
    myFriendCode: String,
    myDirectory: DirectoryUser?,
    isOwnerOrAdmin: Boolean,
    blockedCount: Int,
    mySpaces: List<SocialSpace>,
    allAdminSpaces: List<SocialSpace>,
    onBack: () -> Unit,
    onSubmitAppeal: (space: SocialSpace, reason: String) -> Unit,
    onSubmitGeneralReport: (reason: String) -> Unit,
    onRestoreAllBannedInSpace: (space: SocialSpace) -> Unit,
    onNotify: (String) -> Unit,
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = onBack)

        val bannedSpaces = remember(mySpaces, allAdminSpaces, currentUserId) {
            (mySpaces + allAdminSpaces).distinctBy { it.id }.filter { it.isBanned(currentUserId) || it.suspended }
        }
        val spacesWithBans = remember(mySpaces, allAdminSpaces, currentUserId, isOwnerOrAdmin) {
            (mySpaces + allAdminSpaces).distinctBy { it.id }.filter {
                (isOwnerOrAdmin || it.isSpaceAdmin(currentUserId)) && it.bannedUids.isNotEmpty()
            }
        }
        val isVerified = isOwnerOrAdmin || (myDirectory?.isVerifiedActive() == true)

        val messages = remember {
            mutableStateListOf(
                BotChatLine(
                    id = "welcome_1",
                    fromBot = true,
                    text = buildString {
                        append("أهلاً يا $myName 👋 أنا «بوت سبام 🤖» الخاص بك.\n")
                        append("هنا محادثة خاصة ومؤمّنة تقدر منها:\n")
                        append("• تفحص حالة حسابك والتوثيق (/حسابي)\n")
                        append("• تلصق أي رسالة أو رابط وأفحصه ضد السبام\n")
                        append("• ترسل طلب استرجاع لو محظور من جروب أو قناة (/استرجاع)\n")
                        append("• تراجع البلاغات وحالة القنوات (/القنوات)")
                    },
                ),
            )
        }
        var draft by remember { mutableStateOf("") }
        var showAppealDialog by remember { mutableStateOf(false) }
        var showReportDialog by remember { mutableStateOf(false) }
        val listState = rememberLazyListState()

        fun replyFromBot(replyText: String, isWarning: Boolean = false) {
            messages.add(
                BotChatLine(
                    id = "b_${messages.size}_${System.currentTimeMillis() % 10000}",
                    fromBot = true,
                    text = replyText,
                    isWarning = isWarning,
                ),
            )
        }

        fun handleInput(raw: String) {
            val clean = raw.trim()
            if (clean.isEmpty()) return
            messages.add(
                BotChatLine(
                    id = "u_${messages.size}_${System.currentTimeMillis() % 10000}",
                    fromBot = false,
                    text = clean,
                ),
            )
            when {
                clean.startsWith("/start") || clean.startsWith("/مساعدة") || clean.startsWith("/الاوامر") -> {
                    replyFromBot(
                        "قائمة أوامر بوت سبام 🤖:\n" +
                            "/حسابي — فحص حالة حسابك وتوثيقك\n" +
                            "/القنوات — حالة القنوات والجروبات المحظورة أو الموقوفة\n" +
                            "/استرجاع — فتح نموذج استرجاع حساب من الحظر\n" +
                            "/بلاغ — إرسال بلاغ مباشر لإدارة المنصة\n" +
                            "أو ابعت أي رسالة / رابط وهفحصه فوراً!",
                    )
                }
                clean.startsWith("/حسابي") -> {
                    val userTag = if (myUsername.isNotBlank()) "@$myUsername" else "غير مفعّل"
                    val statusLine = if (isVerified) "موثّق ونشط ✅" else "عادي (غير موثّق)"
                    val roleLine = if (isOwnerOrAdmin) "إدارة / مالك المنصة 👑" else "طالب"
                    replyFromBot(
                        "تقرير حسابك من بوت سبام:\n" +
                            "• الاسم: $myName\n" +
                            "• اليوزرنيم: $userTag\n" +
                            "• كود الصداقة: $myFriendCode\n" +
                            "• الرتبة: $roleLine\n" +
                            "• حالة التوثيق: $statusLine\n" +
                            "• المحظورين عندك: $blockedCount\n" +
                            "• مساحات محظور/موقوف بها: ${bannedSpaces.size}",
                        isWarning = bannedSpaces.isNotEmpty(),
                    )
                }
                clean.startsWith("/القنوات") -> {
                    val totalGroups = mySpaces.count { it.isGroup }
                    val totalChannels = mySpaces.count { it.isChannel }
                    val suspendedCount = mySpaces.count { it.suspended || it.isSubscriptionExpired() }
                    replyFromBot(
                        "ملخص القنوات والجروبات:\n" +
                            "• جروباتك: $totalGroups\n" +
                            "• قنواتك: $totalChannels\n" +
                            "• مساحات موقوفة/منتهية: $suspendedCount\n" +
                            if (spacesWithBans.isNotEmpty()) "• مساحات تحت إدارتك فيها محظورين: ${spacesWithBans.size} (استخدم زر الاسترجاع بالأسفل)." else "• كل شيء مستقر وآمن ✅",
                    )
                }
                clean.startsWith("/استرجاع") -> {
                    if (bannedSpaces.isEmpty()) {
                        replyFromBot("حسابك غير محظور في أي جروب أو قناة حالياً ✅ لو في مشكلة عامة ابعت /بلاغ.")
                    } else {
                        showAppealDialog = true
                        replyFromBot("فتحت لك نموذج طلب الاسترجاع للمساحة المحظور/الموقوف بها.", isWarning = true)
                    }
                }
                clean.startsWith("/بلاغ") -> {
                    showReportDialog = true
                    replyFromBot("فتحت لك نافذة إرسال البلاغ المباشر للإدارة 🛡️.")
                }
                else -> {
                    val flag = SocialConstants.analyzeSpamMessage(clean)
                    if (flag != null) {
                        replyFromBot("⚠️ نتيجة الفحص: $flag\nننصح بعدم نشر هذه الرسالة أو الضغط على أي رابط غير موثوق.", isWarning = true)
                    } else {
                        replyFromBot("✅ نتيجة الفحص: الرسالة تبدو آمنة تماماً ولم يُرصد بها سبام أو روابط مشبوهة.")
                    }
                }
            }
        }

        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            // Glowing Bot Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(BotHeaderStart, BotHeaderEnd)))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .glowAura(Color(0xFF38BDF8), alpha = 0.55f, radiusMultiplier = 0.72f)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF7C3AED)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.SmartToy, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "بوت سبام 🤖",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Icon(Icons.Filled.Verified, contentDescription = "بوت رسمي موثق", tint = Color(0xFFFCD34D), modifier = Modifier.size(16.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF4ADE80)))
                        Text(
                            text = "متاح للجميع • أمان واسترجاع الحسابات",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
                IconButton(onClick = { showReportDialog = true }) {
                    Icon(Icons.Filled.Flag, contentDescription = "إرسال بلاغ", tint = Color.White)
                }
            }

            // Messages Thread
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .chatWallpaperBackground(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (spacesWithBans.isNotEmpty()) {
                    item(key = "admin_bulk_restore") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF059669).copy(alpha = 0.14f),
                            border = BorderStroke(1.2.dp, Color(0xFF059669).copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "أداة الإدارة: استرجاع حسابات الكل وفك الحظر",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF059669),
                                )
                                spacesWithBans.take(4).forEach { sp ->
                                    Button(
                                        onClick = {
                                            onRestoreAllBannedInSpace(sp)
                                            replyFromBot("تم فك الحظر واسترجاع كل الحسابات في «${sp.name}» بنجاح ✅.")
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) {
                                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("استرجاع الكل في «${sp.name}» (${sp.bannedUids.size})")
                                    }
                                }
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (line.fromBot) Arrangement.End else Arrangement.Start,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 20.dp,
                                topEnd = 20.dp,
                                bottomStart = if (line.fromBot) 20.dp else 5.dp,
                                bottomEnd = if (line.fromBot) 5.dp else 20.dp,
                            ),
                            color = when {
                                !line.fromBot -> BotHeaderEnd
                                line.isWarning -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surface
                            },
                            shadowElevation = 2.dp,
                            border = if (line.fromBot && !line.isWarning) {
                                BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.35f))
                            } else null,
                            modifier = Modifier.widthIn(max = 320.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (line.fromBot) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Security,
                                            contentDescription = null,
                                            tint = if (line.isWarning) MaterialTheme.colorScheme.error else Color(0xFF0284C7),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "بوت سبام",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (line.isWarning) MaterialTheme.colorScheme.error else Color(0xFF0284C7),
                                        )
                                    }
                                }
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        !line.fromBot -> Color.White
                                        line.isWarning -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = line.timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!line.fromBot) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.End),
                                )
                            }
                        }
                    }
                }
            }

            // Floating Quick Commands + Composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val quickCmds = listOf(
                        "/حسابي" to Color(0xFF5B4CFF),
                        "/القنوات" to Color(0xFF00A896),
                        "/استرجاع" to Color(0xFFF59E0B),
                        "/بلاغ" to Color(0xFFEF4444),
                        "/الاوامر" to Color(0xFF0284C7),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickCmds) { (cmd, accent) ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = accent.copy(alpha = 0.13f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { handleInput(cmd) },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                    Text(cmd, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = accent)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { if (it.length <= 1000) draft = it },
                            placeholder = { Text("اكتب أمراً أو الصق رسالة للفحص...") },
                            shape = RoundedCornerShape(26.dp),
                            maxLines = 3,
                            modifier = Modifier.weight(1f).testTag("global_spambot_input"),
                        )
                        val canSend = draft.isNotBlank()
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .then(
                                    if (canSend) Modifier.shadow(10.dp, CircleShape, ambientColor = BotHeaderEnd, spotColor = BotHeaderStart)
                                    else Modifier,
                                )
                                .clip(CircleShape)
                                .background(
                                    if (canSend) Brush.linearGradient(listOf(BotHeaderStart, BotHeaderEnd))
                                    else Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)),
                                )
                                .clickable(enabled = canSend) {
                                    val outgoing = draft
                                    draft = ""
                                    handleInput(outgoing)
                                }
                                .testTag("global_spambot_send_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "إرسال لبوت سبام",
                                tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        if (showAppealDialog) {
            var reason by remember { mutableStateOf("") }
            var selectedSpace by remember { mutableStateOf(bannedSpaces.firstOrNull()) }
            AlertDialog(
                onDismissRequest = { showAppealDialog = false },
                title = { Text("طلب استرجاع حساب", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("اختر المساحة واكتب سبب طلب استرجاع حسابك:", style = MaterialTheme.typography.bodySmall)
                        bannedSpaces.forEach { sp ->
                            Surface(
                                onClick = { selectedSpace = sp },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedSpace?.id == sp.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(sp.name, modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("تفاصيل الطلب") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = selectedSpace != null && reason.trim().length >= 3,
                        onClick = {
                            selectedSpace?.let { sp ->
                                onSubmitAppeal(sp, reason.trim())
                                replyFromBot("تم إرسال طلب استرجاعك لإدارة «${sp.name}» بنجاح ✅.")
                            }
                            showAppealDialog = false
                        },
                    ) { Text("إرسال الطلب") }
                },
                dismissButton = { TextButton(onClick = { showAppealDialog = false }) { Text("إلغاء") } },
            )
        }

        if (showReportDialog) {
            var reportReason by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showReportDialog = false },
                title = { Text("إرسال بلاغ مباشر للإدارة", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        label = { Text("اوصف المشكلة أو السبام أو الحساب المخالف") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = reportReason.trim().length >= 4,
                        onClick = {
                            onSubmitGeneralReport(reportReason.trim())
                            replyFromBot("تم استلام بلاغك وتوجيهه لإدارة المنصة 🛡️ شكراً لمساهمتك في أمان التطبيق.")
                            onNotify("تم إرسال البلاغ بنجاح.")
                            showReportDialog = false
                        },
                    ) { Text("إرسال البلاغ") }
                },
                dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("إلغاء") } },
            )
        }
    }
}
