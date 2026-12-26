package com.example.utils

import android.app.KeyguardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class OwnerPinPayload(
    val saltB64: String,
    val hashB64: String,
    val pinLength: Int,
    val updatedAtMs: Long,
)

data class TwoStepSecurityState(
    val enabled: Boolean = false,
    val hasPin: Boolean = false,
    val pinLength: Int = 0, // 4, 6, or 0 for legacy PIN whose exact length was not stored
    val deviceLockEnabled: Boolean = false,
    val relockOnBackground: Boolean = false,
    val autoLockTimeoutSeconds: Int = 0, // 0 = immediate
    val backupCodesRemaining: Int = 0,
    val failedAttempts: Int = 0,
    val lockoutTier: Int = 0,
    val lockedUntilMillis: Long = 0L,
    val lastUnlockTimeMs: Long = 0L,
    val lastUnlockMethod: String = "",
    val usesStrongKdf: Boolean = true,
    val pausedForUserChoice: Boolean = false,
)

/**
 * Hardened local Step-2 security manager layered on top of Google Sign-In (Step 1).
 * Uses PBKDF2WithHmacSHA256 (65,536 iterations, 128-bit random salt, constant-time verify),
 * explicit PIN length tracking (4 or 6 digits), escalating brute-force lockouts,
 * one-time hashed recovery codes, and owner-authorized remote PIN reset/replacement.
 */
class AppSecurityManager private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val secureRandom = SecureRandom()

    @Volatile
    private var backgroundEnteredElapsedMs: Long = 0L

    @Volatile
    private var suppressNextBgNote: Boolean = false

    init {
        runOneTimePauseMigrationIfNeeded()
    }

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<TwoStepSecurityState> = _state.asStateFlow()

    private val _isLocked = MutableStateFlow(computeShouldLockInitially())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    /**
     * One-time safe pause so users affected by the old 4-dot display bug are never locked out
     * and can freely choose whether to re-enable 2-step verification with 4 or 6 digits.
     */
    private fun runOneTimePauseMigrationIfNeeded() {
        if (prefs.getBoolean(KEY_PAUSED_MIGRATION_V2, false)) return
        val hadActiveLock = prefs.getBoolean(KEY_ENABLED, false)
        val editor = prefs.edit().putBoolean(KEY_PAUSED_MIGRATION_V2, true)
        if (hadActiveLock) {
            editor.putBoolean(KEY_ENABLED, false)
            editor.putBoolean(KEY_PAUSED_BANNER, true)
            editor.putInt(KEY_FAILED_ATTEMPTS, 0)
            editor.putInt(KEY_LOCKOUT_TIER, 0)
            editor.putLong(KEY_LOCKED_UNTIL, 0L)
        }
        editor.apply()
    }

    private fun computeShouldLockInitially(): Boolean {
        val st = readState()
        return st.enabled && (st.hasPin || st.deviceLockEnabled)
    }

    private fun readState(): TwoStepSecurityState {
        val codesSet = prefs.getStringSet(KEY_BACKUP_HASHES, emptySet()).orEmpty()
        val pinAlgo = prefs.getString(KEY_PIN_ALGO, ALGO_SHA256)
        val hasPin = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
        val storedLen = prefs.getInt(KEY_PIN_LENGTH, 0).let { if (it in 4..6) it else 0 }
        return TwoStepSecurityState(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            hasPin = hasPin,
            pinLength = if (hasPin) storedLen else 0,
            deviceLockEnabled = prefs.getBoolean(KEY_DEVICE_LOCK, false),
            relockOnBackground = prefs.getBoolean(KEY_RELOCK_BG, false),
            autoLockTimeoutSeconds = prefs.getInt(KEY_AUTO_LOCK_SEC, 0),
            backupCodesRemaining = codesSet.size,
            failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
            lockoutTier = prefs.getInt(KEY_LOCKOUT_TIER, 0),
            lockedUntilMillis = prefs.getLong(KEY_LOCKED_UNTIL, 0L),
            lastUnlockTimeMs = prefs.getLong(KEY_LAST_UNLOCK_MS, 0L),
            lastUnlockMethod = prefs.getString(KEY_LAST_UNLOCK_METHOD, "").orEmpty(),
            usesStrongKdf = pinAlgo == ALGO_PBKDF2 || !hasPin,
            pausedForUserChoice = prefs.getBoolean(KEY_PAUSED_BANNER, false),
        )
    }

    private fun publish() {
        _state.value = readState()
    }

    private fun hashPbkdf2(value: String, saltB64: String): String {
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val spec = PBEKeySpec(value.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(derived, Base64.NO_WRAP)
    }

    private fun hashLegacySha256(value: String, saltB64: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        digest.update(salt)
        digest.update(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest.digest(), Base64.NO_WRAP)
    }

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        val ab = a.toByteArray(Charsets.UTF_8)
        val bb = b.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(ab, bb)
    }

    fun isDeviceCredentialAvailable(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isDeviceSecure == true
    }

    fun dismissPausedBanner() {
        prefs.edit().putBoolean(KEY_PAUSED_BANNER, false).apply()
        publish()
    }

    fun setPin(rawPin: String): Boolean {
        val clean = rawPin.filter { it.isDigit() }
        if (clean.length !in 4..6) return false
        val salt = generateSalt()
        val hash = hashPbkdf2(clean, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putString(KEY_PIN_ALGO, ALGO_PBKDF2)
            .putInt(KEY_PIN_LENGTH, clean.length)
            .putBoolean(KEY_PAUSED_BANNER, false)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putInt(KEY_LOCKOUT_TIER, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .apply()
        publish()
        return true
    }

    /** Hashes a new 4–6 digit PIN using PBKDF2WithHmacSHA256 for owner-authorized sync. */
    fun createOwnerPinPayload(rawPin: String): OwnerPinPayload? {
        val clean = rawPin.filter { it.isDigit() }
        if (clean.length !in 4..6) return null
        val salt = generateSalt()
        val hash = hashPbkdf2(clean, salt)
        return OwnerPinPayload(
            saltB64 = salt,
            hashB64 = hash,
            pinLength = clean.length,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    /**
     * Applies remote owner security actions (reset/disable OR owner-set temporary PIN).
     * Works safely even if the device is currently on TwoStepLockScreen.
     */
    fun applyOwnerSecuritySync(
        securityResetAtMs: Long,
        ownerPinSalt: String?,
        ownerPinHash: String?,
        ownerPinLength: Long,
        ownerPinUpdatedAtMs: Long,
    ): String? {
        var feedback: String? = null
        val lastResetApplied = prefs.getLong(KEY_LAST_OWNER_RESET_MS, 0L)
        if (securityResetAtMs > 0L && securityResetAtMs > lastResetApplied) {
            prefs.edit()
                .putLong(KEY_LAST_OWNER_RESET_MS, securityResetAtMs)
                .putBoolean(KEY_ENABLED, false)
                .putBoolean(KEY_DEVICE_LOCK, false)
                .putBoolean(KEY_PAUSED_BANNER, false)
                .remove(KEY_PIN_SALT)
                .remove(KEY_PIN_HASH)
                .remove(KEY_PIN_ALGO)
                .remove(KEY_PIN_LENGTH)
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putInt(KEY_LOCKOUT_TIER, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .apply()
            _isLocked.value = false
            feedback = "تم تصفير رمز الحماية وفك القفل بواسطة مالك التطبيق."
        }

        val lastOwnerPinApplied = prefs.getLong(KEY_LAST_OWNER_PIN_MS, 0L)
        val validLength = ownerPinLength.toInt()
        if (ownerPinUpdatedAtMs > 0L &&
            ownerPinUpdatedAtMs > lastOwnerPinApplied &&
            ownerPinUpdatedAtMs >= securityResetAtMs &&
            !ownerPinSalt.isNullOrBlank() &&
            !ownerPinHash.isNullOrBlank() &&
            validLength in 4..6
        ) {
            prefs.edit()
                .putLong(KEY_LAST_OWNER_PIN_MS, ownerPinUpdatedAtMs)
                .putString(KEY_PIN_SALT, ownerPinSalt)
                .putString(KEY_PIN_HASH, ownerPinHash)
                .putString(KEY_PIN_ALGO, ALGO_PBKDF2)
                .putInt(KEY_PIN_LENGTH, validLength)
                .putBoolean(KEY_ENABLED, true)
                .putBoolean(KEY_PAUSED_BANNER, false)
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putInt(KEY_LOCKOUT_TIER, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .apply()
            feedback = "تم تعيين رمز حماية جديد ($validLength أرقام) من قِبل مالك التطبيق."
        }

        if (feedback != null) publish()
        return feedback
    }

    fun clearPinAndDisable() {
        prefs.edit()
            .putBoolean(KEY_ENABLED, false)
            .putBoolean(KEY_DEVICE_LOCK, false)
            .putBoolean(KEY_PAUSED_BANNER, false)
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_ALGO)
            .remove(KEY_PIN_LENGTH)
            .remove(KEY_BACKUP_SALT)
            .remove(KEY_BACKUP_HASHES)
            .remove(KEY_BACKUP_ALGO)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putInt(KEY_LOCKOUT_TIER, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .apply()
        _isLocked.value = false
        publish()
    }

    fun setEnabled(enabled: Boolean): Boolean {
        val st = readState()
        if (enabled && !st.hasPin && !st.deviceLockEnabled) return false
        val editor = prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putBoolean(KEY_PAUSED_BANNER, false)
        if (enabled && !prefs.contains(KEY_RELOCK_BG)) {
            editor.putBoolean(KEY_RELOCK_BG, true)
        }
        editor.apply()
        if (!enabled) {
            _isLocked.value = false
        }
        publish()
        return true
    }

    fun lockNow(): Boolean {
        val st = readState()
        if (!st.enabled || (!st.hasPin && !st.deviceLockEnabled)) return false
        _isLocked.value = true
        return true
    }

    fun syncLockOnAuthSessionStart() {
        _isLocked.value = computeShouldLockInitially()
    }

    fun suppressNextBackgroundLock() {
        suppressNextBgNote = true
    }

    fun setDeviceLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEVICE_LOCK, enabled).apply()
        publish()
    }

    fun setRelockOnBackground(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RELOCK_BG, enabled).apply()
        publish()
    }

    fun setAutoLockTimeoutSeconds(seconds: Int) {
        val safe = seconds.coerceIn(0, 3600)
        prefs.edit().putInt(KEY_AUTO_LOCK_SEC, safe).apply()
        publish()
    }

    fun noteEnteredBackground() {
        if (suppressNextBgNote) {
            suppressNextBgNote = false
            return
        }
        backgroundEnteredElapsedMs = SystemClock.elapsedRealtime()
    }

    fun shouldRelockOnForeground(): Boolean {
        val st = readState()
        if (!st.enabled || (!st.hasPin && !st.deviceLockEnabled)) return false
        if (!st.relockOnBackground) return false
        val entered = backgroundEnteredElapsedMs
        if (entered <= 0L) return false
        val elapsedSec = ((SystemClock.elapsedRealtime() - entered) / 1000L).coerceAtLeast(0L)
        return elapsedSec >= st.autoLockTimeoutSeconds
    }

    fun checkRelockOnResume(): Boolean {
        val relock = shouldRelockOnForeground()
        if (relock) {
            _isLocked.value = true
            backgroundEnteredElapsedMs = 0L
        }
        return relock
    }

    fun clearBackgroundMarker() {
        backgroundEnteredElapsedMs = 0L
    }

    fun remainingCooldownSeconds(): Int {
        val until = prefs.getLong(KEY_LOCKED_UNTIL, 0L)
        val diff = until - System.currentTimeMillis()
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }

    private fun recordUnlock(methodLabel: String) {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putInt(KEY_LOCKOUT_TIER, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .putLong(KEY_LAST_UNLOCK_MS, System.currentTimeMillis())
            .putString(KEY_LAST_UNLOCK_METHOD, methodLabel)
            .apply()
        backgroundEnteredElapsedMs = 0L
        suppressNextBgNote = false
        _isLocked.value = false
        publish()
    }

    private fun recordFailedAttempt() {
        val fails = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        if (fails >= MAX_ATTEMPTS) {
            val nextTier = (prefs.getInt(KEY_LOCKOUT_TIER, 0) + 1).coerceAtMost(3)
            val durationMs = when (nextTier) {
                1 -> 30_000L
                2 -> 120_000L
                else -> 300_000L
            }
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putInt(KEY_LOCKOUT_TIER, nextTier)
                .putLong(KEY_LOCKED_UNTIL, System.currentTimeMillis() + durationMs)
                .apply()
        } else {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, fails)
                .apply()
        }
        publish()
    }

    fun verifyPin(rawPin: String): Boolean {
        if (remainingCooldownSeconds() > 0) return false
        val clean = rawPin.filter { it.isDigit() }
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val expected = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val algo = prefs.getString(KEY_PIN_ALGO, ALGO_SHA256)

        val actual = if (algo == ALGO_PBKDF2) hashPbkdf2(clean, salt) else hashLegacySha256(clean, salt)
        return if (constantTimeEquals(actual, expected)) {
            // Upgrade legacy SHA-256 hash and store exact verified PIN length for future unlocks
            val editor = prefs.edit().putInt(KEY_PIN_LENGTH, clean.length)
            if (algo != ALGO_PBKDF2) {
                val upgradedSalt = generateSalt()
                val upgradedHash = hashPbkdf2(clean, upgradedSalt)
                editor.putString(KEY_PIN_SALT, upgradedSalt)
                editor.putString(KEY_PIN_HASH, upgradedHash)
                editor.putString(KEY_PIN_ALGO, ALGO_PBKDF2)
            }
            editor.apply()
            recordUnlock("رمز PIN")
            true
        } else {
            recordFailedAttempt()
            false
        }
    }

    fun recordExternalVerificationSuccess() {
        recordUnlock("البصمة / قفل الجهاز")
    }

    fun generateBackupCodes(): List<String> {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val plainCodes = List(6) {
            buildString {
                repeat(4) { append(alphabet[secureRandom.nextInt(alphabet.length)]) }
                append('-')
                repeat(4) { append(alphabet[secureRandom.nextInt(alphabet.length)]) }
            }
        }
        val salt = generateSalt()
        val hashes = plainCodes.map { code ->
            hashPbkdf2(normalizeCode(code), salt)
        }.toSet()

        prefs.edit()
            .putString(KEY_BACKUP_SALT, salt)
            .putStringSet(KEY_BACKUP_HASHES, hashes)
            .putString(KEY_BACKUP_ALGO, ALGO_PBKDF2)
            .apply()
        publish()
        return plainCodes
    }

    fun verifyAndConsumeBackupCode(rawInput: String): Boolean {
        if (remainingCooldownSeconds() > 0) return false
        val salt = prefs.getString(KEY_BACKUP_SALT, null) ?: return false
        val algo = prefs.getString(KEY_BACKUP_ALGO, ALGO_SHA256)
        val currentHashes = prefs.getStringSet(KEY_BACKUP_HASHES, emptySet()).orEmpty().toMutableSet()
        if (currentHashes.isEmpty()) return false
        val normalized = normalizeCode(rawInput)
        val candidateHash = if (algo == ALGO_PBKDF2) {
            hashPbkdf2(normalized, salt)
        } else {
            hashLegacySha256(normalized, salt)
        }
        val matched = currentHashes.firstOrNull { constantTimeEquals(it, candidateHash) }
        if (matched == null) {
            recordFailedAttempt()
            return false
        }
        currentHashes.remove(matched)
        prefs.edit()
            .putStringSet(KEY_BACKUP_HASHES, currentHashes)
            .apply()
        recordUnlock("رمز استرداد")
        return true
    }

    private fun normalizeCode(raw: String): String =
        raw.uppercase().replace(Regex("[^A-Z0-9]"), "")

    companion object {
        private const val PREFS_NAME = "baccalaureate_two_step_security"
        private const val KEY_ENABLED = "two_step_enabled"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_ALGO = "pin_algo"
        private const val KEY_PIN_LENGTH = "pin_length"
        private const val KEY_DEVICE_LOCK = "device_lock_enabled"
        private const val KEY_RELOCK_BG = "relock_on_background"
        private const val KEY_AUTO_LOCK_SEC = "auto_lock_timeout_sec"
        private const val KEY_BACKUP_SALT = "backup_salt"
        private const val KEY_BACKUP_HASHES = "backup_hashes"
        private const val KEY_BACKUP_ALGO = "backup_algo"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_TIER = "lockout_tier"
        private const val KEY_LOCKED_UNTIL = "locked_until"
        private const val KEY_LAST_UNLOCK_MS = "last_unlock_ms"
        private const val KEY_LAST_UNLOCK_METHOD = "last_unlock_method"
        private const val KEY_PAUSED_MIGRATION_V2 = "paused_migration_v2"
        private const val KEY_PAUSED_BANNER = "paused_banner_v2"
        private const val KEY_LAST_OWNER_RESET_MS = "last_owner_reset_ms"
        private const val KEY_LAST_OWNER_PIN_MS = "last_owner_pin_ms"

        private const val ALGO_SHA256 = "SHA256"
        private const val ALGO_PBKDF2 = "PBKDF2_HMAC_SHA256"
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 65_536
        private const val PBKDF2_KEY_BITS = 256
        private const val MAX_ATTEMPTS = 5

        @Volatile
        private var instance: AppSecurityManager? = null

        fun get(context: Context): AppSecurityManager =
            instance ?: synchronized(this) {
                instance ?: AppSecurityManager(context).also { instance = it }
            }
    }
}
