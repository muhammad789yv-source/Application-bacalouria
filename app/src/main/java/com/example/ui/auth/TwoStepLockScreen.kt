package com.example.ui.auth

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.HeroGoldRing
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.utils.AppSecurityManager
import kotlinx.coroutines.delay

@Composable
fun TwoStepLockScreen(
    userEmail: String?,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val security = remember(context) { AppSecurityManager.get(context) }
    val secState by security.state.collectAsStateWithLifecycle()

    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var cooldownSec by remember { mutableIntStateOf(security.remainingCooldownSeconds()) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var backupInput by remember { mutableStateOf("") }
    var backupError by remember { mutableStateOf<String?>(null) }

    val deviceLockAvailable = remember(context) { security.isDeviceCredentialAvailable(context) }

    val confirmDeviceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            security.recordExternalVerificationSuccess()
            onUnlocked()
        } else {
            errorMessage = "تم إلغاء التحقق عبر قفل الجهاز."
        }
    }

    BackHandler(enabled = true) {
        // Locked vault — Back button cannot bypass Two-Step verification.
    }

    val launchDeviceCredential: () -> Unit = {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        @Suppress("DEPRECATION")
        val intent = km?.createConfirmDeviceCredentialIntent(
            "التحقق بخطوتين",
            "أكّد هويتك بالبصمة أو قفل الجهاز لمتابعة استخدام متراكم البكالوريا",
        )
        if (intent != null) {
            security.suppressNextBackgroundLock()
            confirmDeviceLauncher.launch(intent)
        } else {
            errorMessage = "قفل الجهاز غير مفعّل في إعدادات الهاتف."
        }
    }

    LaunchedEffect(secState.lockedUntilMillis) {
        while (true) {
            val rem = security.remainingCooldownSeconds()
            cooldownSec = rem
            if (rem <= 0) break
            delay(500L)
        }
    }

    // Auto-check device lock if user only enabled device lock without PIN
    LaunchedEffect(secState.hasPin, secState.deviceLockEnabled, deviceLockAvailable) {
        if (!secState.hasPin && secState.deviceLockEnabled && deviceLockAvailable) {
            launchDeviceCredential()
        }
    }

    val expectedLength = secState.pinLength
    val maxDigits = if (expectedLength in 4..6) expectedLength else 6
    val minSubmitDigits = if (expectedLength in 4..6) expectedLength else 4

    val tryVerifyPin: (String) -> Unit = { candidate ->
        if (cooldownSec > 0) {
            errorMessage = "حاول مجدداً بعد $cooldownSec ثانية."
        } else if (candidate.length < minSubmitDigits) {
            errorMessage = if (expectedLength in 4..6) {
                "أدخل $expectedLength أرقام."
            } else {
                "أدخل رمز PIN (4 إلى 6 أرقام)."
            }
        } else if (security.verifyPin(candidate)) {
            onUnlocked()
        } else {
            enteredPin = ""
            val rem = security.remainingCooldownSeconds()
            cooldownSec = rem
            errorMessage = if (rem > 0) {
                "تم تجاوز المحاولات. انتظر $rem ثانية."
            } else {
                "رمز PIN غير صحيح. حاول مرة أخرى."
            }
        }
    }

    val onDigitPress: (String) -> Unit = { digit ->
        if (cooldownSec <= 0 && enteredPin.length < maxDigits) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val next = enteredPin + digit
            enteredPin = next
            errorMessage = null
            if (expectedLength in 4..6 && next.length == expectedLength) {
                tryVerifyPin(next)
            }
        }
    }

    val onSubmitPin: () -> Unit = { tryVerifyPin(enteredPin) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B1120), HeroGradientStart, HeroGradientEnd),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f),
                border = BorderStroke(2.dp, HeroGoldRing),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "التحقق بخطوتين",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = HeroGoldRing,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = userEmail?.takeIf { it.isNotBlank() } ?: "الخطوة 1: Google ✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }

            if (secState.hasPin) {
                // Masked PIN indicator dots (shows exact 6 or 4 slots matching user's PIN)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    val slots = if (expectedLength in 4..6) expectedLength else 6
                    repeat(slots) { idx ->
                        val filled = idx < enteredPin.length
                        Surface(
                            shape = CircleShape,
                            color = if (filled) HeroGoldRing else Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.size(if (filled) 16.dp else 13.dp),
                        ) {}
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFEE2E2),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                } else if (cooldownSec > 0) {
                    Text(
                        text = "مغلق مؤقتاً — انتظر $cooldownSec ثانية",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDE68A),
                        fontWeight = FontWeight.Bold,
                    )
                } else if (secState.failedAttempts > 0) {
                    val left = (5 - secState.failedAttempts).coerceAtLeast(1)
                    Text(
                        text = "أدخل رمز PIN — متبقي $left محاولات قبل القفل المؤقت",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDE68A),
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = when (expectedLength) {
                            6 -> "الخطوة 2: أدخل رمز PIN المكون من 6 أرقام"
                            5 -> "الخطوة 2: أدخل رمز PIN المكون من 5 أرقام"
                            4 -> "الخطوة 2: أدخل رمز PIN المكون من 4 أرقام"
                            else -> "الخطوة 2: أدخل رمز PIN (4 أو 6 أرقام)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                        textAlign = TextAlign.Center,
                    )
                }

                // Tactile Numeric Keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { digit ->
                                Surface(
                                    onClick = { onDigitPress(digit) },
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                    modifier = Modifier
                                        .size(68.dp)
                                        .testTag("pin_key_$digit"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = digit,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                            },
                            modifier = Modifier.size(68.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "مسح رقم",
                                tint = Color.White,
                            )
                        }
                        Surface(
                            onClick = { onDigitPress("0") },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("pin_key_0"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "0",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Button(
                            onClick = onSubmitPin,
                            enabled = cooldownSec <= 0 && enteredPin.length >= minSubmitDigits,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("pin_submit_button"),
                        ) {
                            Text("فتح", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            if (secState.deviceLockEnabled && deviceLockAvailable) {
                OutlinedButton(
                    onClick = launchDeviceCredential,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("two_step_device_lock_button"),
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("التحقق بالبصمة / قفل الجهاز", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (secState.backupCodesRemaining > 0) {
                    TextButton(onClick = { showBackupDialog = true }) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = HeroGoldRing, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("رمز استرداد", color = HeroGoldRing)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                TextButton(onClick = onSignOut) {
                    Text("تسجيل الخروج", color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = {
                showBackupDialog = false
                backupError = null
            },
            title = { Text("الدخول برمز الاسترداد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "أدخل أحد رموز الاسترداد ذات الاستخدام الواحد (مثل ABCD-1234).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = backupInput,
                        onValueChange = {
                            backupInput = it
                            backupError = null
                        },
                        label = { Text("رمز الاسترداد") },
                        singleLine = true,
                        isError = backupError != null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    backupError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (security.verifyAndConsumeBackupCode(backupInput)) {
                            showBackupDialog = false
                            onUnlocked()
                        } else {
                            backupError = "رمز الاسترداد غير صحيح أو مستخدم من قبل."
                        }
                    },
                ) {
                    Text("تحقق")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}
