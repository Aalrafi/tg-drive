package com.rafi.teledrivenext.security

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.util.Base64
import androidx.core.content.ContextCompat
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** How long the app may stay in the background before it locks again. */
enum class LockTimeout(val millis: Long, val label: String) {
    Immediately(0L, "Immediately"),
    OneMinute(60_000L, "After 1 minute"),
    FiveMinutes(300_000L, "After 5 minutes"),
}

/**
 * Pure lock decision, unit-tested.
 * [backgroundedAtMs] is when the app last went to the background
 * (null = never / already handled). Immediately locks on any return.
 */
fun shouldLock(backgroundedAtMs: Long?, nowMs: Long, timeout: LockTimeout): Boolean {
    val backgroundedAt = backgroundedAtMs ?: return false
    if (nowMs < backgroundedAt) return true // clock moved backwards: fail closed
    return nowMs - backgroundedAt >= timeout.millis
}

/** Delay after repeated wrong PINs: 30s, doubling, capped at 5 minutes. */
fun lockoutDelayMs(failedAttempts: Int): Long {
    if (failedAttempts < 5) return 0L
    val doublings = (failedAttempts - 5).coerceAtMost(4)
    return (30_000L shl doublings).coerceAtMost(300_000L)
}

fun isValidPin(pin: String): Boolean = pin.length in 4..6 && pin.all { it.isDigit() }

/**
 * PINs are never stored. Only a random salt and a PBKDF2-HMAC-SHA256
 * derived hash are persisted, and verification is constant-time.
 */
object PinHasher {
    const val ITERATIONS = 210_000
    const val LEGACY_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun hash(pin: String, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(
        pin: String, salt: ByteArray, expectedHash: ByteArray,
        iterations: Int = ITERATIONS,
    ): Boolean = MessageDigest.isEqual(hash(pin, salt, iterations), expectedHash)
}

data class AppLockSettings(
    val enabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val timeout: LockTimeout = LockTimeout.Immediately,
    val hasPin: Boolean = false,
    val pinLength: Int = 4,
)

/**
 * Grace window for system UI we launched ourselves (file pickers,
 * share/open choosers, biometric prompt). While active, going to the
 * background does not count toward the lock timeout; the grace is
 * consumed when the app next comes to the foreground or unlocks.
 */
object AppLockGrace {
    private const val GRACE_MS = 15 * 60_000L

    @Volatile
    private var suppressUntilMs: Long = 0L

    fun mark(nowMs: Long = System.currentTimeMillis()) {
        suppressUntilMs = nowMs + GRACE_MS
    }

    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs < suppressUntilMs

    fun consume() {
        suppressUntilMs = 0L
    }
}

class AppLockStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("teledrive_app_lock", Context.MODE_PRIVATE)

    fun settings(): AppLockSettings = AppLockSettings(
        enabled = prefs.getBoolean(KEY_ENABLED, false),
        biometricEnabled = prefs.getBoolean(KEY_BIOMETRIC, true),
        timeout = runCatching {
            LockTimeout.valueOf(prefs.getString(KEY_TIMEOUT, null) ?: "")
        }.getOrDefault(LockTimeout.Immediately),
        hasPin = prefs.contains(KEY_HASH),
        pinLength = prefs.getInt(KEY_PIN_LENGTH, 4),
    )

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
    }

    fun setTimeout(timeout: LockTimeout) {
        prefs.edit().putString(KEY_TIMEOUT, timeout.name).apply()
    }

    /** Stores only salt + hash (+ length, which is not a secret). */
    fun setPin(pin: String) {
        require(isValidPin(pin)) { "PIN must be 4-6 digits" }
        val salt = PinHasher.newSalt()
        prefs.edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(PinHasher.hash(pin, salt), Base64.NO_WRAP))
            .putInt(KEY_PIN_LENGTH, pin.length)
            .putInt(KEY_ITERATIONS, PinHasher.ITERATIONS)
            .putInt(KEY_FAILED, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_SALT, null) ?: return false
        val hash = prefs.getString(KEY_HASH, null) ?: return false
        val iterations = prefs.getInt(KEY_ITERATIONS, PinHasher.LEGACY_ITERATIONS)
        val ok = runCatching {
            PinHasher.verify(
                pin,
                Base64.decode(salt, Base64.NO_WRAP),
                Base64.decode(hash, Base64.NO_WRAP),
                iterations,
            )
        }.getOrDefault(false)
        // Transparent upgrade: re-hash at current cost on success only.
        if (ok && iterations < PinHasher.ITERATIONS) setPin(pin)
        return ok
    }

    fun failedAttempts(): Int = prefs.getInt(KEY_FAILED, 0)

    fun lockoutUntilMs(): Long = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)

    /** Records a wrong PIN; returns the lockout deadline (0 = no lockout). */
    fun recordFailure(nowMs: Long = System.currentTimeMillis()): Long {
        val attempts = failedAttempts() + 1
        val delay = lockoutDelayMs(attempts)
        val until = if (delay > 0) nowMs + delay else 0L
        prefs.edit().putInt(KEY_FAILED, attempts).putLong(KEY_LOCKOUT_UNTIL, until).apply()
        return until
    }

    fun recordSuccess() {
        prefs.edit().putInt(KEY_FAILED, 0).putLong(KEY_LOCKOUT_UNTIL, 0L).apply()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_BIOMETRIC = "biometric_enabled"
        const val KEY_TIMEOUT = "timeout"
        const val KEY_SALT = "pin_salt"
        const val KEY_HASH = "pin_hash"
        const val KEY_PIN_LENGTH = "pin_length"
        const val KEY_ITERATIONS = "pin_iterations"
        const val KEY_FAILED = "failed_attempts"
        const val KEY_LOCKOUT_UNTIL = "lockout_until_ms"
    }
}

enum class BiometricAvailability {
    Available, NotEnrolled, NoHardware, Unavailable,

    /** Android 8.0/8.1 (API 26-27): no framework BiometricPrompt; PIN only. */
    UnsupportedOs,
}

/**
 * Framework biometric availability (no androidx.biometric, no
 * FragmentActivity). API 29+ uses BiometricManager; API 28 has
 * BiometricPrompt but no BiometricManager, so fingerprint hardware +
 * enrolment are checked directly; API 26-27 is honestly PIN-only.
 */
fun biometricAvailability(context: Context): BiometricAvailability {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        return BiometricAvailability.UnsupportedOs
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val manager = context.getSystemService(BiometricManager::class.java)
            ?: return BiometricAvailability.Unavailable
        // canAuthenticate(authenticators) is API 30+; API 29 uses the
        // no-arg form.
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION") manager.canAuthenticate()
        }
        return when (result) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Available
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                BiometricAvailability.NotEnrolled
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                BiometricAvailability.NoHardware
            else -> BiometricAvailability.Unavailable
        }
    }
    // API 28: BiometricPrompt exists but BiometricManager does not, and
    // FingerprintManager is removed from current SDK stubs. Hardware
    // feature check only; if nothing is enrolled the prompt itself
    // errors and the PIN pad remains as fallback.
    val pm = context.packageManager
    val hasHardware = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ||
        pm.hasSystemFeature(PackageManager.FEATURE_FACE) ||
        pm.hasSystemFeature(PackageManager.FEATURE_IRIS)
    return if (hasHardware) {
        BiometricAvailability.Available
    } else {
        BiometricAvailability.NoHardware
    }
}

// Kept so the prompt's cancellation signal is not garbage-collected
// while the system prompt is showing.
private var activeCancellationSignal: CancellationSignal? = null

/**
 * Shows the system biometric prompt (framework API 28+). Success
 * unlocks; the negative button / errors fall back to the PIN pad
 * (never a bypass). On API 26-27 this reports PIN-only via onError.
 */
fun showBiometricPrompt(
    activity: Activity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    onCancel: () -> Unit = {},
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        onError("Fingerprint unlock needs Android 9 or newer. Use your PIN.")
        return
    }
    AppLockGrace.mark()
    val executor = ContextCompat.getMainExecutor(activity)
    val builder = BiometricPrompt.Builder(activity)
        .setTitle("Unlock TG Drive")
        .setSubtitle("Use your fingerprint or face")
        .setNegativeButton("Use PIN", executor) { _, _ -> onCancel() }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    }
    val signal = CancellationSignal()
    activeCancellationSignal = signal
    runCatching {
        builder.build().authenticate(
            signal,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult?,
                ) {
                    activeCancellationSignal = null
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    activeCancellationSignal = null
                    // User cancel / "Use PIN" is a normal fallback,
                    // not an error to shout about.
                    // "Use PIN" goes through the negative-button
                    // listener, not this error callback.
                    if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED ||
                        errorCode == 13 /* BIOMETRIC_ERROR_NEGATIVE_BUTTON (androidx constant) */
                    ) {
                        // Cancelled / crossed / "Use PIN": show the PIN pad.
                        onCancel()
                    } else {
                        onError(errString?.toString() ?: "Biometric unlock failed. Use your PIN.")
                    }
                }
            },
        )
    }.onFailure {
        activeCancellationSignal = null
        onError("Could not open fingerprint unlock. Use your PIN.")
    }
}
