package com.rafi.teledrivenext

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.core.content.FileProvider
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.DisposableEffect
import com.rafi.teledrivenext.security.AppLockGrace
import com.rafi.teledrivenext.security.CrashCapture
import com.rafi.teledrivenext.security.AppLockStore
import com.rafi.teledrivenext.security.shouldLock
import com.rafi.teledrivenext.auth.DriveTextSize
import com.rafi.teledrivenext.drive.resolvedAccentArgb
import com.rafi.teledrivenext.drive.useDarkOnAccent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.rafi.teledrivenext.auth.TelegramAuthViewModel
import com.rafi.teledrivenext.core.telegram.DriveFile
import com.rafi.teledrivenext.core.telegram.StorageSetupState
import com.rafi.teledrivenext.core.telegram.TelegramAuthState
import com.rafi.teledrivenext.core.telegram.formatFileSize
import com.rafi.teledrivenext.drive.AppThemeMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val AccentPurple = Color(0xFFA98BFF)
internal val SuccessGreen = Color(0xFF0E9F6E)

/** User-chosen accent colour (Settings > Appearance), app-wide. */
internal val LocalAccent = compositionLocalOf { AccentPurple }

/** Resolved light/dark for the whole app (1.0.0 theme mode). */
internal val LocalAppDark = compositionLocalOf { false }

@Composable
internal fun accentColor(): Color = LocalAccent.current

@Composable
internal fun onAccentColor(): Color {
    val c = accentColor()
    val argb = 0xFF000000L or
        ((c.red * 255).toLong() shl 16) or
        ((c.green * 255).toLong() shl 8) or
        (c.blue * 255).toLong()
    return if (useDarkOnAccent(argb)) Color.Black else Color.White
}
internal val ErrorRed = Color(0xFFE5484D)

private val TeleDriveTypography = tgDriveTypography(1.0f)

private val TeleDriveDarkScheme = darkColorScheme(
    primary = Color(DesignTokens.DarkAccent),
    secondary = Color(DesignTokens.DarkAccentSecondary),
    tertiary = AccentPurple,
    background = Color(DesignTokens.DarkBg),
    surface = Color(DesignTokens.DarkSurface),
    surfaceVariant = Color(DesignTokens.DarkElevated),
    onPrimary = Color.White,
    onBackground = Color(DesignTokens.DarkText),
    onSurface = Color(DesignTokens.DarkText),
    onSurfaceVariant = Color(DesignTokens.DarkTextSecondary),
    outline = Color(DesignTokens.DarkBorder),
    error = ErrorRed,
)

private val TeleDriveLightScheme = lightColorScheme(
    primary = Color(DesignTokens.LightAccent),
    secondary = Color(DesignTokens.LightAccent),
    tertiary = AccentPurple,
    background = Color(DesignTokens.LightBg),
    surface = Color(DesignTokens.LightSurface),
    surfaceVariant = Color(DesignTokens.LightElevated),
    onPrimary = Color.White,
    onBackground = Color(DesignTokens.LightText),
    onSurface = Color(DesignTokens.LightText),
    onSurfaceVariant = Color(DesignTokens.LightTextSecondary),
    outline = Color(DesignTokens.LightBorder),
    error = ErrorRed,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Capture stack traces to an app-private file (Settings > Last crash)
        // before anything else can crash; handler chains to the default.
        CrashCapture.install(this, BuildConfig.VERSION_NAME)
        setContent {
            // 1.2.6: draw the logo splash on the FIRST frame, create the
            // ViewModel (TDLib client, vault, stores) only after it.
            // Creating it as a default parameter blocked the first frame
            // for seconds: plain black screen, splash logo never seen.
            var started by remember { mutableStateOf(false) }
            if (!started) {
                MaterialTheme(colorScheme = TeleDriveDarkScheme) {
                    CompositionLocalProvider(LocalAppDark provides true) {
                        SplashScreen()
                    }
                }
                LaunchedEffect(Unit) {
                    androidx.compose.runtime.withFrameNanos { }
                    started = true
                }
            } else {
                TeleDriveNextApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Android paused uploads at the dataSync FGS time cap (0.9.7):
        // bringing the app to the foreground is the honest resume point.
        runCatching { com.rafi.teledrivenext.drive.UploadQueue.onAppForegrounded(this) }
    }
}

@Composable
private fun TeleDriveNextApp(viewModel: TelegramAuthViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val error by viewModel.lastError.collectAsState()
    val textSize by viewModel.textSize.collectAsState()
    val appearance by viewModel.appearance.collectAsState()
    val darkTheme = when (appearance.themeMode) {
        AppThemeMode.Light -> false
        AppThemeMode.Dark -> true
        AppThemeMode.System -> isSystemInDarkTheme()
    }
    val resolvedAccent = resolvedAccentArgb(appearance.accentArgb, darkTheme)
    val accent = if (appearance.iconArgb != 0L) Color(appearance.iconArgb) else Color(resolvedAccent)
    val context = LocalContext.current
    val appLockStore = remember { AppLockStore(context) }
    var appLockSettings by remember { mutableStateOf(appLockStore.settings()) }
    // Cold start: locked whenever app lock is enabled with a PIN set.
    var locked by remember {
        mutableStateOf(appLockSettings.enabled && appLockSettings.hasPin)
    }
    var backgroundedAtMs by remember { mutableStateOf<Long?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, appLockSettings) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    // System UI we launched (pickers, choosers, biometric
                    // prompt) must not count as leaving the app.
                    if (!AppLockGrace.isActive()) {
                        backgroundedAtMs = System.currentTimeMillis()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (AppLockGrace.isActive()) {
                        AppLockGrace.consume()
                        backgroundedAtMs = null
                    } else if (
                        appLockSettings.enabled && appLockSettings.hasPin &&
                        shouldLock(
                            backgroundedAtMs,
                            System.currentTimeMillis(),
                            appLockSettings.timeout,
                        )
                    ) {
                        locked = true
                    }
                    backgroundedAtMs = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // One-time crash notice: if the previous run crashed, offer the report
    // immediately instead of burying it in Settings.
    var crashReport by remember { mutableStateOf(CrashCapture.lastCrash(context)) }
    val typography = remember(textSize) {
        tgDriveTypography(textSize.scale)
    }
    MaterialTheme(
        colorScheme = (if (darkTheme) TeleDriveDarkScheme else TeleDriveLightScheme).copy(
            primary = accent,
            onPrimary = if (useDarkOnAccent(resolvedAccent)) Color.Black else Color.White,
        ),
        typography = typography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(12.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
            large = RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
            extraLarge = RoundedCornerShape(DesignTokens.RadiusStorageDp.dp),
        ),
    ) {
      CompositionLocalProvider(
        LocalAccent provides accent,
        LocalAppDark provides darkTheme,
        // Plain Text() without an explicit style uses the same default
        // typography as styled text.
        androidx.compose.material3.LocalTextStyle provides typography.bodyMedium,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            if (locked) {
                AppLockScreen(
                    store = appLockStore,
                    accountName = (state as? TelegramAuthState.Ready)
                        ?.account?.displayName,
                    profilePhotoPath = (state as? TelegramAuthState.Ready)
                        ?.account?.profilePhotoPath,
                    onUnlocked = { locked = false },
                )
            } else {
                val currentState = state
                // Single root state machine: splash until auth resolves and
                // the account is known, so auth and Drive never compose
                // together / ghost over each other during start.
                if (currentState is TelegramAuthState.Starting ||
                    (currentState is TelegramAuthState.Ready && currentState.account == null)
                ) {
                    SplashScreen()
                } else if (currentState is TelegramAuthState.Ready) {
                    DriveScreen(
                        state = currentState,
                        error = error,
                        viewModel = viewModel,
                        appLockStore = appLockStore,
                        appLockSettings = appLockSettings,
                        onAppLockSettingsChanged = {
                            appLockSettings = appLockStore.settings()
                        },
                    )
                } else {
                    AuthScreen(
                        state = state,
                        error = error,
                        viewModel = viewModel,
                    )
                }
            }
        }
        if (crashReport != null) {
            AlertDialog(
                onDismissRequest = { crashReport = null },
                shape = RoundedCornerShape(DesignTokens.RadiusCardDp.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text("TG Drive crashed last time") },
                text = {
                    Text(
                        "Sorry about that. A crash report was saved on this phone. " +
                            "You can copy it and send it for fixing, or dismiss. " +
                            "Nothing is uploaded automatically.",
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val report = crashReport
                        crashReport = null
                        if (report != null) {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "TG Drive crash report")
                                putExtra(Intent.EXTRA_TEXT, report)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(send, "Send crash report"))
                            }
                        }
                    }) { Text("Send report") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        CrashCapture.clear(context); crashReport = null
                    }) { Text("Dismiss") }
                },
            )
        }
      }
    }
}

@Composable
private fun SplashScreen() {
    val dark = LocalAppDark.current
    Box(
        Modifier.fillMaxSize().background(Color(DesignTokens.bg(dark))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            TeleDriveLogo(size = 84.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                "TG Drive",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color(DesignTokens.text(dark)),
            )
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color = accentColor(), modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun AuthScreen(
    state: TelegramAuthState,
    error: String?,
    viewModel: TelegramAuthViewModel,
) {
    var showPhoneEntry by remember(state) { mutableStateOf(false) }
    val dark = LocalAppDark.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(DesignTokens.bg(dark))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            TeleDriveLogo(size = 56.dp)
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "TG ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Drive",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor(),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor().copy(alpha = 0.16f),
                    contentColor = accentColor(),
                ) {
                    Text(
                        text = "CLOUD",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Your private Telegram cloud drive",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))
            FeatureRow()
            Spacer(modifier = Modifier.height(14.dp))

            if (error != null) {
                ErrorCard(error = error, onDismiss = viewModel::clearError)
                Spacer(modifier = Modifier.height(16.dp))
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = Color(DesignTokens.border(dark)),
                        shape = RoundedCornerShape(DesignTokens.RadiusStorageDp.dp),
                    ),
                shape = RoundedCornerShape(DesignTokens.RadiusStorageDp.dp),
                color = Color(DesignTokens.surface(dark)),
                shadowElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    when {
                        showPhoneEntry -> PhoneEntry(
                            title = "Use a different number",
                            message = "Enter the dedicated test account number.",
                            onSubmit = { phone ->
                                showPhoneEntry = false
                                viewModel.submitPhoneNumber(phone)
                            },
                            onCancel = { showPhoneEntry = false },
                        )

                        state is TelegramAuthState.Starting -> LoadingState("Starting the Telegram engine…")
                        state is TelegramAuthState.NeedsApiCredentials -> ApiCredentialsEntry(viewModel)
                        state is TelegramAuthState.WaitPhoneNumber -> PhoneEntry(
                            title = "Welcome Back",
                            message = "Continue with your Telegram account",
                            onSubmit = viewModel::submitPhoneNumber,
                            onCancel = null,
                        )
                        state is TelegramAuthState.WaitCode -> CodeEntry(
                            state = state,
                            onSubmit = viewModel::submitCode,
                            onResend = viewModel::resendCode,
                            onChangePhone = { showPhoneEntry = true },
                        )
                        state is TelegramAuthState.WaitPassword -> PasswordEntry(
                            hint = state.hint,
                            onSubmit = viewModel::submitPassword,
                            onChangePhone = { showPhoneEntry = true },
                        )
                        state is TelegramAuthState.WaitOtherDeviceConfirmation -> OtherDeviceEntry(
                            link = state.link,
                            onChangePhone = { showPhoneEntry = true },
                        )
                        state is TelegramAuthState.Unsupported -> UnsupportedState(
                            state = state,
                            onChangePhone = { showPhoneEntry = true },
                            onRestart = viewModel::restart,
                        )
                        state is TelegramAuthState.Ready -> ReadyState(
                            state = state,
                            onLogout = viewModel::logout,
                        )
                        state is TelegramAuthState.LoggingOut -> LoadingState("Signing out…")
                        state is TelegramAuthState.Closing -> LoadingState("Restarting the Telegram engine…")
                        state is TelegramAuthState.Closed -> ClosedState(onRestart = viewModel::restart)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Secured by Telegram MTProto · ${AppFoundation.PHASE_LABEL}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Unofficial third-party app using the Telegram API. Not affiliated with Telegram.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun TeleDriveLogo(size: androidx.compose.ui.unit.Dp = 88.dp) {
    // Rafi's circular logo (2026-12-23): always round, never square.
    androidx.compose.foundation.Image(
        painter = painterResource(id = R.drawable.tg_drive_logo),
        contentDescription = "TG Drive logo",
        modifier = Modifier
            .size(size)
            .clip(CircleShape),
    )
}

@Composable
private fun FeatureRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FeatureItem(iconRes = R.drawable.ic_lock, title = "Private", subtitle = "Storage")
        FeatureDivider()
        FeatureItem(iconRes = R.drawable.ic_shield, title = "Secure", subtitle = "Sign-in")
        FeatureDivider()
        FeatureItem(iconRes = R.drawable.ic_key, title = "Encrypted", subtitle = "Local keys")
    }
}

@Composable
private fun FeatureItem(iconRes: Int, title: String, subtitle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(accentColor().copy(alpha = 0.14f))
                .border(1.dp, accentColor().copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = accentColor(),
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FeatureDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(36.dp)
            .background(MaterialTheme.colorScheme.outline),
    )
}

@Composable
private fun LoadingState(message: String) {
    CircularProgressIndicator(color = accentColor())
    Spacer(modifier = Modifier.height(16.dp))
    Text(text = message, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun ApiCredentialsEntry(viewModel: TelegramAuthViewModel) {
    var apiId by remember { mutableStateOf("") }
    var apiHash by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    // Number-first login (0.9.2): saved credentials skip this screen
    // entirely and go straight to phone-number entry. TDLib cannot start
    // without an api_id/api_hash, so first-time setup stays here as an
    // advanced one-time step — no credentials are built into the app.
    val uriHandler = LocalUriHandler.current
    var showHelp by remember { mutableStateOf(false) }
    Text(
        text = "Sign in with your number",
        fontSize = 19.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = if (showHelp) "ⓘ How to get api_id / api_hash  ▴" else "ⓘ How to get api_id / api_hash  ▾",
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.SemiBold,
        color = accentColor(),
        modifier = Modifier.clickable { showHelp = !showHelp },
    )
    if (showHelp) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "my.telegram.org ↗",
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = accentColor(),
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable { uriHandler.openUri("https://my.telegram.org") },
        )
        listOf(
            "1. Tap the link above and sign in with your number.",
            "2. Open API development tools.",
            "3. Create an app (any name) if asked.",
            "4. Copy api_id and api_hash into the boxes below.",
            "5. Never share them in chat. Next time: number + code only.",
            "Stored encrypted on this phone (Android Keystore).",
        ).forEach { point ->
            Text(
                text = point,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = apiId,
        onValueChange = { apiId = it.filter(Char::isDigit) },
        label = { Text("api_id") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedTextField(
        value = apiHash,
        onValueChange = { apiHash = it.trim() },
        label = { Text("api_hash") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
    if (localError != null) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(text = localError.orEmpty(), color = ErrorRed)
    }
    Spacer(modifier = Modifier.height(14.dp))
    Button(
        onClick = {
            localError = if (viewModel.saveCredentials(apiId, apiHash)) {
                null
            } else {
                "Check the credentials. api_id must be a number and api_hash must be 32 hexadecimal characters."
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Save securely and continue")
    }
}

@Composable
private fun PhoneEntry(
    title: String,
    message: String,
    onSubmit: (String) -> Unit,
    onCancel: (() -> Unit)?,
) {
    val countries = listOf(
        CountryCode("Bangladesh", "+880", "1XXXXXXXXX"),
        CountryCode("India", "+91", "XXXXXXXXXX"),
        CountryCode("United Arab Emirates", "+971", "5XXXXXXXX"),
        CountryCode("Saudi Arabia", "+966", "5XXXXXXXX"),
        CountryCode("United Kingdom", "+44", "7XXXXXXXXX"),
        CountryCode("United States", "+1", "XXXXXXXXXX"),
    )
    var selectedCountry by remember { mutableStateOf(countries.first()) }
    var countryMenuExpanded by remember { mutableStateOf(false) }
    var localNumber by remember { mutableStateOf("") }

    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    BodyText(message)
    Spacer(modifier = Modifier.height(12.dp))
    Box(
        modifier = Modifier
            .width(54.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(accentColor()),
    )
    Spacer(modifier = Modifier.height(22.dp))
    Text(
        text = "Phone Number",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box {
            OutlinedButton(
                onClick = { countryMenuExpanded = true },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.height(58.dp),
            ) {
                Text("${selectedCountry.flagLabel}  ${selectedCountry.dialCode} ⌄")
            }
            DropdownMenu(
                expanded = countryMenuExpanded,
                onDismissRequest = { countryMenuExpanded = false },
            ) {
                countries.forEach { country ->
                    DropdownMenuItem(
                        text = { Text("${country.name}  ${country.dialCode}") },
                        onClick = {
                            selectedCountry = country
                            countryMenuExpanded = false
                        },
                    )
                }
            }
        }
        OutlinedTextField(
            value = localNumber,
            onValueChange = { value ->
                localNumber = value.filter { it.isDigit() || it == ' ' || it == '-' }
            },
            placeholder = { Text(selectedCountry.placeholder) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Use your dedicated test account for early testing.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(20.dp))
    PrimaryActionButton(
        text = "Continue  →",
        onClick = {
            val digits = localNumber.filter(Char::isDigit).trimStart('0')
            onSubmit(selectedCountry.dialCode + digits)
        },
    )
    if (onCancel != null) {
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Cancel")
        }
    }
}

private data class CountryCode(
    val name: String,
    val dialCode: String,
    val placeholder: String,
) {
    val flagLabel: String
        get() = when (dialCode) {
            "+880" -> "BD"
            "+91" -> "IN"
            "+971" -> "AE"
            "+966" -> "SA"
            "+44" -> "UK"
            "+1" -> "US"
            else -> ""
        }
}

@Composable
private fun SegmentButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.pressScale(0.97f).height(36.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) accentColor() else Color.Transparent,
            contentColor = if (selected) onAccentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
        Text(text = text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PrimaryActionButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.pressScale(0.98f)
            .fillMaxWidth()
            .height(58.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = accentColor(),
            contentColor = onAccentColor(),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CodeEntry(
    state: TelegramAuthState.WaitCode,
    onSubmit: (String) -> Unit,
    onResend: () -> Unit,
    onChangePhone: () -> Unit,
) {
    var code by remember(state.phoneNumber) { mutableStateOf("") }

    SectionTitle("Enter authentication code")
    BodyText("Telegram sent a code for ${maskPhone(state.phoneNumber)}.")
    if (state.codeLength != null) {
        Spacer(modifier = Modifier.height(6.dp))
        BodyText("Expected code length: ${state.codeLength} characters.")
    }
    Spacer(modifier = Modifier.height(18.dp))
    OutlinedTextField(
        value = code,
        onValueChange = { code = it.trim() },
        label = { Text("Authentication code") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(14.dp))
    Button(onClick = { onSubmit(code) }, modifier = Modifier.fillMaxWidth()) {
        Text("Verify code")
    }
    if (state.canResend) {
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(onClick = onResend, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (state.timeoutSeconds > 0) {
                    "Resend code (Telegram timeout: ${state.timeoutSeconds}s)"
                } else {
                    "Resend code"
                },
            )
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    TextButton(onClick = onChangePhone, modifier = Modifier.fillMaxWidth()) {
        Text("Use a different phone number")
    }
}

@Composable
private fun PasswordEntry(
    hint: String,
    onSubmit: (String) -> Unit,
    onChangePhone: () -> Unit,
) {
    var password by remember { mutableStateOf("") }

    SectionTitle("Two-step verification")
    BodyText("Telegram requires your two-step verification password for this account.")
    if (hint.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        BodyText("Password hint: $hint")
    }
    Spacer(modifier = Modifier.height(18.dp))
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Telegram password") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(14.dp))
    Button(onClick = { onSubmit(password) }, modifier = Modifier.fillMaxWidth()) {
        Text("Verify password")
    }
    Spacer(modifier = Modifier.height(6.dp))
    TextButton(onClick = onChangePhone, modifier = Modifier.fillMaxWidth()) {
        Text("Use a different phone number")
    }
}

@Composable
private fun OtherDeviceEntry(link: String, onChangePhone: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var copied by remember(link) { mutableStateOf(false) }

    SectionTitle("Confirm on another device")
    BodyText(
        "Telegram provided a confirmation link. Open it with an already signed-in Telegram app, " +
            "or copy it to another device.",
    )
    Spacer(modifier = Modifier.height(16.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = link,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Button(
        onClick = { uriHandler.openUri(link) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Open confirmation link")
    }
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedButton(
        onClick = {
            clipboard.setText(AnnotatedString(link))
            copied = true
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (copied) "Link copied" else "Copy confirmation link")
    }
    Spacer(modifier = Modifier.height(6.dp))
    TextButton(onClick = onChangePhone, modifier = Modifier.fillMaxWidth()) {
        Text("Use phone number instead")
    }
}

@Composable
private fun UnsupportedState(
    state: TelegramAuthState.Unsupported,
    onChangePhone: () -> Unit,
    onRestart: () -> Unit,
) {
    SectionTitle(state.title)
    BodyText(state.message)
    Spacer(modifier = Modifier.height(18.dp))
    if (state.canUsePhoneNumber) {
        Button(onClick = onChangePhone, modifier = Modifier.fillMaxWidth()) {
            Text("Use a different phone number")
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
    OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) {
        Text("Restart Telegram engine")
    }
}

@Composable
private fun ReadyState(
    state: TelegramAuthState.Ready,
    onLogout: () -> Unit,
) {
    SectionTitle("Telegram sign-in ready")
    val account = state.account
    if (account == null) {
        BodyText("Telegram accepted the sign-in. Loading account details…")
        Spacer(modifier = Modifier.height(16.dp))
        CircularProgressIndicator(color = accentColor())
    } else {
        BodyText("Signed in as ${account.displayName}.")
        if (!account.username.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            BodyText("Username: @${account.username}")
        }
        if (account.phoneNumber.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            BodyText("Phone: ${maskPhone(account.phoneNumber)}")
        }
        Spacer(modifier = Modifier.height(6.dp))
        BodyText("Telegram user ID: ${account.id}")
    }
    Spacer(modifier = Modifier.height(18.dp))
    BodyText(
        "Phase 2 stops here honestly: the private storage channel and file upload/download " +
            "are the next phase and are not connected yet.",
    )
    Spacer(modifier = Modifier.height(18.dp))
    var showLogoutConfirm by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { showLogoutConfirm = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Sign out")
    }
    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log out?") },
            text = { Text("Are you sure you want to log out?") },
            confirmButton = { Button(onClick = { showLogoutConfirm = false; onLogout() }) { Text("Yes") } },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text("No") } },
        )
    }
}

@Composable
private fun ClosedState(onRestart: () -> Unit) {
    SectionTitle("Telegram engine closed")
    BodyText("The local Telegram engine is closed. Restart it to continue sign-in.")
    Spacer(modifier = Modifier.height(14.dp))
    Button(onClick = onRestart, modifier = Modifier.fillMaxWidth()) {
        Text("Restart Telegram engine")
    }
}

@Composable
private fun ErrorCard(error: String, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(DesignTokens.errorSurface(LocalAppDark.current)),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = error,
                color = Color(DesignTokens.errorText(LocalAppDark.current)),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
private fun BodyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun maskPhone(phone: String): String {
    val digits = phone.filter(Char::isDigit)
    if (digits.length <= 5) return phone
    return "+" + digits.take(3) + "•••••" + digits.takeLast(2)
}


// ---- Phase 3 drive home ----

@Preview(showBackground = true, backgroundColor = 0xFF050B18)
@Composable
private fun AuthScreenPreview() {
    MaterialTheme(colorScheme = TeleDriveDarkScheme, typography = TeleDriveTypography) {
        Surface(color = Color(DesignTokens.DarkBg)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text("TG Drive", style = MaterialTheme.typography.headlineLarge)
                Spacer(modifier = Modifier.height(12.dp))
                Text(AppFoundation.PHASE_LABEL, color = AccentPurple)
            }
        }
    }
}
