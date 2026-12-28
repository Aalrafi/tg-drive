package com.rafi.teledrivenext

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import android.app.Activity
import com.rafi.teledrivenext.security.AppLockGrace
import com.rafi.teledrivenext.security.AppLockSettings
import com.rafi.teledrivenext.security.AppLockStore
import com.rafi.teledrivenext.security.BiometricAvailability
import com.rafi.teledrivenext.security.LockTimeout
import com.rafi.teledrivenext.security.biometricAvailability
import com.rafi.teledrivenext.security.isValidPin
import com.rafi.teledrivenext.security.showBiometricPrompt
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun Modifier.glass(shape: RoundedCornerShape = RoundedCornerShape(28.dp)): Modifier =
    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.03f)),
            ),
        )
        .border(
            1.dp,
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.06f)),
            ),
            shape,
        )

@Composable
private fun PinDots(entered: Int, total: Int, error: Boolean, onDark: Boolean? = null) {
    val dark = onDark ?: LocalAppDark.current
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(total.coerceAtLeast(4)) { index ->
            val filled = index < entered
            val dotSize by animateDpAsState(
                targetValue = if (filled) 16.dp else 12.dp,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
                label = "pinDot",
            )
            val dotColor by animateColorAsState(
                targetValue = when {
                    error -> ErrorRed
                    filled -> accentColor()
                    else -> if (dark) Color.White.copy(alpha = 0.18f)
                        else Color.Black.copy(alpha = 0.10f)
                },
                label = "pinDotColor",
            )
            Box(
                Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(1.dp,
                        if (dark) Color.White.copy(alpha = 0.25f)
                        else Color.Black.copy(alpha = 0.15f), CircleShape),
            )
        }
    }
}

@Composable
private fun PinPad(
    enabled: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onDark: Boolean? = null,
    bottomStart: @Composable () -> Unit = {},
) {
    val dark = onDark ?: LocalAppDark.current
    val rows = listOf("123", "456", "789")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { digit -> PinKey(digit.toString(), enabled, dark) { onDigit(digit) } }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) { bottomStart() }
            PinKey("0", enabled, dark) { onDigit('0') }
            Box(
                Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .clickable(enabled = enabled, onClick = onBackspace),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "⌫",
                    color = if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant
                        else if (dark) Color.White
                        else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }
    }
}

@Composable
private fun PinKey(label: String, enabled: Boolean, dark: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f),
        label = "pinKey",
    )
    Box(
        Modifier
            .size(72.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(if (dark) Color.White.copy(alpha = 0.07f)
                else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(interactionSource = interaction, indication = null,
                enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                dark -> Color.White
                else -> MaterialTheme.colorScheme.onSurface
            },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Full-screen lock (1.0.3 redesign, Plasma One-inspired): fingerprint
 * first — circular avatar, "Welcome back", medium Unlock pill, small
 * discreet "Use PIN" at the bottom. The PIN pad appears only on
 * "Use PIN", or automatically when the fingerprint sheet is
 * cancelled/crossed or fails. All lock logic (PIN verify, lockout,
 * timeout, grace) is unchanged; there is no bypass.
 */
@Composable
internal fun AppLockScreen(
    store: AppLockStore,
    accountName: String? = null,
    profilePhotoPath: String? = null,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val dark = LocalAppDark.current
    val settings = remember { store.settings() }
    val availability = remember { biometricAvailability(context) }
    val biometricUsable = settings.biometricEnabled &&
        availability == BiometricAvailability.Available

    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var lockoutUntil by remember { mutableLongStateOf(store.lockoutUntilMs()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // PIN pad hidden initially when fingerprint is usable (fingerprint
    // is primary); shown immediately when it is not.
    var showPin by remember { mutableStateOf(!biometricUsable) }
    val shake = remember { Animatable(0f) }

    val lockedOut = nowMs < lockoutUntil
    LaunchedEffect(lockoutUntil) {
        while (System.currentTimeMillis() < lockoutUntil) {
            nowMs = System.currentTimeMillis()
            delay(500)
        }
        nowMs = System.currentTimeMillis()
    }

    fun unlock() {
        store.recordSuccess()
        AppLockGrace.consume()
        onUnlocked()
    }

    fun promptBiometric() {
        val activity = context as? Activity ?: run { showPin = true; return }
        showBiometricPrompt(
            activity = activity,
            onSuccess = { unlock() },
            onError = {
                // Fingerprint failed: PIN pad appears right there.
                error = it
                showPin = true
            },
            onCancel = {
                // Sheet cancelled/crossed or "Use PIN": PIN pad appears.
                showPin = true
            },
        )
    }

    LaunchedEffect(Unit) {
        if (biometricUsable) promptBiometric()
    }

    // FLAG_SECURE while locked: no screenshot / recents thumbnail leak.
    // The lock screen itself is fully opaque and app content is not
    // composed behind it, so nothing flashes before the lock.
    androidx.compose.runtime.DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun submit(pin: String) {
        if (store.verifyPin(pin)) {
            unlock()
        } else {
            lockoutUntil = store.recordFailure()
            entered = ""
            error = if (lockoutUntil > System.currentTimeMillis()) {
                "Too many wrong PINs. Wait before trying again."
            } else {
                "Wrong PIN. Try again."
            }
        }
    }

    LaunchedEffect(error) {
        if (error != null && showPin) {
            repeat(3) {
                shake.animateTo(12f, tween(45))
                shake.animateTo(-12f, tween(45))
            }
            shake.animateTo(0f, tween(45))
        }
    }

    var showForgot by remember { mutableStateOf(false) }

    val bg = if (dark) Color(0xFF0A0A0C) else Color(0xFFF4F4F6)
    val fg = if (dark) Color.White else Color(0xFF111318)
    val muted = if (dark) Color.White.copy(alpha = 0.55f) else Color(0xFF646B7A)

    Box(Modifier.fillMaxSize().background(bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            LockAvatar(profilePhotoPath = profilePhotoPath, dark = dark)
            Spacer(Modifier.height(18.dp))
            Text(
                "Welcome back",
                color = fg,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (!accountName.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    accountName,
                    color = muted,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(30.dp))

            if (!showPin) {
                // Fingerprint-primary view.
                Button(
                    onClick = { promptBiometric() },
                    shape = RoundedCornerShape(50),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = if (dark) Color.White else Color(0xFF111318),
                        contentColor = if (dark) Color.Black else Color.White,
                    ),
                    modifier = Modifier.width(176.dp).height(48.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_fingerprint),
                        contentDescription = null,
                        tint = if (dark) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Unlock",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (error != null) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        error!!,
                        color = ErrorRed,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                // PIN view: dots + clean pad.
                Text(
                    "Enter your PIN",
                    color = muted,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Box(Modifier.offset { IntOffset(shake.value.roundToInt(), 0) }) {
                    PinDots(
                        entered = entered.length,
                        total = settings.pinLength,
                        error = error != null && entered.isEmpty(),
                        onDark = dark,
                    )
                }
                Spacer(Modifier.height(12.dp))
                val message = when {
                    lockedOut -> {
                        val seconds = ((lockoutUntil - nowMs) / 1000).coerceAtLeast(1)
                        "Too many wrong PINs. Try again in ${seconds}s."
                    }
                    error != null -> error!!
                    else -> " "
                }
                Text(
                    message,
                    color = ErrorRed,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                PinPad(
                    enabled = !lockedOut,
                    onDark = dark,
                    onDigit = { digit ->
                        if (entered.length < settings.pinLength) {
                            error = null
                            entered += digit
                            if (entered.length == settings.pinLength) submit(entered)
                        }
                    },
                    onBackspace = {
                        if (entered.isNotEmpty()) entered = entered.dropLast(1)
                    },
                    bottomStart = {
                        if (biometricUsable) {
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable { promptBiometric() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_fingerprint),
                                    contentDescription = "Unlock with fingerprint",
                                    tint = fg,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { showForgot = true }) {
                    Text("Forgot PIN?", color = muted)
                }
            }

            Spacer(Modifier.weight(1f))
            if (!showPin) {
                // Small, discreet PIN option at the bottom.
                TextButton(onClick = { showPin = true }) {
                    Text(
                        "Use PIN",
                        color = muted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            Text(
                "Developed with AI, guided by Abdullah Al Rafi",
                color = muted.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showForgot) {
        AlertDialog(
            onDismissRequest = { showForgot = false },
            title = { Text("Forgot your PIN?") },
            text = {
                Text(
                    "For your safety there is no PIN reset inside the app — " +
                        "anyone holding the phone could use it. If you cannot " +
                        "remember the PIN, clear TG Drive's app data in Android " +
                        "Settings (or uninstall and reinstall), then sign in again " +
                        "with your Telegram number and set up the app again.\n\n" +
                        "Your files are safe: they stay in your private Telegram " +
                        "storage channel. Only phone-local settings like folders " +
                        "and the PIN are removed.",
                )
            },
            confirmButton = {
                Button(onClick = { showForgot = false }) { Text("I understand") }
            },
        )
    }
}

/** Circular avatar: Telegram profile photo when available, else logo. */
@Composable
private fun LockAvatar(profilePhotoPath: String?, dark: Boolean) {
    val bitmap = remember(profilePhotoPath) {
        profilePhotoPath?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching {
                android.graphics.BitmapFactory.decodeFile(path)
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(if (dark) Color.White.copy(alpha = 0.08f)
                else Color.Black.copy(alpha = 0.05f))
            .border(1.dp,
                if (dark) Color.White.copy(alpha = 0.18f)
                else Color.Black.copy(alpha = 0.10f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap,
                contentDescription = "Profile photo",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            TeleDriveLogo(size = 72.dp)
        }
    }
}

private enum class PinDialogMode { SetNew, ConfirmNew, VerifyCurrent, VerifyToDisable }

/**
 * Settings card: enable/disable, set/change PIN, biometric toggle,
 * lock timeout. Disabling or changing requires the current PIN.
 */
@Composable
internal fun AppLockSettingsCard(
    store: AppLockStore,
    settings: AppLockSettings,
    onSettingsChanged: () -> Unit,
) {
    val context = LocalContext.current
    val availability = remember { biometricAvailability(context) }
    var dialogMode by remember { mutableStateOf<PinDialogMode?>(null) }
    var pendingPin by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }

    fun refresh() = onSettingsChanged()

    Column(Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(DesignTokens.RadiusCardDp.dp))
        .background(MaterialTheme.colorScheme.surface)
        .border(
            1.dp,
            MaterialTheme.colorScheme.outline,
            RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
        )
        .padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_fingerprint),
                contentDescription = null,
                tint = accentColor(),
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "App lock",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (settings.enabled) {
                        "PIN${if (settings.biometricEnabled) " + fingerprint" else ""} · " +
                            settings.timeout.label.lowercase()
                    } else {
                        "Protect TG Drive with a PIN and fingerprint."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = settings.enabled,
                onCheckedChange = { wantEnabled ->
                    when {
                        wantEnabled && !settings.hasPin -> dialogMode = PinDialogMode.SetNew
                        wantEnabled -> {
                            store.setEnabled(true); refresh()
                        }
                        else -> dialogMode = PinDialogMode.VerifyToDisable
                    }
                },
            )
        }

        if (settings.enabled || settings.hasPin) {
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Fingerprint unlock", color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        when (availability) {
                            BiometricAvailability.Available ->
                                "Use fingerprint or face instead of typing the PIN."
                            BiometricAvailability.NotEnrolled ->
                                "No fingerprint/face is set up on this phone yet. " +
                                    "Add one in Android Settings; PIN still works."
                            BiometricAvailability.NoHardware ->
                                "This phone has no fingerprint/face hardware. PIN still works."
                            BiometricAvailability.Unavailable ->
                                "Biometrics are unavailable right now. PIN still works."
                            BiometricAvailability.UnsupportedOs ->
                                "Fingerprint unlock needs Android 9 or newer. " +
                                    "On this phone, app lock uses PIN only."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = settings.biometricEnabled &&
                        availability == BiometricAvailability.Available,
                    enabled = availability == BiometricAvailability.Available,
                    onCheckedChange = { store.setBiometricEnabled(it); refresh() },
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "LOCK AUTOMATICALLY",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LockTimeout.entries.forEach { timeout ->
                    val selected = timeout == settings.timeout
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) accentColor()
                            else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f)
                            .heightIn(min = DesignTokens.ButtonHeightDp.dp)
                            .clickable {
                                store.setTimeout(timeout); refresh()
                            },
                    ) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center) {
                            Text(
                                when (timeout) {
                                    LockTimeout.Immediately -> "Immediately"
                                    LockTimeout.OneMinute -> "1 minute"
                                    LockTimeout.FiveMinutes -> "5 minutes"
                                },
                                color = if (selected) onAccentColor()
                                    else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedButton(onClick = {
                dialogMode = if (settings.hasPin) {
                    PinDialogMode.VerifyCurrent
                } else {
                    PinDialogMode.SetNew
                }
            }) {
                Text(if (settings.hasPin) "Change PIN" else "Set PIN")
            }
            Text(
                "If you forget the PIN, the only recovery is clearing the app " +
                    "data and signing in again. Your files stay safe in your " +
                    "private Telegram channel.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        if (notice != null) {
            Spacer(Modifier.height(8.dp))
            Text(notice!!, color = SuccessGreen, style = MaterialTheme.typography.bodySmall)
        }
    }

    val mode = dialogMode
    if (mode != null) {
        PinEntryDialog(
            title = when (mode) {
                PinDialogMode.SetNew -> "Set a PIN"
                PinDialogMode.ConfirmNew -> "Confirm your PIN"
                PinDialogMode.VerifyCurrent -> "Enter current PIN"
                PinDialogMode.VerifyToDisable -> "Enter PIN to turn off app lock"
            },
            subtitle = when (mode) {
                PinDialogMode.SetNew -> "Choose 4-6 digits, then tap Done."
                PinDialogMode.ConfirmNew -> "Enter the same PIN again."
                else -> "For your safety, confirm it's you."
            },
            fixedLength = when (mode) {
                PinDialogMode.ConfirmNew -> pendingPin.length
                PinDialogMode.VerifyCurrent, PinDialogMode.VerifyToDisable ->
                    settings.pinLength
                PinDialogMode.SetNew -> null
            },
            onDismiss = { dialogMode = null; pendingPin = "" },
            onComplete = { pin ->
                when (mode) {
                    PinDialogMode.SetNew -> {
                        pendingPin = pin
                        dialogMode = PinDialogMode.ConfirmNew
                        null
                    }
                    PinDialogMode.ConfirmNew -> {
                        if (pin == pendingPin) {
                            store.setPin(pin)
                            store.setEnabled(true)
                            pendingPin = ""
                            dialogMode = null
                            notice = "App lock is on. TG Drive will ask for " +
                                "your PIN${if (settings.biometricEnabled) " or fingerprint" else ""}."
                            refresh()
                            null
                        } else {
                            pendingPin = ""
                            dialogMode = PinDialogMode.SetNew
                            "PINs did not match. Start again."
                        }
                    }
                    PinDialogMode.VerifyCurrent -> {
                        if (store.verifyPin(pin)) {
                            dialogMode = PinDialogMode.SetNew
                            null
                        } else {
                            "Wrong PIN."
                        }
                    }
                    PinDialogMode.VerifyToDisable -> {
                        if (store.verifyPin(pin)) {
                            store.setEnabled(false)
                            dialogMode = null
                            notice = "App lock is off."
                            refresh()
                            null
                        } else {
                            "Wrong PIN."
                        }
                    }
                }
            },
        )
    }
}

/**
 * PIN entry dialog. With [fixedLength] it completes automatically at
 * that many digits; otherwise a Done button appears at 4-6 digits.
 * [onComplete] returns an error message to show, or null on success.
 */
@Composable
private fun PinEntryDialog(
    title: String,
    subtitle: String,
    fixedLength: Int?,
    onDismiss: () -> Unit,
    onComplete: (String) -> String?,
) {
    var entered by remember(title) { mutableStateOf("") }
    var error by remember(title) { mutableStateOf<String?>(null) }
    val maxLength = fixedLength ?: 6

    fun complete(pin: String) {
        val result = onComplete(pin)
        if (result != null) {
            error = result
            entered = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title, color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                PinDots(
                    entered = entered.length,
                    total = fixedLength ?: maxOf(entered.length, 4),
                    error = error != null && entered.isEmpty(),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    error ?: " ",
                    color = ErrorRed,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                PinPad(
                    enabled = true,
                    onDigit = { digit ->
                        if (entered.length < maxLength) {
                            error = null
                            entered += digit
                            if (fixedLength != null && entered.length == fixedLength) {
                                complete(entered)
                            }
                        }
                    },
                    onBackspace = {
                        if (entered.isNotEmpty()) entered = entered.dropLast(1)
                    },
                )
            }
        },
        confirmButton = {
            if (fixedLength == null) {
                Button(
                    enabled = isValidPin(entered),
                    onClick = { complete(entered) },
                ) { Text("Done") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
