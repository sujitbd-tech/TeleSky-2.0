package com.mytelecloud.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.withContext

/** Settings and scheduling for the automatic Camera backup. */
private val BackupBlue = Color(0xFF4388D8)

internal object AutoBackup {
    private const val PREFS = "my_tele_cloud_auto_backup"
    private const val PERIODIC = "telesky_auto_backup_periodic"
    private const val ONCE = "telesky_auto_backup_once"
    const val CHANNEL_ID = "telesky_backup"
    const val NOTIFICATION_ID = 4102
    const val ALERT_CHANNEL_ID = "telesky_backup_alerts"
    const val ALERT_NOTIFICATION_ID = 4103
    private const val LAST_PAUSE_ALERT_AT = "last_pause_alert_at"
    private const val PAUSE_ALERT_COOLDOWN_MS = 15 * 60_000L

    fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)
    fun chatId(context: Context) = prefs(context).getLong("chat_id", 0L)
    fun chatTitle(context: Context) = prefs(context).getString("chat_title", "") ?: ""
    fun includeVideos(context: Context) = prefs(context).getBoolean("include_videos", true)
    fun useMobileData(context: Context) = prefs(context).getBoolean("mobile_data", false)
    fun skipRoaming(context: Context) = prefs(context).getBoolean("skip_roaming", true)
    fun skipVideosOnData(context: Context) = prefs(context).getBoolean("skip_videos_on_data", true)
    fun onlyCharging(context: Context) = prefs(context).getBoolean("only_charging", false)
    fun status(context: Context) = prefs(context).getString("status", "") ?: ""
    fun setStatus(context: Context, text: String) = prefs(context).edit().putString("status", text).apply()

    data class WatchedFolder(val uri: String, val name: String, val enabled: Boolean, val lastSyncMillis: Long)

    private const val FOLDERS_KEY = "watched_folders"

    fun watchedFolders(context: Context): List<WatchedFolder> = runCatching {
        val raw = prefs(context).getString(FOLDERS_KEY, "[]") ?: "[]"
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            WatchedFolder(o.getString("uri"), o.getString("name"), o.getBoolean("enabled"), o.optLong("lastSyncMillis", 0L))
        }
    }.getOrDefault(emptyList())

    private fun saveWatchedFolders(context: Context, list: List<WatchedFolder>, reschedule: Boolean = true) {
        val array = JSONArray()
        list.forEach { folder ->
            array.put(
                JSONObject()
                    .put("uri", folder.uri)
                    .put("name", folder.name)
                    .put("enabled", folder.enabled)
                    .put("lastSyncMillis", folder.lastSyncMillis)
            )
        }
        prefs(context).edit().putString(FOLDERS_KEY, array.toString()).apply()
        if (reschedule) schedule(context)
    }

    fun anyFolderEnabled(context: Context): Boolean = watchedFolders(context).any { it.enabled }

    /** Whether the background worker has anything to do at all: Camera backup, or any watched folder. */
    fun backupActive(context: Context): Boolean = enabled(context) || anyFolderEnabled(context)

    fun addWatchedFolder(context: Context, uri: Uri, name: String) {
        val existing = watchedFolders(context)
        if (existing.any { it.uri == uri.toString() }) return
        // Only files added from this moment on — matches the Camera backup's "only new" behavior.
        saveWatchedFolders(context, existing + WatchedFolder(uri.toString(), name, true, System.currentTimeMillis()))
    }

    fun removeWatchedFolder(context: Context, uri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        saveWatchedFolders(context, watchedFolders(context).filterNot { it.uri == uri })
    }

    fun setFolderEnabled(context: Context, uri: String, value: Boolean) {
        saveWatchedFolders(context, watchedFolders(context).map { if (it.uri == uri) it.copy(enabled = value) else it })
    }

    fun advanceFolder(context: Context, uri: String, syncedThroughMillis: Long) {
        saveWatchedFolders(context, watchedFolders(context).map {
            if (it.uri == uri && syncedThroughMillis > it.lastSyncMillis) it.copy(lastSyncMillis = syncedThroughMillis) else it
        }, reschedule = false)
    }

    fun hasPermission(context: Context): Boolean {
        val needed = if (Build.VERSION.SDK_INT >= 33)
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        else listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        return needed.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    }

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    fun constraints(context: Context): Constraints {
        val network = when {
            !useMobileData(context) -> NetworkType.UNMETERED
            skipRoaming(context) -> NetworkType.NOT_ROAMING
            else -> NetworkType.CONNECTED
        }
        return Constraints.Builder()
            .setRequiredNetworkType(network)
            .setRequiresCharging(onlyCharging(context))
            .build()
    }

    /** (Re)creates the background schedule from the saved settings. */
    fun schedule(context: Context, runNow: Boolean = false) {
        val app = context.applicationContext
        val manager = WorkManager.getInstance(app)
        if (!backupActive(app)) {
            manager.cancelUniqueWork(PERIODIC)
            manager.cancelUniqueWork(ONCE)
            return
        }
        val constraints = constraints(app)
        manager.enqueueUniquePeriodicWork(
            PERIODIC, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<AutoBackupWorker>(15, TimeUnit.MINUTES).setConstraints(constraints).build()
        )
        manager.enqueueUniqueWork(
            ONCE, if (runNow) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<AutoBackupWorker>().setConstraints(constraints).build()
        )
    }

    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("enabled", value).apply()
        schedule(context)
    }

    fun put(context: Context, key: String, value: Boolean) {
        prefs(context).edit().putBoolean(key, value).apply()
        schedule(context)
    }

    fun setChannel(context: Context, channel: TelegramChannel) {
        prefs(context).edit().putLong("chat_id", channel.chatId).putString("chat_title", channel.title).apply()
    }

    /** Whether Custom Folders upload to their own separate channel instead of the Camera one. */
    fun folderUsesOwnChannel(context: Context) = prefs(context).getBoolean("folder_own_channel", false)
    fun folderChatId(context: Context) = prefs(context).getLong("folder_chat_id", 0L)
    fun folderChatTitle(context: Context) = prefs(context).getString("folder_chat_title", "") ?: ""

    fun setFolderUsesOwnChannel(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("folder_own_channel", value).apply()
    }

    fun setFolderChannel(context: Context, channel: TelegramChannel) {
        prefs(context).edit().putLong("folder_chat_id", channel.chatId).putString("folder_chat_title", channel.title).apply()
    }

    /** The chat Custom Folders should actually upload to right now: their own channel if set up, else the Camera one. */
    fun effectiveFolderChatId(context: Context): Long {
        val own = folderChatId(context)
        return if (folderUsesOwnChannel(context) && own != 0L) own else chatId(context)
    }

    private fun maxId(context: Context, uri: android.net.Uri): Long {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, "${MediaStore.MediaColumns._ID} DESC")?.use {
            if (it.moveToFirst()) return it.getLong(0)
        }
        return 0L
    }

    /** Remembers where the backup starts: from the very first photo, or only from now on. */
    suspend fun setStart(context: Context, includeExisting: Boolean) = withContext(Dispatchers.IO) {
        val edit = prefs(context).edit()
        if (includeExisting) {
            edit.putLong("last_image_id", 0L).putLong("last_video_id", 0L)
        } else {
            edit.putLong("last_image_id", maxId(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI))
                .putLong("last_video_id", maxId(context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI))
        }
        edit.apply()
    }

    data class MediaFile(val id: Long, val path: String, val name: String, val size: Long)

    /**
     * Best-effort absolute filesystem path for a Custom Folder's SAF tree Uri, when it's on the
     * primary external storage volume (the common case). Used only to avoid double-backing-up a
     * file that's already handled by the Custom Folders loop — e.g. some phones save things like
     * DCIM/Facebook, which would otherwise also match the Camera backup's "%/DCIM/%" scan below
     * and get uploaded a second time, to the Camera channel instead of the folder's own channel.
     */
    private fun primaryStoragePathFor(treeUri: Uri): String? {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        val parts = docId.split(":", limit = 2)
        if (parts.size != 2 || parts[0] != "primary") return null
        return "${Environment.getExternalStorageDirectory().absolutePath}/${parts[1]}"
    }

    fun queryNew(context: Context, video: Boolean, limit: Int = 200): List<MediaFile> {
        val uri = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val key = if (video) "last_video_id" else "last_image_id"
        val last = prefs(context).getLong(key, 0L)
        val excludedFolderPaths = watchedFolders(context).filter { it.enabled }
            .mapNotNull { runCatching { primaryStoragePathFor(Uri.parse(it.uri)) }.getOrNull() }
        val result = ArrayList<MediaFile>()
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE),
            "${MediaStore.MediaColumns._ID} > ? AND ${MediaStore.MediaColumns.DATA} LIKE ?",
            arrayOf(last.toString(), "%/DCIM/%"),
            "${MediaStore.MediaColumns._ID} ASC"
        )?.use { cursor ->
            while (cursor.moveToNext() && result.size < limit) {
                val path = cursor.getString(1) ?: continue
                if (excludedFolderPaths.any { folderPath -> path.startsWith("$folderPath/") }) continue
                val name = cursor.getString(2) ?: File(path).name
                result += MediaFile(cursor.getLong(0), path, name, cursor.getLong(3))
            }
        }
        return result
    }

    fun advance(context: Context, video: Boolean, id: Long) {
        prefs(context).edit().putLong(if (video) "last_video_id" else "last_image_id", id).apply()
    }

    fun pendingCount(context: Context): Int = runCatching {
        queryNew(context, false, 5000).size + (if (includeVideos(context)) queryNew(context, true, 5000).size else 0)
    }.getOrDefault(0)

    fun onWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    /**
     * True at most once every [PAUSE_ALERT_COOLDOWN_MS] — lets a pause/fail notification fire
     * once per episode instead of on every WorkManager retry while the same issue persists.
     */
    fun shouldAlertPause(context: Context): Boolean {
        val now = System.currentTimeMillis()
        val last = prefs(context).getLong(LAST_PAUSE_ALERT_AT, 0L)
        if (now - last < PAUSE_ALERT_COOLDOWN_MS) return false
        prefs(context).edit().putLong(LAST_PAUSE_ALERT_AT, now).apply()
        return true
    }
}

internal class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val app = context.applicationContext

    private fun notification(text: String) = run {
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(AutoBackup.CHANNEL_ID, "Auto Backup", NotificationManager.IMPORTANCE_LOW))
        }
        NotificationCompat.Builder(app, AutoBackup.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("TeleSky Auto Backup")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    /**
     * A normal (dismissible, alerting) notification for when backup actually pauses or stalls —
     * the ongoing progress notification above is low-importance/silent, so a real pause can go
     * unnoticed until the app happens to be opened. Rate-limited via [AutoBackup.shouldAlertPause]
     * so repeated retries of the same issue don't spam the user.
     */
    private fun notifyPause(text: String) {
        if (!AutoBackup.shouldAlertPause(app)) return
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(AutoBackup.ALERT_CHANNEL_ID, "Auto Backup alerts", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val n = NotificationCompat.Builder(app, AutoBackup.ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("TeleSky Auto Backup paused")
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(AutoBackup.ALERT_NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
            // Notification permission not granted — status is still visible in-app.
        }
    }

    private suspend fun show(text: String) {
        AutoBackup.setStatus(app, text)
        try {
            val n = notification(text)
            setForeground(
                if (Build.VERSION.SDK_INT >= 29)
                    ForegroundInfo(AutoBackup.NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                else ForegroundInfo(AutoBackup.NOTIFICATION_ID, n)
            )
        } catch (_: Exception) {
            // Background start limits: keep working without the notification.
        }
    }

    private suspend fun awaitUpload(path: String): Boolean {
        var lastProgress = -1
        var lastChange = System.currentTimeMillis()
        while (true) {
            val transfer = TelegramAuthManager.uploadTransfers.value.lastOrNull { it.filePath == path }
            if (transfer != null) {
                if (transfer.status == "Completed") return true
                if (transfer.status.startsWith("Failed")) return false
                if (transfer.progress != lastProgress) { lastProgress = transfer.progress; lastChange = System.currentTimeMillis() }
            }
            if (System.currentTimeMillis() - lastChange > 10 * 60_000L) return false
            delay(1000)
        }
    }

    /** Uploads one already-local file and waits for it to finish; returns false to signal a retry is needed. */
    private suspend fun uploadAndWait(chatId: Long, path: String, name: String): Boolean {
        TelegramAuthManager.sendDocument(chatId, path, name, {}, {})
        val ok = try {
            awaitUpload(path)
        } catch (e: CancellationException) {
            TelegramAuthManager.cancelUploadByPath(path, chatId)
            throw e
        }
        if (!ok) TelegramAuthManager.cancelUploadByPath(path, chatId)
        return ok
    }

    /** Copies a SAF document into a temp cache file (TDLib needs a real path), uploads it, then deletes the copy. */
    private suspend fun backupFolder(folder: AutoBackup.WatchedFolder, chatId: Long, deadline: Long): Int {
        val tree = runCatching { DocumentFile.fromTreeUri(app, Uri.parse(folder.uri)) }.getOrNull()
        if (tree == null || !tree.isDirectory) return 0
        val children = runCatching {
            tree.listFiles()
                .filter { it.isFile && it.lastModified() > folder.lastSyncMillis && it.length() > 0L }
                .sortedBy { it.lastModified() }
        }.getOrDefault(emptyList())

        var uploaded = 0
        for ((index, doc) in children.withIndex()) {
            if (System.currentTimeMillis() > deadline) break
            val name = doc.name ?: continue
            // Each file gets its own uniquely-named temp folder so the file itself keeps
            // its real name (TDLib names the uploaded document after the local file).
            val tempDir = File(app.cacheDir, "autobackup_${System.nanoTime()}")
            tempDir.mkdirs()
            val temp = File(tempDir, name)
            val copied = runCatching {
                app.contentResolver.openInputStream(doc.uri)?.use { input ->
                    FileOutputStream(temp).use { output -> input.copyTo(output) }
                } != null
            }.getOrDefault(false)
            if (!copied || !temp.isFile || temp.length() <= 0L) {
                tempDir.deleteRecursively()
                continue
            }
            show("Backing up ${index + 1}/${children.size} from ${folder.name}")
            val ok = uploadAndWait(chatId, temp.absolutePath, name)
            tempDir.deleteRecursively()
            if (!ok) {
                AutoBackup.setStatus(app, "Upload paused — will retry")
                notifyPause("A file from ${folder.name} didn't upload — will retry automatically.")
                return uploaded
            }
            AutoBackup.advanceFolder(app, folder.uri, doc.lastModified())
            uploaded++
        }
        return uploaded
    }

    override suspend fun doWork(): Result {
        if (!AutoBackup.backupActive(app)) return Result.success()
        val chatId = AutoBackup.chatId(app)
        if (chatId == 0L) {
            AutoBackup.setStatus(app, "Choose a backup channel")
            return Result.success()
        }
        val wifi = AutoBackup.onWifi(app)
        if (!wifi && !AutoBackup.useMobileData(app)) {
            AutoBackup.setStatus(app, "Waiting for Wi-Fi")
            return Result.retry()
        }
        withContext(Dispatchers.Main) { TelegramAuthManager.initialize(app) }
        var waited = 0
        while (TelegramAuthManager.state.value.stage != "ready") {
            if (waited >= 180) {
                AutoBackup.setStatus(app, "Waiting for Telegram connection")
                notifyPause("Couldn't reach Telegram in the background — will retry automatically. Opening the app can speed this up.")
                return Result.retry()
            }
            delay(1000); waited++
        }
        TelegramAuthManager.prepareChat(chatId)
        delay(1500)

        var uploaded = 0
        var pausedForRetry = false
        val deadline = System.currentTimeMillis() + 9 * 60_000L

        if (AutoBackup.enabled(app)) {
            if (!AutoBackup.hasPermission(app)) {
                AutoBackup.setStatus(app, "Photo permission needed — open Settings → Auto Backup")
            } else {
                cameraLoop@ for (video in listOf(false, true)) {
                    if (video && !AutoBackup.includeVideos(app)) continue
                    if (video && !wifi && AutoBackup.skipVideosOnData(app)) continue
                    val files = AutoBackup.queryNew(app, video)
                    for ((index, file) in files.withIndex()) {
                        if (System.currentTimeMillis() > deadline) return Result.retry()
                        val f = File(file.path)
                        if (file.name.startsWith(".") || !f.isFile || f.length() <= 0L) {
                            AutoBackup.advance(app, video, file.id); continue
                        }
                        val via = if (AutoBackup.onWifi(app)) "Wi-Fi" else "mobile data"
                        show("Backing up ${index + 1}/${files.size} (${if (video) "video" else "photo"}) via $via")
                        val ok = uploadAndWait(chatId, f.absolutePath, file.name)
                        if (!ok) {
                            AutoBackup.setStatus(app, "Upload paused — will retry")
                            notifyPause("A ${if (video) "video" else "photo"} didn't upload — will retry automatically.")
                            pausedForRetry = true
                            break@cameraLoop
                        }
                        AutoBackup.advance(app, video, file.id)
                        uploaded++
                    }
                }
            }
        }

        if (!pausedForRetry) {
            val folderChatId = AutoBackup.effectiveFolderChatId(app)
            if (folderChatId != chatId) {
                withContext(Dispatchers.Main) { TelegramAuthManager.prepareChat(folderChatId) }
                delay(500)
            }
            for (folder in AutoBackup.watchedFolders(app).filter { it.enabled }) {
                if (System.currentTimeMillis() > deadline) return Result.retry()
                uploaded += backupFolder(folder, folderChatId, deadline)
            }
        }

        if (pausedForRetry) return Result.retry()
        val time = java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.getDefault()).format(java.util.Date())
        AutoBackup.setStatus(app, if (uploaded > 0) "Backed up $uploaded file(s) • $time" else "Everything is backed up • $time")
        return Result.success()
    }
}

@Composable
internal fun AutoBackupCard() {
    var selectedTab by remember { mutableStateOf("camera") }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("camera" to "Camera", "folders" to "Custom Folders").forEach { (key, label) ->
            val active = selectedTab == key
            TextButton(
                onClick = { selectedTab = key },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.textButtonColors(
                    containerColor = if (active) BackupBlue else MaterialTheme.colorScheme.surface,
                    contentColor = if (active) Color(0xFF0B1A33) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp) }
        }
    }
    Spacer(Modifier.height(14.dp))

    if (selectedTab == "camera") CameraBackupSection() else CustomFoldersSection()
}

@Composable
private fun CameraBackupSection() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AutoBackup.enabled(context)) }
    var includeVideos by remember { mutableStateOf(AutoBackup.includeVideos(context)) }
    var mobileData by remember { mutableStateOf(AutoBackup.useMobileData(context)) }
    var skipRoaming by remember { mutableStateOf(AutoBackup.skipRoaming(context)) }
    var skipVideosOnData by remember { mutableStateOf(AutoBackup.skipVideosOnData(context)) }
    var onlyCharging by remember { mutableStateOf(AutoBackup.onlyCharging(context)) }
    var channelTitle by remember { mutableStateOf(AutoBackup.chatTitle(context)) }
    var status by remember { mutableStateOf(AutoBackup.status(context)) }
    var pending by remember { mutableStateOf(0) }
    var anyFolderOn by remember { mutableStateOf(AutoBackup.anyFolderEnabled(context)) }
    var showStartDialog by remember { mutableStateOf(false) }
    var showDataWarning by remember { mutableStateOf(false) }
    var showChannelPicker by remember { mutableStateOf(false) }
    val channels by TelegramChannelManager.channels.collectAsState()
    val selected by TelegramChannelManager.selectedChannel.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val anyActive = enabled || anyFolderOn

    LaunchedEffect(enabled) {
        while (true) {
            status = AutoBackup.status(context)
            pending = if (enabled && AutoBackup.hasPermission(context))
                withContext(Dispatchers.IO) { AutoBackup.pendingCount(context) } else 0
            anyFolderOn = AutoBackup.anyFolderEnabled(context)
            delay(4000)
        }
    }

    fun ensureChannel(): Boolean {
        if (AutoBackup.chatId(context) == 0L) {
            val channel = selected ?: return false
            AutoBackup.setChannel(context, channel)
            channelTitle = channel.title
        }
        return true
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) showStartDialog = true
        else android.widget.Toast.makeText(context, "Photo permission is needed for Auto Backup.", android.widget.Toast.LENGTH_LONG).show()
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("AUTO BACKUP", color = BackupBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text("Automatically upload new Camera photos and videos to your Telegram channel.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            SettingRow("Back up Camera", if (enabled) "On" else "Off", enabled) { turnOn ->
                if (!turnOn) { enabled = false; AutoBackup.setEnabled(context, false); status = "" }
                else if (!ensureChannel()) {
                    android.widget.Toast.makeText(context, "Choose a storage channel on the Home screen first.", android.widget.Toast.LENGTH_LONG).show()
                } else if (!AutoBackup.hasPermission(context)) permissionLauncher.launch(AutoBackup.requiredPermissions())
                else showStartDialog = true
            }
            if (anyActive) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Backup channel", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(channelTitle.ifBlank { "Not chosen" }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    TextButton(onClick = { showChannelPicker = true }) { Text("Change", color = BackupBlue) }
                }
                if (enabled) {
                    SettingRow("Include videos", "Videos can be large.", includeVideos) { includeVideos = it; AutoBackup.put(context, "include_videos", it) }
                }
                SettingRow("Use mobile data too", if (mobileData) "Data may be used. A notification will show it." else "Wi-Fi only.", mobileData) { on ->
                    if (on) showDataWarning = true else { mobileData = false; AutoBackup.put(context, "mobile_data", false) }
                }
                if (mobileData) {
                    SettingRow("Pause when roaming", "Saves money abroad.", skipRoaming) { skipRoaming = it; AutoBackup.put(context, "skip_roaming", it) }
                    if (enabled) {
                        SettingRow("Videos on Wi-Fi only", "On mobile data only photos go.", skipVideosOnData) { skipVideosOnData = it; AutoBackup.put(context, "skip_videos_on_data", it) }
                    }
                }
                SettingRow("Only while charging", "Saves battery.", onlyCharging) { onlyCharging = it; AutoBackup.put(context, "only_charging", it) }
                Spacer(Modifier.height(6.dp))
                Text(
                    buildString {
                        append(status.ifBlank { "Ready" })
                        if (pending > 0) append("\n$pending file(s) waiting")
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        AutoBackup.schedule(context, runNow = true)
                        status = "Starting…"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BackupBlue)
                ) { Text("Back up now") }
            }
        }
    }

    if (showStartDialog) {
        AlertDialog(
            onDismissRequest = { showStartDialog = false },
            title = { Text("Start Auto Backup") },
            text = { Text("Upload the photos and videos already on this phone too, or only new ones from now on?") },
            confirmButton = {
                TextButton(onClick = {
                    showStartDialog = false
                    scope.launch { AutoBackup.setStart(context, true); AutoBackup.setEnabled(context, true); AutoBackup.schedule(context, runNow = true); enabled = true }
                }) { Text("Existing + new") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showStartDialog = false
                    scope.launch { AutoBackup.setStart(context, false); AutoBackup.setEnabled(context, true); AutoBackup.schedule(context, runNow = true); enabled = true }
                }) { Text("Only new") }
            }
        )
    }
    if (showDataWarning) {
        AlertDialog(
            onDismissRequest = { showDataWarning = false },
            title = { Text("Use mobile data?") },
            text = { Text("Backing up over mobile data will use your internet pack. TeleSky will show a notification whenever a backup is running on mobile data.") },
            confirmButton = {
                TextButton(onClick = {
                    showDataWarning = false
                    mobileData = true
                    AutoBackup.put(context, "mobile_data", true)
                }) { Text("OK, allow") }
            },
            dismissButton = { TextButton(onClick = { showDataWarning = false }) { Text("Cancel") } }
        )
    }
    if (showChannelPicker) {
        var query by remember { mutableStateOf("") }
        val shown = channels.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
        fun pick(channel: TelegramChannel) {
            AutoBackup.setChannel(context, channel)
            channelTitle = channel.title
            showChannelPicker = false
        }
        AlertDialog(
            onDismissRequest = { showChannelPicker = false },
            title = { Text("Backup channel") },
            text = {
                Column {
                    CreateChannelRow(onCreated = { channel -> pick(channel) })
                    androidx.compose.material3.OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Search channel or Saved Messages") },
                        trailingIcon = {
                            if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Clear") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (channels.isEmpty()) Text("No channels loaded yet. Open Home and tap Refresh.")
                        else if (shown.isEmpty()) Text("No channel found for \"${query.trim()}\".")
                        shown.forEach { channel ->
                            TextButton(onClick = { pick(channel) }, modifier = Modifier.fillMaxWidth()) {
                                Text(channel.displayLabel, maxLines = 1, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showChannelPicker = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun CustomFoldersSection() {
    val context = LocalContext.current
    var folders by remember { mutableStateOf(AutoBackup.watchedFolders(context)) }
    var folderUsesOwnChannel by remember { mutableStateOf(AutoBackup.folderUsesOwnChannel(context)) }
    var folderChannelTitle by remember { mutableStateOf(AutoBackup.folderChatTitle(context)) }
    var showChannelPicker by remember { mutableStateOf(false) }
    val channels by TelegramChannelManager.channels.collectAsState()
    val selected by TelegramChannelManager.selectedChannel.collectAsState()

    fun ensureChannel(): Boolean {
        if (folderUsesOwnChannel) return AutoBackup.folderChatId(context) != 0L
        if (AutoBackup.chatId(context) == 0L) {
            val channel = selected ?: return false
            AutoBackup.setChannel(context, channel)
        }
        return true
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!ensureChannel()) {
            android.widget.Toast.makeText(context, "Choose a storage channel on the Home screen first.", android.widget.Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val doc = DocumentFile.fromTreeUri(context, uri)
        val name = doc?.name ?: uri.lastPathSegment ?: "Folder"
        AutoBackup.addWatchedFolder(context, uri, name)
        folders = AutoBackup.watchedFolders(context)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("CUSTOM FOLDERS", color = BackupBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Pick any folder on your phone. Any new file saved directly inside it (photo, video, audio, document, APK — anything) uploads here automatically once Wi-Fi is available. Subfolders are not included.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp
            )
            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = { folderPickerLauncher.launch(null) },
                contentPadding = PaddingValues(horizontal = 0.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = BackupBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add folder", color = BackupBlue, fontWeight = FontWeight.SemiBold)
            }
            if (folders.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                folders.forEach { folder ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(folder.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.5.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Switch(checked = folder.enabled, onCheckedChange = { value ->
                            AutoBackup.setFolderEnabled(context, folder.uri, value)
                            folders = AutoBackup.watchedFolders(context)
                        })
                        IconButton(onClick = {
                            AutoBackup.removeWatchedFolder(context, folder.uri)
                            folders = AutoBackup.watchedFolders(context)
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Remove folder", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            SettingRow(
                "Use a different channel",
                if (folderUsesOwnChannel) "Custom folders upload separately from Camera." else "Uploads to the same channel as Camera backup.",
                folderUsesOwnChannel
            ) { on ->
                folderUsesOwnChannel = on
                AutoBackup.setFolderUsesOwnChannel(context, on)
                if (on && AutoBackup.folderChatId(context) == 0L) showChannelPicker = true
            }
            if (folderUsesOwnChannel) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Custom folders channel", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(folderChannelTitle.ifBlank { "Not chosen" }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    TextButton(onClick = { showChannelPicker = true }) { Text("Change", color = BackupBlue) }
                }
            }
        }
    }

    if (showChannelPicker) {
        var query by remember { mutableStateOf("") }
        val shown = channels.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
        fun pick(channel: TelegramChannel) {
            AutoBackup.setFolderChannel(context, channel)
            folderChannelTitle = channel.title
            showChannelPicker = false
        }
        AlertDialog(
            onDismissRequest = { showChannelPicker = false },
            title = { Text("Custom folders channel") },
            text = {
                Column {
                    CreateChannelRow(onCreated = { channel -> pick(channel) })
                    androidx.compose.material3.OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Search channel or Saved Messages") },
                        trailingIcon = {
                            if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Clear") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (channels.isEmpty()) Text("No channels loaded yet. Open Home and tap Refresh.")
                        else if (shown.isEmpty()) Text("No channel found for \"${query.trim()}\".")
                        shown.forEach { channel ->
                            TextButton(onClick = { pick(channel) }, modifier = Modifier.fillMaxWidth()) {
                                Text(channel.displayLabel, maxLines = 1, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showChannelPicker = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
