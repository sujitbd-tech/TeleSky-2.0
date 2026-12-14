package com.mytelecloud.app

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private data class TeleSkyRelease(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val changelog: List<String>
)

@Composable
fun TeleSkyUpdaterCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<TeleSkyRelease?>(null) }
    var status by remember { mutableStateOf("Check whether a newer TeleSky version is available.") }
    var checking by remember { mutableStateOf(false) }
    var downloadId by remember { mutableStateOf<Long?>(null) }
    var downloadProgress by remember { mutableStateOf(0) }
    var downloadedUri by remember { mutableStateOf<Uri?>(null) }
    var isDownloading by remember { mutableStateOf(false) }

    val installSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val uri = downloadedUri
        if (uri != null && context.packageManager.canRequestPackageInstalls()) {
            openTeleSkyInstaller(context, uri)
        } else if (uri != null) {
            status = "Allow TeleSky to install unknown apps, then tap Install Update."
        }
    }

    fun installDownloadedUpdate() {
        val uri = downloadedUri ?: return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            status = "Allow installation permission for TeleSky to continue."
            installSettingsLauncher.launch(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            )
        } else {
            openTeleSkyInstaller(context, uri)
        }
    }

    LaunchedEffect(downloadId) {
        val id = downloadId ?: return@LaunchedEffect
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        isDownloading = true
        while (true) {
            val query = DownloadManager.Query().setFilterById(id)
            val cursor = manager.query(query)
            var finished = false
            cursor?.use {
                if (it.moveToFirst()) {
                    val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val soFar = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val statusCode = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    if (total > 0L) downloadProgress = ((soFar * 100L) / total).toInt().coerceIn(0, 100)
                    when (statusCode) {
                        DownloadManager.STATUS_PENDING -> {
                            status = "Download queued. Waiting for Android to start the transfer…"
                        }
                        DownloadManager.STATUS_RUNNING -> {
                            status = if (soFar > 0L) "Downloading update…" else "Connected. Waiting for APK data…"
                        }
                        DownloadManager.STATUS_PAUSED -> {
                            val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                            status = when (reason) {
                                DownloadManager.PAUSED_WAITING_TO_RETRY -> "Download temporarily paused. Android will retry automatically…"
                                DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "Waiting for an internet connection. Check Wi-Fi/mobile data…"
                                DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "Waiting for Wi-Fi. Enable Wi-Fi or allow mobile downloads…"
                                DownloadManager.PAUSED_UNKNOWN -> "Android paused the download for an unknown reason (code $reason)."
                                else -> "Download paused by Android (code $reason)."
                            }
                        }
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            val uri = manager.getUriForDownloadedFile(id)
                            if (uri == null) {
                                status = "Download completed, but Android could not open the APK."
                            } else {
                                val expected = release?.sha256.orEmpty().lowercase()
                                val actual = withContext(Dispatchers.IO) {
                                    context.contentResolver.openInputStream(uri)?.use { input ->
                                        val digest = MessageDigest.getInstance("SHA-256")
                                        val buffer = ByteArray(8192)
                                        while (true) {
                                            val count = input.read(buffer)
                                            if (count < 0) break
                                            digest.update(buffer, 0, count)
                                        }
                                        digest.digest().joinToString("") { "%02x".format(it) }
                                    }
                                }
                                if (expected.isNotBlank() && actual == expected) {
                                    downloadedUri = uri
                                    downloadProgress = 100
                                    status = "Download verified. Ready to install."
                                } else {
                                    manager.remove(id)
                                    status = "APK verification failed. The downloaded file was removed."
                                }
                            }
                            finished = true
                        }
                        DownloadManager.STATUS_FAILED -> {
                            val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                            status = "Download failed (code $reason). Please try again."
                            finished = true
                        }
                    }
                } else {
                    status = "Download could not be found."
                    finished = true
                }
            }
            if (finished) break
            delay(500)
        }
        isDownloading = false
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth()) {
                Text("APP UPDATES", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                Text("TeleSky ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp)
                Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            release?.let { latest ->
                if (latest.versionCode > BuildConfig.VERSION_CODE) {
                    Text("Version ${latest.versionName} is available.", color = MaterialTheme.colorScheme.onSurface)
                    latest.changelog.forEach { item ->
                        Text("• $item", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                } else {
                    Text("You are using the latest version.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            if (isDownloading) {
                LinearProgressIndicator(progress = { downloadProgress / 100f }, modifier = Modifier.fillMaxWidth())
                Text("$downloadProgress% downloaded", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !checking && !isDownloading,
                    onClick = {
                        scope.launch {
                            checking = true
                            status = "Checking for updates…"
                            try {
                                val latest = withContext(Dispatchers.IO) {
                                    val connection = (URL("https://raw.githubusercontent.com/sujitsaha26/TeleSky-Releases/main/latest.json").openConnection() as HttpURLConnection)
                                    connection.connectTimeout = 12000
                                    connection.readTimeout = 12000
                                    connection.requestMethod = "GET"
                                    try {
                                        if (connection.responseCode !in 200..299) error("Update server returned HTTP ${connection.responseCode}.")
                                        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                                        TeleSkyRelease(
                                            versionCode = json.getInt("versionCode"),
                                            versionName = json.getString("versionName"),
                                            apkUrl = json.getString("apkUrl"),
                                            sha256 = json.getString("sha256"),
                                            changelog = buildList {
                                                val array = json.optJSONArray("changelog")
                                                if (array != null) for (i in 0 until array.length()) add(array.getString(i))
                                            }
                                        )
                                    } finally {
                                        connection.disconnect()
                                    }
                                }
                                require(latest.apkUrl.startsWith("https://github.com/sujitsaha26/TeleSky-Releases/")) {
                                    "The update source is not trusted."
                                }
                                require(latest.sha256.matches(Regex("[a-fA-F0-9]{64}"))) {
                                    "The update checksum is invalid."
                                }
                                release = latest
                                status = if (latest.versionCode > BuildConfig.VERSION_CODE) "A new version is ready to download." else "You are using the latest version."
                            } catch (error: Exception) {
                                status = "Could not check updates: ${error.message ?: "Network error"}"
                            } finally {
                                checking = false
                            }
                        }
                    }
                ) { Text(if (checking) "Checking…" else "Check for Updates") }

                val latest = release
                if (latest != null && latest.versionCode > BuildConfig.VERSION_CODE && downloadedUri == null) {
                    Button(
                        enabled = !isDownloading,
                        onClick = {
                            try {
                                val request = DownloadManager.Request(Uri.parse(latest.apkUrl))
                                    .setTitle("TeleSky ${latest.versionName}")
                                    .setDescription("Downloading verified TeleSky update")
                                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "TeleSky-${latest.versionName}.apk")
                                    .setMimeType("application/vnd.android.package-archive")
                                    .addRequestHeader("User-Agent", "TeleSky-Android-Updater")
                                    .addRequestHeader("Accept", "application/vnd.android.package-archive, application/octet-stream")
                                    .setAllowedNetworkTypes(
                                        DownloadManager.Request.NETWORK_WIFI or DownloadManager.Request.NETWORK_MOBILE
                                    )
                                    .setAllowedOverMetered(true)
                                    .setAllowedOverRoaming(false)
                                val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                downloadProgress = 0
                                status = "Starting download…"
                                downloadId = manager.enqueue(request)
                            } catch (error: Exception) {
                                status = "Could not start download: ${error.message ?: "Unknown error"}"
                            }
                        }
                    ) { Text("Download Update") }
                }
                if (downloadedUri != null) {
                    Button(onClick = { installDownloadedUpdate() }) { Text("Install Update") }
                }
            }
        }
    }
}

private fun openTeleSkyInstaller(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
