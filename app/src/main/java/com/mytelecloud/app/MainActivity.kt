package com.mytelecloud.app

import android.app.Activity
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.graphics.BitmapFactory
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.view.View
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.foundation.ScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import com.mytelecloud.app.ui.theme.TeleSkyTheme

private val CloudGreen = Color(0xFF4388D8)

class MainActivity : FragmentActivity() {
    fun authenticateBiometric(onSuccess: () -> Unit, onFailure: (String) -> Unit = {}) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onFailure("A supported fingerprint or biometric is not available on this device.")
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onSuccess() }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { onFailure(errString.toString()) }
            })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("TeleSky")
            .setSubtitle("Confirm your identity")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }

    var sharedFileUris by mutableStateOf<List<Uri>>(emptyList())
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only read the shared files on a real launch. When Android re-creates the
        // activity (rotation, theme change) the same files must not be offered again.
        if (savedInstanceState == null) sharedFileUris = extractSharedFileUris(intent)
        setContent {
            var appearanceMode by remember { mutableStateOf(getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE).getString("appearance_mode", "System") ?: "System") }
            val darkTheme = when (appearanceMode) {
                "Dark" -> true
                "Light" -> false
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                window.navigationBarColor = if (darkTheme) android.graphics.Color.rgb(24, 33, 28) else android.graphics.Color.WHITE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val currentFlags = window.decorView.systemUiVisibility
                    window.decorView.systemUiVisibility = if (darkTheme) {
                        currentFlags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
                    } else {
                        currentFlags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
            }
            TeleSkyTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    TeleSkyHomeScreen(this, appearanceMode, sharedFileUris) { mode ->
                        appearanceMode = mode
                        getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                            .edit().putString("appearance_mode", mode).apply()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedFileUris = extractSharedFileUris(intent)
    }

    @Suppress("DEPRECATION")
    private fun extractSharedFileUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val received = linkedSetOf<Uri>()
        intent.clipData?.let { clip ->
            for (index in 0 until clip.itemCount) {
                clip.getItemAt(index).uri?.let(received::add)
            }
        }
        when (intent.action) {
            Intent.ACTION_SEND -> {
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let(received::add)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.forEach(received::add)
            }
        }
        return received.toList()
    }

    fun clearSharedFileUris() {
        sharedFileUris = emptyList()
        // Forget the SEND intent too, so a re-created activity does not read it again.
        setIntent(Intent(this, MainActivity::class.java))
    }
}

@Composable
private fun TeleSkyHomeScreen(
    activity: MainActivity,
    appearanceMode: String,
    sharedFileUris: List<Uri>,
    onAppearanceChange: (String) -> Unit
) {
    val context = activity.applicationContext
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        context.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
            .edit().putBoolean("transfer_notifications_granted", granted).apply()
    }
    var selectedTab by remember { mutableStateOf("Home") }
    var showExitDialog by remember { mutableStateOf(false) }
    var appUnlocked by remember { mutableStateOf(!AppSecurity.isPinEnabled(context)) }
    LaunchedEffect(appUnlocked) {
        if (appUnlocked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val alreadyAsked = context.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                .getBoolean("transfer_notifications_permission_asked", false)
            val permissionMissing = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
            if (permissionMissing && !alreadyAsked) {
                context.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                    .edit().putBoolean("transfer_notifications_permission_asked", true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    BackHandler(enabled = appUnlocked) {
        if (showExitDialog) showExitDialog = false
        else if (selectedTab != "Home") selectedTab = "Home"
        else showExitDialog = true
    }
    var lockPin by remember { mutableStateOf("") }
    var lockError by remember { mutableStateOf("") }
    val lockPinFocus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (AppSecurity.isPinEnabled(context)) {
                        AppSecurity.setBackgroundTimestamp(context, System.currentTimeMillis())
                    }
                }
                Lifecycle.Event.ON_START -> {
                    val backgroundAt = AppSecurity.getBackgroundTimestamp(context)
                    if (AppSecurity.isPinEnabled(context) && backgroundAt > 0L) {
                        val awayFor = System.currentTimeMillis() - backgroundAt
                        if (awayFor >= AppSecurity.getAutoLockTimeout(context)) {
                            appUnlocked = false
                            lockPin = ""
                            lockError = ""
                        }
                        AppSecurity.clearBackgroundTimestamp(context)
                    }
                }
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(appUnlocked) {
        if (!appUnlocked && AppSecurity.isBiometricEnabled(context)) {
            activity.authenticateBiometric(
                onSuccess = {
                    appUnlocked = true
                    lockPin = ""
                    lockError = ""
                    AppSecurity.clearBackgroundTimestamp(context)
                    AppSecurity.clearBackgroundTimestamp(context)
                },
                onFailure = { lockError = it }
            )
        }
    }

    LaunchedEffect(appUnlocked) {
        if (!appUnlocked) {
            try {
                lockPinFocus.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) { }
        }
    }
    var showTelegramLogin by remember { mutableStateOf(false) }
    var loginInput by remember { mutableStateOf("") }
    var selectedPhoneCountry by remember { mutableStateOf(CountryCodes.default) }
    var showCountryPicker by remember { mutableStateOf(false) }
    val telegramLoginFocus = remember { FocusRequester() }
    var showAllChannels by remember { mutableStateOf(false) }
    var channelSearchQuery by remember { mutableStateOf("") }
    var channelPickerDismissed by remember { mutableStateOf(false) }
    var uploadStatus by remember { mutableStateOf("") }
    var uploadProgress by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(uploadStatus) {
        val completedMessage = uploadStatus
        if (completedMessage.startsWith("All ") && completedMessage.contains("file(s) processed. Check Transfers for details.")) {
            delay(5_000)
            if (uploadStatus == completedMessage) uploadStatus = ""
        }
    }
    var showUploadOptions by remember { mutableStateOf(false) }
    var showIncomingShareDialog by remember { mutableStateOf(false) }
    var showWelcomeDialog by remember { mutableStateOf(false) }
    val authState by TelegramAuthManager.state.collectAsState()
    val profilePhotoPath by TelegramAuthManager.profilePhotoPath.collectAsState()
    val profilePhotoBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = profilePhotoPath) {
        value = if (profilePhotoPath.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(profilePhotoPath) }.getOrNull()
        }
    }
    val greetingClock by produceState(initialValue = System.currentTimeMillis()) {
        while (true) { delay(30_000L); value = System.currentTimeMillis() }
    }
    val greetingHour = LocalTime.ofInstant(java.time.Instant.ofEpochMilli(greetingClock), java.time.ZoneId.systemDefault()).hour
    val greeting = when (greetingHour) {
        in 5..11 -> "Good Morning"
        12 -> "Good Noon"
        in 13..16 -> "Good Afternoon"
        in 17..19 -> "Good Evening"
        else -> "Good Night"
    }
    val greetingEmoji = when (greetingHour) {
        in 5..11 -> "🌞"
        12 -> "☀️"
        in 13..16 -> "🌤️"
        in 17..19 -> "🌇"
        else -> "🌙"
    }
    LaunchedEffect(authState.stage) {
        if (authState.stage == "ready") {
            // The connection dialog is no longer needed once Telegram is connected.
            showTelegramLogin = false
        }
    }
    LaunchedEffect(authState.stage, authState.profileId) {
        if (authState.stage == "ready" && authState.profileId > 0L) {
            val welcomedId = context.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                .getLong("welcomed_telegram_user_id", 0L)
            showWelcomeDialog = welcomedId != authState.profileId
        }
    }
    var resendCountdown by remember { mutableStateOf(0) }
    LaunchedEffect(authState.stage, authState.resendAfterSeconds) {
        resendCountdown = authState.resendAfterSeconds.coerceAtLeast(0)
        while (resendCountdown > 0 && authState.stage == "code") {
            delay(1000)
            resendCountdown -= 1
        }
    }
    val telegramChannels by TelegramChannelManager.channels.collectAsState()
    val selectedStorageChannel by TelegramChannelManager.selectedChannel.collectAsState()
    val sharedFileSummaries = remember(sharedFileUris) {
        sharedFileUris.map { uri ->
            val displayName = context.contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0) cursor.getString(nameIndex) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Shared file"
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            val rawCategory = classifyCloudFile(displayName, mimeType)
            val category = when (rawCategory) {
                "Audio" -> "Audios"
                "Other files" -> "Others"
                else -> rawCategory
            }
            "$displayName • $category"
        }
    }
    LaunchedEffect(sharedFileUris, appUnlocked, authState.stage, selectedStorageChannel?.chatId) {
        showIncomingShareDialog = sharedFileUris.isNotEmpty() &&
            appUnlocked && authState.stage == "ready" && selectedStorageChannel != null
    }
    var homeRefreshing by remember { mutableStateOf(false) }
    val homeScrollState = rememberScrollState()
    fun refreshEntireApp(full: Boolean = false) {
        if (authState.stage != "ready") return
        homeRefreshing = true
        TelegramAuthManager.refreshAccountInfo()
        TelegramChannelManager.refresh()
        selectedStorageChannel?.let { TelegramAuthManager.loadStorageFiles(it.chatId, forceFullReconcile = full) }
        Handler(Looper.getMainLooper()).postDelayed({ homeRefreshing = false }, 1800L)
    }
    val cloudFiles by TelegramAuthManager.cloudFiles.collectAsState()
    val cloudFilesMessage by TelegramAuthManager.filesMessage.collectAsState()
    var selectedFilesCategory by remember { mutableStateOf("All") }
    LaunchedEffect(appUnlocked) {
        if (appUnlocked) {
            // Restore the saved channel first, then let TDLib restore the existing
            // Telegram session automatically when the app starts or is reopened.
            TelegramChannelManager.loadSavedSelection(context)
            TelegramAuthManager.initialize(context)
        }
    }
    LaunchedEffect(selectedStorageChannel?.chatId) {
        // Before Telegram is signed in this request always fails; the auth manager
        // loads the library by itself the moment the account is ready.
        if (TelegramAuthManager.state.value.stage == "ready") {
            selectedStorageChannel?.let { TelegramAuthManager.loadStorageFiles(it.chatId) }
        }
    }
    var showOnboarding by remember { mutableStateOf(false) }
    var onboardingChecked by remember { mutableStateOf(false) }
    LaunchedEffect(authState.stage) {
        if (authState.stage == "ready") {
            // Refresh account and channel metadata after TDLib restores the saved session.
            TelegramAuthManager.refreshAccountInfo()
            TelegramChannelManager.refresh()
            if (!onboardingChecked) {
                onboardingChecked = true
                showOnboarding = OnboardingManager.shouldShow(context, selectedStorageChannel != null)
            }
        }
        loginInput = ""
        if (showTelegramLogin && authState.stage in listOf("phone", "code", "password")) {
            delay(250)
            try {
                telegramLoginFocus.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) { }
        }
    }
    LaunchedEffect(showTelegramLogin) {
        if (showTelegramLogin && authState.stage in listOf("phone", "code", "password")) {
            delay(300)
            try {
                telegramLoginFocus.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) { }
        }
    }

    if (!appUnlocked) {
        Column(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Cloud, contentDescription = null, tint = CloudGreen, modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(18.dp))
            Text("TeleSky is locked", color = MaterialTheme.colorScheme.onSurface, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Enter your PIN to continue.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = lockPin,
                onValueChange = { lockPin = it.filter(Char::isDigit).take(8); lockError = "" },
                label = { Text("4–8 digit PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.focusRequester(lockPinFocus)
            )
            if (lockError.isNotBlank()) Text(lockError, color = Color(0xFFB3261E), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                if (AppSecurity.verifyPin(context, lockPin)) {
                    appUnlocked = true
                    lockPin = ""
                    lockError = ""
                } else lockError = "Incorrect PIN. Please try again."
            }, modifier = Modifier.fillMaxWidth()) { Text("Unlock") }
            if (AppSecurity.isBiometricEnabled(context)) {
                TextButton(onClick = {
                    activity.authenticateBiometric(
                        onSuccess = {
                            appUnlocked = true
                            lockPin = ""
                            AppSecurity.clearBackgroundTimestamp(context)
                        },
                        onFailure = { lockError = it }
                    )
                }) { Text("Unlock with fingerprint") }
            }
        }
        return
    }

    fun uploadSelectedUris(uris: List<Uri>) {
        val storageChannel = selectedStorageChannel
        if (storageChannel == null) { uploadStatus = "Select a storage option first."; return }
        if (uris.isEmpty()) return

        uploadStatus = "Queued ${uris.size} file(s)…"
        uploadProgress = 0

        fun processUpload(index: Int) {
            if (index >= uris.size) {
                uploadProgress = null
                uploadStatus = "All ${uris.size} file(s) processed. Check Transfers for details."
                return
            }

            uploadStatus = "Preparing ${index + 1}/${uris.size}…"
            uploadProgress = 0
            val uri = uris[index]
            Thread {
                var localFile: File? = null
                var uniqueDirectory: File? = null
                try {
                    val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && nameIndex >= 0) cursor.getString(nameIndex) else null
                    } ?: "upload_${System.currentTimeMillis()}"
                    val safeName = File(displayName).name.take(120).ifBlank { "upload_file" }
                    uniqueDirectory = File(context.cacheDir, "pending_uploads/item_${System.currentTimeMillis()}_$index").apply { mkdirs() }
                    localFile = File(uniqueDirectory, safeName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        localFile!!.outputStream().use { output -> input.copyTo(output) }
                    } ?: throw IllegalStateException("Could not read selected file.")

                    Handler(Looper.getMainLooper()).post {
                        uploadStatus = "Uploading ${index + 1}/${uris.size}: $safeName"
                        uploadProgress = 0
                        val cleanedUp = java.util.concurrent.atomic.AtomicBoolean(false)
                        val queueAdvanced = java.util.concurrent.atomic.AtomicBoolean(false)
                        fun cleanupCurrent() {
                            if (!cleanedUp.compareAndSet(false, true)) return
                            localFile?.delete()
                            uniqueDirectory?.delete()
                        }
                        fun advanceQueue(message: String) {
                            if (!queueAdvanced.compareAndSet(false, true)) return
                            uploadStatus = message
                            uploadProgress = null
                            processUpload(index + 1)
                        }
                        TelegramAuthManager.sendDocument(
                            storageChannel.chatId,
                            localFile!!.absolutePath,
                            safeName,
                            onProgress = { percent ->
                                Handler(Looper.getMainLooper()).post {
                                    if (percent >= 100) {
                                        cleanupCurrent()
                                    } else if (!queueAdvanced.get()) {
                                        uploadProgress = percent.coerceIn(0, 99)
                                    }
                                }
                            },
                            onResult = { result ->
                                Handler(Looper.getMainLooper()).post {
                                    when (result) {
                                        is org.drinkless.tdlib.TdApi.Message -> {
                                            // TDLib has accepted this message; let the next queued
                                            // file start while this file finishes in the background.
                                            advanceQueue("Queued upload accepted: ${index + 1}/${uris.size}")
                                        }
                                        is org.drinkless.tdlib.TdApi.Error -> {
                                            cleanupCurrent()
                                            advanceQueue("Failed: $safeName — ${result.message}")
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                        )
                    }
                } catch (error: Exception) {
                    Handler(Looper.getMainLooper()).post {
                        localFile?.delete()
                        uniqueDirectory?.delete()
                        uploadStatus = "Could not prepare ${File(uris[index].lastPathSegment ?: "file").name}: ${error.message ?: "Unknown error"}"
                        processUpload(index + 1)
                    }
                }
            }.start()
        }

        processUpload(0)
    }

    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> uploadSelectedUris(uris) }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { uris -> uploadSelectedUris(uris) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            BottomNavigationBar(
                selectedTab = selectedTab,
                onSelect = { selectedTab = it }
            )
        }
    ) { innerPadding ->
        if (selectedTab == "Settings") {
            SecuritySettingsScreen(context, activity, appearanceMode, onAppearanceChange) { showOnboarding = true }
        } else if (selectedTab == "Files") {
            FilesBrowserScreen(selectedStorageChannel, selectedFilesCategory, onCategoryChange = { selectedFilesCategory = it }, onRefresh = { refreshEntireApp() })
        } else if (selectedTab == "Transfers") {
            TransfersPlaceholderScreen()
        } else if (selectedTab == "Overview") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 18.dp,
                        bottom = 24.dp
                    )
            ) {
                Text("Overview", color = MaterialTheme.colorScheme.onSurface, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                            val totalLibraryBytes = cloudFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                            val overviewCategories = listOf(
                                Triple("Photos", Color(0xFF4388D8), cloudFiles.filter { it.type == "Photos" }),
                                Triple("Videos", Color(0xFF9362C8), cloudFiles.filter { it.type == "Videos" }),
                                Triple("Audio", Color(0xFF16C784), cloudFiles.filter { it.type == "Audio" }),
                                Triple("Documents", Color(0xFFFFA51F), cloudFiles.filter { it.type == "Documents" }),
                                Triple("Archives", Color(0xFF16C7C5), cloudFiles.filter { it.type == "Archives" }),
                                Triple("Other files", Color(0xFF8A9AA8), cloudFiles.filter { it.type == "Other files" })
                            )
                            // Hero card: a donut ring breakdown of storage by category, with a legend.
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val strokePx = 15.dp.toPx()
                                            val diameter = size.minDimension - strokePx
                                            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                                            val arcSize = Size(diameter, diameter)
                                            var startAngle = -90f
                                            if (totalLibraryBytes > 0L) {
                                                overviewCategories.forEach { (_, color, items) ->
                                                    val bytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                                                    val sweep = 360f * (bytes.toFloat() / totalLibraryBytes.toFloat())
                                                    if (sweep > 0.5f) {
                                                        drawArc(
                                                            color = color,
                                                            startAngle = startAngle,
                                                            sweepAngle = sweep,
                                                            useCenter = false,
                                                            topLeft = topLeft,
                                                            size = arcSize,
                                                            style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                                                        )
                                                        startAngle += sweep
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(18.dp))
                                    Column {
                                        Text(
                                            if (totalLibraryBytes > 0L) formatCloudFileSize(totalLibraryBytes) else "—",
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "used across ${cloudFiles.size} files",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        overviewCategories.filter { (_, _, items) -> items.isNotEmpty() }.take(3).forEach { (label, color, items) ->
                                            val bytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                                Box(modifier = Modifier.size(7.dp).background(color, CircleShape))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "$label ${formatCloudFileSize(bytes)}",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            // Category grid — same six categories as the Files dashboard, tap any to jump straight to it.
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                overviewCategories.take(3).forEach { (label, color, items) ->
                                    OverviewCategoryCard(label, color, items.size, Modifier.weight(1f)) {
                                        selectedFilesCategory = label; selectedTab = "Files"
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                overviewCategories.drop(3).forEach { (label, color, items) ->
                                    OverviewCategoryCard(label, color, items.size, Modifier.weight(1f)) {
                                        selectedFilesCategory = label; selectedTab = "Files"
                                    }
                                }
                            }
                            val monthlyAdd = remember(cloudFiles) {
                                cloudFiles.groupBy { storageMonthKey(it.dateSeconds) }
                                    .mapValues { (_, items) -> items.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
                            }
                            val growthPoints = remember(monthlyAdd) { buildStorageGrowthPoints(monthlyAdd) }
                            if (growthPoints.size >= 2) {
                                Spacer(Modifier.height(18.dp))
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(Modifier.padding(20.dp)) {
                                        Text("STORAGE GROWTH", color = CloudGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                        Spacer(Modifier.height(4.dp))
                                        Text("How much you uploaded, month by month.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                        Spacer(Modifier.height(18.dp))
                                        val maxBytes = growthPoints.maxOf { it.second }.coerceAtLeast(1L)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().height(130.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            growthPoints.forEach { (_, bytes) ->
                                                val fraction = (bytes.toFloat() / maxBytes.toFloat()).coerceIn(if (bytes > 0L) 0.04f else 0f, 1f)
                                                Column(
                                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Bottom
                                                ) {
                                                    Text(
                                                        if (bytes > 0L) formatCloudFileSize(bytes) else "—",
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontSize = 9.5.sp,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                    Spacer(Modifier.height(4.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .fillMaxHeight(fraction)
                                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                            .background(CloudGreen)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            growthPoints.forEach { (monthKey, _) ->
                                                Text(
                                                    storageMonthLabel(monthKey),
                                                    modifier = Modifier.weight(1f),
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 10.5.sp
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        Text(
                                            "Total in these months: ${formatCloudFileSize(growthPoints.sumOf { it.second })}",
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
            }
        } else Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Color(0xFF2456D6), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Cloud,
                        contentDescription = "TeleSky",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(start = 14.dp)
                ) {
                    Text("TELESKY", color = CloudGreen, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(2.dp))
                    Text("Personal cloud drive", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (profilePhotoBitmap != null) {
                        Image(
                            bitmap = profilePhotoBitmap!!.asImageBitmap(),
                            contentDescription = "Telegram profile photo",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = authState.profileName.firstOrNull()?.uppercase() ?: "T",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }
            }


            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(homeScrollState)
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
            ) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier.height(29.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(greetingEmoji, fontSize = 27.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "$greeting, ${authState.profileName.ifBlank { "there" }}!",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 23.sp,
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = "Your files, All in one place.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.2.sp,
                        lineHeight = 20.7.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2456D6))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            "CLOUD STORAGE",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Ready for your files",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Connect your Telegram channel to start building your library.",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    if (authState.stage == "ready") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("Connected", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        if (authState.profileName.isNotBlank()) {
                                            Text(authState.profileName, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = {
                                    if (selectedStorageChannel == null) uploadStatus = "Choose a storage option first."
                                    else showUploadOptions = !showUploadOptions
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = CloudGreen),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f).height(50.dp)
                            ) {
                                Text("Upload files", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(6.dp))
                                Text("↑", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                showTelegramLogin = true
                                TelegramAuthManager.initialize(context)
                            },
                            enabled = authState.stage != "connecting",
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = CloudGreen,
                                disabledContainerColor = Color.White.copy(alpha = 0.65f),
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth(0.78f).height(50.dp)
                        ) {
                            Text("Connect Telegram", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(12.dp))
                            Text("→", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (authState.stage == "ready" && selectedStorageChannel != null && showUploadOptions) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = {
                                galleryLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                showUploadOptions = false
                            }) { Text("Gallery", color = Color.White) }
                            TextButton(onClick = {
                                uploadLauncher.launch(arrayOf("*/*"))
                                showUploadOptions = false
                            }) { Text("File Manager", color = Color.White) }
                        }
                    }
                    if (uploadStatus.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(uploadStatus, color = Color.White, fontSize = 12.sp, lineHeight = 17.sp)
                        if (uploadProgress != null) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (uploadProgress ?: 0) / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.28f)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${uploadProgress}% uploaded",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Telegram storage", color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (homeRefreshing) "Refreshing…" else "Refresh",
                        color = CloudGreen,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(enabled = !homeRefreshing) { refreshEntireApp(full = true) }
                    )
                }

                Spacer(Modifier.height(10.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        if (authState.stage != "ready") {
                            Text("Connect Telegram to load your channels.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        } else if (telegramChannels.isEmpty()) {
                            Text(
                                "No storage options found yet. Tap Refresh after Telegram connects.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )
                        } else {
                            // Keep channel selection closed after Telegram connects.
                            // The user opens it explicitly with Choose or Change.
                            val channelPickerOpen = showAllChannels
                            val channelsToShow = if (channelPickerOpen) {
                                telegramChannels.filter { it.title.contains(channelSearchQuery.trim(), ignoreCase = true) }
                            } else {
                                telegramChannels.filter { it.chatId == selectedStorageChannel?.chatId }
                            }
                            if (channelPickerOpen) {
                                CreateChannelRow(onCreated = { channel ->
                                    TelegramChannelManager.selectChannel(context, channel)
                                    showAllChannels = false
                                    channelPickerDismissed = false
                                    channelSearchQuery = ""
                                })
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = channelSearchQuery,
                                        onValueChange = { channelSearchQuery = it },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        placeholder = { Text("Search channel or Saved Messages...") },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search storage options") }
                                    )
                                    TextButton(
                                        onClick = {
                                            showAllChannels = false
                                            channelPickerDismissed = true
                                            channelSearchQuery = ""
                                        }
                                    ) { Text("Cancel") }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (selectedStorageChannel == null) "No storage channel selected yet." else "Storage: ${selectedStorageChannel?.title.orEmpty()}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            showAllChannels = true
                                            channelPickerDismissed = false
                                            channelSearchQuery = ""
                                        },
                                        modifier = Modifier.height(32.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) { Text(if (selectedStorageChannel == null) "Choose" else "Change") }
                                }
                            }
                            if (channelPickerOpen && channelsToShow.isEmpty()) {
                                Text(
                                    if (channelSearchQuery.isBlank()) "No storage options found." else "No matching storage options found.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                            channelsToShow.forEach { channel ->
                                val isSelected = selectedStorageChannel?.chatId == channel.chatId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Cloud, contentDescription = null, tint = CloudGreen)
                                    Text(
                                        if (channel.isSavedMessages) "Saved Messages • Personal" else channel.title,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f).padding(start = 10.dp)
                                    )
                                    if (channelPickerOpen) {
                                        TextButton(
                                            onClick = {
                                                TelegramChannelManager.selectChannel(context, channel)
                                                showAllChannels = false
                                                channelPickerDismissed = false
                                                channelSearchQuery = ""
                                            },
                                            modifier = Modifier.height(32.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            enabled = !isSelected
                                        ) {
                                            Text(if (isSelected) "Selected" else "Use for storage")
                                        }
                                    } else {
                                        Text("Selected", color = CloudGreen, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Your library",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "View all",
                    color = CloudGreen,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { selectedTab = "Files" }
                )
            }

            Spacer(Modifier.height(8.dp))

            val photoCount = cloudFiles.count { it.type == "Photos" }
            val videoCount = cloudFiles.count { it.type == "Videos" }
            val audioCount = cloudFiles.count { it.type == "Audio" }
            val documentCount = cloudFiles.count { it.type == "Documents" }
            val archiveCount = cloudFiles.count { it.type == "Archives" }
            val otherCount = cloudFiles.count { it.type == "Other files" }
            val totalCount = cloudFiles.size
            val isSyncing = cloudFilesMessage.contains("Checking", true) ||
                cloudFilesMessage.contains("Syncing", true) ||
                cloudFilesMessage.contains("Updating", true) ||
                cloudFilesMessage.contains("First sync", true)

            Text(
                text = if (isSyncing) cloudFilesMessage else
                    "Sync complete  •  Total $totalCount",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
            if (isSyncing) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = CloudGreen
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryGridCard("Photos", photoCount, Icons.Default.Image, Color(0xFF4388D8), Modifier.weight(1f)) { selectedFilesCategory = "Photos"; selectedTab = "Files" }
                LibraryGridCard("Videos", videoCount, Icons.Default.VideoLibrary, Color(0xFF9362C8), Modifier.weight(1f)) { selectedFilesCategory = "Videos"; selectedTab = "Files" }
                LibraryGridCard("Audios", audioCount, Icons.Default.MusicNote, Color(0xFF16C784), Modifier.weight(1f)) { selectedFilesCategory = "Audio"; selectedTab = "Files" }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryGridCard("Documents", documentCount, Icons.Default.Description, Color(0xFFFFA51F), Modifier.weight(1f)) { selectedFilesCategory = "Documents"; selectedTab = "Files" }
                LibraryGridCard("Archives", archiveCount, Icons.Default.Archive, Color(0xFF16C7C5), Modifier.weight(1f)) { selectedFilesCategory = "Archives"; selectedTab = "Files" }
                LibraryGridCard("Others", otherCount, Icons.Default.InsertDriveFile, Color(0xFF8A9AA8), Modifier.weight(1f)) { selectedFilesCategory = "Other files"; selectedTab = "Files" }
            }
            Spacer(Modifier.height(12.dp))


            }
        }
    }

    TeleSkyUpdatePopup()

    if (showOnboarding) {
        OnboardingOverlay(onFinished = { showOnboarding = false })
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Exit TeleSky?") },
            text = {
                Column {
                    Text("Are you sure you want to exit the app?")
                    Spacer(Modifier.height(14.dp))
                    Text("©2026 Sujit Saha, All rights reserved.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showExitDialog = false; activity.finish() }) { Text("Yes") } },
            dismissButton = { TextButton(onClick = { showExitDialog = false }) { Text("No") } }
        )
    }

    if (showWelcomeDialog && authState.stage == "ready" && authState.profileId > 0L) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Welcome to TeleSky", fontWeight = FontWeight.Bold) },
            text = { Text("Hello ${authState.profileName.ifBlank { "there" }}, Welcome to TeleSky") },
            confirmButton = {
                TextButton(onClick = {
                    context.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                        .edit().putLong("welcomed_telegram_user_id", authState.profileId).apply()
                    showWelcomeDialog = false
                }) { Text("OK") }
            }
        )
    }

    if (showTelegramLogin) {
        val needsInput = authState.stage == "phone" || authState.stage == "code" || authState.stage == "password"
        AlertDialog(
            onDismissRequest = { showTelegramLogin = false },
            title = { Text("Connect Telegram", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(authState.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (authState.stage == "code") {
                        if (authState.deliveryHint.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(authState.deliveryHint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                        if (authState.resendAfterSeconds > 0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (resendCountdown > 0) "Telegram's wait time: ${resendCountdown}s remaining."
                                else "Telegram's wait time has ended.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        } else {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Telegram did not provide a resend countdown for this request.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        if (authState.nextDeliveryHint.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Next available method:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(authState.nextDeliveryHint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                enabled = resendCountdown <= 0,
                                onClick = { TelegramAuthManager.resendAuthenticationCode() }
                            ) {
                                Text(if (resendCountdown > 0) "Request next method in ${resendCountdown}s" else "Request next code method")
                            }
                        }
                    }
                    if (authState.stage == "password" && authState.passwordHint.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Password hint: ${authState.passwordHint}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (authState.stage == "qr" && authState.qrLoginLink.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        val qrBitmap = remember(authState.qrLoginLink) { generateQrCodeBitmap(authState.qrLoginLink, 640) }
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Telegram login QR code",
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            )
                        } else {
                            CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                        }
                    }
                    if (authState.stage == "phone") {
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = { TelegramAuthManager.requestQrCodeLogin() }) {
                            Text("Login with QR code instead")
                        }
                    }
                    if (needsInput && authState.stage == "phone") {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { showCountryPicker = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text("${selectedPhoneCountry.flag} ${selectedPhoneCountry.dialCode}")
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedTextField(
                                value = loginInput,
                                onValueChange = { input -> loginInput = input.filter { it.isDigit() } },
                                singleLine = true,
                                label = { Text("Phone number") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1f).focusRequester(telegramLoginFocus)
                            )
                        }
                    } else if (needsInput) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = loginInput,
                            onValueChange = { loginInput = it },
                            singleLine = true,
                            label = {
                                Text(
                                    when (authState.stage) {
                                        "code" -> "Telegram verification code"
                                        else -> "2-Step Verification password"
                                    }
                                )
                            },
                            visualTransformation = if (authState.stage == "password") PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = when (authState.stage) {
                                    "code" -> KeyboardType.Number
                                    else -> KeyboardType.Password
                                }
                            ),
                            modifier = Modifier.focusRequester(telegramLoginFocus)
                        )
                    }
                    if (authState.stage == "ready") {
                        Spacer(Modifier.height(8.dp))
                        Text("Your Telegram account is now connected.", color = CloudGreen, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = needsInput && loginInput.isNotBlank(),
                    onClick = {
                        when (authState.stage) {
                            "phone" -> TelegramAuthManager.submitPhone(selectedPhoneCountry.dialCode + loginInput)
                            "code" -> TelegramAuthManager.submitCode(loginInput)
                            "password" -> TelegramAuthManager.submitPassword(loginInput)
                        }
                    }
                ) {
                    Text(when (authState.stage) {
                        "phone" -> "Send code"
                        "code" -> "Verify code"
                        "password" -> "Verify password"
                        "qr" -> "Waiting for scan…"
                        else -> "Please wait"
                    })
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (authState.stage == "code" || authState.stage == "password" || authState.stage == "qr") {
                        loginInput = ""
                        TelegramAuthManager.cancelPendingLogin()
                    } else {
                        showTelegramLogin = false
                    }
                }) {
                    Text(
                        when (authState.stage) {
                            "ready" -> "Done"
                            "code", "password" -> "Back"
                            "qr" -> "Use phone number"
                            else -> "Close"
                        }
                    )
                }
            }
        )
    }

    if (showCountryPicker) {
        var countrySearch by remember { mutableStateOf("") }
        val filteredCountries = remember(countrySearch) {
            if (countrySearch.isBlank()) CountryCodes.all
            else CountryCodes.all.filter {
                it.name.contains(countrySearch, ignoreCase = true) || it.dialCode.contains(countrySearch)
            }
        }
        AlertDialog(
            onDismissRequest = { showCountryPicker = false },
            title = { Text("Select country", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 420.dp)) {
                    OutlinedTextField(
                        value = countrySearch,
                        onValueChange = { countrySearch = it },
                        singleLine = true,
                        label = { Text("Search country") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn {
                        items(filteredCountries) { country ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPhoneCountry = country
                                        showCountryPicker = false
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(country.flag, fontSize = 18.sp)
                                Spacer(Modifier.width(10.dp))
                                Text(country.name, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                                Text(country.dialCode, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryPicker = false }) { Text("Close") }
            }
        )
    }

    if (showIncomingShareDialog) {
        val extraCount = (sharedFileSummaries.size - 8).coerceAtLeast(0)
        val fileList = sharedFileSummaries.take(8).joinToString("\n") +
            if (extraCount > 0) "\n…and $extraCount more file(s)" else ""
        AlertDialog(
            onDismissRequest = {
                showIncomingShareDialog = false
                activity.clearSharedFileUris()
            },
            title = { Text("Upload to TeleSky?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${sharedFileUris.size} file(s) received from another app.")
                    Text(fileList, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Text("Files will be uploaded to ${selectedStorageChannel?.title ?: "your selected storage"}.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val urisToUpload = sharedFileUris
                    showIncomingShareDialog = false
                    activity.clearSharedFileUris()
                    uploadSelectedUris(urisToUpload)
                }) {
                    Text("Upload files")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showIncomingShareDialog = false
                    activity.clearSharedFileUris()
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}


@Composable
private fun SettingsGroupLabel(text: String) {
    Spacer(Modifier.height(18.dp))
    Text(text, color = CloudGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
}

@Composable
private fun SettingsGroupBox(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) { Column(content = content) }
}

@Composable
private fun SettingsMenuRow(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(38.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 18.sp) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 22.sp)
    }
}

@Composable
private fun SecuritySettingsScreen(context: Context, activity: MainActivity, appearanceMode: String, onAppearanceChange: (String) -> Unit, onShowGuide: () -> Unit) {
    var pinEnabled by remember { mutableStateOf(AppSecurity.isPinEnabled(context)) }
    var biometricEnabled by remember { mutableStateOf(AppSecurity.isBiometricEnabled(context)) }
    var showPinDialog by remember { mutableStateOf(false) }
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var showAccountSignOutDialog by remember { mutableStateOf(false) }
    var autoLockTimeout by remember { mutableStateOf(AppSecurity.getAutoLockTimeout(context)) }
    var backupMessage by remember { mutableStateOf("") }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var page by remember { mutableStateOf("") }
    BackHandler(enabled = page.isNotEmpty()) { page = "" }
    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            backupMessage = try {
                AppDataBackupManager.export(context, uri)
            } catch (error: Exception) {
                "Backup failed: ${error.message ?: "Unknown error"}"
            }
        }
    }
    val backupRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> restoreUri = uri }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp,
                end = 20.dp,
                bottom = 120.dp
            )
    ) {
        if (page.isEmpty()) {
            Text("Settings", color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Your cloud, your rules.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            SettingsGroupLabel("BACKUP")
            SettingsGroupBox {
                val backupOn = AutoBackup.enabled(context)
                SettingsMenuRow("📤", "Auto Backup", if (backupOn) "On • " + AutoBackup.status(context).ifBlank { "Waiting for new photos" } else "Off") { page = "backup" }
                SettingsMenuRow("💾", "Backup & Restore", "Save or restore your file index") { page = "restore" }
            }
            SettingsGroupLabel("SECURITY")
            SettingsGroupBox {
                SettingsMenuRow("🔒", "PIN, Biometric & Auto Lock",
                    (if (pinEnabled) "PIN on" else "PIN off") + " • " + (if (biometricEnabled) "Biometric on" else "Biometric off")) { page = "security" }
            }
            SettingsGroupLabel("APP")
            SettingsGroupBox {
                SettingsMenuRow("🎨", "Appearance", when (appearanceMode) { "System" -> "System default"; else -> "$appearanceMode mode" }) { page = "appearance" }
                SettingsMenuRow("🔄", "App Updates", "TeleSky ${BuildConfig.VERSION_NAME}") { page = "updates" }
                SettingsMenuRow("🧭", "Getting Started Guide", "See the welcome steps again") { onShowGuide() }
                SettingsMenuRow("💬", "Help & Feedback", "Report a problem or send an idea") { page = "feedback" }
            }
            SettingsGroupLabel("ACCOUNT")
            SettingsGroupBox {
                SettingsMenuRow("👤", "Telegram Account", "Switch to another account") { page = "account" }
            }
        } else {
            Text(
                "‹ Settings", color = CloudGreen, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { page = "" }.padding(vertical = 6.dp, horizontal = 2.dp)
            )
            Spacer(Modifier.height(10.dp))
        }
        if (page == "appearance") Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("APPEARANCE", color = CloudGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Text("Choose how TeleSky looks.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                listOf("Light", "Dark", "System").forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onAppearanceChange(mode) }.padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.RadioButton(selected = appearanceMode == mode, onClick = { onAppearanceChange(mode) })
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(when (mode) { "System" -> "System default"; else -> "$mode mode" }, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                            if (mode == "System") Text("Follows your phone's current theme.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (page == "updates") TeleSkyUpdaterCard()
        if (page == "feedback") FeedbackCard()
        if (page == "backup") AutoBackupCard()
        if (page == "account") Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("TELEGRAM ACCOUNT", color = CloudGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Text("Sign out from this Telegram account and connect another one.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { showAccountSignOutDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Switch Telegram Account")
                }
            }
        }
        if (page == "restore") Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("BACKUP & RESTORE", color = CloudGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Back up your file index, selected channel, app preferences and transfer history. Telegram sign-in credentials and PIN secrets are never included.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { backupExportLauncher.launch("TeleSky-Backup.json") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Create Backup") }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { backupRestoreLauncher.launch(arrayOf("application/json", "text/json", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                ) { Text("Restore Backup") }
                if (backupMessage.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(backupMessage, color = CloudGreen, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        }
        if (page == "security") Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("SECURITY", color = CloudGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(16.dp))
                Text(if (pinEnabled) "PIN lock is enabled" else "PIN lock is disabled", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(5.dp))
                Text("A 4–8 digit PIN is required when opening the app. Your PIN is stored as a salted password hash.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { showPinDialog = true; oldPin = ""; newPin = ""; pinError = "" }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (pinEnabled) "Change PIN" else "Set up PIN")
                }
                Spacer(Modifier.height(18.dp))
                Text(if (biometricEnabled) "Biometric unlock is enabled" else "Biometric unlock is disabled", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(5.dp))
                Text("Use your phone's supported fingerprint or strong biometric authentication. PIN remains as a fallback.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Spacer(Modifier.height(22.dp))
                Text("AUTO LOCK", color = CloudGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text("Lock the app after it stays in the background for:", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                val timeoutOptions = listOf(
                    10_000L to "10 sec",
                    30_000L to "30 sec",
                    60_000L to "1 min",
                    15 * 60_000L to "15 min",
                    30 * 60_000L to "30 min",
                    60 * 60_000L to "1 hour"
                )
                timeoutOptions.chunked(3).forEach { optionRow ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        optionRow.forEach { (duration, label) ->
                            Button(
                                onClick = {
                                    autoLockTimeout = duration
                                    AppSecurity.setAutoLockTimeout(context, duration)
                                    message = "Auto Lock set to $label."
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (autoLockTimeout == duration) CloudGreen else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (autoLockTimeout == duration) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            ) { Text(label, fontSize = 12.sp) }
                        }
                        repeat(3 - optionRow.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    if (!pinEnabled) {
                        message = "Set a PIN first to keep a secure fallback."
                    } else if (biometricEnabled) {
                        AppSecurity.setBiometricEnabled(context, false)
                        biometricEnabled = false
                        message = "Biometric unlock disabled."
                    } else {
                        activity.authenticateBiometric(
                            onSuccess = {
                                AppSecurity.setBiometricEnabled(context, true)
                                biometricEnabled = true
                                message = "Biometric unlock enabled."
                            },
                            onFailure = { message = it }
                        )
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (biometricEnabled) "Disable biometric unlock" else "Enable biometric unlock")
                }
                if (message.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(message, color = CloudGreen, fontSize = 13.sp)
                }
            }
        }
    }

    if (restoreUri != null) {
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Restore app backup?") },
            text = { Text("This will replace the backed-up app preferences, file index and transfer history. Telegram sign-in credentials and PIN secrets will remain untouched. Continue only with a backup you trust.") },
            confirmButton = {
                TextButton(onClick = {
                    val selectedUri = restoreUri
                    restoreUri = null
                    if (selectedUri != null) {
                        backupMessage = try {
                            val result = AppDataBackupManager.restore(context, selectedUri)
                            TelegramChannelManager.loadSavedSelection(context)
                            TelegramChannelManager.refresh()
                            TelegramChannelManager.selectedChannel.value?.let { channel ->
                                if (TelegramAuthManager.state.value.stage == "ready") {
                                    TelegramAuthManager.loadStorageFiles(channel.chatId)
                                }
                            }
                            result
                        } catch (error: Exception) {
                            "Restore failed: ${error.message ?: "Unknown error"}"
                        }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text("Cancel") } }
        )
    }

    if (showAccountSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showAccountSignOutDialog = false },
            title = { Text("Switch Telegram account?") },
            text = { Text("Your current Telegram account will be signed out. You can then sign in with another account. Your files already stored in the private channel will remain in Telegram.") },
            confirmButton = {
                TextButton(onClick = {
                    showAccountSignOutDialog = false
                    TelegramChannelManager.clearSelection(context)
                    TelegramAuthManager.signOut()
                    message = "Signed out. Enter the next Telegram account details on the connection screen."
                }) { Text("Sign Out") }
            },
            dismissButton = { TextButton(onClick = { showAccountSignOutDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPinDialog) {
        val pinDialogFocus = remember { FocusRequester() }
        val pinDialogKeyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(showPinDialog) {
            if (showPinDialog) {
                try {
                    pinDialogFocus.requestFocus()
                    pinDialogKeyboard?.show()
                } catch (_: Exception) { }
            }
        }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (pinEnabled) "Change security PIN" else "Create security PIN") },
            text = {
                Column {
                    if (pinEnabled) {
                        OutlinedTextField(
                            value = oldPin,
                            onValueChange = { oldPin = it.filter(Char::isDigit).take(8) },
                            label = { Text("Current PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.focusRequester(pinDialogFocus)
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter(Char::isDigit).take(8); pinError = "" },
                        label = { Text("New 4–8 digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = if (!pinEnabled) Modifier.focusRequester(pinDialogFocus) else Modifier
                    )
                    if (pinError.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(pinError, color = Color(0xFFB3261E), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        pinEnabled && !AppSecurity.verifyPin(context, oldPin) -> pinError = "Current PIN is incorrect."
                        newPin.length !in 4..8 -> pinError = "PIN must contain 4 to 8 digits."
                        else -> {
                            AppSecurity.savePin(context, newPin)
                            pinEnabled = true
                            showPinDialog = false
                            message = "Security PIN saved successfully."
                        }
                    }
                }) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }
}



@Composable
private fun rememberPullToRefreshConnection(
    scrollState: ScrollState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
): NestedScrollConnection {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 88.dp.toPx() }
    var pullDistance by remember { mutableStateOf(0f) }
    return remember(scrollState, isRefreshing, onRefresh, thresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && scrollState.value == 0 && !isRefreshing) {
                    pullDistance += available.y
                    return Offset(0f, available.y)
                }
                if (available.y < 0f) pullDistance = 0f
                return Offset.Zero
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (pullDistance >= thresholdPx && !isRefreshing) onRefresh()
                pullDistance = 0f
                return Velocity.Zero
            }
        }
    }
}

@Composable
private fun rememberLazyPullToRefreshConnection(
    listState: LazyListState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
): NestedScrollConnection {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 88.dp.toPx() }
    var pullDistance by remember { mutableStateOf(0f) }
    return remember(listState, isRefreshing, onRefresh, thresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (available.y > 0f && atTop && !isRefreshing) {
                    pullDistance += available.y
                    return Offset(0f, available.y)
                }
                if (available.y < 0f) pullDistance = 0f
                return Offset.Zero
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (pullDistance >= thresholdPx && !isRefreshing) onRefresh()
                pullDistance = 0f
                return Velocity.Zero
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilesBrowserScreen(
    storageChannel: TelegramChannel?,
    initialCategory: String,
    onCategoryChange: (String) -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val files by TelegramAuthManager.cloudFiles.collectAsState()
    val message by TelegramAuthManager.filesMessage.collectAsState()
    val transfers by TelegramAuthManager.downloadTransfers.collectAsState()
    LaunchedEffect(Unit) { TelegramAuthManager.ensureFileRenamesLoaded() }
    val filesListState = rememberLazyListState()
    var filesRefreshing by remember { mutableStateOf(false) }
    val refreshFiles: () -> Unit = {
        if (!filesRefreshing) {
            filesRefreshing = true
            onRefresh()
        }
    }
    LaunchedEffect(filesRefreshing) {
        if (filesRefreshing) {
            delay(1800)
            filesRefreshing = false
        }
    }
    val pullRefreshConnection = rememberLazyPullToRefreshConnection(filesListState, filesRefreshing, refreshFiles)
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    val fileViewPreferences = remember { context.getSharedPreferences("my_tele_cloud_file_view", Context.MODE_PRIVATE) }
    var viewMode by remember {
        mutableStateOf(fileViewPreferences.getString("view_mode", "Medium Icons") ?: "Medium Icons")
    }
    var showViewMenu by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedFileIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var detailsRequestFileId by remember { mutableStateOf<Int?>(null) }
    var showBulkDeleteConfirmation by remember { mutableStateOf(false) }
    var bulkDeleteInProgress by remember { mutableStateOf(false) }
    var sortMode by remember {
        mutableStateOf(fileViewPreferences.getString("sort_mode", "Newest first") ?: "Newest first")
    }
    var showSortMenu by remember { mutableStateOf(false) }
    val categories = listOf("All", "Photos", "Videos", "Audio", "Documents", "Archives", "Other files")
    val viewModes = listOf("Medium Icons", "Small Icons", "Grid", "List", "Details")
    val sortModes = listOf("Newest first", "Oldest first", "Name A–Z", "Name Z–A", "Largest first", "Smallest first")
    LaunchedEffect(viewMode) {
        fileViewPreferences.edit().putString("view_mode", viewMode).apply()
    }
    LaunchedEffect(sortMode) {
        fileViewPreferences.edit().putString("sort_mode", sortMode).apply()
    }
    fun toggleFileSelection(fileId: Int) {
        selectedFileIds = if (fileId in selectedFileIds) selectedFileIds - fileId else selectedFileIds + fileId
        if (selectedFileIds.isEmpty()) selectionMode = false
    }
    fun enterOrExitSelection(fileId: Int) {
        if (selectionMode) { selectionMode = false; selectedFileIds = emptySet() }
        else { selectionMode = true; selectedFileIds = setOf(fileId) }
    }
    // Filtering and sorting can involve hundreds of Telegram items. Keep the
    // derived list stable across unrelated UI state changes (for example transfer progress).
    val visibleFiles = remember(
        files, selectedCategory, searchQuery, sortMode
    ) {
        val filtered = files.filter { item ->
            (selectedCategory == "All" || item.type == selectedCategory) &&
                item.name.contains(searchQuery, ignoreCase = true)
        }
        when (sortMode) {
            "Oldest first" -> filtered.sortedBy { it.dateSeconds }
            "Name A–Z" -> filtered.sortedBy { it.name.lowercase(Locale.ROOT) }
            "Name Z–A" -> filtered.sortedByDescending { it.name.lowercase(Locale.ROOT) }
            "Largest first" -> filtered.sortedByDescending { it.sizeBytes }
            "Smallest first" -> filtered.sortedBy { it.sizeBytes }
            else -> filtered.sortedByDescending { it.dateSeconds }
        }
    }
    val photoFiles = remember(visibleFiles) { visibleFiles.filter { it.type == "Photos" } }
    LaunchedEffect(storageChannel?.chatId) {
        if (storageChannel != null && TelegramAuthManager.state.value.stage == "ready") {
            TelegramAuthManager.loadStorageFiles(storageChannel.chatId)
        }
    }
    val gridColumns = if (viewMode == "Grid" || viewMode == "Medium Icons") 2 else 3
    val visibleFileRows = remember(visibleFiles, gridColumns) { visibleFiles.chunked(gridColumns) }
    val timelineSections = remember(visibleFiles, selectedCategory, sortMode, viewMode) {
        if (selectedCategory == "Photos" && (sortMode == "Newest first" || sortMode == "Oldest first") &&
            (viewMode == "Grid" || viewMode == "Medium Icons")) {
            photoTimelineSections(visibleFiles)
        } else emptyList()
    }
    val cardRow: @Composable (List<CloudFileItem>) -> Unit = { rowItems ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            rowItems.forEach { item ->
                CloudFileCard(
                    item, viewMode,
                    { TelegramAuthManager.downloadFile(context, item.id, item.name, onProgress = {}, onResult = { _, _ -> }) },
                    { TelegramAuthManager.deleteDownloadedFile(context, item.id, item.name, item.type) },
                    { openDownloadedCloudFile(context, item.name, item.type) },
                    selected = item.id in selectedFileIds,
                    selectionMode = selectionMode,
                    onToggleSelection = { toggleFileSelection(item.id) },
                    onLongPress = { enterOrExitSelection(item.id) },
                    photoItems = photoFiles,
                    showDetailsRequest = detailsRequestFileId == item.id,
                    onDetailsRequestHandled = { detailsRequestFileId = null },
                    modifier = Modifier.weight(1f)
                )
            }
            repeat(gridColumns - rowItems.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        state = filesListState,
        modifier = Modifier.fillMaxSize()
            .nestedScroll(pullRefreshConnection)
            .padding(start = 18.dp, end = 18.dp, top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 18.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Column {
                Text("My Files", color = MaterialTheme.colorScheme.onSurface, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(5.dp))
                Text(storageChannel?.title ?: "Select a Storage Channel from Home", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = searchQuery, onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Search files") }, placeholder = { Text("Search by file name…") }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    categories.take(4).forEach { category ->
                        TextButton(onClick = { selectedCategory = category; onCategoryChange(category) }) {
                            Text(category, color = if (selectedCategory == category) CloudGreen else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    categories.drop(4).forEach { category ->
                        TextButton(onClick = { selectedCategory = category; onCategoryChange(category) }) {
                            Text(category, color = if (selectedCategory == category) CloudGreen else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(if (selectionMode) "${selectedFileIds.size} selected" else "${visibleFiles.size} files", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    if (selectionMode) {
                        TextButton(onClick = {
                            val visibleIds = visibleFiles.map { it.id }.toSet()
                            selectedFileIds = if (visibleIds.isNotEmpty() && selectedFileIds.containsAll(visibleIds)) selectedFileIds - visibleIds else selectedFileIds + visibleIds
                            if (selectedFileIds.isEmpty()) selectionMode = false
                        }) {
                            Text(if (visibleFiles.isNotEmpty() && selectedFileIds.containsAll(visibleFiles.map { it.id })) "Deselect All" else "Select All", color = CloudGreen, fontSize = 11.sp)
                        }
                        TextButton(onClick = { selectionMode = false; selectedFileIds = emptySet(); detailsRequestFileId = null }) { Text("Cancel", color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
                    }
                    TextButton(onClick = { showSortMenu = true }) { Text("Sort", color = CloudGreen, fontSize = 12.sp) }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        sortModes.forEach { mode -> DropdownMenuItem(text = { Text(mode) }, onClick = { sortMode = mode; showSortMenu = false }) }
                    }
                    TextButton(onClick = { showViewMenu = true }) { Text("View: $viewMode", color = CloudGreen, fontSize = 12.sp) }
                    DropdownMenu(expanded = showViewMenu, onDismissRequest = { showViewMenu = false }) {
                        viewModes.forEach { mode -> DropdownMenuItem(text = { Text(mode) }, onClick = { viewMode = mode; showViewMenu = false }) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (storageChannel == null) {
            item {
                Text("Choose your private Telegram storage channel on the Home screen first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            item {
                Column {
                    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    val syncingFiles = message.contains("Checking", true) || message.contains("Syncing", true) ||
                        message.contains("Updating", true) || message.contains("First sync", true)
                    if (syncingFiles) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CloudGreen)
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
            if (visibleFiles.isEmpty() && message.startsWith("Loading")) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CloudGreen) }
            } else if (visibleFiles.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (files.isEmpty()) Icons.Default.CloudOff else Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                when {
                                    files.isEmpty() -> "No files yet"
                                    searchQuery.isNotBlank() -> "No search results"
                                    else -> "No files in this category"
                                },
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                when {
                                    files.isEmpty() -> "Upload files to your Telegram storage channel and refresh to see them here."
                                    searchQuery.isNotBlank() -> "Try a different file name or clear the search."
                                    else -> "Try another category or choose All."
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            if (searchQuery.isNotBlank()) TextButton(onClick = { searchQuery = "" }) { Text("Clear search") }
                        }
                    }
                }
            } else if (timelineSections.isNotEmpty()) {
                timelineSections.forEach { section ->
                    stickyHeader(key = "hdr_${section.label}") {
                        val ids = section.items.map { it.id }
                        val allSelected = selectedFileIds.containsAll(ids)
                        Row(
                            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(section.label, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("  ${ids.size}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                selectedFileIds = if (allSelected) selectedFileIds - ids.toSet() else selectedFileIds + ids
                                selectionMode = selectedFileIds.isNotEmpty()
                            }) { Text(if (allSelected) "Deselect" else "Select", color = CloudGreen, fontSize = 12.sp) }
                        }
                    }
                    items(section.items.chunked(gridColumns), key = { rowItems -> "ph_${rowItems.first().id}" }) { rowItems ->
                        cardRow(rowItems)
                    }
                }
            } else if (viewMode == "Grid" || viewMode == "Medium Icons") {
                items(visibleFileRows, key = { rowItems -> rowItems.first().id }) { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { item ->
                            CloudFileCard(
                                item, viewMode,
                                { TelegramAuthManager.downloadFile(context, item.id, item.name, onProgress = {}, onResult = { _, _ -> }) },
                                { TelegramAuthManager.deleteDownloadedFile(context, item.id, item.name, item.type) },
                                { openDownloadedCloudFile(context, item.name, item.type) },
                                selected = item.id in selectedFileIds,
                                selectionMode = selectionMode,
                                onToggleSelection = { toggleFileSelection(item.id) },
                                onLongPress = { enterOrExitSelection(item.id) },
                                photoItems = photoFiles,
                                showDetailsRequest = detailsRequestFileId == item.id,
                                onDetailsRequestHandled = { detailsRequestFileId = null },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(gridColumns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                items(visibleFiles, key = { it.id }) { item ->
                    CloudFileCard(
                        item, viewMode,
                        { TelegramAuthManager.downloadFile(context, item.id, item.name, onProgress = {}, onResult = { _, _ -> }) },
                        { TelegramAuthManager.deleteDownloadedFile(context, item.id, item.name, item.type) },
                        { openDownloadedCloudFile(context, item.name, item.type) },
                        selected = item.id in selectedFileIds,
                        selectionMode = selectionMode,
                        onToggleSelection = { toggleFileSelection(item.id) },
                        onLongPress = { enterOrExitSelection(item.id) },
                        photoItems = photoFiles,
                        showDetailsRequest = detailsRequestFileId == item.id,
                        onDetailsRequestHandled = { detailsRequestFileId = null },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
    FastScrollBar(filesListState, Modifier.align(Alignment.CenterEnd).padding(end = 2.dp))
    if (selectionMode) {
        androidx.compose.material3.Surface(
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shadowElevation = 8.dp
        ) {
            Column(Modifier.padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()).padding(horizontal = 8.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = { selectionMode = false; selectedFileIds = emptySet(); detailsRequestFileId = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel selection", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Text("${selectedFileIds.size} selected", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    val visibleIds = visibleFiles.map { it.id }
                    val allSel = visibleIds.isNotEmpty() && selectedFileIds.containsAll(visibleIds)
                    TextButton(onClick = {
                        selectedFileIds = if (allSel) selectedFileIds - visibleIds.toSet() else selectedFileIds + visibleIds
                        if (selectedFileIds.isEmpty()) selectionMode = false
                    }) { Text(if (allSel) "None" else "All", color = CloudGreen, fontSize = 13.sp) }
                    if (selectedFileIds.size == 1) {
                        TextButton(onClick = { detailsRequestFileId = selectedFileIds.first() }) { Text("Info", color = CloudGreen, fontSize = 13.sp) }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val itemsToDownload = files.filter { it.id in selectedFileIds }
                            itemsToDownload.forEach { item ->
                                TelegramAuthManager.downloadFile(context, item.id, item.name, onProgress = {}, onResult = { _, _ -> })
                            }
                            selectedFileIds = emptySet()
                            selectionMode = false
                            android.widget.Toast.makeText(context, "Queued ${itemsToDownload.size} file(s) for download.", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        enabled = selectedFileIds.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = CloudGreen),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) { Text("Download (${selectedFileIds.size})", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                    Button(
                        onClick = { showBulkDeleteConfirmation = true },
                        enabled = !bulkDeleteInProgress && selectedFileIds.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) { Text(if (bulkDeleteInProgress) "Deleting…" else "Delete (${selectedFileIds.size})", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
    }
        if (showBulkDeleteConfirmation) {
            val selectedItems = files.filter { it.id in selectedFileIds }
            AlertDialog(
                onDismissRequest = { if (!bulkDeleteInProgress) showBulkDeleteConfirmation = false },
                title = { Text("Delete selected files?") },
                text = {
                    Text("This will permanently delete ${selectedItems.size} selected file(s) from your Telegram storage channel. This cannot be undone.")
                },
                confirmButton = {
                    TextButton(
                        enabled = !bulkDeleteInProgress,
                        onClick = {
                            val chatId = storageChannel?.chatId
                            val messageIds = selectedItems.map { it.messageId }
                            if (chatId == null) {
                                android.widget.Toast.makeText(context, "Storage channel not selected.", android.widget.Toast.LENGTH_LONG).show()
                                showBulkDeleteConfirmation = false
                            } else {
                                bulkDeleteInProgress = true
                                TelegramAuthManager.deleteCloudMessages(chatId, messageIds) { success, resultMessage ->
                                    Handler(Looper.getMainLooper()).post {
                                        bulkDeleteInProgress = false
                                        showBulkDeleteConfirmation = false
                                        android.widget.Toast.makeText(context, resultMessage, android.widget.Toast.LENGTH_LONG).show()
                                        if (success) {
                                            selectedFileIds = emptySet()
                                            selectionMode = false
                                            TelegramAuthManager.loadStorageFiles(chatId)
                                        }
                                    }
                                }
                            }
                        }
                    ) { Text("Delete permanently", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(
                        enabled = !bulkDeleteInProgress,
                        onClick = { showBulkDeleteConfirmation = false }
                    ) { Text("Cancel") }
                }
            )
        }
}

@Composable
private fun FastScrollBar(state: LazyListState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var isVisible by remember { mutableStateOf(false) }
    var dragRevision by remember { mutableStateOf(0) }
    val totalItems = state.layoutInfo.totalItemsCount
    val visibleItems = state.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
    val maxScrollIndex = (totalItems - visibleItems).coerceAtLeast(1)
    val firstVisibleIndex = state.firstVisibleItemIndex
    val firstVisibleOffset = state.firstVisibleItemScrollOffset

    LaunchedEffect(firstVisibleIndex, firstVisibleOffset, dragRevision, totalItems) {
        if (totalItems > 1) {
            isVisible = true
            delay(5000)
            isVisible = false
        }
    }

    if (totalItems > 1) {
        BoxWithConstraints(
            modifier = modifier
                .width(28.dp)
                .fillMaxHeight()
        ) {
            val visibleFraction = (visibleItems.toFloat() / totalItems)
                .coerceIn(0.08f, 0.30f)
            val thumbHeight = maxOf(40.dp, maxHeight * visibleFraction)
            val maxTravel = (maxHeight - thumbHeight).coerceAtLeast(0.dp)
            val scrollFraction = (firstVisibleIndex.toFloat() / maxScrollIndex)
                .coerceIn(0f, 1f)

            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(totalItems, maxHeight, maxScrollIndex) {
                        detectDragGestures(
                            onDragStart = { position ->
                                isVisible = true
                                dragRevision++
                                val fraction = (position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                val target = (fraction * maxScrollIndex).roundToInt()
                                scope.launch { state.scrollToItem(target) }
                            },
                            onDragEnd = { dragRevision++ },
                            onDragCancel = { dragRevision++ }
                        ) { change, _ ->
                            val fraction = (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                            val target = (fraction * maxScrollIndex).roundToInt()
                            scope.launch { state.scrollToItem(target) }
                            isVisible = true
                            dragRevision++
                        }
                    }
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.18f), CircleShape)
                )
                if (isVisible) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = maxTravel * scrollFraction)
                            .width(6.dp)
                            .height(thumbHeight)
                            .background(CloudGreen, CircleShape)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CloudFileCard(
    item: CloudFileItem,
    viewMode: String,
    onDownload: () -> Unit,
    onDelete: () -> Boolean,
    onOpen: () -> Unit,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelection: () -> Unit = {},
    onLongPress: () -> Unit = {},
    photoItems: List<CloudFileItem> = listOf(item),
    showDetailsRequest: Boolean = false,
    onDetailsRequestHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val transfers by TelegramAuthManager.downloadTransfers.collectAsState()
    val previewPaths by TelegramAuthManager.imagePreviewPaths.collectAsState()
    val fileRenames by TelegramAuthManager.fileRenames.collectAsState()
    val displayName = fileRenames[item.messageId] ?: item.name
    var viewerItem by remember(item.id) { mutableStateOf(item) }
    val thumbnailPath = previewPaths[item.previewFileId]
    val viewerThumbnailPath = previewPaths[viewerItem.previewFileId]
    val viewerFullImagePath = previewPaths[viewerItem.id]
    // Bitmap decoding is disk I/O + CPU work: never do it synchronously during
    // composition. Decode small gallery-sized images on a background dispatcher.
    val previewBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null, key1 = thumbnailPath
    ) {
        value = thumbnailPath?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(
                        path,
                        BitmapFactory.Options().apply { inSampleSize = 4 }
                    )?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    val viewerThumbnailBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = viewerThumbnailPath) {
        value = viewerThumbnailPath?.let { cachedViewerBitmap(it) }
        value = viewerThumbnailPath?.let { loadViewerBitmap(it) }
    }
    val fullPreviewBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null, key1 = viewerFullImagePath
    ) {
        value = viewerFullImagePath?.let { cachedViewerBitmap(it) }
        value = viewerFullImagePath?.let { loadViewerBitmap(it) }
    }
    var fullResolutionRequested by remember(item.id) { mutableStateOf(false) }
    val fullResolutionBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = viewerFullImagePath,
        key2 = fullResolutionRequested
    ) {
        value = if (fullResolutionRequested && !viewerFullImagePath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(
                        viewerFullImagePath,
                        BitmapFactory.Options().apply { inSampleSize = 1 }
                    )?.asImageBitmap()
                }.getOrNull()
            }
        } else null
    }
    val imageForViewer = fullResolutionBitmap ?: fullPreviewBitmap ?: viewerThumbnailBitmap
    val galleryThumbnail = previewBitmap
    LaunchedEffect(item.id, item.previewFileId) {
        if (item.type == "Photos") item.previewFileId?.let { TelegramAuthManager.loadImagePreview(it) }
    }
    val transfer = transfers.lastOrNull { it.fileId == item.id }
    val active = transfer?.status in setOf("Starting download", "Downloading", "Saving to device")
    val paused = transfer?.status in setOf("Paused", "Waiting for Internet", "Interrupted — resume available")
    var locallyDeleted by remember(item.id) { mutableStateOf(false) }
    val saved = transfer?.status?.startsWith("Saved to ") == true && !locallyDeleted
    var showDeleteConfirmation by remember(item.id) { mutableStateOf(false) }
    val iconSize = when (viewMode) { "Medium Icons" -> 34.dp; "Small Icons" -> 22.dp; else -> 28.dp }
    var showFileDetails by remember(item.id) { mutableStateOf(false) }
    var showRenameDialog by remember(item.id) { mutableStateOf(false) }
    var renameDraft by remember(item.id) { mutableStateOf("") }
    var renameTargetItem by remember(item.id) { mutableStateOf(item) }
    LaunchedEffect(showDetailsRequest) { if (showDetailsRequest) { showFileDetails = true; onDetailsRequestHandled() } }
    var showImagePreview by remember(item.id) { mutableStateOf(false) }
    // Prefetch the photos around the one being viewed so swiping is instant.
    LaunchedEffect(showImagePreview, viewerItem.id) {
        if (!showImagePreview) return@LaunchedEffect
        val idx = photoItems.indexOfFirst { it.id == viewerItem.id }
        if (idx < 0) return@LaunchedEffect
        for (off in intArrayOf(2, -2, 1, -1)) {
            photoItems.getOrNull(idx + off)?.let { n ->
                n.previewFileId?.let { TelegramAuthManager.loadImagePreview(it, prioritize = true) }
                TelegramAuthManager.loadImagePreview(n.id, prioritize = true)
            }
        }
        viewerItem.previewFileId?.let { TelegramAuthManager.loadImagePreview(it, prioritize = true) }
        TelegramAuthManager.loadImagePreview(viewerItem.id, prioritize = true)
    }
    LaunchedEffect(showImagePreview, viewerItem.id, previewPaths) {
        if (!showImagePreview) return@LaunchedEffect
        val idx = photoItems.indexOfFirst { it.id == viewerItem.id }
        if (idx < 0) return@LaunchedEffect
        for (off in intArrayOf(-1, 1, -2, 2)) {
            val n = photoItems.getOrNull(idx + off) ?: continue
            (previewPaths[n.id] ?: previewPaths[n.previewFileId])?.let { loadViewerBitmap(it) }
        }
    }
    var mediaPreviewUri by remember(item.id) { mutableStateOf<Uri?>(null) }
    var pdfPreviewUri by remember(item.id) { mutableStateOf<Uri?>(null) }
    val isPdfFile = item.type == "Documents" && item.name.endsWith(".pdf", ignoreCase = true)
    fun handleOpenClick() {
        when {
            item.type == "Videos" || item.type == "Audio" -> {
                mediaPreviewUri = findDownloadedCloudFileUri(context, item.name, item.type)
                if (mediaPreviewUri == null) android.widget.Toast.makeText(context, "Downloaded copy not found. Please download the file again.", android.widget.Toast.LENGTH_LONG).show()
            }
            isPdfFile -> {
                val uri = findDownloadedCloudFileUri(context, item.name, item.type)
                if (uri == null) android.widget.Toast.makeText(context, "Downloaded copy not found. Please download the file again.", android.widget.Toast.LENGTH_LONG).show()
                else pdfPreviewUri = uri
            }
            else -> onOpen()
        }
    }
    var audioPreparing by remember(item.id) { mutableStateOf(false) }
    fun playAudioFromTelegram() {
        if (audioPreparing) return
        audioPreparing = true
        TelegramAuthManager.prepareAudioForPlayback(item.id, item.name) { success, path, message ->
            Handler(Looper.getMainLooper()).post {
                audioPreparing = false
                if (success) {
                    mediaPreviewUri = Uri.fromFile(File(path))
                } else {
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    fun playVideoFromTelegram() {
        if (audioPreparing || item.id <= 0) return
        TelegramAuthManager.clearVideoStreamProgress(item.id)
        mediaPreviewUri = Uri.parse(
            "${TelegramVideoDataSource.SCHEME}://video/${item.id}?size=${item.sizeBytes.coerceAtLeast(0L)}"
        )
    }
    var imageScale by remember(item.id) { mutableStateOf(1f) }
    var imageOffset by remember(item.id) { mutableStateOf(Offset.Zero) }
    fun openPhotoPreview() {
        viewerItem = item
        imageScale = 1f
        imageOffset = Offset.Zero
        fullResolutionRequested = false
        showImagePreview = true
        item.previewFileId?.let { TelegramAuthManager.loadImagePreview(it, prioritize = true) }
    }
    Card(modifier = modifier.padding(bottom = 9.dp).combinedClickable(
        onClick = {
            if (selectionMode) onToggleSelection()
            else if (item.type == "Photos") openPhotoPreview()
            else if (item.type == "Videos") playVideoFromTelegram()
            else showFileDetails = true
        },
        onLongClick = onLongPress
    ), colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        if (viewMode == "Grid" || viewMode == "Large Icons" || viewMode == "Medium Icons") {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 220.dp).padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (selectionMode) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
                }
                if (item.type == "Photos" && galleryThumbnail != null) {
                    Image(bitmap = galleryThumbnail, contentDescription = item.name, modifier = Modifier.fillMaxWidth().height(132.dp).clickable { openPhotoPreview() })
                } else {
                    Icon(imageVector = when (item.type) {
                        "Photos" -> Icons.Default.Image
                        "Videos" -> Icons.Default.VideoLibrary
                        "Audio" -> Icons.Default.Headphones
                        "Archives" -> Icons.Default.Archive
                        else -> Icons.Default.Description
                    }, contentDescription = null, tint = CloudGreen, modifier = Modifier.size(iconSize))
                }
                Text(displayName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 2)
                Text("${item.type} • ${formatCloudFileSize(item.sizeBytes)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                if (item.type == "Audio" && !selectionMode) {
                    TextButton(onClick = { playAudioFromTelegram() }, enabled = !audioPreparing) {
                        Text(if (audioPreparing) "Preparing audio…" else "Play (no save)", maxLines = 1)
                    }
                }
                if (active) Text("${transfer?.progress ?: 0}% • Downloading", color = CloudGreen, fontSize = 10.sp)
                if (paused) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(modifier = Modifier.weight(1f), onClick = { TelegramAuthManager.resumeDownload(context, item.id) }) { Text("Resume", maxLines = 1, softWrap = false) }
                        TextButton(modifier = Modifier.weight(1f), onClick = { TelegramAuthManager.cancelDownload(item.id) }) { Text("Cancel", maxLines = 1, softWrap = false) }
                    }
                } else if (active) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(modifier = Modifier.weight(1f), onClick = { TelegramAuthManager.pauseDownload(item.id) }) { Text("Pause", maxLines = 1, softWrap = false) }
                        TextButton(modifier = Modifier.weight(1f), onClick = { TelegramAuthManager.cancelDownload(item.id) }) { Text("Cancel", maxLines = 1, softWrap = false) }
                    }
                } else if (saved) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                            onClick = { handleOpenClick() }
                        ) { Text("Open", maxLines = 1, softWrap = false) }
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                            onClick = { showDeleteConfirmation = true }
                        ) { Text("Delete", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false) }
                    }
                }
                else TextButton(onClick = { locallyDeleted = false; onDownload() }) { Text("Download") }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
                if (item.type == "Photos" && galleryThumbnail != null) {
                    Image(bitmap = galleryThumbnail, contentDescription = item.name, modifier = Modifier.size(width = 64.dp, height = 52.dp).clickable {
                        viewerItem = item
                        imageScale = 1f
                        imageOffset = Offset.Zero
                        fullResolutionRequested = false
                        showImagePreview = true
                        item.previewFileId?.let { TelegramAuthManager.loadImagePreview(it, prioritize = true) }
                    })
                } else {
                    Icon(imageVector = when (item.type) {
                        "Photos" -> Icons.Default.Image
                        "Videos" -> Icons.Default.VideoLibrary
                        "Audio" -> Icons.Default.Headphones
                        "Archives" -> Icons.Default.Archive
                        else -> Icons.Default.Description
                    }, contentDescription = null, tint = CloudGreen, modifier = Modifier.size(iconSize))
                }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(displayName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                    Text("${item.type} • ${formatCloudFileSize(item.sizeBytes)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    if (viewMode == "Details") Text(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(item.dateSeconds * 1000L)), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    if (transfer != null) Text(transfer.status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
                    if (item.type == "Audio" && !selectionMode) {
                        TextButton(
                            onClick = { playAudioFromTelegram() },
                            enabled = !audioPreparing,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(if (audioPreparing) "Preparing audio…" else "Play (no save)", fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
                if (paused) {
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { TelegramAuthManager.resumeDownload(context, item.id) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text("Resume", fontSize = 10.sp, maxLines = 1, softWrap = false) }
                        TextButton(onClick = { TelegramAuthManager.cancelDownload(item.id) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text("Cancel", fontSize = 10.sp, maxLines = 1, softWrap = false) }
                    }
                } else if (active) {
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { TelegramAuthManager.pauseDownload(item.id) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text("Pause", fontSize = 10.sp, maxLines = 1, softWrap = false) }
                        TextButton(onClick = { TelegramAuthManager.cancelDownload(item.id) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) { Text("Cancel", fontSize = 10.sp, maxLines = 1, softWrap = false) }
                    }
                } else if (saved) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                            onClick = { handleOpenClick() }
                        ) { Text("Open", fontSize = 10.sp, maxLines = 1, softWrap = false) }
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                            onClick = { showDeleteConfirmation = true }
                        ) { Text("Delete", color = MaterialTheme.colorScheme.error, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                    }
                }
                else TextButton(onClick = { locallyDeleted = false; onDownload() }) { Text("Download", fontSize = 10.sp) }
            }
        }
    }
    if (showImagePreview) {
        val transformState = rememberTransformableState { zoomChange, panChange, _ ->
            imageScale = (imageScale * zoomChange).coerceIn(1f, 5f)
            imageOffset = if (imageScale > 1f) imageOffset + panChange else Offset.Zero
        }
        Dialog(
            onDismissRequest = {
                showImagePreview = false
                imageScale = 1f
                imageOffset = Offset.Zero
                fullResolutionRequested = false
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                if (imageForViewer != null) {
                    Image(
                        bitmap = imageForViewer,
                        contentDescription = viewerItem.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(viewerItem.id, viewerFullImagePath) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (imageScale > 1f) {
                                            imageScale = 1f
                                            imageOffset = Offset.Zero
                                        } else {
                                            fullResolutionRequested = true
                                            if (viewerFullImagePath.isNullOrBlank()) {
                                                TelegramAuthManager.loadImagePreview(viewerItem.id)
                                            }
                                            imageScale = 2.5f
                                        }
                                    }
                                )
                            }
                            .pointerInput(viewerItem.id, photoItems) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    var multiTouch = false
                                    var totalX = 0f
                                    var totalY = 0f
                                    var last = down.position
                                    while (true) {
                                        val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                        if (ev.changes.size > 1) multiTouch = true
                                        val ch = ev.changes.firstOrNull() ?: break
                                        totalX += ch.position.x - last.x
                                        totalY += ch.position.y - last.y
                                        last = ch.position
                                        if (ev.changes.none { it.pressed }) break
                                    }
                                    val swipeThreshold = size.width * 0.15f
                                    if (!multiTouch && imageScale <= 1.05f &&
                                        abs(totalX) >= swipeThreshold && abs(totalX) > abs(totalY) * 1.2f
                                    ) {
                                        val currentIndex = photoItems.indexOfFirst { it.id == viewerItem.id }
                                        val targetIndex = if (totalX < 0f) currentIndex + 1 else currentIndex - 1
                                        if (currentIndex >= 0 && targetIndex in photoItems.indices) {
                                            viewerItem = photoItems[targetIndex]
                                            imageScale = 1f
                                            imageOffset = Offset.Zero
                                            fullResolutionRequested = false
                                            viewerItem.previewFileId?.let { TelegramAuthManager.loadImagePreview(it, prioritize = true) }
                                            TelegramAuthManager.loadImagePreview(viewerItem.id, prioritize = true)
                                        }
                                    }
                                }
                            }
                            .transformable(transformState)
                            .graphicsLayer {
                                scaleX = imageScale
                                scaleY = imageScale
                                translationX = imageOffset.x
                                translationY = imageOffset.y
                                transformOrigin = TransformOrigin.Center
                            }
                    )
                } else {
                    val progressMap by TelegramAuthManager.imagePreviewProgress.collectAsState()
                    val thumbPct = progressMap[viewerItem.previewFileId ?: -1] ?: 0
                    val fullPct = progressMap[viewerItem.id] ?: 0
                    val shownPct by androidx.compose.animation.core.animateIntAsState(
                        targetValue = maxOf(thumbPct, fullPct), label = "photoLoadPercent"
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(0.7f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Loading photo… $shownPct%", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { shownPct / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = CloudGreen
                        )
                    }
                }
                IconButton(
                    onClick = {
                        renameTargetItem = viewerItem
                        renameDraft = fileRenames[viewerItem.messageId] ?: viewerItem.name
                        showRenameDialog = true
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 64.dp, top = 12.dp).background(Color(0x66000000), CircleShape)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Rename", tint = Color.White)
                }
                IconButton(
                    onClick = {
                        showImagePreview = false
                        imageScale = 1f
                        imageOffset = Offset.Zero
                        fullResolutionRequested = false
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color(0x66000000), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close preview", tint = Color.White)
                }
                Text(
                    when {
                        fullResolutionRequested && fullResolutionBitmap == null -> "Loading full-quality photo…"
                        imageScale > 1f -> "Double-tap to reset • Pinch to zoom"
                        else -> "Double-tap for clear zoom • Pinch to zoom"
                    },
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(18.dp)
                )
            }
        }
    }

    if (mediaPreviewUri != null) {
        val mediaUri = mediaPreviewUri!!
        val sessionToken = remember(context) {
            SessionToken(context, ComponentName(context, AudioPlaybackService::class.java))
        }
        val controllerFuture = remember(sessionToken) {
            MediaController.Builder(context, sessionToken).buildAsync()
        }
        var mediaController by remember { mutableStateOf<MediaController?>(null) }
        DisposableEffect(controllerFuture) {
            val listener = Runnable {
                try { mediaController = controllerFuture.get() } catch (_: Exception) { }
            }
            controllerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
            onDispose {
                mediaController = null
                MediaController.releaseFuture(controllerFuture)
            }
        }
        val audioPlaylist = remember(mediaUri, item.name, item.type) {
            if (item.type == "Audio") {
                val downloaded = findDownloadedAudioPlaylist(context)
                if (downloaded.any { it.second == mediaUri }) downloaded else emptyList()
            } else emptyList()
        }
        var showAudioQueue by remember { mutableStateOf(false) }
        var shuffleEnabled by remember { mutableStateOf(false) }
        var repeatMode by remember { mutableStateOf(androidx.media3.common.Player.REPEAT_MODE_OFF) }
        var playbackSpeed by remember { mutableStateOf(1f) }
        var playbackPosition by remember(mediaUri) { mutableStateOf(0L) }
        var playbackDuration by remember(mediaUri) { mutableStateOf(0L) }
        var videoReady by remember(mediaUri) { mutableStateOf(item.type != "Videos") }
        var videoIsPlaying by remember(mediaUri) { mutableStateOf(false) }
        var isVideoFullscreen by remember(mediaUri) { mutableStateOf(false) }
        var videoLoadPercent by remember(mediaUri) { mutableStateOf(0) }
        val animatedVideoLoadPercent by animateIntAsState(
            targetValue = videoLoadPercent,
            animationSpec = tween(durationMillis = 180),
            label = "videoLoadPercent"
        )
        var showPlaybackControls by remember(mediaUri) { mutableStateOf(true) }
        var playbackControlsRevision by remember(mediaUri) { mutableStateOf(0) }
        val resumePrefs = remember { context.getSharedPreferences("my_tele_cloud_resume", Context.MODE_PRIVATE) }
        fun saveResumePosition() {
            val controller = mediaController ?: return
            if (item.type != "Videos") return
            val pos = controller.currentPosition
            val duration = controller.duration
            if (duration != androidx.media3.common.C.TIME_UNSET && duration > 0L && pos >= duration - 5000L) {
                resumePrefs.edit().remove("pos_${item.id}").apply()
            } else if (pos > 5000L) {
                resumePrefs.edit().putLong("pos_${item.id}", pos).apply()
            }
        }
        fun revealPlaybackControls() {
            showPlaybackControls = true
            playbackControlsRevision++
        }
        fun hidePlaybackControls() {
            showPlaybackControls = false
            playbackControlsRevision++
        }
        fun togglePlaybackControls() {
            if (showPlaybackControls) hidePlaybackControls() else revealPlaybackControls()
        }
        LaunchedEffect(playbackControlsRevision, mediaUri) {
            if (showPlaybackControls) {
                delay(5000)
                showPlaybackControls = false
            }
        }
        LaunchedEffect(mediaController, mediaUri, item.id, item.type) {
            val controller = mediaController
            var resumeSaveTicks = 0
            while (true) {
                if (controller != null) {
                    if (item.type == "Videos") videoIsPlaying = controller.isPlaying
                    if (item.type == "Videos" && controller.isPlaying) {
                        resumeSaveTicks += 1
                        if (resumeSaveTicks >= 20) { resumeSaveTicks = 0; saveResumePosition() }
                    }
                    playbackPosition = controller.currentPosition.coerceAtLeast(0L)
                    val duration = controller.duration
                    playbackDuration = if (duration != androidx.media3.common.C.TIME_UNSET && duration > 0L) duration else 0L
                    if (item.type == "Videos") {
                        val buffered = TelegramAuthManager.videoStreamProgress.value[item.id] ?: 0
                        if (controller.playbackState == androidx.media3.common.Player.STATE_READY) {
                            videoLoadPercent = 100
                            videoReady = true
                            TelegramAuthManager.clearVideoStreamProgress(item.id)
                        } else {
                            videoLoadPercent = maxOf(videoLoadPercent, buffered).coerceAtMost(99)
                        }
                    }
                }
                delay(150)
            }
        }
        fun formatMediaTime(milliseconds: Long): String {
            val seconds = (milliseconds.coerceAtLeast(0L) / 1000L)
            val hours = seconds / 3600L
            val minutes = (seconds % 3600L) / 60L
            val remainder = seconds % 60L
            return if (hours > 0L) {
                String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, remainder)
            } else {
                String.format(Locale.getDefault(), "%02d:%02d", minutes, remainder)
            }
        }
        var seekFeedback by remember(mediaUri) { mutableStateOf("") }
        var seekFeedbackTick by remember(mediaUri) { mutableStateOf(0) }
        LaunchedEffect(seekFeedbackTick) {
            if (seekFeedbackTick > 0) { delay(700); seekFeedback = "" }
        }
        fun skipBy(deltaMs: Long) {
            val controller = mediaController ?: return
            val duration = controller.duration.takeIf { it != androidx.media3.common.C.TIME_UNSET && it > 0L }
            val target = (controller.currentPosition + deltaMs).coerceAtLeast(0L)
            controller.seekTo(if (duration != null) target.coerceAtMost(duration) else target)
            seekFeedback = if (deltaMs < 0) "−${-deltaMs / 1000}s" else "+${deltaMs / 1000}s"
            seekFeedbackTick += 1
            revealPlaybackControls()
        }
        fun closeMediaPlayer() {
            saveResumePosition()
            mediaController?.let { controller ->
                // Stop playback and clear the active media item so the MediaSession
                // notification and lock-screen controls are dismissed as well.
                controller.stop()
                controller.clearMediaItems()
            }
            mediaPreviewUri = null
        }
        LaunchedEffect(mediaController, mediaUri, item.name, item.type) {
            val controller = mediaController ?: return@LaunchedEffect
            if (item.type == "Audio") {
                val mediaItems = audioPlaylist.map { (name, uri) ->
                    MediaItem.Builder().setUri(uri).setMediaMetadata(
                        MediaMetadata.Builder().setTitle(name).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).build()
                    ).build()
                }
                val currentIndex = audioPlaylist.indexOfFirst { it.second == mediaUri }.coerceAtLeast(0)
                if (mediaItems.isNotEmpty()) controller.setMediaItems(mediaItems, currentIndex, 0L)
                else controller.setMediaItem(MediaItem.Builder().setUri(mediaUri).setMediaMetadata(
                    MediaMetadata.Builder().setTitle(item.name).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).build()
                ).build())
            } else {
                val savedPosition = resumePrefs.getLong("pos_${item.id}", 0L)
                controller.setPlaybackSpeed(1f)
                controller.setMediaItem(MediaItem.Builder().setUri(mediaUri).setMediaMetadata(
                    MediaMetadata.Builder().setTitle(item.name).build()
                ).build(), if (item.type == "Videos" && savedPosition > 5000L) savedPosition else 0L)
            }
            controller.prepare()
            controller.play()
        }
        val activity = context as? Activity
        DisposableEffect(activity, isVideoFullscreen) {
            val previousOrientation = activity?.requestedOrientation
            val decorView = activity?.window?.decorView
            val previousSystemUiVisibility = decorView?.systemUiVisibility
            if (item.type == "Videos" && isVideoFullscreen) {
                activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                decorView?.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    )
            }
            onDispose {
                if (previousOrientation != null) activity?.requestedOrientation = previousOrientation
                if (previousSystemUiVisibility != null) decorView?.systemUiVisibility = previousSystemUiVisibility
            }
        }
        val videoControlsContent: @Composable () -> Unit = {
                if (mediaController != null && showPlaybackControls) {
                    val controller = mediaController!!
                    Spacer(Modifier.height(8.dp))
                    Slider(
                        value = if (playbackDuration > 0L) playbackPosition.coerceIn(0L, playbackDuration).toFloat() else 0f,
                        onValueChange = { value -> controller.seekTo(value.toLong()); revealPlaybackControls() },
                        enabled = playbackDuration > 0L,
                        valueRange = 0f..(playbackDuration.coerceAtLeast(1L).toFloat())
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatMediaTime(playbackPosition), color = Color.White, fontSize = 11.sp)
                        Text(formatMediaTime(playbackDuration), color = Color.White, fontSize = 11.sp)
                    }
                }
                if (item.type == "Videos" && mediaController != null) {
                    val controller = mediaController!!
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { skipBy(-10_000L) }) { Text("−10s", color = Color.White, fontSize = 12.sp) }
                        TextButton(onClick = { if (controller.isPlaying) controller.pause() else controller.play() }) {
                            Text(if (controller.isPlaying) "Pause" else "Play", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { skipBy(10_000L) }) { Text("+10s", color = Color.White, fontSize = 12.sp) }
                        TextButton(onClick = {
                            playbackSpeed = when (playbackSpeed) { 1f -> 1.5f; 1.5f -> 2f; 2f -> 0.5f; else -> 1f }
                            controller.setPlaybackSpeed(playbackSpeed)
                            revealPlaybackControls()
                        }) { Text("${playbackSpeed}x", color = if (playbackSpeed != 1f) Color(0xFF8BE0B0) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
        }
        Dialog(
            onDismissRequest = { closeMediaPlayer() },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = !isVideoFullscreen)
        ) {
            val dialogView = androidx.compose.ui.platform.LocalView.current
            val configOrientation = androidx.compose.ui.platform.LocalConfiguration.current.orientation
            // Forcing the device to landscape AND resizing this Dialog's own window in the same
            // instant can make the window glitch and appear to close while playback keeps going
            // underneath it. Keying on configOrientation makes this effect re-run once the real
            // rotation lands (Compose recomposes on configuration changes), instead of racing it;
            // the delay+fallback below still applies the layout if a device can't rotate at all.
            LaunchedEffect(isVideoFullscreen, configOrientation, dialogView) {
                val w = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@LaunchedEffect
                if (item.type != "Videos") return@LaunchedEffect
                if (isVideoFullscreen && configOrientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                    delay(700)
                }
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, !isVideoFullscreen)
                val ctl = androidx.core.view.WindowInsetsControllerCompat(w, dialogView)
                if (isVideoFullscreen) {
                    w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                    if (android.os.Build.VERSION.SDK_INT >= 28) {
                        w.attributes = w.attributes.also {
                            it.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        }
                    }
                    ctl.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    ctl.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                } else {
                    ctl.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                }
            }
            Box(modifier = if (item.type == "Videos" && isVideoFullscreen) Modifier.fillMaxSize().background(Color.Black) else Modifier.fillMaxWidth()) {
            Column(
                modifier = if (item.type == "Videos" && isVideoFullscreen) Modifier.fillMaxSize().background(Color.Black) else Modifier.fillMaxWidth().background(Color.Black).padding(16.dp),
                verticalArrangement = Arrangement.Center
            ) {
                if (!isVideoFullscreen) Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(displayName, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                    IconButton(onClick = { renameTargetItem = item; renameDraft = displayName; showRenameDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename", tint = Color.White)
                    }
                    IconButton(onClick = { closeMediaPlayer() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close player and stop playback", tint = Color.White)
                    }
                }
                if (mediaController != null) {
                    Box(modifier = if (item.type == "Videos" && isVideoFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(if (item.type == "Videos") 260.dp else 150.dp)) {
                        AndroidView(
                            factory = { viewContext -> PlayerView(viewContext).apply {
                                this.player = mediaController
                                useController = false
                                keepScreenOn = item.type == "Videos" && videoIsPlaying
                                setOnClickListener { togglePlaybackControls() }
                            } },
                            update = {
                                it.player = mediaController
                                it.useController = false
                                it.keepScreenOn = item.type == "Videos" && videoIsPlaying
                                it.setOnClickListener { togglePlaybackControls() }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (item.type == "Videos") {
                            Box(
                                Modifier.fillMaxSize().pointerInput(mediaController) {
                                    detectTapGestures(
                                        onTap = { togglePlaybackControls() },
                                        onDoubleTap = { offset ->
                                            if (offset.x < size.width / 2f) skipBy(-10_000L) else skipBy(10_000L)
                                        }
                                    )
                                }
                            )
                            if (seekFeedback.isNotEmpty()) {
                                Text(
                                    seekFeedback, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                                    modifier = Modifier.align(Alignment.Center)
                                        .background(Color(0x99000000), RoundedCornerShape(24.dp))
                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                )
                            }
                        }
                        if (item.type == "Videos" && showPlaybackControls) {
                            TextButton(
                                onClick = {
                                    isVideoFullscreen = !isVideoFullscreen
                                    revealPlaybackControls()
                                },
                                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                            ) {
                                Text(if (isVideoFullscreen) "Exit Fullscreen ⛶" else "Fullscreen ⛶", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (item.type == "Videos" && !videoReady) {
                            Column(
                                modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.82f)
                                    .background(Color(0xCC101010), RoundedCornerShape(14.dp)).padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Loading video… $animatedVideoLoadPercent%", color = Color.White, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { animatedVideoLoadPercent / 100f },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = CloudGreen
                                )
                                Text("Streaming from Telegram", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
                            }
                        }
                    }
                } else {
                    Text("Preparing player…", color = Color.White, modifier = Modifier.padding(20.dp))
                }
                if (!(item.type == "Videos" && isVideoFullscreen)) videoControlsContent()
                if (item.type == "Audio" && mediaController != null) {
                    val controller = mediaController!!
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { controller.seekToPreviousMediaItem() }) { Text("Previous", color = Color.White, fontSize = 12.sp) }
                        TextButton(onClick = { if (controller.isPlaying) controller.pause() else controller.play() }) {
                            Text(if (controller.isPlaying) "Pause" else "Play", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { controller.seekToNextMediaItem() }) { Text("Next", color = Color.White, fontSize = 12.sp) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            shuffleEnabled = !shuffleEnabled
                            controller.shuffleModeEnabled = shuffleEnabled
                        }) { Text(if (shuffleEnabled) "Shuffle: On" else "Shuffle: Off", color = if (shuffleEnabled) Color(0xFF8BE0B0) else Color.White, fontSize = 11.sp) }
                        TextButton(onClick = {
                            repeatMode = when (repeatMode) {
                                androidx.media3.common.Player.REPEAT_MODE_OFF -> androidx.media3.common.Player.REPEAT_MODE_ALL
                                androidx.media3.common.Player.REPEAT_MODE_ALL -> androidx.media3.common.Player.REPEAT_MODE_ONE
                                else -> androidx.media3.common.Player.REPEAT_MODE_OFF
                            }
                            controller.repeatMode = repeatMode
                        }) {
                            Text("Repeat: " + when (repeatMode) {
                                androidx.media3.common.Player.REPEAT_MODE_ALL -> "All"
                                androidx.media3.common.Player.REPEAT_MODE_ONE -> "One"
                                else -> "Off"
                            }, color = Color.White, fontSize = 11.sp)
                        }
                        TextButton(onClick = {
                            playbackSpeed = when (playbackSpeed) {
                                1f -> 1.25f
                                1.25f -> 1.5f
                                1.5f -> 2f
                                else -> 1f
                            }
                            controller.setPlaybackSpeed(playbackSpeed)
                        }) { Text("Speed: ${playbackSpeed}x", color = Color.White, fontSize = 11.sp) }
                    }
                    TextButton(onClick = { showAudioQueue = !showAudioQueue }) {
                        Text(if (showAudioQueue) "Hide Queue" else "Show Queue (${audioPlaylist.size})", color = Color(0xFF8BE0B0))
                    }
                    if (showAudioQueue) {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState())
                        ) {
                            audioPlaylist.forEachIndexed { index, entry ->
                                TextButton(
                                    onClick = {
                                        controller.seekTo(index, 0L)
                                        controller.play()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        (if (index == controller.currentMediaItemIndex) "▶  " else "") + entry.first,
                                        color = if (index == controller.currentMediaItemIndex) Color(0xFF8BE0B0) else Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (audioPlaylist.isEmpty()) Text("No downloaded audio files in the queue.", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        }
                    }
                    Text("Background playback enabled • Controls also available from notification and lock screen", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            if (item.type == "Videos" && isVideoFullscreen && mediaController != null) {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Color(0x99000000)).padding(horizontal = 32.dp, vertical = 8.dp)
                ) { videoControlsContent() }
            }
            }
        }
    }
    if (pdfPreviewUri != null) {
        PdfViewerOverlay(
            uri = pdfPreviewUri!!,
            title = displayName,
            onDismiss = { pdfPreviewUri = null }
        )
    }
    if (showFileDetails) {
        val fileExtension = item.name.substringAfterLast('.', "").uppercase(Locale.ROOT).ifBlank { "Unknown" }
        val mimeType = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(fileExtension.lowercase(Locale.ROOT)) ?: "Not available"
        AlertDialog(
            onDismissRequest = { showFileDetails = false },
            title = { Text("File Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(displayName, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            if (displayName != item.name) {
                                Text("Originally \"${item.name}\"", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            }
                        }
                        IconButton(onClick = { renameTargetItem = item; renameDraft = displayName; showRenameDialog = true }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename", tint = CloudGreen, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("File type", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Text(item.type, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                    Text("Format", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Text(fileExtension, color = MaterialTheme.colorScheme.onSurface)
                    Text("MIME type", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Text(mimeType, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    Text("File size", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Text("${formatCloudFileSize(item.sizeBytes)} (${String.format(Locale.getDefault(), "%,d", item.sizeBytes)} bytes)", color = MaterialTheme.colorScheme.onSurface)
                    Text("File ID", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Text(item.id.toString(), color = MaterialTheme.colorScheme.onSurface)
                    Text("Uploaded", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Text(
                        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(item.dateSeconds * 1000L)),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        showFileDetails = false
                        onDownload()
                    }) {
                        Text("Download")
                    }
                    TextButton(onClick = { showFileDetails = false }) { Text("Close") }
                }
            }
        )
    }
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename") },
            text = {
                Column {
                    Text(
                        "This only changes the name shown in TeleSky — the file itself in your Telegram channel keeps its original name.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        singleLine = true,
                        label = { Text("Display name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (fileRenames[renameTargetItem.messageId] != null) {
                        TextButton(onClick = {
                            TelegramAuthManager.setFileDisplayName(renameTargetItem.messageId, "")
                            renameDraft = renameTargetItem.name
                            showRenameDialog = false
                        }) { Text("Reset") }
                    }
                    TextButton(onClick = {
                        TelegramAuthManager.setFileDisplayName(renameTargetItem.messageId, renameDraft)
                        showRenameDialog = false
                    }) { Text("Save") }
                    TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete downloaded file?") },
            text = {
                Text("This will delete \"${item.name}\" from your phone's Downloads folder only. The original file in your Telegram storage channel will not be deleted.")
            },
            confirmButton = {
                TextButton(onClick = {
                    val deleted = onDelete()
                    locallyDeleted = deleted
                    if (!deleted) {
                        android.widget.Toast.makeText(context, "Could not delete the downloaded copy. Please check the file location.", android.widget.Toast.LENGTH_LONG).show()
                    }
                    showDeleteConfirmation = false
                }) {
                    Text("Yes, Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun findDownloadedCloudFileUri(context: Context, fileName: String, fileType: String): Uri? {
    val folderName = when (fileType) {
        "Photos" -> "Photos"
        "Videos" -> "Videos"
        "Audio" -> "Audio"
        "Documents" -> "Documents"
        "Archives" -> "Archives"
        else -> "Other files"
    }
    val safeName = File(fileName).name
    val expectedPath = android.os.Environment.DIRECTORY_DOWNLOADS + "/My Tele Cloud/" + folderName
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.RELATIVE_PATH)
        context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            projection,
            MediaStore.MediaColumns.DISPLAY_NAME + "=?",
            arrayOf(safeName),
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                if (cursor.getString(pathColumn)?.trimEnd('/') == expectedPath.trimEnd('/')) {
                    return Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(idColumn).toString())
                }
            }
        }
    } else {
        val localFile = File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), "My Tele Cloud/$folderName/$safeName")
        if (localFile.exists()) {
            return androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", localFile)
        }
    }
    return null
}

private fun openDownloadedCloudFile(context: Context, fileName: String, fileType: String) {
    val uri = findDownloadedCloudFileUri(context, fileName, fileType)
    if (uri == null) {
        android.widget.Toast.makeText(context, "Downloaded copy not found on this device. Please download the file again.", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    val safeName = File(fileName).name
    val extension = safeName.substringAfterLast(".", "").lowercase(Locale.ROOT)
    val mime = context.contentResolver.getType(uri)
        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        ?: when (fileType) {
            "Photos" -> "image/*"
            "Videos" -> "video/*"
            "Audio" -> "audio/*"
            else -> "*/*"
        }
    val resolvedMime = when {
        mime == "application/octet-stream" && safeName.endsWith(".pdf", true) -> "application/pdf"
        mime == "application/octet-stream" && fileType == "Videos" -> "video/*"
        mime == "application/octet-stream" && fileType == "Audio" -> "audio/*"
        else -> mime
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, resolvedMime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        if (context.packageManager.queryIntentActivities(intent, 0).isEmpty()) {
            android.widget.Toast.makeText(context, "No app can preview this file. Install a compatible photo, video, audio or PDF viewer, then try again.", android.widget.Toast.LENGTH_LONG).show()
        } else {
            context.startActivity(Intent.createChooser(intent, "Preview with"))
        }
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "Could not open this file. Try downloading it again or use another compatible app.", android.widget.Toast.LENGTH_LONG).show()
    }
}


private fun findDownloadedAudioPlaylist(context: Context): List<Pair<String, Uri>> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
    val result = mutableListOf<Pair<String, Uri>>()
    val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
    val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
    val selection = "${MediaStore.Downloads.RELATIVE_PATH} = ?"
    val selectionArgs = arrayOf("Download/My Tele Cloud/Audio/")
    val sortOrder = "${MediaStore.Downloads.DATE_ADDED} ASC"
    try {
        context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn) ?: continue
                result.add(name to Uri.withAppendedPath(collection, id.toString()))
            }
        }
    } catch (_: Exception) { }
    return result
}

internal fun formatCloudFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    if (bytes < 1024 * 1024) return "${bytes / 1024} KB"
    if (bytes < 1024L * 1024L * 1024L) return String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    return String.format(Locale.getDefault(), "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

/** Year*100 + month (1-12) bucket for a file's upload date, used by the Storage Growth chart. */
private fun storageMonthKey(dateSeconds: Int): Int {
    val cal = Calendar.getInstance()
    cal.timeInMillis = dateSeconds.toLong() * 1000L
    return cal.get(Calendar.YEAR) * 100 + (cal.get(Calendar.MONTH) + 1)
}

private fun storageMonthLabel(monthKey: Int): String {
    val year = monthKey / 100
    val month = monthKey % 100
    val cal = Calendar.getInstance()
    cal.set(year, month - 1, 1)
    return SimpleDateFormat("MMM", Locale.getDefault()).format(cal.time)
}

/**
 * How many bytes were newly uploaded in each month, from the first-ever upload through the
 * current month (gaps filled in as 0), capped to the most recent 6 months so the chart stays
 * readable. This is per-month, not a running total — it answers "how much went up in June?".
 */
private fun buildStorageGrowthPoints(monthlyAdd: Map<Int, Long>): List<Pair<Int, Long>> {
    if (monthlyAdd.isEmpty()) return emptyList()
    val now = Calendar.getInstance()
    val currentKey = now.get(Calendar.YEAR) * 100 + (now.get(Calendar.MONTH) + 1)
    val earliestKey = monthlyAdd.keys.minOrNull() ?: return emptyList()
    val allKeys = mutableListOf<Int>()
    var year = earliestKey / 100
    var month = earliestKey % 100
    while (year * 100 + month <= currentKey) {
        allKeys.add(year * 100 + month)
        month += 1
        if (month > 12) { month = 1; year += 1 }
    }
    val shown = allKeys.takeLast(6)
    return shown.map { key -> key to (monthlyAdd[key] ?: 0L) }
}

@Composable
private fun TransfersPlaceholderScreen() {
    val context = LocalContext.current
    var transferFilter by remember { mutableStateOf("All") }
    val transferFilters = listOf("All", "Active", "Completed", "Failed")
    val transfers by TelegramAuthManager.downloadTransfers.collectAsState()
    val uploads by TelegramAuthManager.uploadTransfers.collectAsState()
    val activeUploads = uploads.count { it.status in setOf("Uploading", "Preparing upload", "Waiting", "Waiting for Internet") }
    val completedUploads = uploads.count { it.status == "Completed" }
    val failedUploads = uploads.count {
        it.status.contains("Failed", ignoreCase = true) ||
            it.status.contains("Interrupted", ignoreCase = true)
    }
    val completedDownloads = transfers.count { it.status.startsWith("Saved to") }
    val activeDownloads = transfers.count {
        it.status in setOf("Starting download", "Downloading", "Saving to device", "Paused", "Waiting for Internet", "Interrupted — resume available")
    }
    fun matchesTransferFilter(status: String): Boolean = when (transferFilter) {
        "Active" -> status in setOf("Uploading", "Preparing upload", "Waiting", "Waiting for Internet", "Starting download", "Downloading", "Saving to device", "Paused", "Interrupted — resume available")
        "Completed" -> status == "Completed" || status.startsWith("Saved to")
        "Failed" -> status.contains("failed", true) || status.contains("interrupted", true) || status.contains("cancelled", true)
        else -> true
    }
    val visibleUploads = uploads.asReversed().filter { matchesTransferFilter(it.status) }
    val visibleDownloads = transfers.asReversed().filter { matchesTransferFilter(it.status) }
    LaunchedEffect(Unit) {
        TelegramAuthManager.refreshUploadTransferStatuses()
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp,
                end = 20.dp,
                bottom = 20.dp
            ),
    ) {
        Text("Transfers", color = MaterialTheme.colorScheme.onSurface, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Monitor uploads and downloads", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            transferFilters.forEach { filter ->
                FilterChip(
                    selected = transferFilter == filter,
                    onClick = { transferFilter = filter },
                    label = { Text(filter, fontSize = 11.sp) }
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Active", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text("${activeUploads + activeDownloads}", color = CloudGreen, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("Completed", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text("${completedUploads + completedDownloads}", color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("Failed", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text("${failedUploads + transfers.count { it.status.contains("failed", ignoreCase = true) }}", color = MaterialTheme.colorScheme.error, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Uploads", color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (completedUploads > 0) {
                TextButton(onClick = { TelegramAuthManager.clearCompletedUploadHistory() }) {
                    Text("Clear Completed", color = CloudGreen)
                }
            }
        }
        if (uploads.isEmpty()) {
            Text("No uploads yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        } else if (visibleUploads.isEmpty()) {
            Text("No ${transferFilter.lowercase()} uploads.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        } else {
            visibleUploads.forEach { upload ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(upload.fileName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "${if (upload.sizeBytes > 0L) formatCloudFileSize(upload.sizeBytes) else "Size unavailable"}  •  ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(upload.createdAtMillis))}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(upload.status, color = if (upload.status.contains("Failed", true)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        if (upload.status == "Uploading" || upload.status == "Preparing upload" || upload.status == "Interrupted — retry available") {
                            Spacer(Modifier.height(7.dp))
                            LinearProgressIndicator(
                                progress = { upload.progress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = CloudGreen
                            )
                            Text("${upload.progress}%", color = CloudGreen, fontSize = 11.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (upload.status == "Uploading" || upload.status == "Preparing upload") {
                                TextButton(onClick = { TelegramAuthManager.cancelUpload(upload.filePath) }) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (upload.status.contains("Failed", ignoreCase = true) ||
                                upload.status.contains("Interrupted", ignoreCase = true)) {
                                TextButton(onClick = { TelegramAuthManager.removeUpload(upload.filePath) }) {
                                    Text("Remove", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { TelegramAuthManager.retryUpload(context, upload) }) {
                                    Text("Retry", color = CloudGreen)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Downloads", color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (completedDownloads > 0) {
                TextButton(onClick = { TelegramAuthManager.clearCompletedDownloadHistory() }) {
                    Text("Clear Completed", color = CloudGreen)
                }
            }
        }
        if (transfers.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.SwapVert, contentDescription = null, tint = CloudGreen, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No downloads yet", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text("Downloads and their progress will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        } else if (visibleDownloads.isEmpty()) {
            Text("No ${transferFilter.lowercase()} downloads.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        } else {
            visibleDownloads.forEach { transfer ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(transfer.fileName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "${if (transfer.sizeBytes > 0L) formatCloudFileSize(transfer.sizeBytes) else "Size unavailable"}  •  ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(transfer.createdAtMillis))}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(transfer.status, color = if (transfer.status.contains("failed", ignoreCase = true)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        if (transfer.status in setOf("Starting download", "Downloading", "Saving to device", "Paused", "Waiting for Internet", "Interrupted — resume available")) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { transfer.progress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = CloudGreen
                            )
                            Text("${transfer.progress}%", color = CloudGreen, fontSize = 11.sp)
                        }
                        if (transfer.status.contains("failed", ignoreCase = true) ||
                            transfer.status.contains("could not save", ignoreCase = true)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { TelegramAuthManager.removeDownload(transfer.fileId) }) {
                                    Text("Remove", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = {
                                    TelegramAuthManager.retryDownload(context, transfer.fileId, transfer.fileName)
                                }) {
                                    Text("Retry", color = CloudGreen)
                                }
                            }
                        }
                        if (transfer.status in setOf("Starting download", "Downloading")) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { TelegramAuthManager.pauseDownload(transfer.fileId) }) {
                                    Text("Pause", color = CloudGreen)
                                }
                                TextButton(onClick = { TelegramAuthManager.cancelDownload(transfer.fileId) }) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        } else if (transfer.status == "Paused" || transfer.status == "Waiting for Internet" || transfer.status == "Interrupted — resume available") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { TelegramAuthManager.resumeDownload(context, transfer.fileId) }) {
                                    Text("Resume", color = CloudGreen)
                                }
                                TextButton(onClick = { TelegramAuthManager.cancelDownload(transfer.fileId) }) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewCategoryCard(
    label: String,
    color: Color,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val displayLabel = when (label) {
        "Audio" -> "Audios"
        "Other files" -> "Others"
        else -> label
    }
    val icon = when (label) {
        "Photos" -> Icons.Default.Image
        "Videos" -> Icons.Default.VideoLibrary
        "Audio" -> Icons.Default.MusicNote
        "Documents" -> Icons.Default.Description
        "Archives" -> Icons.Default.Archive
        else -> Icons.Default.InsertDriveFile
    }
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Box(
                modifier = Modifier.size(34.dp).background(color.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(displayLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.5.sp)
            Text(count.toString(), color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StorageOverviewStat(
    label: String,
    count: Int,
    categoryBytes: Long,
    totalBytes: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val sizeShare = if (totalBytes > 0L) {
        (categoryBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Text(count.toString(), color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(
            if (categoryBytes > 0L) formatCloudFileSize(categoryBytes) else "0 B",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(50))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(sizeShare)
                    .height(5.dp)
                    .background(CloudGreen, RoundedCornerShape(50))
            )
        }
    }
}

@Composable
private fun LibraryGridCard(
    title: String,
    fileCount: Int,
    icon: ImageVector,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.height(88.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "$fileCount",
                    color = CloudGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LibraryCard(
    title: String,
    fileCount: Int,
    icon: ImageVector,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.height(64.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = fileCount.toString(),
                    color = CloudGreen,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LibraryMiniCard(
    title: String,
    fileCount: Int,
    icon: ImageVector,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.height(56.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(7.dp))
            Column(verticalArrangement = Arrangement.Center) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(fileCount.toString(), color = CloudGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BottomNavigationBar(
    selectedTab: String,
    onSelect: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(30.dp),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem("Home", Icons.Default.Home, selectedTab == "Home") { onSelect("Home") }
                BottomNavItem("Overview", Icons.Default.PieChart, selectedTab == "Overview") { onSelect("Overview") }
                BottomNavItem("Files", Icons.Default.Folder, selectedTab == "Files") { onSelect("Files") }
                BottomNavItem("Transfers", Icons.Default.SwapVert, selectedTab == "Transfers") { onSelect("Transfers") }
                BottomNavItem("Settings", Icons.Default.Settings, selectedTab == "Settings") { onSelect("Settings") }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .background(
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    shape = CircleShape
                )
                .padding(horizontal = 10.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            maxLines = 1,
            softWrap = false,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

private val viewerBitmapCache = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(12)

private fun cachedViewerBitmap(path: String): androidx.compose.ui.graphics.ImageBitmap? =
    synchronized(viewerBitmapCache) { viewerBitmapCache.get(path) }

private suspend fun loadViewerBitmap(path: String): androidx.compose.ui.graphics.ImageBitmap? {
    cachedViewerBitmap(path)?.let { return it }
    return withContext(Dispatchers.IO) {
        runCatching {
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap()
        }.getOrNull()?.also { synchronized(viewerBitmapCache) { viewerBitmapCache.put(path, it) } }
    }
}


private data class PhotoSection(val label: String, val items: List<CloudFileItem>)

private fun photoTimelineSections(files: List<CloudFileItem>): List<PhotoSection> {
    val cal = java.util.Calendar.getInstance()
    fun dayStart(c: java.util.Calendar): Long {
        c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }
    val today = dayStart(java.util.Calendar.getInstance())
    val dayMs = 24L * 60 * 60 * 1000
    val dayFmt = java.text.SimpleDateFormat("EEE, d MMM", Locale.getDefault())
    val monthFmt = java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val result = LinkedHashMap<String, MutableList<CloudFileItem>>()
    files.forEach { item ->
        val millis = item.dateSeconds * 1000L
        cal.timeInMillis = millis
        val start = dayStart(cal)
        val label = when {
            millis <= 0L -> "Unknown date"
            start >= today -> "Today"
            start >= today - dayMs -> "Yesterday"
            start >= today - 6 * dayMs -> dayFmt.format(java.util.Date(millis))
            else -> monthFmt.format(java.util.Date(millis))
        }
        result.getOrPut(label) { mutableListOf() }.add(item)
    }
    return result.map { PhotoSection(it.key, it.value) }
}
