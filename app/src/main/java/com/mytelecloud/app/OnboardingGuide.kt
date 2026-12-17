package com.mytelecloud.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** First-time welcome guide: shown once, right after Telegram connects for a brand-new user. */
internal object OnboardingManager {
    private const val PREFS = "my_tele_cloud_onboarding"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun completed(context: Context) = prefs(context).getBoolean("completed", false)

    fun markCompleted(context: Context) {
        prefs(context).edit().putBoolean("completed", true).apply()
    }

    /** Someone already using the app before this guide shipped should never be forced through it. */
    fun shouldShow(context: Context, alreadyHasChannel: Boolean): Boolean {
        if (completed(context)) return false
        if (alreadyHasChannel) {
            markCompleted(context)
            return false
        }
        return true
    }

    /** Lets Settings offer "Show the getting-started guide again". */
    fun reset(context: Context) {
        prefs(context).edit().putBoolean("completed", false).apply()
    }
}

private val GuideAccent = Color(0xFF6F93FF)

@Composable
internal fun OnboardingOverlay(onFinished: () -> Unit) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(0) }
    val totalSteps = 4

    // Back should step through the guide (and close it from the first step) instead of
    // falling through to the app's own exit confirmation underneath this overlay.
    BackHandler(enabled = true) {
        if (step > 0) step -= 1
        else {
            OnboardingManager.markCompleted(context)
            onFinished()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(totalSteps) { index ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(7.dp)
                            .background(
                                if (index == step) GuideAccent else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape
                            )
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Box(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                when (step) {
                    0 -> WelcomeStep()
                    1 -> ChannelSetupStep(onDone = { step = 2 })
                    2 -> AutoBackupIntroStep()
                    else -> BatteryStep()
                }
            }
            Spacer(Modifier.height(16.dp))
            if (step != 1) {
                Button(
                    onClick = {
                        if (step < totalSteps - 1) step += 1
                        else {
                            OnboardingManager.markCompleted(context)
                            onFinished()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GuideAccent, contentColor = Color.White)
                ) {
                    Text(if (step < totalSteps - 1) "Continue" else "Got it, let's go", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                if (step > 0) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = {
                        OnboardingManager.markCompleted(context)
                        onFinished()
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Skip for now", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Small "+ Create new channel" row usable anywhere a channel-picker list is shown. */
@Composable
internal fun CreateChannelRow(onCreated: (TelegramChannel) -> Unit) {
    var showCreate by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showCreate = true }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("✨", fontSize = 16.sp)
        Spacer(Modifier.width(8.dp))
        Text("Create a new private channel", color = GuideAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
    }
    if (showCreate) {
        CreateChannelDialog(
            onDismiss = { showCreate = false },
            onCreated = { showCreate = false; onCreated(it) }
        )
    }
}

@Composable
internal fun CreateChannelDialog(onDismiss: () -> Unit, onCreated: (TelegramChannel) -> Unit) {
    var name by remember { mutableStateOf("TeleSky Backup ☁️") }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        title = { Text("Create new channel") },
        text = {
            Column {
                Text(
                    "This will be a private channel only you can see.",
                    fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                if (creating) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = GuideAccent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Creating…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !creating,
                onClick = {
                    creating = true
                    error = ""
                    TelegramAuthManager.createPrivateChannel(name) { channel, message ->
                        creating = false
                        if (channel != null) onCreated(channel) else error = message ?: "Could not create the channel."
                    }
                }
            ) { Text("Create") }
        },
        dismissButton = { TextButton(enabled = !creating, onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GuideHeading(emoji: String, title: String, subtitle: String) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 48.sp)
        Spacer(Modifier.height(18.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(10.dp))
        Text(
            subtitle, fontSize = 13.5.sp, textAlign = TextAlign.Center, lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WelcomeStep() {
    Column(modifier = Modifier.fillMaxWidth()) {
        GuideHeading(
            "☁️",
            "Welcome to TeleSky",
            "Your photos, videos and files are stored safely in your own Telegram account. TeleSky just makes them easy to browse, play and organize."
        )
    }
}

@Composable
private fun ChannelSetupStep(onDone: () -> Unit) {
    var mode by remember { mutableStateOf("choose") } // choose | create | creating | existing | done
    // While picking how to get a channel, back should return to the two options first,
    // not immediately step back out of this whole guide step.
    BackHandler(enabled = mode == "create" || mode == "existing") { mode = "choose" }
    var channelName by remember { mutableStateOf("TeleSky Backup ☁️") }
    var error by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var createdTitle by remember { mutableStateOf("") }
    val channels by TelegramChannelManager.channels.collectAsState()
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxWidth()) {
        when (mode) {
            "choose" -> {
                GuideHeading(
                    "☁️", "Where should your files go?",
                    "Your photos and videos are stored in a private Telegram channel that belongs to you."
                )
                Spacer(Modifier.height(22.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { mode = "create" },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("✨", fontSize = 20.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Create a new private channel", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text("TeleSky sets up a brand-new private channel for you automatically.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        mode = "existing"
                        TelegramChannelManager.refresh()
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("📁", fontSize = 20.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Use an existing channel", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text("Pick a private channel you already have.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                    }
                }
            }
            "create" -> {
                GuideHeading(
                    "✨", "Name your channel",
                    "This will be a private channel only you can see. You can rename it anytime in Telegram."
                )
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = channelName,
                    onValueChange = { channelName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.5.sp)
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        error = ""
                        mode = "creating"
                        createdTitle = channelName
                        TelegramAuthManager.createPrivateChannel(channelName) { channel, message ->
                            if (channel != null) {
                                TelegramChannelManager.selectChannel(context, channel)
                                TelegramChannelManager.refresh()
                                mode = "done"
                            } else {
                                error = message ?: "Could not create the channel. Try again."
                                mode = "create"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GuideAccent, contentColor = Color.White)
                ) { Text("Create channel", fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { mode = "choose"; error = "" }, modifier = Modifier.fillMaxWidth()) {
                    Text("‹ Back to options", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            "creating" -> {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(40.dp))
                    CircularProgressIndicator(color = GuideAccent)
                    Spacer(Modifier.height(18.dp))
                    Text("Creating \"$createdTitle\"…", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text("This takes just a few seconds.", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            "existing" -> {
                GuideHeading("📁", "Pick your channel", "Choose the private channel TeleSky should use.")
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search channel or Saved Messages") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                val shown = channels.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
                if (channels.isEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("No channels loaded yet. Give it a moment after Telegram connects.", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (shown.isEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("No channel found for \"${query.trim()}\".", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                shown.forEach { channel ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                TelegramChannelManager.selectChannel(context, channel)
                                createdTitle = channel.title
                                mode = "done"
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (channel.isSavedMessages) "Saved Messages • Personal" else channel.title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { mode = "choose"; query = "" }, modifier = Modifier.fillMaxWidth()) {
                    Text("‹ Back to options", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            "done" -> {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(60.dp).background(Color(0xFF17302A), CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text("✓", color = Color(0xFF7BE0A8), fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(16.dp))
                    Text("All set!", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Your channel is ready and selected as your storage.", fontSize = 13.sp, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF17302A))
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("☁️", fontSize = 20.sp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(createdTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                Text("Selected • Private channel", color = Color(0xFF7BE0A8), fontSize = 11.5.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onDone,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GuideAccent, contentColor = Color.White)
                    ) { Text("Continue", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun AutoBackupIntroStep() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AutoBackup.enabled(context)) }
    Column(modifier = Modifier.fillMaxWidth()) {
        GuideHeading(
            "📤", "Back up your Camera automatically",
            "New photos and videos from your Camera folder can upload by themselves, over Wi-Fi by default."
        )
        Spacer(Modifier.height(20.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Turn on Auto Backup", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(3.dp))
                    Text("You can change this anytime in Settings.", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        AutoBackup.setEnabled(context, it)
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = GuideAccent)
                )
            }
        }
    }
}

@Composable
private fun BatteryStep() {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth()) {
        GuideHeading(
            "🔋", "One last thing: battery settings",
            "Some phones stop background apps to save battery. Allow TeleSky to run unrestricted so Auto Backup keeps working."
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                try {
                    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    val alreadyAllowed = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
                    val intent = if (alreadyAllowed) {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                    } else {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    }
                    context.startActivity(intent)
                } catch (_: Exception) { }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface)
        ) { Text("Open battery settings", fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(10.dp))
        Text(
            "This step is optional, but skipping it can make Auto Backup unreliable on some phones.",
            fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp
        )
    }
}
