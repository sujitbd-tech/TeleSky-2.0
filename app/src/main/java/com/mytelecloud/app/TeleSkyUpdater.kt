package com.mytelecloud.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

internal data class TeleSkyRelease(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val changelog: List<String>
)

internal data class TeleSkyUpdateState(
    val release: TeleSkyRelease? = null,
    val message: String = "Check whether a newer TeleSky version is available.",
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val apkFile: File? = null,
    val popupVisible: Boolean = false
)

/**
 * Update logic that does not depend on any screen: the download keeps running when the
 * pop-up is hidden, and both the pop-up and the Settings card show the same live state.
 */
internal object TeleSkyUpdateManager {
    private const val LATEST_JSON_URL = "https://raw.githubusercontent.com/sujitbd-tech/TeleSky-2.0/main/latest.json"
    private const val TRUSTED_PREFIX = "https://github.com/sujitbd-tech/TeleSky-2.0/"

    private val mutableState = MutableStateFlow(TeleSkyUpdateState())
    val state = mutableState.asStateFlow()
    @Volatile private var autoChecked = false

    fun isNewer(release: TeleSkyRelease?): Boolean =
        release != null && release.versionCode > BuildConfig.VERSION_CODE

    fun hidePopup() {
        mutableState.update { it.copy(popupVisible = false) }
    }

    /** Called when the app opens: one silent check per app launch. */
    fun autoCheckOnce(context: Context) {
        if (autoChecked) return
        autoChecked = true
        check(context, auto = true)
    }

    fun check(context: Context, auto: Boolean) {
        val current = mutableState.value
        if (current.checking || current.downloading) return
        val appContext = context.applicationContext
        mutableState.update { it.copy(checking = true, message = "Checking for updates…") }
        Thread {
            try {
                val latest = fetchLatest()
                val newer = isNewer(latest)
                mutableState.update {
                    it.copy(
                        release = latest,
                        checking = false,
                        message = if (newer) "A new version is ready to download." else "You are using the latest version.",
                        popupVisible = if (newer) true else it.popupVisible
                    )
                }
                if (newer) {
                    markAlreadyDownloaded(appContext, latest)
                    markPartialDownload(appContext, latest)
                }
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(
                        checking = false,
                        message = "Could not check updates: ${error.message ?: "Network error"}"
                    )
                }
            }
        }.apply { isDaemon = true; name = "TeleSky-update-check" }.start()
    }

    private fun fetchLatest(): TeleSkyRelease {
        val connection = URL("$LATEST_JSON_URL?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection
        connection.connectTimeout = 12000
        connection.readTimeout = 12000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Cache-Control", "no-cache")
        try {
            if (connection.responseCode !in 200..299) error("Update server returned HTTP ${connection.responseCode}.")
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val release = TeleSkyRelease(
                versionCode = json.getInt("versionCode"),
                versionName = json.getString("versionName"),
                apkUrl = json.getString("apkUrl"),
                sha256 = json.getString("sha256"),
                changelog = buildList {
                    val array = json.optJSONArray("changelog")
                    if (array != null) for (i in 0 until array.length()) add(array.getString(i))
                }
            )
            require(release.apkUrl.startsWith(TRUSTED_PREFIX)) { "The update source is not trusted." }
            require(release.sha256.matches(Regex("[a-fA-F0-9]{64}"))) { "The update checksum is invalid." }
            return release
        } finally {
            connection.disconnect()
        }
    }

    private fun updateDirectory(context: Context): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
        dir.mkdirs()
        return dir
    }

    private fun apkFileFor(context: Context, release: TeleSkyRelease): File =
        File(updateDirectory(context), "TeleSky-${release.versionName}.apk")

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** If an earlier attempt left a partial file on disk, show "Resume" instead of "Update". */
    private fun markPartialDownload(context: Context, release: TeleSkyRelease) {
        if (mutableState.value.apkFile != null) return
        try {
            val target = apkFileFor(context, release)
            val part = File(target.parentFile, target.name + ".part")
            if (part.isFile && part.length() > 0L) {
                mutableState.update { it.copy(downloadedBytes = part.length()) }
            }
        } catch (_: Exception) { }
    }

    /** If this version was already downloaded and verified earlier, offer Install right away. */
    private fun markAlreadyDownloaded(context: Context, release: TeleSkyRelease) {
        try {
            val file = apkFileFor(context, release)
            if (file.isFile && sha256Of(file).equals(release.sha256, ignoreCase = true)) {
                mutableState.update {
                    it.copy(apkFile = file, progress = 100, message = "Download verified. Ready to install.")
                }
            }
        } catch (_: Exception) { }
    }

    fun download(context: Context) {
        val appContext = context.applicationContext
        val release = mutableState.value.release ?: return
        if (mutableState.value.downloading || !isNewer(release)) return
        val target = apkFileFor(appContext, release)
        val part = File(target.parentFile, target.name + ".part")
        // Resume a partial download left over from before the app was closed or killed,
        // instead of throwing away progress and starting at 0% again.
        val resumeFrom = if (part.isFile) part.length() else 0L
        mutableState.update {
            it.copy(
                downloading = true, progress = 0, downloadedBytes = resumeFrom, totalBytes = 0L,
                apkFile = null, message = if (resumeFrom > 0L) "Resuming the update download…" else "Connecting to the update server…"
            )
        }
        // A plain background thread gets killed the moment the app is no longer in the
        // foreground; this foreground service keeps the process (and this thread) alive.
        UpdateForegroundService.refresh(appContext)
        Thread {
            var connection: HttpURLConnection? = null
            try {
                target.delete()
                // The file on disk might already be the complete, correct APK (e.g. the app
                // was killed right after the last byte arrived but before the rename). Skip
                // the network entirely in that case.
                if (resumeFrom > 0L && sha256Of(part).equals(release.sha256, ignoreCase = true)) {
                    if (part.renameTo(target)) {
                        mutableState.update {
                            it.copy(
                                downloading = false, progress = 100, downloadedBytes = resumeFrom,
                                totalBytes = resumeFrom, apkFile = target,
                                message = "Download verified. Ready to install.", popupVisible = true
                            )
                        }
                        return@Thread
                    }
                }
                connection = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "TeleSky-Android-Updater")
                    setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream")
                    // No compression, so the reported size matches the bytes we count.
                    setRequestProperty("Accept-Encoding", "identity")
                    if (resumeFrom > 0L) setRequestProperty("Range", "bytes=$resumeFrom-")
                }
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) error("Server returned HTTP $responseCode.")
                val resuming = resumeFrom > 0L && responseCode == HttpURLConnection.HTTP_PARTIAL
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                if (resuming) {
                    // Feed the bytes already on disk into the digest so the final checksum
                    // still covers the whole file, not just the newly downloaded part.
                    part.inputStream().use { existing ->
                        val buffer = ByteArray(256 * 1024)
                        while (true) {
                            val count = existing.read(buffer)
                            if (count < 0) break
                            digest.update(buffer, 0, count)
                            downloaded += count
                        }
                    }
                } else {
                    part.delete()
                }
                val total = (connection.contentLengthLong.coerceAtLeast(0L)).let { fromServer ->
                    if (resuming && fromServer > 0L) fromServer + downloaded else fromServer
                }
                var lastReport = 0L
                connection.inputStream.use { input ->
                    java.io.FileOutputStream(part, resuming).use { output ->
                        val buffer = ByteArray(256 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            downloaded += count
                            val now = System.nanoTime()
                            if (now - lastReport > 150_000_000L) {
                                lastReport = now
                                val percent = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                                val soFar = downloaded
                                mutableState.update {
                                    it.copy(
                                        progress = percent, downloadedBytes = soFar,
                                        totalBytes = total, message = "Downloading update…"
                                    )
                                }
                            }
                        }
                    }
                }
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(release.sha256, ignoreCase = true)) {
                    // A real mismatch (not just an interrupted download) — this file cannot
                    // be resumed into something valid, so remove it and start over next time.
                    part.delete()
                    mutableState.update {
                        it.copy(
                            downloading = false, progress = 0, downloadedBytes = 0L,
                            message = "APK verification failed. Please try again."
                        )
                    }
                    return@Thread
                }
                if (!part.renameTo(target)) error("Could not save the update file.")
                mutableState.update {
                    it.copy(
                        downloading = false, progress = 100, downloadedBytes = downloaded,
                        totalBytes = if (total > 0L) total else downloaded, apkFile = target,
                        message = "Download verified. Ready to install.",
                        popupVisible = true
                    )
                }
            } catch (error: Exception) {
                // Keep the partial file — the next attempt resumes from here instead of
                // downloading everything again from 0%.
                mutableState.update {
                    it.copy(
                        downloading = false,
                        message = "Download paused: ${error.message ?: "network error"}. Tap Resume to continue."
                    )
                }
            } finally {
                connection?.disconnect()
                UpdateForegroundService.refresh(appContext)
            }
        }.apply { isDaemon = true; name = "TeleSky-update-download" }.start()
    }

    fun install(context: Context) {
        val appContext = context.applicationContext
        val file = mutableState.value.apkFile ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appContext.packageManager.canRequestPackageInstalls()) {
            mutableState.update {
                it.copy(message = "Allow TeleSky to install apps on the next screen, then come back and tap Install Update again.")
            }
            try {
                appContext.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${appContext.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) { }
            return
        }
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(appContext, appContext.packageName + ".fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        } catch (error: Exception) {
            mutableState.update { it.copy(message = "Could not open the installer: ${error.message ?: "Unknown error"}") }
        }
    }
}

private fun formatUpdateSize(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))

@Composable
private fun UpdateProgressView(state: TeleSkyUpdateState) {
    if (state.totalBytes > 0L) {
        LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth())
        Text(
            "${state.progress}% • ${formatUpdateSize(state.downloadedBytes)} / ${formatUpdateSize(state.totalBytes)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Text(
            if (state.downloadedBytes > 0L) "${formatUpdateSize(state.downloadedBytes)} downloaded" else "Connecting…",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    }
}

/** Pop-up shown when the app opens (or after a manual check) and a newer version exists. */
@Composable
fun TeleSkyUpdatePopup() {
    val context = LocalContext.current
    val state by TeleSkyUpdateManager.state.collectAsState()
    LaunchedEffect(Unit) { TeleSkyUpdateManager.autoCheckOnce(context) }
    val release = state.release
    if (state.popupVisible && release != null && TeleSkyUpdateManager.isNewer(release)) {
        AlertDialog(
            onDismissRequest = { TeleSkyUpdateManager.hidePopup() },
            title = { Text("New version available", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TeleSky ${release.versionName} is ready. You have ${BuildConfig.VERSION_NAME}.")
                    release.changelog.forEach { item ->
                        Text("• $item", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    if (state.downloading || state.apkFile != null) {
                        Spacer(Modifier.height(4.dp))
                        if (state.downloading) UpdateProgressView(state)
                    }
                    Text(state.message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            },
            confirmButton = {
                when {
                    state.apkFile != null -> Button(onClick = { TeleSkyUpdateManager.install(context) }) { Text("Install Update") }
                    state.downloading -> Button(onClick = { }, enabled = false) { Text("Downloading…") }
                    state.downloadedBytes > 0L -> Button(onClick = { TeleSkyUpdateManager.download(context) }) { Text("Resume Download") }
                    else -> Button(onClick = { TeleSkyUpdateManager.download(context) }) { Text("Update") }
                }
            },
            dismissButton = {
                TextButton(onClick = { TeleSkyUpdateManager.hidePopup() }) {
                    Text(if (state.downloading) "Hide" else "Later")
                }
            }
        )
    }
}

@Composable
fun TeleSkyUpdaterCard() {
    val context = LocalContext.current
    val state by TeleSkyUpdateManager.state.collectAsState()
    val release = state.release
    val newer = TeleSkyUpdateManager.isNewer(release)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth()) {
                Text("APP UPDATES", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                Text("TeleSky ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp)
                Text(state.message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            if (release != null) {
                if (newer) {
                    Text("Version ${release.versionName} is available.", color = MaterialTheme.colorScheme.onSurface)
                    release.changelog.forEach { item ->
                        Text("• $item", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                } else if (state.message.isBlank()) {
                    Text("You are using the latest version.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            if (state.downloading) UpdateProgressView(state)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !state.checking && !state.downloading,
                    onClick = { TeleSkyUpdateManager.check(context, auto = false) }
                ) { Text(if (state.checking) "Checking…" else "Check for Updates") }
                if (newer && state.apkFile == null) {
                    Button(
                        enabled = !state.downloading,
                        onClick = { TeleSkyUpdateManager.download(context) }
                    ) {
                        Text(
                            when {
                                state.downloading -> "Downloading…"
                                state.downloadedBytes > 0L -> "Resume Download"
                                else -> "Download Update"
                            }
                        )
                    }
                }
                if (newer && state.apkFile != null) {
                    Button(onClick = { TeleSkyUpdateManager.install(context) }) { Text("Install Update") }
                }
            }
        }
    }
}
