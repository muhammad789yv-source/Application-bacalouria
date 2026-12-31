package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PremiumThemePreset
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.data.VerificationPlanOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated Telegram Premium–style verified badge (gold/shimmer for Owner, vibrant blue/violet for verified users & spaces).
 */
@Composable
fun VerifiedStarBadge(
    isOwner: Boolean,
    size: Dp = 18.dp,
    statusEmoji: String = "",
    modifier: Modifier = Modifier,
) {
    val badgeColor = if (isOwner) Color(0xFFFBBF24) else Color(0xFF38BDF8)
    val haloColor = if (isOwner) Color(0xFFF59E0B).copy(alpha = 0.22f) else Color(0xFF6366F1).copy(alpha = 0.22f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(size + 4.dp)
                .clip(CircleShape)
                .background(haloColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isOwner) Icons.Filled.AutoAwesome else Icons.Filled.Verified,
                contentDescription = if (isOwner) "مالك موثّق رسمياً" else "حساب موثّق",
                tint = badgeColor,
                modifier = Modifier.size(size),
            )
        }
        if (statusEmoji.isNotBlank()) {
            Text(text = statusEmoji, fontSize = (size.value * 0.85f).sp)
        }
    }
}

/**
 * Renders a vibrant animated Telegram Premium–style gradient surface with subtle orbiting starlight glow.
 */
@Composable
fun PremiumAnimatedGradientBox(
    theme: PremiumThemePreset,
    cornerRadius: Dp = 26.dp,
    animate: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val angle = if (animate) {
        val transition = rememberInfiniteTransition(label = "premium_aura")
        val animVal by transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.283185f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "angle",
        )
        animVal
    } else {
        0.9f
    }
    val c1 = Color(theme.colorStartHex)
    val c2 = Color(theme.colorMidHex)
    val c3 = Color(theme.colorEndHex)
    val accent = Color(theme.accentHex)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .border(
                width = 1.8.dp,
                brush = Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), Color.White.copy(alpha = 0.45f), c3.copy(alpha = 0.9f))),
                shape = RoundedCornerShape(cornerRadius),
            )
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(c1, c2, c3),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                    ),
                )
                val cx1 = size.width * (0.25f + 0.14f * cos(angle))
                val cy1 = size.height * (0.25f + 0.18f * sin(angle))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(cx1, cy1),
                        radius = size.maxDimension * 0.48f,
                    ),
                    center = Offset(cx1, cy1),
                    radius = size.maxDimension * 0.48f,
                )
                val cx2 = size.width * (0.82f - 0.12f * sin(angle))
                val cy2 = size.height * (0.78f + 0.12f * cos(angle))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(cx2, cy2),
                        radius = size.maxDimension * 0.38f,
                    ),
                    center = Offset(cx2, cy2),
                    radius = size.maxDimension * 0.38f,
                )
            },
    ) {
        content()
    }
}

@Composable
fun PremiumNameRow(
    name: String,
    isOwner: Boolean = false,
    isVerified: Boolean = false,
    statusEmoji: String = "",
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    badgeSize: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = name,
            color = textColor,
            fontWeight = if (isOwner || isVerified) FontWeight.ExtraBold else FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (isOwner || isVerified) {
            VerifiedStarBadge(isOwner = isOwner, size = badgeSize, statusEmoji = statusEmoji)
        } else if (statusEmoji.isNotBlank()) {
            Text(text = statusEmoji, fontSize = (badgeSize.value * 0.85f).sp)
        }
    }
}

/**
 * Telegram Premium–style theme & custom status emoji picker dialog.
 */
@Composable
fun PremiumStylePickerDialog(
    currentThemeKey: String,
    currentEmoji: String,
    canCustomize: Boolean,
    onDismiss: () -> Unit,
    onSave: (themeKey: String, statusEmoji: String) -> Unit,
    onOpenVerification: () -> Unit,
) {
    var selectedTheme by remember(currentThemeKey) { mutableStateOf(PremiumThemePreset.fromKey(currentThemeKey)) }
    var selectedEmoji by remember(currentEmoji) { mutableStateOf(currentEmoji) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFF59E0B))
                Text("مظهر بريميوم والإيموجي", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PremiumAnimatedGradientBox(
                    theme = selectedTheme,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VerifiedStarBadge(isOwner = true, size = 22.dp, statusEmoji = selectedEmoji)
                        Column {
                            Text("معاينة مظهر حسابك المميز", color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text("ثيم: ${selectedTheme.labelAr}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.88f))
                        }
                    }
                }

                Text("اختر ألوان صفحتك:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PremiumThemePreset.entries.forEach { preset ->
                        val selected = selectedTheme == preset
                        Surface(
                            onClick = { selectedTheme = preset },
                            shape = RoundedCornerShape(14.dp),
                            border = if (selected) BorderStroke(2.dp, Color(preset.accentHex)) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.horizontalGradient(listOf(Color(preset.colorStartHex), Color(preset.colorMidHex), Color(preset.colorEndHex))))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(preset.labelAr, color = Color.White, fontWeight = FontWeight.Bold)
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = "محدد", tint = Color.White)
                                }
                            }
                        }
                    }
                }

                Text("إيموجي الحالة بجانب اسمك:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SocialConstants.STATUS_EMOJIS) { emoji ->
                        val selected = selectedEmoji == emoji
                        Surface(
                            onClick = { selectedEmoji = if (selected) "" else emoji },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }

                if (!canCustomize) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("الميزة الكاملة للحسابات الموثّقة والمالك", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("يمكنك توثيق حسابك الآن لتفعيل الثيمات الملونة والشارة الموثقة وإيموجي الحالة!", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (canCustomize) {
                Button(
                    onClick = { onSave(selectedTheme.key, selectedEmoji) },
                    modifier = Modifier.testTag("save_premium_style_btn"),
                ) { Text("حفظ المظهر", fontWeight = FontWeight.Bold) }
            } else {
                Button(onClick = {
                    onDismiss()
                    onOpenVerification()
                }) { Text("اطلب التوثيق الآن", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )
}

/**
 * Payment & verification request dialog for Accounts, Groups, and Channels.
 * Uses manual payment transfer verification (Vodafone Cash / InstaPay) + optional receipt photo via Photo Picker.
 */
@Composable
fun VerificationPaymentDialog(
    currentUserId: String,
    myName: String,
    ownedSpaces: List<SocialSpace>,
    initialTargetSpace: SocialSpace? = null,
    paymentInstructions: String = SocialConstants.DEFAULT_PAYMENT_INFO,
    onDismiss: () -> Unit,
    onSubmit: (
        targetType: String,
        targetId: String,
        targetName: String,
        plan: VerificationPlanOption,
        paymentMethod: String,
        transferReference: String,
        receiptBase64: String?,
        notes: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var targetType by remember {
        mutableStateOf(if (initialTargetSpace != null) SocialConstants.TARGET_SPACE else SocialConstants.TARGET_USER)
    }
    var selectedSpace by remember(initialTargetSpace, ownedSpaces) {
        mutableStateOf(initialTargetSpace ?: ownedSpaces.firstOrNull())
    }
    val availablePlans = remember(targetType) {
        if (targetType == SocialConstants.TARGET_USER) {
            SocialConstants.VERIFICATION_PLANS.filter { it.targetType == SocialConstants.TARGET_USER }
        } else {
            SocialConstants.VERIFICATION_PLANS.filter { it.targetType != SocialConstants.TARGET_USER }
        }
    }
    var selectedPlan by remember(targetType) { mutableStateOf(availablePlans.first()) }
    var paymentMethod by remember { mutableStateOf(SocialConstants.PAYMENT_METHODS.first()) }
    var transferRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var receiptBase64 by remember { mutableStateOf<String?>(null) }
    var receiptBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) { compressReceiptToBase64(context.contentResolver, uri) }
                if (encoded != null) {
                    receiptBase64 = encoded.first
                    receiptBitmap = encoded.second
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = Color(0xFF0EA5E9))
                Text("توثيق الحساب أو القناة والدفع", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = targetType == SocialConstants.TARGET_USER,
                        onClick = { targetType = SocialConstants.TARGET_USER },
                        label = { Text("توثيق حسابي") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = targetType == SocialConstants.TARGET_SPACE,
                        onClick = { targetType = SocialConstants.TARGET_SPACE },
                        enabled = ownedSpaces.isNotEmpty(),
                        label = { Text("قناة / جروب") },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (targetType == SocialConstants.TARGET_SPACE) {
                    if (ownedSpaces.isEmpty()) {
                        Text("أنشئ قناة أو جروب أولاً لتتمكن من توثيقه.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text("اختر القناة أو الجروب:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ownedSpaces, key = { it.id }) { sp ->
                                FilterChip(
                                    selected = selectedSpace?.id == sp.id,
                                    onClick = { selectedSpace = sp },
                                    label = { Text(sp.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }

                Text("اختر الباقة:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                availablePlans.forEach { plan ->
                    val active = selectedPlan.id == plan.id
                    Surface(
                        onClick = { selectedPlan = plan },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = if (active) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plan.labelAr, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Text(plan.highlight, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${plan.priceEgp} ج.م", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0EA5E9).copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Payments, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(16.dp))
                            Text("بيانات التحويل والتفعيل:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Text(paymentInstructions, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "ملاحظة: أي قناة أو جروب ينتهي اشتراك التوثيق الخاص به يتم إيقافه تلقائياً لحين التجديد.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Text("وسيلة الدفع:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SocialConstants.PAYMENT_METHODS) { method ->
                        FilterChip(selected = paymentMethod == method, onClick = { paymentMethod = method }, label = { Text(method) })
                    }
                }

                OutlinedTextField(
                    value = transferRef,
                    onValueChange = { if (it.length <= 120) transferRef = it },
                    label = { Text("رقم المحوّل منه / رقم العملية") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("verify_transfer_ref_input"),
                )

                OutlinedButton(
                    onClick = {
                        receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (receiptBitmap != null) "تم إرفاق صورة الإيصال (تغيير)" else "إرفاق صورة إيصال التحويل (اختياري)")
                }
                receiptBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "صورة إيصال التحويل",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)),
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 200) notes = it },
                    label = { Text("ملاحظات إضافية (اختياري)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            val targetId = if (targetType == SocialConstants.TARGET_USER) currentUserId else selectedSpace?.id.orEmpty()
            val targetName = if (targetType == SocialConstants.TARGET_USER) myName else selectedSpace?.name.orEmpty()
            Button(
                onClick = {
                    onSubmit(targetType, targetId, targetName, selectedPlan, paymentMethod, transferRef.trim(), receiptBase64, notes.trim())
                },
                enabled = targetId.isNotBlank() && transferRef.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                modifier = Modifier.testTag("submit_verification_btn"),
            ) { Text("إرسال طلب التوثيق", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

private fun compressReceiptToBase64(resolver: android.content.ContentResolver, uri: Uri): Pair<String, Bitmap>? {
    return try {
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val maxDim = 960
        val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true)
        } else {
            raw
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
        val bytes = out.toByteArray()
        if (bytes.size > 380_000) return null
        Base64.encodeToString(bytes, Base64.NO_WRAP) to scaled
    } catch (_: Exception) {
        null
    }
}
