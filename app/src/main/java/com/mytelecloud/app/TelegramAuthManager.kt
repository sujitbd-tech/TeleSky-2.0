package com.mytelecloud.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.webkit.MimeTypeMap
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import android.os.Handler
import android.os.Looper
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONArray
import org.json.JSONObject

data class TelegramAuthUiState(
    val stage: String = "idle",
    val message: String = "Connect your Telegram account",
    val passwordHint: String = "",
    val deliveryHint: String = "",
    val nextDeliveryHint: String = "",
    val resendAfterSeconds: Int = 0,
    val profileName: String = "",
    val profileId: Long = 0L,
    val qrLoginLink: String = ""
)

data class CloudFileItem(
    val id: Int,
    val name: String,
    val type: String,
    val sizeBytes: Long,
    val dateSeconds: Int,
    val previewFileId: Int? = null,
    val messageId: Long = 0L
)

data class CloudDownloadTransfer(
    val fileId: Int,
    val fileName: String,
    val progress: Int,
    val status: String,
    val sizeBytes: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class VideoStreamChunk(val path: String, val downloadOffset: Long, val availableBytes: Long, val complete: Boolean)

/** One plain-text message in the in-app Help & Feedback chat with the developer. */
data class FeedbackChatMessage(val id: Long, val fromMe: Boolean, val text: String, val date: Int)

data class CloudUploadTransfer(
    val filePath: String,
    val fileName: String,
    val chatId: Long,
    val progress: Int,
    val status: String,
    val sizeBytes: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

object TelegramAuthManager {
    private val mutableState = MutableStateFlow(TelegramAuthUiState())
    val state = mutableState.asStateFlow()
    private var client: Client? = null
    private val mutableProfilePhotoPath = MutableStateFlow("")
    val profilePhotoPath = mutableProfilePhotoPath.asStateFlow()
    @Volatile private var profilePhotoFileId: Int = 0
    private val profilePhotoDownloadsInFlight = ConcurrentHashMap.newKeySet<Int>()
    // Copying a finished download to the public Downloads folder can take a long time
    // for big files. It runs here so TDLib's update thread is never blocked.
    private val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { task ->
        Thread(task, "TeleSky-save").apply { isDaemon = true }
    }

    private fun reflectedField(target: Any?, vararg names: String): Any? {
        if (target == null) return null
        for (name in names) {
            try {
                val field = target.javaClass.getField(name)
                return field.get(target)
            } catch (_: Exception) { }
            try {
                val field = target.javaClass.getDeclaredField(name)
                field.isAccessible = true
                return field.get(target)
            } catch (_: Exception) { }
        }
        return null
    }

    private fun syncProfilePhoto(user: TdApi.User) {
        val photo = reflectedField(user, "profilePhoto") ?: run {
            profilePhotoFileId = 0
            mutableProfilePhotoPath.value = ""
            return
        }
        val photoFile = (reflectedField(photo, "small", "smallFile", "small_file") as? TdApi.File)
            ?: (reflectedField(photo, "big", "bigFile", "big_file") as? TdApi.File)
        if (photoFile == null || photoFile.id <= 0) {
            profilePhotoFileId = 0
            mutableProfilePhotoPath.value = ""
            return
        }
        profilePhotoFileId = photoFile.id
        val local = photoFile.local
        if (local != null && local.isDownloadingCompleted && local.path.isNotBlank() && File(local.path).isFile) {
            mutableProfilePhotoPath.value = local.path
            applicationContext?.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                ?.edit()?.putString("telegram_profile_photo_path", local.path)?.apply()
            return
        }
        val activeClient = client ?: return
        if (!profilePhotoDownloadsInFlight.add(photoFile.id)) return
        activeClient.send(TdApi.DownloadFile(photoFile.id, 8, 0L, 0L, false)) { result ->
            profilePhotoDownloadsInFlight.remove(photoFile.id)
            if (result is TdApi.File) {
                val downloaded = result.local
                if (result.id == profilePhotoFileId && downloaded != null &&
                    downloaded.isDownloadingCompleted && downloaded.path.isNotBlank() && File(downloaded.path).isFile) {
                    mutableProfilePhotoPath.value = downloaded.path
                    applicationContext?.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                        ?.edit()?.putString("telegram_profile_photo_path", downloaded.path)?.apply()
                }
            }
        }
    }

    fun refreshAccountInfo() {
        val activeClient = client ?: return
        activeClient.send(TdApi.GetMe()) { result ->
            if (result is TdApi.User) {
                val displayName = listOf(result.firstName, result.lastName)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Telegram User" }
                val current = mutableState.value
                if (current.stage == "ready") {
                    mutableState.value = current.copy(profileName = displayName, profileId = result.id)
                    syncProfilePhoto(result)
                }
            }
        }
    }

    private var initialized = false
    private var applicationContext: Context? = null
    @Volatile private var internetAvailable = true
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var phoneRequestInFlight = false
    private var phoneRetryAfterMillis = 0L
    private val uploadProgressCallbacks = ConcurrentHashMap<Int, (Int) -> Unit>()
    private val uploadFileMetadata = ConcurrentHashMap<Int, Pair<String, String>>()
    private val uploadMessageIdsByPath = ConcurrentHashMap<String, Long>()
    private val uploadRetryInFlight = ConcurrentHashMap.newKeySet<String>()
    private val downloadCallbacks = ConcurrentHashMap<Int, (TdApi.File) -> Unit>()
    private val playbackCallbacks = ConcurrentHashMap<Int, (TdApi.File) -> Unit>()
    private val downloadFileStates = ConcurrentHashMap<Int, TdApi.File>()
    private val previewCallbacks = ConcurrentHashMap<Int, (TdApi.File) -> Unit>()
    private val mutableImagePreviewPaths = MutableStateFlow<Map<Int, String>>(emptyMap())
    val imagePreviewPaths = mutableImagePreviewPaths.asStateFlow()
    private val mutableImagePreviewProgress = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val imagePreviewProgress = mutableImagePreviewProgress.asStateFlow()

    private fun reportImagePreviewProgress(file: TdApi.File) {
        val local = file.local ?: return
        val total = if (file.size > 0L) file.size else file.expectedSize
        if (total <= 0L) return
        val percent = ((local.downloadedSize * 100L) / total).toInt().coerceIn(0, 99)
        if (mutableImagePreviewProgress.value[file.id] != percent) {
            mutableImagePreviewProgress.update { it + (file.id to percent) }
        }
    }
    private val mutableVideoStreamProgress = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val videoStreamProgress = mutableVideoStreamProgress.asStateFlow()

    fun reportVideoStreamProgress(fileId: Int, percent: Int) {
        mutableVideoStreamProgress.update { it + (fileId to percent.coerceIn(0, 100)) }
    }

    fun clearVideoStreamProgress(fileId: Int) {
        mutableVideoStreamProgress.update { it - fileId }
    }

    /**
     * Requests only a bounded byte range from Telegram and waits until that range
     * is readable in TDLib's private cache. The full remote video is never requested.
     */
    fun awaitVideoStreamChunk(
        fileId: Int,
        offset: Long,
        requestedBytes: Int,
        timeoutMillis: Long = 45_000L
    ): VideoStreamChunk {
        val activeClient = client ?: throw java.io.IOException("Telegram is not connected.")
        val limit = requestedBytes.coerceAtLeast(1).toLong()
        val startLatch = CountDownLatch(1)
        val startError = AtomicReference<String?>(null)
        activeClient.send(TdApi.DownloadFile(fileId, 32, offset.coerceAtLeast(0L), 0L, false)) { result ->
            if (result is TdApi.Error) startError.set(result.message)
            startLatch.countDown()
        }
        if (!startLatch.await(15L, TimeUnit.SECONDS)) {
            throw java.io.IOException("Telegram did not start the video stream in time.")
        }
        startError.get()?.let { throw java.io.IOException(it) }

        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            val fileRef = AtomicReference<TdApi.File?>(null)
            val fileLatch = CountDownLatch(1)
            activeClient.send(TdApi.GetFile(fileId)) { result ->
                if (result is TdApi.File) fileRef.set(result)
                fileLatch.countDown()
            }
            if (!fileLatch.await(5L, TimeUnit.SECONDS)) {
                throw java.io.IOException("Timed out while checking Telegram video data.")
            }
            val file = fileRef.get()
            val local = file?.local
            if (local != null && local.path.isNotBlank() && File(local.path).isFile) {
                if (local.isDownloadingCompleted) {
                    val available = (file.size.takeIf { it > 0L } ?: file.expectedSize).coerceAtLeast(0L)
                    reportVideoStreamProgress(fileId, 100)
                    return VideoStreamChunk(local.path, 0L, available, true)
                }

                val prefixRef = AtomicReference<Long?>(null)
                val prefixLatch = CountDownLatch(1)
                activeClient.send(TdApi.GetFileDownloadedPrefixSize(fileId, offset.coerceAtLeast(0L))) { result ->
                    if (result is TdApi.FileDownloadedPrefixSize) prefixRef.set(result.size)
                    prefixLatch.countDown()
                }
                if (!prefixLatch.await(5L, TimeUnit.SECONDS)) {
                    throw java.io.IOException("Timed out while checking video buffer.")
                }
                // Wait for the complete startup range before allowing Media3 to
                // prepare the decoder. This makes 100% mean "initial buffer ready",
                // not "the first few bytes arrived".
                val available = (prefixRef.get() ?: 0L).coerceAtMost(limit)
                val rangeProgress = ((available * 99L) / limit).toInt().coerceIn(0, 99)
                reportVideoStreamProgress(fileId, rangeProgress)
                if (available >= limit) {
                    reportVideoStreamProgress(fileId, 100)
                    return VideoStreamChunk(local.path, local.downloadOffset, limit, false)
                }
            }
            Thread.sleep(40L)
        }
        throw java.io.IOException("Video stream timed out. Please try again.")
    }
    private val mutableDownloadTransfers = MutableStateFlow<List<CloudDownloadTransfer>>(emptyList())
    val downloadTransfers = mutableDownloadTransfers.asStateFlow()
    private val mutableUploadTransfers = MutableStateFlow<List<CloudUploadTransfer>>(emptyList())
    val uploadTransfers = mutableUploadTransfers.asStateFlow()

    private fun updateUploadTransfer(filePath: String, fileName: String, progress: Int, status: String, chatId: Long = TelegramChannelManager.selectedChannel.value?.chatId ?: 0L) {
        val effectiveStatus = if (!internetAvailable && status in setOf("Preparing upload", "Uploading")) "Waiting for Internet" else status
        val clampedProgress = progress.coerceIn(0, 100)
        val previous = mutableUploadTransfers.value.lastOrNull { it.filePath == filePath }
        // TDLib reports file progress many times per second. Skip updates that change
        // nothing visible, otherwise every tick rewrites the saved history and
        // restarts the notification service.
        if (previous != null && previous.status == effectiveStatus && previous.progress == clampedProgress &&
            previous.fileName == fileName && previous.chatId == chatId) return
        val actualSize = File(filePath).takeIf { it.exists() }?.length() ?: 0L
        val updated = CloudUploadTransfer(
            filePath, fileName, chatId, clampedProgress, effectiveStatus,
            actualSize.takeIf { it > 0L } ?: previous?.sizeBytes ?: 0L,
            previous?.createdAtMillis ?: System.currentTimeMillis()
        )
        mutableUploadTransfers.update { current ->
            (current.filterNot { it.filePath == filePath } + updated).takeLast(100)
        }
        persistUploadTransfers()
        applicationContext?.let { TransferForegroundService.refresh(it) }
    }

    private fun restoreUploadTransfers(context: Context) {
        val prefs = context.getSharedPreferences("my_tele_cloud_uploads", Context.MODE_PRIVATE)
        val raw = prefs.getString("history", null) ?: return
        try {
            val array = JSONArray(raw)
            val restored = mutableListOf<CloudUploadTransfer>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val oldStatus = item.optString("status")
                val status = if (oldStatus == "Uploading" || oldStatus == "Preparing upload") "Interrupted — retry available" else oldStatus
                restored += CloudUploadTransfer(item.optString("filePath"), item.optString("fileName"), item.optLong("chatId"), item.optInt("progress"), status, item.optLong("sizeBytes"), item.optLong("createdAtMillis", System.currentTimeMillis()))
            }
            mutableUploadTransfers.value = restored.takeLast(100)
        } catch (_: Exception) {
            prefs.edit().remove("history").apply()
        }
    }

    private fun persistUploadTransfers() {
        val context = applicationContext ?: return
        val array = JSONArray()
        mutableUploadTransfers.value.takeLast(100).forEach { transfer ->
            array.put(JSONObject().apply {
                put("filePath", transfer.filePath)
                put("fileName", transfer.fileName)
                put("chatId", transfer.chatId)
                put("progress", transfer.progress)
                put("status", transfer.status)
                put("sizeBytes", transfer.sizeBytes)
                put("createdAtMillis", transfer.createdAtMillis)
            })
        }
        context.getSharedPreferences("my_tele_cloud_uploads", Context.MODE_PRIVATE)
            .edit().putString("history", array.toString()).apply()
    }

    fun cancelUpload(filePath: String) {
        val activeClient = client
        val item = mutableUploadTransfers.value.lastOrNull { it.filePath == filePath } ?: return
        val messageId = uploadMessageIdsByPath[filePath]
        if (activeClient == null || messageId == null) {
            updateUploadTransfer(filePath, item.fileName, item.progress, "Cannot cancel: upload is not active yet", item.chatId)
            return
        }
        // TDLib's bundled API does not expose CancelUploadFile. Deleting the
        // outgoing message while it is still sending cancels that send operation.
        activeClient.send(TdApi.DeleteMessages(item.chatId, longArrayOf(messageId), true)) { result ->
            if (result is TdApi.Error) {
                updateUploadTransfer(filePath, item.fileName, item.progress, "Failed to cancel: ${result.message}", item.chatId)
            } else {
                uploadMessageIdsByPath.remove(filePath)
                val fileId = uploadFileMetadata.entries.firstOrNull { it.value.first == filePath }?.key
                if (fileId != null) {
                    uploadProgressCallbacks.remove(fileId)
                    uploadFileMetadata.remove(fileId)
                }
                updateUploadTransfer(filePath, item.fileName, item.progress, "Cancelled", item.chatId)
            }
        }
    }

    fun refreshUploadTransferStatuses() {
        val chatId = TelegramChannelManager.selectedChannel.value?.chatId ?: 0L
        if (chatId > 0L) reconcileUploadHistory(chatId)
    }

    private fun scanRecentChannelMessages(
        chatId: Long,
        onComplete: (List<TdApi.Message>) -> Unit
    ) {
        val activeClient = client ?: return
        val collected = mutableListOf<TdApi.Message>()
        fun loadPage(fromMessageId: Long, pageNumber: Int) {
            activeClient.send(TdApi.GetChatHistory(chatId, fromMessageId, 0, 100, false)) { result ->
                if (result !is TdApi.Messages) {
                    onComplete(collected)
                    return@send
                }
                val page = result.messages
                collected.addAll(page)
                val oldestId = page.lastOrNull()?.id ?: 0L
                if (page.isNotEmpty() && oldestId > 0L && oldestId != fromMessageId && pageNumber < 20) {
                    loadPage(oldestId, pageNumber + 1)
                } else {
                    onComplete(collected)
                }
            }
        }
        loadPage(0L, 1)
    }

    // Upload reconciliation is deliberately isolated from Library/Photo sync.
    // It runs only when the Transfers screen explicitly requests a status refresh.
    private val uploadReconciliationInFlight = ConcurrentHashMap.newKeySet<Long>()

    private fun reconcileUploadHistory(chatId: Long) {
        if (client == null || chatId <= 0L || !uploadReconciliationInFlight.add(chatId)) return
        val unresolved = mutableUploadTransfers.value.filter { transfer ->
            transfer.chatId == chatId && (
                transfer.status.contains("Failed", true) ||
                transfer.status.contains("Interrupted", true) ||
                transfer.status == "Waiting for Internet" ||
                transfer.status.startsWith("Retry", true)
            )
        }
        if (unresolved.isEmpty()) {
            uploadReconciliationInFlight.remove(chatId)
            return
        }
        try {
            scanRecentChannelMessages(chatId) { messages ->
                try {
                    val uploaded = messages.mapNotNull { message ->
                        val document = (message.content as? TdApi.MessageDocument)?.document ?: return@mapNotNull null
                        Triple(document.fileName, document.document.size, message.id)
                    }.toMutableList()
                    unresolved.forEach { transfer ->
                        val expectedName = File(transfer.fileName).name
                        val matchIndex = uploaded.indexOfFirst { (name, size, _) ->
                            File(name).name.equals(expectedName, ignoreCase = true) &&
                                (transfer.sizeBytes <= 0L || size <= 0L || size == transfer.sizeBytes)
                        }
                        if (matchIndex >= 0) {
                            uploaded.removeAt(matchIndex)
                            uploadMessageIdsByPath.remove(transfer.filePath)
                            updateUploadTransfer(transfer.filePath, transfer.fileName, 100, "Completed", transfer.chatId)
                        }
                    }
                } finally {
                    uploadReconciliationInFlight.remove(chatId)
                }
            }
        } catch (error: Exception) {
            uploadReconciliationInFlight.remove(chatId)
        }
    }

    fun retryUpload(context: Context, transfer: CloudUploadTransfer) {
        if (!uploadRetryInFlight.add(transfer.filePath)) return
        attemptUploadRetry(context, transfer, waited = 0)
    }

    /**
     * Retries an upload, but first gives Telegram a chance to reconnect if the client
     * isn't ready yet — tapping Retry used to instantly re-report the same "not connected"
     * failure without ever trying to reconnect. Polls [state] for up to ~20 seconds before
     * giving up, mirroring the wait loop already used by AutoBackupWorker.
     */
    private fun attemptUploadRetry(context: Context, transfer: CloudUploadTransfer, waited: Int) {
        val activeClient = client
        if (activeClient == null || transfer.chatId <= 0L) {
            if (waited == 0) {
                updateUploadTransfer(transfer.filePath, transfer.fileName, transfer.progress, "Reconnecting to Telegram…", transfer.chatId)
                if (!initialized) initialize(context.applicationContext)
            }
            if (waited >= 20) {
                updateUploadTransfer(transfer.filePath, transfer.fileName, transfer.progress, "Failed: Telegram is not connected.", transfer.chatId)
                uploadRetryInFlight.remove(transfer.filePath)
                return
            }
            Handler(Looper.getMainLooper()).postDelayed({
                attemptUploadRetry(context, transfer, waited + 1)
            }, 1000)
            return
        }
        try {
            scanRecentChannelMessages(transfer.chatId) { messages ->
                try {
                    val expectedName = File(transfer.fileName).name
                    val alreadyUploaded = messages.any { message ->
                        val document = (message.content as? TdApi.MessageDocument)?.document ?: return@any false
                        File(document.fileName).name.equals(expectedName, ignoreCase = true) &&
                            (transfer.sizeBytes <= 0L || document.document.size <= 0L || document.document.size == transfer.sizeBytes)
                    }
                    if (alreadyUploaded) {
                        updateUploadTransfer(transfer.filePath, transfer.fileName, 100, "Completed", transfer.chatId)
                        uploadRetryInFlight.remove(transfer.filePath)
                        return@scanRecentChannelMessages
                    }
                    val file = File(transfer.filePath)
                    if (!file.exists() || !file.isFile) {
                        updateUploadTransfer(transfer.filePath, transfer.fileName, transfer.progress, "Failed: Original file unavailable. Please select it again.", transfer.chatId)
                        uploadRetryInFlight.remove(transfer.filePath)
                        return@scanRecentChannelMessages
                    }
                    sendDocument(transfer.chatId, file.absolutePath, transfer.fileName, {}, { resultObject ->
                        if (resultObject is TdApi.Error) {
                            updateUploadTransfer(transfer.filePath, transfer.fileName, transfer.progress, "Failed: ${resultObject.message}", transfer.chatId)
                        }
                        uploadRetryInFlight.remove(transfer.filePath)
                    })
                } catch (error: Exception) {
                    updateUploadTransfer(transfer.filePath, transfer.fileName, transfer.progress, "Retry failed: ${error.message ?: "Please try again."}", transfer.chatId)
                    uploadRetryInFlight.remove(transfer.filePath)
                }
            }
        } catch (error: Exception) {
            updateUploadTransfer(transfer.filePath, transfer.fileName, transfer.progress, "Retry failed: ${error.message ?: "Please try again."}", transfer.chatId)
            uploadRetryInFlight.remove(transfer.filePath)
        }
    }
    fun clearUploadHistory() {
        mutableUploadTransfers.value = emptyList()
        persistUploadTransfers()
    }

    fun clearCompletedUploadHistory() {
        mutableUploadTransfers.value = mutableUploadTransfers.value.filterNot { it.status == "Completed" }
        persistUploadTransfers()
    }

    fun clearCompletedDownloadHistory() {
        mutableDownloadTransfers.value = mutableDownloadTransfers.value.filterNot { it.status.startsWith("Saved to") }
        persistDownloadTransfers()
    }

    /** Removes one upload entry regardless of its status — e.g. a stuck Failed item. */
    fun removeUpload(filePath: String) {
        uploadRetryInFlight.remove(filePath)
        mutableUploadTransfers.value = mutableUploadTransfers.value.filterNot { it.filePath == filePath }
        persistUploadTransfers()
    }

    /** Removes one download entry regardless of its status — e.g. a stuck Failed item. */
    fun removeDownload(fileId: Int) {
        mutableDownloadTransfers.value = mutableDownloadTransfers.value.filterNot { it.fileId == fileId }
        persistDownloadTransfers()
    }

    private fun updateDownloadTransfer(fileId: Int, fileName: String, progress: Int, status: String, sizeBytes: Long = 0L) {
        val effectiveStatus = if (!internetAvailable && status in setOf("Starting download", "Downloading")) "Waiting for Internet" else status
        val previous = mutableDownloadTransfers.value.lastOrNull { it.fileId == fileId }
        // Skip updates that change nothing visible (see updateUploadTransfer).
        if (previous != null && previous.status == effectiveStatus && previous.progress == progress &&
            previous.fileName == fileName && (sizeBytes <= 0L || sizeBytes == previous.sizeBytes)) return
        val updated = CloudDownloadTransfer(
            fileId, fileName, progress, effectiveStatus,
            sizeBytes.takeIf { it > 0L } ?: previous?.sizeBytes ?: 0L,
            previous?.createdAtMillis ?: System.currentTimeMillis()
        )
        mutableDownloadTransfers.update { current ->
            (current.filterNot { it.fileId == fileId } + updated).takeLast(100)
        }
        persistDownloadTransfers()
        applicationContext?.let { TransferForegroundService.refresh(it) }
    }

    private fun restoreDownloadTransfers(context: Context) {
        val raw = context.getSharedPreferences("my_tele_cloud_downloads", Context.MODE_PRIVATE)
            .getString("history", null) ?: return
        try {
            val array = JSONArray(raw)
            val restored = mutableListOf<CloudDownloadTransfer>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val oldStatus = item.optString("status")
                val restoredStatus = if (oldStatus in setOf("Starting download", "Downloading", "Saving to device", "Pausing")) "Interrupted — resume available" else oldStatus
                restored += CloudDownloadTransfer(
                    item.optInt("fileId"),
                    item.optString("fileName"),
                    item.optInt("progress"),
                    restoredStatus,
                    item.optLong("sizeBytes"),
                    item.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
            mutableDownloadTransfers.value = restored.takeLast(100)
        } catch (_: Exception) {
            context.getSharedPreferences("my_tele_cloud_downloads", Context.MODE_PRIVATE)
                .edit().remove("history").apply()
        }
    }

    private fun persistDownloadTransfers() {
        val context = applicationContext ?: return
        val array = JSONArray()
        mutableDownloadTransfers.value.takeLast(100).forEach { transfer ->
            array.put(JSONObject().apply {
                put("fileId", transfer.fileId)
                put("fileName", transfer.fileName)
                put("progress", transfer.progress)
                put("status", transfer.status)
                put("sizeBytes", transfer.sizeBytes)
                put("createdAtMillis", transfer.createdAtMillis)
            })
        }
        context.getSharedPreferences("my_tele_cloud_downloads", Context.MODE_PRIVATE)
            .edit().putString("history", array.toString()).apply()
    }
    private val mutableCloudFiles = MutableStateFlow<List<CloudFileItem>>(emptyList())
    val cloudFiles = mutableCloudFiles.asStateFlow()
    private val mutableFilesMessage = MutableStateFlow("")
    val filesMessage = mutableFilesMessage.asStateFlow()

    @Synchronized
    fun initialize(context: Context) {
        applicationContext = context.applicationContext
        registerNetworkMonitor(context.applicationContext)
        phoneRetryAfterMillis = context.getSharedPreferences("telegram_login_limits", Context.MODE_PRIVATE)
            .getLong("phone_retry_after", 0L)
        if (initialized) return
        // Restore the saved transfer history only when TDLib is started. Doing it again
        // (for example after the PIN lock) would mark running transfers as interrupted.
        restoreDownloadTransfers(context.applicationContext)
        restoreUploadTransfers(context.applicationContext)
        val apiId = context.getString(R.string.telegram_api_id).toIntOrNull()
        val apiHash = context.getString(R.string.telegram_api_hash)
        if (apiId == null || apiId <= 0 || apiHash.isBlank()) {
            mutableState.value = TelegramAuthUiState(
                stage = "configuration",
                message = "Telegram API credentials are not configured. Add TELEGRAM_API_ID and TELEGRAM_API_HASH in GitHub Actions secrets."
            )
            return
        }

        initialized = true
        mutableState.value = TelegramAuthUiState("connecting", "Connecting securely to Telegram…")
        client = Client.create(
            { update ->
                if (update is TdApi.UpdateUser) {
                    // Telegram sends this update for every user it sees; only our own matters.
                    val myId = mutableState.value.profileId
                    if (myId == 0L || update.user.id == myId) refreshAccountInfo()
                }
                if (update is TdApi.UpdateFile) {
                    val file = update.file
                    if (file.id == profilePhotoFileId) {
                        val localPhoto = file.local
                        if (localPhoto != null && localPhoto.isDownloadingCompleted &&
                            localPhoto.path.isNotBlank() && File(localPhoto.path).isFile) {
                            mutableProfilePhotoPath.value = localPhoto.path
                            applicationContext?.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                                ?.edit()?.putString("telegram_profile_photo_path", localPhoto.path)?.apply()
                        }
                    }
                    val progressCallback = uploadProgressCallbacks[file.id]
                    if (progressCallback != null) {
                        val totalBytes = if (file.size > 0) file.size else file.expectedSize
                        val uploadedBytes = file.remote?.uploadedSize ?: 0L
                        val progress = if (file.remote?.isUploadingCompleted == true) 100 else if (totalBytes > 0) {
                            ((uploadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                        } else 0
                        progressCallback(progress)
                        uploadFileMetadata[file.id]?.let { (path, name) ->
                            val completed = file.remote?.isUploadingCompleted == true
                            updateUploadTransfer(path, name, progress, if (completed) "Completed" else "Uploading")
                            if (completed) {
                                uploadMessageIdsByPath.remove(path)
                                refreshLibraryAfterUploads(TelegramChannelManager.selectedChannel.value?.chatId ?: 0L)
                            }
                        }
                        if (file.remote?.isUploadingCompleted == true) {
                            uploadProgressCallbacks.remove(file.id)
                            uploadFileMetadata.remove(file.id)
                        }
                    }
                }
                if (update is TdApi.UpdateFile) {
                    downloadCallbacks[update.file.id]?.invoke(update.file)
                    playbackCallbacks[update.file.id]?.invoke(update.file)
                    previewCallbacks[update.file.id]?.invoke(update.file)
                }
                if (update is TdApi.UpdateMessageSendSucceeded) {
                    handleUploadMessageSucceeded(update.oldMessageId, update.message.chatId)
                }
                if (update is TdApi.UpdateMessageSendFailed) {
                    handleUploadMessageFailed(update.oldMessageId, uploadErrorText(update))
                }
                if (update is TdApi.UpdateAuthorizationState) {
                    handleAuthorizationState(context.applicationContext, update.authorizationState, apiId, apiHash)
                }
                handleFeedbackUpdate(update)
            },
            // A single failed callback must not throw away a working, signed-in session.
            { error -> if (mutableState.value.stage != "ready") mutableState.value = TelegramAuthUiState("error", error.message ?: "TDLib update error") },
            { error -> if (mutableState.value.stage != "ready") mutableState.value = TelegramAuthUiState("error", error.message ?: "TDLib error") }
        )
    }

    private fun registerNetworkMonitor(context: Context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val current = manager.activeNetwork
        val capabilities = current?.let { manager.getNetworkCapabilities(it) }
        internetAvailable = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        if (networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            private fun isConnected(): Boolean {
                val active = manager.activeNetwork
                val caps = active?.let { manager.getNetworkCapabilities(it) }
                return caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }

            private fun refreshConnectivity(force: Boolean) {
                val connected = isConnected()
                if (!force && connected == internetAvailable) return
                internetAvailable = connected
                if (connected) {
                    mutableUploadTransfers.value.filter { it.status == "Waiting for Internet" }.forEach {
                        if (uploadMessageIdsByPath.containsKey(it.filePath)) {
                            updateUploadTransfer(it.filePath, it.fileName, it.progress, "Uploading", it.chatId)
                        } else {
                            retryUpload(context, it)
                        }
                    }
                    mutableDownloadTransfers.value.filter { it.status == "Waiting for Internet" }.forEach {
                        resumeDownload(context, it.fileId)
                    }
                } else {
                    mutableUploadTransfers.value.filter { it.status in setOf("Preparing upload", "Uploading") }.forEach {
                        updateUploadTransfer(it.filePath, it.fileName, it.progress, "Waiting for Internet", it.chatId)
                    }
                    mutableDownloadTransfers.value.filter { it.status in setOf("Starting download", "Downloading") }.forEach {
                        updateDownloadTransfer(it.fileId, it.fileName, it.progress, "Waiting for Internet", it.sizeBytes)
                    }
                }
            }

            override fun onAvailable(network: Network) = refreshConnectivity(force = true)

            // Android marks a new network as "validated" a moment AFTER onAvailable.
            // Without this callback the app kept believing it was offline after every
            // Wi-Fi/mobile-data switch, and transfers stayed on "Waiting for Internet".
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
                refreshConnectivity(force = false)

            override fun onLost(network: Network) = refreshConnectivity(force = true)
        }
        networkCallback = callback
        try {
            manager.registerNetworkCallback(
                NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),
                callback
            )
        } catch (_: Exception) {
            networkCallback = null
        }
    }

    /**
     * After LogOut (or close) TDLib destroys the client for good: the sequence is
     * LoggingOut -> Closing -> Closed. A brand-new client must be created to log in
     * again, otherwise the app stays stuck on "connecting" until it is restarted.
     */
    private fun restartClient(context: Context) {
        val appContext = context.applicationContext
        synchronized(this) {
            client = null
            initialized = false
        }
        mutableCloudFiles.value = emptyList()
        mutableFilesMessage.value = ""
        mutableImagePreviewPaths.value = emptyMap()
        mutableProfilePhotoPath.value = ""
        profilePhotoFileId = 0
        Handler(Looper.getMainLooper()).post { initialize(appContext) }
    }

    private fun uploadErrorText(update: TdApi.UpdateMessageSendFailed): String {
        val error = reflectedField(update, "error") as? TdApi.Error
        if (error != null) return error.message.ifBlank { "Error ${error.code}" }
        val legacy = reflectedField(update, "errorMessage") as? String
        return legacy?.takeIf { it.isNotBlank() } ?: "Telegram could not send the file."
    }

    private fun handleUploadMessageSucceeded(oldMessageId: Long, chatId: Long) {
        val path = uploadMessageIdsByPath.entries.firstOrNull { it.value == oldMessageId }?.key
        if (path != null) {
            uploadMessageIdsByPath.remove(path)
            val item = mutableUploadTransfers.value.lastOrNull { it.filePath == path }
            if (item != null) updateUploadTransfer(path, item.fileName, 100, "Completed", item.chatId)
            val fileId = uploadFileMetadata.entries.firstOrNull { it.value.first == path }?.key
            if (fileId != null) {
                uploadProgressCallbacks.remove(fileId)?.invoke(100)
                uploadFileMetadata.remove(fileId)
            }
        }
        // Re-index the channel now that Telegram has confirmed the final message.
        refreshLibraryAfterUploads(chatId)
    }

    private fun handleUploadMessageFailed(oldMessageId: Long, reason: String) {
        val path = uploadMessageIdsByPath.entries.firstOrNull { it.value == oldMessageId }?.key ?: return
        uploadMessageIdsByPath.remove(path)
        val fileId = uploadFileMetadata.entries.firstOrNull { it.value.first == path }?.key
        if (fileId != null) {
            uploadProgressCallbacks.remove(fileId)
            uploadFileMetadata.remove(fileId)
        }
        val item = mutableUploadTransfers.value.lastOrNull { it.filePath == path } ?: return
        updateUploadTransfer(path, item.fileName, item.progress, "Failed: $reason", item.chatId)
    }

    private fun handleAuthorizationState(context: Context, auth: TdApi.AuthorizationState, apiId: Int, apiHash: String) {
        when (auth) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                val directory = context.filesDir.absolutePath
                val parameters = TdApi.SetTdlibParameters()
                parameters.useTestDc = false
                parameters.databaseDirectory = "$directory/tdlib"
                parameters.filesDirectory = "$directory/tdlib-files"
                parameters.databaseEncryptionKey = DatabaseKeyStore.get(context)
                parameters.useFileDatabase = true
                parameters.useChatInfoDatabase = true
                parameters.useMessageDatabase = true
                parameters.useSecretChats = false
                parameters.apiId = apiId
                parameters.apiHash = apiHash
                parameters.systemLanguageCode = "en"
                parameters.deviceModel = Build.MODEL ?: "Android"
                parameters.systemVersion = Build.VERSION.RELEASE ?: ""
                parameters.applicationVersion = "1.0.0"
                client?.send(parameters) { result ->
                    if (result is TdApi.Error) {
                        mutableState.value = TelegramAuthUiState("error", result.message)
                    }
                }
                mutableState.value = TelegramAuthUiState("connecting", "Preparing your private Telegram database…")
            }
            is TdApi.AuthorizationStateWaitPhoneNumber ->
                mutableState.value = TelegramAuthUiState("phone", "Enter your Telegram phone number with country code.")
            is TdApi.AuthorizationStateWaitOtherDeviceConfirmation ->
                mutableState.value = TelegramAuthUiState(
                    stage = "qr",
                    message = "Open Telegram on your phone → Settings → Devices → Link Desktop Device, then scan this QR code.",
                    qrLoginLink = auth.link
                )
            is TdApi.AuthorizationStateWaitCode -> {
                val info = auth.codeInfo
                fun describeDelivery(type: TdApi.AuthenticationCodeType?): String {
                    if (type == null) return ""
                    return when (type.javaClass.simpleName.lowercase()) {
                        "authenticationcodetypetelegrammessage" ->
                            "Telegram app message: check the official Telegram service chat on another device where this account is already logged in."
                        "authenticationcodetypesms" ->
                            "SMS: Telegram selected a text message to the phone number shown below. Note: some non-official apps may not receive SMS login codes."
                        "authenticationcodetypecall" ->
                            "Phone call: answer the call to the number shown below and listen for the code."
                        "authenticationcodetypeflashcall" ->
                            "Flash call: check the incoming call details shown by Telegram."
                        "authenticationcodetypemissedcall" ->
                            "Missed call: Telegram expects the calling number details to be used as the code."
                        "authenticationcodetypefragment" ->
                            "Fragment delivery: Telegram selected an external code-delivery flow."
                        "authenticationcodetypefirebaseandroid" ->
                            "Firebase Android verification: this delivery method needs an additional supported Android verification step."
                        "authenticationcodetypefirebaseios" ->
                            "Firebase iOS verification was selected."
                        "authenticationcodetypesmsword" ->
                            "SMS: Telegram selected a text message containing a word."
                        "authenticationcodetypesmsphrase" ->
                            "SMS: Telegram selected a text message containing a phrase."
                        else -> "Telegram selected delivery method: ${type.javaClass.simpleName.removePrefix("AuthenticationCodeType")}."
                    }
                }
                mutableState.value = TelegramAuthUiState(
                    stage = "code",
                    message = "Telegram accepted the phone number and is waiting for the verification code.",
                    deliveryHint = "For ${info.phoneNumber}: ${describeDelivery(info.type)}",
                    nextDeliveryHint = describeDelivery(info.nextType),
                    resendAfterSeconds = info.timeout.coerceAtLeast(0)
                )
            }
            is TdApi.AuthorizationStateWaitPassword ->
                mutableState.value = TelegramAuthUiState("password", "Enter your Telegram 2-Step Verification password.", auth.passwordHint)
            is TdApi.AuthorizationStateReady -> {
                mutableState.value = TelegramAuthUiState("ready", "Telegram account connected successfully.")
                // On a cold start the screen asks for the library before TDLib is signed in
                // and that request fails. Load the saved channel's files as soon as we are ready.
                TelegramChannelManager.selectedChannel.value?.let { loadStorageFiles(it.chatId) }
                client?.send(TdApi.GetMe()) { result ->
                    if (result is TdApi.User) {
                        val displayName = listOf(result.firstName, result.lastName)
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                            .ifBlank { "Telegram User" }
                        val current = mutableState.value
                        if (current.stage == "ready") {
                            mutableState.value = current.copy(profileName = displayName, profileId = result.id)
                            val cachedPhoto = context.getSharedPreferences("my_tele_cloud_preferences", Context.MODE_PRIVATE)
                                .getString("telegram_profile_photo_path", "").orEmpty()
                            if (cachedPhoto.isNotBlank() && File(cachedPhoto).isFile) {
                                mutableProfilePhotoPath.value = cachedPhoto
                            }
                            syncProfilePhoto(result)
                        }
                        TelegramChannelManager.loadChannels(client, result.id)
                    } else {
                        TelegramChannelManager.loadChannels(client)
                    }
                }
            }
            is TdApi.AuthorizationStateWaitRegistration ->
                mutableState.value = TelegramAuthUiState("registration", "This phone number is not registered. Create the account in the official Telegram app first.")
            is TdApi.AuthorizationStateLoggingOut ->
                mutableState.value = TelegramAuthUiState("connecting", "Signing out from Telegram…")
            is TdApi.AuthorizationStateClosing -> Unit
            is TdApi.AuthorizationStateClosed -> {
                mutableState.value = TelegramAuthUiState("connecting", "Preparing Telegram login…")
                restartClient(context)
            }
            else -> mutableState.value = TelegramAuthUiState("connecting", "Telegram authorization: " + auth.javaClass.simpleName)
        }
    }

    fun sendDocument(
        chatId: Long,
        filePath: String,
        fileName: String,
        onProgress: (Int) -> Unit,
        onResult: (TdApi.Object) -> Unit
    ) {
        val activeClient = client
        if (activeClient == null) {
            onResult(TdApi.Error(500, "Telegram is not connected."))
            return
        }
        updateUploadTransfer(filePath, fileName, 0, "Preparing upload")
        val inputDocument = TdApi.InputDocument(TdApi.InputFileLocal(filePath), null, false)
        val document = TdApi.InputMessageDocument(inputDocument, null)
        val request = TdApi.SendMessage(chatId, null, null, null, null, document)
        activeClient.send(request) { result ->
            if (result is TdApi.Error) {
                updateUploadTransfer(filePath, fileName, 0, "Failed: ${result.message}")
                onResult(result)
                return@send
            }
            if (result is TdApi.Message) {
                uploadMessageIdsByPath[filePath] = result.id
                updateUploadTransfer(filePath, fileName, 0, "Uploading")
                val messageDocument = result.content as? TdApi.MessageDocument
                // Do not insert a provisional SendMessage result into the library.
                // TDLib can replace its temporary message/file identifiers after the
                // server confirms the upload. The authoritative channel-history scan
                // below indexes the final message exactly once.
                val fileId = messageDocument?.document?.document?.id
                if (fileId != null) {
                    uploadProgressCallbacks[fileId] = onProgress
                    uploadFileMetadata[fileId] = filePath to fileName
                    // Fetch the latest file state too, in case the first upload updates arrived
                    // before the callback was registered.
                    activeClient.send(TdApi.GetFile(fileId)) { fileResult ->
                        if (fileResult is TdApi.File) {
                            val file = fileResult
                            val totalBytes = if (file.size > 0) file.size else file.expectedSize
                            val uploadedBytes = file.remote?.uploadedSize ?: 0L
                            val progress = if (file.remote?.isUploadingCompleted == true) 100 else if (totalBytes > 0) {
                                ((uploadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            } else 0
                            onProgress(progress)
                            updateUploadTransfer(filePath, fileName, progress, if (file.remote?.isUploadingCompleted == true) "Completed" else "Uploading")
                            if (file.remote?.isUploadingCompleted == true) {
                                uploadProgressCallbacks.remove(fileId)
                                uploadFileMetadata.remove(fileId)
                                refreshLibraryAfterUploads(chatId)
                            }
                        }
                    }
                }
            }
            onResult(result)
        }
    }

    /** Makes sure TDLib knows the chat before a background upload sends to it. */
    fun prepareChat(chatId: Long) {
        client?.send(TdApi.GetChat(chatId)) { }
    }

    private const val FEEDBACK_USERNAME = "sujitsaha"
    @Volatile private var feedbackChatId: Long = 0L
    @Volatile private var feedbackUserId: Long = 0L
    private val mutableFeedbackMessages = MutableStateFlow<List<FeedbackChatMessage>>(emptyList())
    /** The feedback/support chat with the developer, in the order they were sent. */
    val feedbackMessages = mutableFeedbackMessages.asStateFlow()
    private val mutableFeedbackOnline = MutableStateFlow("")
    /** "online", "offline", or "" while unknown — the developer's live presence. */
    val feedbackOnlineStatus = mutableFeedbackOnline.asStateFlow()
    private val mutableFeedbackLoading = MutableStateFlow(false)
    val feedbackLoading = mutableFeedbackLoading.asStateFlow()

    private fun feedbackTextOf(message: TdApi.Message): FeedbackChatMessage? {
        val content = message.content as? TdApi.MessageText ?: return null
        return FeedbackChatMessage(message.id, message.isOutgoing, content.text.text, message.date)
    }

    private fun updateFeedbackPresence(status: TdApi.UserStatus?) {
        mutableFeedbackOnline.value = when (status) {
            is TdApi.UserStatusOnline -> "online"
            is TdApi.UserStatusOffline -> "offline"
            else -> ""
        }
    }

    private fun handleFeedbackUpdate(update: TdApi.Object) {
        if (feedbackChatId != 0L && update is TdApi.UpdateNewMessage && update.message.chatId == feedbackChatId) {
            feedbackTextOf(update.message)?.let { incoming ->
                if (incoming.id in loadHiddenFeedbackIds()) return
                val current = mutableFeedbackMessages.value
                if (current.none { it.id == incoming.id }) mutableFeedbackMessages.value = current + incoming
            }
        }
        if (feedbackUserId != 0L && update is TdApi.UpdateUserStatus && update.userId == feedbackUserId) {
            updateFeedbackPresence(update.status)
        }
    }

    private const val FILE_RENAME_PREFS = "my_tele_cloud_renames"
    private val mutableFileRenames = MutableStateFlow<Map<Long, String>>(emptyMap())
    /** messageId -> the display name the user gave it. Purely cosmetic: the underlying
     *  Telegram document and any already-downloaded copy keep their original file name. */
    val fileRenames = mutableFileRenames.asStateFlow()
    @Volatile private var fileRenamesLoaded = false

    /** Loads the saved renames from disk once per process. Safe to call repeatedly. */
    fun ensureFileRenamesLoaded() {
        if (fileRenamesLoaded) return
        fileRenamesLoaded = true
        val prefs = applicationContext?.getSharedPreferences(FILE_RENAME_PREFS, Context.MODE_PRIVATE) ?: return
        mutableFileRenames.value = prefs.all.entries.mapNotNull { (key, value) ->
            val messageId = key.toLongOrNull() ?: return@mapNotNull null
            val name = value as? String ?: return@mapNotNull null
            messageId to name
        }.toMap()
    }

    /** Gives a file a custom display name, or clears it back to the original when [newName] is blank. */
    fun setFileDisplayName(messageId: Long, newName: String) {
        val trimmed = newName.trim()
        val prefs = applicationContext?.getSharedPreferences(FILE_RENAME_PREFS, Context.MODE_PRIVATE) ?: return
        if (trimmed.isBlank()) {
            prefs.edit().remove(messageId.toString()).apply()
            mutableFileRenames.value = mutableFileRenames.value - messageId
        } else {
            prefs.edit().putString(messageId.toString(), trimmed).apply()
            mutableFileRenames.value = mutableFileRenames.value + (messageId to trimmed)
        }
    }

    private const val FEEDBACK_PREFS = "my_tele_cloud_feedback"
    private const val FEEDBACK_HIDDEN_KEY = "hidden_message_ids"

    private fun loadHiddenFeedbackIds(): Set<Long> {
        val prefs = applicationContext?.getSharedPreferences(FEEDBACK_PREFS, Context.MODE_PRIVATE)
        return prefs?.getStringSet(FEEDBACK_HIDDEN_KEY, emptySet())
            ?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
    }

    private fun hideFeedbackMessageLocally(messageId: Long) {
        val prefs = applicationContext?.getSharedPreferences(FEEDBACK_PREFS, Context.MODE_PRIVATE) ?: return
        val updated = loadHiddenFeedbackIds().map { it.toString() }.toMutableSet().apply { add(messageId.toString()) }
        prefs.edit().putStringSet(FEEDBACK_HIDDEN_KEY, updated).apply()
    }

    /**
     * Removes one message from the in-app feedback chat view only. This never calls Telegram's
     * own delete — the message stays exactly as it is in the user's real Telegram history (and
     * the developer's), it's only hidden from this screen, on this device, from now on.
     */
    fun deleteFeedbackMessage(messageId: Long, onResult: (Boolean, String?) -> Unit) {
        hideFeedbackMessageLocally(messageId)
        mutableFeedbackMessages.value = mutableFeedbackMessages.value.filterNot { it.id == messageId }
        onResult(true, null)
    }

    /** Clears the whole feedback thread from this device's view (does not touch Telegram history). */
    fun clearFeedbackMessagesLocally() {
        mutableFeedbackMessages.value.forEach { hideFeedbackMessageLocally(it.id) }
        mutableFeedbackMessages.value = emptyList()
    }

    private fun loadFeedbackHistory(activeClient: Client) {
        activeClient.send(TdApi.GetChatHistory(feedbackChatId, 0, 0, 50, false)) { result ->
            mutableFeedbackLoading.value = false
            if (result is TdApi.Messages) {
                val hidden = loadHiddenFeedbackIds()
                val list = result.messages.filterNotNull().mapNotNull { feedbackTextOf(it) }
                    .filterNot { it.id in hidden }
                    .sortedBy { it.date }
                mutableFeedbackMessages.value = list
            }
        }
    }

    /** Resolves (once) the developer's chat, loads recent history and starts watching presence/new messages. */
    fun openFeedbackChat(onReady: (Boolean, String?) -> Unit) {
        val activeClient = client
        if (activeClient == null) {
            onReady(false, "Not connected to Telegram yet.")
            return
        }
        if (feedbackChatId != 0L) {
            mutableFeedbackLoading.value = true
            loadFeedbackHistory(activeClient)
            onReady(true, null)
            return
        }
        mutableFeedbackLoading.value = true
        activeClient.send(TdApi.SearchPublicChat(FEEDBACK_USERNAME)) { chatResult ->
            when (chatResult) {
                is TdApi.Chat -> {
                    feedbackChatId = chatResult.id
                    prepareChat(feedbackChatId)
                    val type = chatResult.type
                    if (type is TdApi.ChatTypePrivate) {
                        feedbackUserId = type.userId
                        activeClient.send(TdApi.GetUser(feedbackUserId)) { userResult ->
                            if (userResult is TdApi.User) updateFeedbackPresence(userResult.status)
                        }
                    }
                    loadFeedbackHistory(activeClient)
                    onReady(true, null)
                }
                is TdApi.Error -> {
                    mutableFeedbackLoading.value = false
                    onReady(false, chatResult.message)
                }
                else -> {
                    mutableFeedbackLoading.value = false
                    onReady(false, "Could not find the support contact.")
                }
            }
        }
    }

    /**
     * Sends a feedback/bug-report message as a normal Telegram DM, from the user's own
     * account to the developer's account — no backend needed, and it shows up as a real,
     * replyable chat in the developer's Telegram.
     */
    fun sendFeedbackMessage(message: String, onResult: (Boolean, String?) -> Unit) {
        val activeClient = client
        if (activeClient == null) {
            onResult(false, "Not connected to Telegram yet.")
            return
        }
        val trimmed = message.trim()
        if (trimmed.isBlank()) {
            onResult(false, "Please write a message first.")
            return
        }
        if (feedbackChatId == 0L) {
            openFeedbackChat { ok, error ->
                if (ok) sendFeedbackMessage(message, onResult) else onResult(false, error)
            }
            return
        }
        val firstMessage = mutableFeedbackMessages.value.isEmpty()
        val body = if (firstMessage) {
            "📩 TeleSky Feedback (v${BuildConfig.VERSION_NAME} · " +
                "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE})\n\n$trimmed"
        } else trimmed
        val content = TdApi.InputMessageText(TdApi.FormattedText(body, arrayOf()), null, false)
        val request = TdApi.SendMessage(feedbackChatId, null, null, null, null, content)
        activeClient.send(request) { sendResult ->
            when (sendResult) {
                is TdApi.Message -> onResult(true, null)
                is TdApi.Error -> onResult(false, sendResult.message)
                else -> onResult(false, "Could not send the message.")
            }
        }
    }

    /** Creates a brand-new private channel for storage, used by the first-time guide. */
    fun createPrivateChannel(title: String, onResult: (TelegramChannel?, String?) -> Unit) {
        val activeClient = client
        if (activeClient == null) {
            onResult(null, "Not connected to Telegram yet.")
            return
        }
        val trimmed = title.trim().ifBlank { "TeleSky Backup" }
        activeClient.send(TdApi.CreateNewSupergroupChat(trimmed, false, true, "", null, 0, false)) { result ->
            when (result) {
                is TdApi.Chat -> {
                    prepareChat(result.id)
                    onResult(TelegramChannel(result.id, result.title), null)
                }
                is TdApi.Error -> onResult(null, result.message)
                else -> onResult(null, "Could not create the channel.")
            }
        }
    }

    /** Stops a pending upload (used when Auto Backup loses its allowed network). */
    fun cancelUploadByPath(filePath: String, chatId: Long) {
        val messageId = uploadMessageIdsByPath.remove(filePath)
        val item = mutableUploadTransfers.value.lastOrNull { it.filePath == filePath }
        if (messageId != null && chatId > 0L) {
            client?.send(TdApi.DeleteMessages(chatId, longArrayOf(messageId), true)) { }
        }
        if (item != null && item.status != "Completed") {
            updateUploadTransfer(filePath, item.fileName, item.progress, "Interrupted — retry available", item.chatId)
        }
    }

    private fun refreshLibraryAfterUploads(chatId: Long) {
        if (chatId <= 0L || TelegramChannelManager.selectedChannel.value?.chatId != chatId) return
        val stillUploading = mutableUploadTransfers.value.any { transfer ->
            transfer.chatId == chatId && transfer.status in setOf(
                "Preparing upload", "Uploading", "Waiting", "Waiting for Internet"
            )
        }
        if (!stillUploading) loadStorageFiles(chatId, forceFullReconcile = true)
    }

    fun downloadFile(
        context: Context,
        fileId: Int,
        fileName: String,
        onProgress: (Int) -> Unit,
        onResult: (Boolean, String) -> Unit,
        startOffset: Long = 0L
    ) {
        val activeClient = client
        if (activeClient == null) {
            onResult(false, "Telegram is not connected.")
            return
        }

        val appContext = context.applicationContext
        val existingProgress = mutableDownloadTransfers.value.lastOrNull { it.fileId == fileId }?.progress ?: 0
        updateDownloadTransfer(fileId, fileName, if (startOffset > 0L) existingProgress else 0, "Starting download")
        val callback: (TdApi.File) -> Unit = callback@{ file ->
            downloadFileStates[fileId] = file
            val currentStatus = mutableDownloadTransfers.value.lastOrNull { it.fileId == fileId }?.status
            if (currentStatus in setOf("Pausing", "Paused", "Cancelled")) return@callback
            val totalBytes = if (file.size > 0) file.size else file.expectedSize
            val downloadedBytes = file.local?.downloadedSize ?: 0L
            val completed = file.local?.isDownloadingCompleted == true
            val percent = if (completed) 100 else if (totalBytes > 0) {
                ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
            } else 0
            onProgress(percent)
            updateDownloadTransfer(fileId, fileName, percent, if (completed) "Saving to device" else "Downloading", totalBytes)

            if (completed && downloadCallbacks.remove(fileId) != null) {
                // Copying + verifying a big file takes a long time; never do it on TDLib's thread.
                val cachePath = file.local.path
                ioExecutor.execute {
                    try {
                        val fileType = classifyCloudFile(fileName, MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileName.substringAfterLast(".", "").lowercase()) ?: "")
                        val savedLocation = saveDownloadedFile(appContext, cachePath, fileName, fileType)
                        updateDownloadTransfer(fileId, fileName, 100, "Saved to $savedLocation")
                        onResult(true, "Saved to $savedLocation")
                        // The verified copy now lives in Downloads. Remove TDLib's duplicate cache
                        // copy so every download does not use double the phone storage.
                        // (Photos stay cached because the photo viewer reads them from there.)
                        if (fileType != "Photos") client?.send(TdApi.DeleteFile(fileId)) { }
                    } catch (error: Exception) {
                        val reason = "Download finished, but could not save the file: ${error.message ?: "Unknown error"}"
                        updateDownloadTransfer(fileId, fileName, percent, reason)
                        onResult(false, reason)
                    }
                }
            }
        }
        downloadCallbacks[fileId] = callback
        activeClient.send(TdApi.DownloadFile(fileId, 16, startOffset.coerceAtLeast(0L), 0L, false)) { result ->
            when (result) {
                is TdApi.Error -> {
                    downloadCallbacks.remove(fileId)
                    if (!internetAvailable) {
                        updateDownloadTransfer(fileId, fileName, existingProgress, "Waiting for Internet")
                    } else {
                        updateDownloadTransfer(fileId, fileName, 0, "Failed: ${result.message}")
                        onResult(false, "Download failed: ${result.message}")
                    }
                }
                is TdApi.File -> callback(result)
            }
        }
    }

    /**
     * Prepares audio in TDLib's private local cache for in-app playback.
     * This deliberately does not copy the file to the public Downloads folder.
     * TDLib still needs to finish downloading the file before ExoPlayer can open it;
     * this is temporary-cache playback, not true network streaming.
     */
    fun prepareAudioForPlayback(
        fileId: Int,
        fileName: String,
        onResult: (Boolean, String, String) -> Unit
    ) {
        val activeClient = client
        if (activeClient == null) {
            onResult(false, "", "Telegram is not connected.")
            return
        }

        activeClient.send(TdApi.GetFile(fileId)) { result ->
            when (result) {
                is TdApi.Error -> onResult(false, "", "Could not access audio: ${result.message}")
                is TdApi.File -> {
                    val local = result.local
                    if (local != null && local.isDownloadingCompleted && local.path.isNotBlank() && File(local.path).isFile) {
                        onResult(true, local.path, "Ready to play")
                        return@send
                    }

                    val callback: (TdApi.File) -> Unit = callback@{ file ->
                        val currentLocal = file.local ?: return@callback
                        if (currentLocal.isDownloadingCompleted && currentLocal.path.isNotBlank() && File(currentLocal.path).isFile) {
                            if (playbackCallbacks.remove(fileId) != null) {
                                onResult(true, currentLocal.path, "Ready to play")
                            }
                        }
                    }
                    playbackCallbacks[fileId] = callback
                    activeClient.send(TdApi.DownloadFile(fileId, 32, 0L, 0L, false)) { downloadResult ->
                        when (downloadResult) {
                            is TdApi.Error -> {
                                if (playbackCallbacks.remove(fileId) != null) {
                                    onResult(false, "", "Could not prepare audio: ${downloadResult.message}")
                                }
                            }
                            is TdApi.File -> callback(downloadResult)
                        }
                    }
                }
            }
        }
    }

    /**
     * Prepares video in TDLib's private cache for in-app playback without
     * copying it to the public Downloads folder.
     */
    fun prepareVideoForPlayback(
        fileId: Int,
        fileName: String,
        onResult: (Boolean, String, String) -> Unit
    ) {
        val activeClient = client
        if (activeClient == null) {
            onResult(false, "", "Telegram is not connected.")
            return
        }

        activeClient.send(TdApi.GetFile(fileId)) { result ->
            when (result) {
                is TdApi.Error -> onResult(false, "", "Could not access video: ${result.message}")
                is TdApi.File -> {
                    val local = result.local
                    if (local != null && local.isDownloadingCompleted &&
                        local.path.isNotBlank() && File(local.path).isFile) {
                        onResult(true, local.path, "Ready to play")
                        return@send
                    }

                    val callback: (TdApi.File) -> Unit = callback@{ file ->
                        val currentLocal = file.local ?: return@callback
                        if (currentLocal.isDownloadingCompleted &&
                            currentLocal.path.isNotBlank() && File(currentLocal.path).isFile) {
                            if (playbackCallbacks.remove(fileId) != null) {
                                onResult(true, currentLocal.path, "Ready to play")
                            }
                        }
                    }
                    playbackCallbacks[fileId] = callback
                    activeClient.send(TdApi.DownloadFile(fileId, 32, 0L, 0L, false)) { downloadResult ->
                        when (downloadResult) {
                            is TdApi.Error -> {
                                if (playbackCallbacks.remove(fileId) != null) {
                                    onResult(false, "", "Could not prepare video: ${downloadResult.message}")
                                }
                            }
                            is TdApi.File -> callback(downloadResult)
                        }
                    }
                }
            }
        }
    }

    fun retryDownload(context: Context, fileId: Int, fileName: String) {
        downloadCallbacks.remove(fileId)
        downloadFileStates.remove(fileId)
        downloadFile(context, fileId, fileName, onProgress = {}, onResult = { _, _ -> })
    }

    fun pauseDownload(fileId: Int) {
        val activeClient = client ?: return
        val transfer = mutableDownloadTransfers.value.lastOrNull { it.fileId == fileId } ?: return
        if (transfer.status !in setOf("Starting download", "Downloading")) return

        // DownloadFile downloads are not managed by TDLib's download-list pause
        // API. Cancel the current request, keep its partial local file, then
        // resume from the downloaded byte offset.
        updateDownloadTransfer(fileId, transfer.fileName, transfer.progress, "Pausing")
        activeClient.send(TdApi.CancelDownloadFile(fileId, false)) { result ->
            when (result) {
                is TdApi.Error -> updateDownloadTransfer(fileId, transfer.fileName, transfer.progress, "Pause failed: ${result.message}")
                else -> {
                    val file = downloadFileStates[fileId]
                    val total = file?.size?.takeIf { it > 0 } ?: file?.expectedSize ?: 0L
                    val downloaded = file?.local?.downloadedSize ?: 0L
                    val progress = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 99) else transfer.progress
                    updateDownloadTransfer(fileId, transfer.fileName, progress, "Paused")
                }
            }
        }
    }

    fun resumeDownload(context: Context, fileId: Int) {
        val activeClient = client ?: return
        val transfer = mutableDownloadTransfers.value.lastOrNull { it.fileId == fileId } ?: return
        if (transfer.status != "Paused" && transfer.status != "Waiting for Internet" &&
            !transfer.status.contains("Interrupted", ignoreCase = true)) return
        val file = downloadFileStates[fileId]
        if (file == null) {
            // Re-query TDLib after a process restart so we can recover its persisted
            // local file state and continue from the downloaded byte offset.
            activeClient.send(TdApi.GetFile(fileId)) { result ->
                if (result is TdApi.File) {
                    downloadFileStates[fileId] = result
                    val offset = result.local?.downloadedSize ?: 0L
                    downloadFile(
                        context,
                        fileId,
                        transfer.fileName,
                        onProgress = {},
                        onResult = { _, _ -> },
                        startOffset = offset
                    )
                } else if (result is TdApi.Error) {
                    updateDownloadTransfer(fileId, transfer.fileName, transfer.progress, "Resume failed: ${result.message}")
                } else {
                    updateDownloadTransfer(fileId, transfer.fileName, transfer.progress, "Resume failed: download state unavailable")
                }
            }
            return
        }
        val offset = file.local?.downloadedSize ?: 0L
        updateDownloadTransfer(fileId, transfer.fileName, transfer.progress, "Downloading")
        activeClient.send(TdApi.DownloadFile(fileId, 16, offset, 0L, false)) { result ->
            when (result) {
                is TdApi.Error -> updateDownloadTransfer(fileId, transfer.fileName, transfer.progress, "Resume failed: ${result.message}")
                is TdApi.File -> downloadCallbacks[fileId]?.invoke(result)
            }
        }
    }

    fun cancelDownload(fileId: Int) {
        val activeClient = client ?: return
        val transfer = mutableDownloadTransfers.value.lastOrNull { it.fileId == fileId } ?: return
        if (transfer.status !in setOf("Starting download", "Downloading", "Paused", "Waiting for Internet", "Interrupted — resume available")) return
        downloadCallbacks.remove(fileId)
        downloadFileStates.remove(fileId)
        activeClient.send(TdApi.CancelDownloadFile(fileId, false)) { result ->
            if (result is TdApi.Error) {
                updateDownloadTransfer(fileId, transfer.fileName, transfer.progress, "Cancel failed: ${result.message}")
            } else {
                updateDownloadTransfer(fileId, transfer.fileName, transfer.progress, "Cancelled")
            }
        }
    }

    private fun sha256Stream(input: java.io.InputStream): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count > 0) digest.update(buffer, 0, count)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256File(file: File): String =
        file.inputStream().use { sha256Stream(it) }

    private fun saveDownloadedFile(context: Context, sourcePath: String, fileName: String, fileType: String): String {
        val source = File(sourcePath)
        if (!source.exists() || !source.isFile) {
            throw IllegalStateException("Downloaded file is not available yet.")
        }
        val sourceHash = sha256File(source)

        val safeName = File(fileName).name
            .replace("/", "_")
            .replace("\\", "_")
            .replace(":", "_")
            .replace("*", "_")
            .replace("?", "_")
            .replace("\"", "_")
            .replace("<", "_")
            .replace(">", "_")
            .replace("|", "_")
            .ifBlank { "Downloaded file" }
        val folderName = when (fileType) {
            "Photos" -> "Photos"
            "Videos" -> "Videos"
            "Audio" -> "Audio"
            "Documents" -> "Documents"
            "Archives" -> "Archives"
            else -> "Other files"
        }

        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, MimeTypeMap.getSingleton().getMimeTypeFromExtension(safeName.substringAfterLast(".", "").lowercase()) ?: "application/octet-stream")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/My Tele Cloud/" + folderName)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val destination = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create a file in Downloads.")
            try {
                resolver.openOutputStream(destination)?.use { output ->
                    source.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IllegalStateException("Could not write the downloaded file.")
                val destinationHash = resolver.openInputStream(destination)?.use { sha256Stream(it) }
                    ?: throw IllegalStateException("Could not verify the saved file.")
                if (destinationHash != sourceHash) {
                    throw IllegalStateException("SHA-256 verification failed. The incomplete copy was removed.")
                }
                val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(destination, ready, null, null)
            } catch (error: Exception) {
                resolver.delete(destination, null, null)
                throw error
            }
            return "Downloads/My Tele Cloud/$folderName/$safeName • SHA-256 verified"
        }

        val directory = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "My Tele Cloud/$folderName")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Could not create the download folder.")
        }
        val destination = File(directory, safeName)
        source.inputStream().use { input -> destination.outputStream().use { output -> input.copyTo(output) } }
        if (sha256File(destination) != sourceHash) {
            destination.delete()
            throw IllegalStateException("SHA-256 verification failed. The incomplete copy was removed.")
        }
        return "${destination.absolutePath} • SHA-256 verified"
    }

    fun deleteDownloadedFile(context: Context, fileId: Int, fileName: String, fileType: String): Boolean {
        val folderName = when (fileType) {
            "Photos" -> "Photos"
            "Videos" -> "Videos"
            "Audio" -> "Audio"
            "Documents" -> "Documents"
            "Archives" -> "Archives"
            else -> "Other files"
        }
        val safeName = File(fileName).name
            .replace("/", "_").replace("\\", "_").replace(":", "_")
            .replace("*", "_").replace("?", "_").replace("\"", "_")
            .replace("<", "_").replace(">", "_").replace("|", "_")
        val deleted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val expectedPath = (Environment.DIRECTORY_DOWNLOADS + "/My Tele Cloud/" + folderName).trimEnd('/')
            val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.RELATIVE_PATH)
            val selection = MediaStore.MediaColumns.DISPLAY_NAME + "=?"
            var count = 0
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection, arrayOf(safeName), null
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val actualPath = cursor.getString(pathColumn)?.trimEnd('/')
                    if (actualPath == expectedPath) {
                        val uri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(idColumn).toString())
                        count += context.contentResolver.delete(uri, null, null)
                    }
                }
            }
            count > 0
        } else {
            val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "My Tele Cloud/$folderName/$safeName")
            file.exists() && file.delete()
        }
        if (deleted) updateDownloadTransfer(fileId, fileName, 0, "Deleted from device")
        return deleted
    }

    // Keep preview downloads bounded, but always move the photo currently being
    // opened to the front so it is not stuck behind background thumbnails.
    private val previewQueue = java.util.ArrayDeque<Int>()
    private val previewQueuedIds = ConcurrentHashMap.newKeySet<Int>()
    private var activePreviewDownloads = 0
    private val maxConcurrentPreviewDownloads = 8
    private val previewScheduler = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "TeleSky-photo-preview").apply { isDaemon = true }
    }

    fun loadImagePreview(fileId: Int, prioritize: Boolean = false) {
        if (fileId <= 0 || client == null || mutableImagePreviewPaths.value.containsKey(fileId)) return
        synchronized(previewQueue) {
            if (!previewQueuedIds.add(fileId)) {
                if (prioritize && previewQueue.remove(fileId)) previewQueue.addFirst(fileId)
            } else if (prioritize) {
                previewQueue.addFirst(fileId)
            } else {
                previewQueue.addLast(fileId)
            }
        }
        pumpImagePreviewQueue()
    }

    private fun pumpImagePreviewQueue() {
        val nextIds = mutableListOf<Int>()
        synchronized(previewQueue) {
            while (activePreviewDownloads < maxConcurrentPreviewDownloads && previewQueue.isNotEmpty()) {
                nextIds.add(previewQueue.removeFirst())
                activePreviewDownloads += 1
            }
        }
        nextIds.forEach(::startImagePreviewDownload)
    }

    private fun finishImagePreviewDownload(fileId: Int) {
        previewCallbacks.remove(fileId)
        previewQueuedIds.remove(fileId)
        synchronized(previewQueue) {
            activePreviewDownloads = (activePreviewDownloads - 1).coerceAtLeast(0)
        }
        pumpImagePreviewQueue()
    }

    private fun startImagePreviewDownload(fileId: Int) {
        val activeClient = client
        if (activeClient == null) {
            finishImagePreviewDownload(fileId)
            return
        }
        val finished = AtomicBoolean(false)
        val startedAt = System.currentTimeMillis()
        var pollCount = 0
        var downloadAttempts = 0

        fun finishOnce() {
            if (finished.compareAndSet(false, true)) finishImagePreviewDownload(fileId)
        }

        fun acceptIfReady(file: TdApi.File): Boolean {
            val local = file.local
            if (local != null && !local.isDownloadingCompleted) reportImagePreviewProgress(file)
            if (local != null && local.isDownloadingCompleted && local.path.isNotBlank() && File(local.path).isFile) {
                mutableImagePreviewProgress.update { it - fileId }
                mutableImagePreviewPaths.update { it + (fileId to local.path) }
                finishOnce()
                return true
            }
            return false
        }

        val callback: (TdApi.File) -> Unit = { file -> acceptIfReady(file) }
        previewCallbacks[fileId] = callback

        lateinit var pollForCompletion: () -> Unit
        fun requestDownload() {
            if (finished.get() || downloadAttempts >= 2) return
            downloadAttempts += 1
            activeClient.send(TdApi.DownloadFile(fileId, 32, 0L, 0L, false)) { result ->
                if (finished.get()) return@send
                if (result is TdApi.File && acceptIfReady(result)) return@send
                // TDLib may return before the local file is complete. Poll GetFile
                // as well as listening for UpdateFile so a missed update cannot
                // leave the preview spinner running forever.
                pollForCompletion()
            }
        }

        pollForCompletion = {
            if (!finished.get()) {
                if (System.currentTimeMillis() - startedAt > 30_000L) {
                    finishOnce()
                } else {
                    pollCount += 1
                    activeClient.send(TdApi.GetFile(fileId)) { result ->
                        if (finished.get()) return@send
                        if (result is TdApi.File && acceptIfReady(result)) return@send
                        if (pollCount == 20 && downloadAttempts < 2) requestDownload()
                        if (!finished.get()) {
                            previewScheduler.schedule({ pollForCompletion() }, 250L, java.util.concurrent.TimeUnit.MILLISECONDS)
                        }
                    }
                }
            }
        }

        activeClient.send(TdApi.GetFile(fileId)) { result ->
            if (finished.get()) return@send
            if (result is TdApi.File && acceptIfReady(result)) return@send
            requestDownload()
            if (!finished.get()) {
                previewScheduler.schedule({ pollForCompletion() }, 250L, java.util.concurrent.TimeUnit.MILLISECONDS)
            }
        }
    }

    @Volatile private var storageLoadGeneration = 0

    // Telegram can expose different TDLib file IDs for the same sent message
    // before and after upload completion. The message ID is the stable identity.
    private fun mergeCloudFiles(items: Collection<CloudFileItem>): List<CloudFileItem> {
        // Hash lookups instead of scanning the whole list for every item: a library
        // with thousands of files used to take minutes to merge (quadratic time).
        val merged = ArrayList<CloudFileItem>(items.size)
        val idIndex = HashMap<Int, Int>()
        val messageIndex = HashMap<Long, Int>()
        items.forEach { item ->
            val existingIndex = idIndex[item.id]
                ?: if (item.messageId > 0L) messageIndex[item.messageId] else null
            if (existingIndex != null) {
                val old = merged[existingIndex]
                if (idIndex[old.id] == existingIndex) idIndex.remove(old.id)
                if (old.messageId > 0L && messageIndex[old.messageId] == existingIndex) messageIndex.remove(old.messageId)
                merged[existingIndex] = item
                idIndex[item.id] = existingIndex
                if (item.messageId > 0L) messageIndex[item.messageId] = existingIndex
            } else {
                merged.add(item)
                idIndex[item.id] = merged.size - 1
                if (item.messageId > 0L) messageIndex[item.messageId] = merged.size - 1
            }
        }
        // The list screen uses the file id as a key, so ids must be unique.
        return merged.distinctBy { it.id }.sortedByDescending { it.dateSeconds }
    }

    private fun putCloudFile(collected: LinkedHashMap<Int, CloudFileItem>, item: CloudFileItem) {
        val duplicateKeys = collected.entries.filter { (_, existing) ->
            existing.id == item.id ||
                (item.messageId > 0L && existing.messageId == item.messageId)
        }.map { it.key }
        duplicateKeys.forEach(collected::remove)
        collected[item.id] = item
    }

    private fun encodeCloudFiles(items: Collection<CloudFileItem>): String {
        val array = JSONArray()
        items.forEach { file ->
            array.put(JSONObject().apply {
                put("id", file.id)
                put("name", file.name)
                put("type", file.type)
                put("sizeBytes", file.sizeBytes)
                put("dateSeconds", file.dateSeconds)
                put("previewFileId", file.previewFileId ?: -1)
                put("messageId", file.messageId)
            })
        }
        return array.toString()
    }

    private fun decodeCloudFiles(raw: String?): List<CloudFileItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            mergeCloudFiles(buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optInt("id", 0)
                    if (id <= 0) continue
                    add(CloudFileItem(
                        id = id,
                        name = item.optString("name", "File"),
                        type = item.optString("type", "Other"),
                        sizeBytes = item.optLong("sizeBytes"),
                        dateSeconds = item.optInt("dateSeconds"),
                        previewFileId = item.optInt("previewFileId", -1).takeIf { it > 0 },
                        messageId = item.optLong("messageId")
                    ))
                }
            })
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun sha256Text(value: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun readCloudFilesCache(chatId: Long): List<CloudFileItem> {
        val context = applicationContext ?: return emptyList()
        val prefs = context.getSharedPreferences("my_tele_cloud_file_cache", Context.MODE_PRIVATE)
        val raw = prefs.getString(chatId.toString(), null) ?: return emptyList()
        val expectedHash = prefs.getString("${chatId}_cache_sha256", null)
        if (!expectedHash.isNullOrBlank() && expectedHash != sha256Text(raw)) {
            return emptyList()
        }
        return decodeCloudFiles(raw)
    }

    private fun syncPrefsForChat(chatId: Long) =
        applicationContext?.getSharedPreferences("my_tele_cloud_file_cache", Context.MODE_PRIVATE)

    private fun persistCloudFilesCache(chatId: Long, items: List<CloudFileItem>) {
        val raw = encodeCloudFiles(items)
        syncPrefsForChat(chatId)?.edit()
            ?.putString(chatId.toString(), raw)
            ?.putString("${chatId}_cache_sha256", sha256Text(raw))
            ?.apply()
    }

    fun loadStorageFiles(chatId: Long, forceFullReconcile: Boolean = false) {
        val activeClient = client
        if (activeClient == null) {
            mutableFilesMessage.value = "Telegram is not connected."
            return
        }
        // Keep gallery/library sync independent from upload-history reconciliation.
        // The latter can scan up to 2,000 Telegram messages and must not compete
        // with photo metadata and preview requests when Photos is opened.
        val generation = synchronized(this) { ++storageLoadGeneration }
        val cachedFiles = readCloudFilesCache(chatId)
        val syncPrefs = applicationContext?.getSharedPreferences("my_tele_cloud_file_cache", Context.MODE_PRIVATE)
        val lastFullSync = syncPrefs?.getLong("${chatId}_full_sync_at", 0L) ?: 0L
        val fullSyncVersion = syncPrefs?.getInt("${chatId}_full_sync_version", 0) ?: 0
        // Force one complete scan for older installations, then run a weekly
        // integrity reconciliation. Regular app opens only fetch messages newer
        // than the newest cached message, avoiding repeated full-channel scans.
        val fullReconcile = forceFullReconcile || cachedFiles.isEmpty() ||
            fullSyncVersion < 4 ||
            System.currentTimeMillis() - lastFullSync >= 7L * 24L * 60L * 60L * 1000L
        val checkpointCursor = if (forceFullReconcile) 0L else
            (syncPrefs?.getLong("${chatId}_full_sync_checkpoint_cursor", 0L) ?: 0L)
        val checkpointItems = decodeCloudFiles(
            syncPrefs?.getString("${chatId}_full_sync_checkpoint_items", null)
        )
        val canResumeFullSync = !forceFullReconcile && fullReconcile && checkpointCursor > 0L && checkpointItems.isNotEmpty()
        val collected = linkedMapOf<Int, CloudFileItem>()
        when {
            canResumeFullSync -> checkpointItems.forEach { collected[it.id] = it }
            !fullReconcile -> cachedFiles.forEach { collected[it.id] = it }
        }
        val newestCachedMessageId = cachedFiles.maxOfOrNull { it.messageId } ?: 0L
        val startMessageId = if (canResumeFullSync) checkpointCursor else 0L

        // Keep the last known-good index visible while Telegram checks for updates.
        mutableCloudFiles.value = cachedFiles.sortedByDescending { it.dateSeconds }
        mutableFilesMessage.value = when {
            canResumeFullSync -> "Resuming full library sync from saved checkpoint…"
            fullReconcile && cachedFiles.isNotEmpty() ->
                "Showing ${cachedFiles.size} saved files • Checking full library…"
            fullReconcile -> "Syncing channel files…"
            else -> "Showing ${cachedFiles.size} saved files • Checking for updates…"
        }
        loadStorageFilesPage(activeClient, chatId, startMessageId, generation, collected, newestCachedMessageId, fullReconcile, 1)
    }

    private fun formatSyncCategoryCounts(items: Collection<CloudFileItem>): String {
        val counts = items.groupingBy { it.type }.eachCount()
        return "Total ${items.size} • Photos ${counts["Photos"] ?: 0} • Videos ${counts["Videos"] ?: 0} • Audio ${counts["Audio"] ?: 0} • Docs ${counts["Documents"] ?: 0} • Archives ${counts["Archives"] ?: 0}"
    }

    private fun loadStorageFilesPage(
        activeClient: Client,
        chatId: Long,
        fromMessageId: Long,
        generation: Int,
        collected: LinkedHashMap<Int, CloudFileItem>,
        newestCachedMessageId: Long,
        fullReconcile: Boolean,
        pageNumber: Int
    ) {
        activeClient.send(TdApi.GetChatHistory(chatId, fromMessageId, 0, 100, false)) { result ->
            if (generation != storageLoadGeneration || activeClient !== client) return@send
            if (result is TdApi.Error) {
                mutableFilesMessage.value = if (collected.isEmpty()) {
                    "Could not load files: ${result.message}"
                } else {
                    "${collected.size} files available. Sync paused: ${result.message}"
                }
                return@send
            }
            if (result !is TdApi.Messages) {
                mutableFilesMessage.value = if (collected.isEmpty()) "Could not read the channel history." else "${collected.size} files available."
                return@send
            }

            val page = result.messages
            var pageChangedIndex = false
            page.forEach { message ->
                val item = when (val content = message.content) {
                    is TdApi.MessageDocument -> {
                        val doc = content.document
                        val name = doc.fileName.ifBlank { "File_${message.id shr 20}" }
                        val type = classifyCloudFile(name, doc.mimeType)
                        CloudFileItem(doc.document.id, name, type, doc.document.size, message.date, if (type == "Photos") doc.document.id else null, message.id)
                    }
                    is TdApi.MessagePhoto -> {
                        val sizes = content.photo.sizes
                        val original = sizes.lastOrNull()?.photo
                        val thumbnail = sizes.filter { maxOf(it.width, it.height) <= 640 }
                            .maxByOrNull { maxOf(it.width, it.height) }?.photo
                            ?: sizes.minByOrNull { maxOf(it.width, it.height) }?.photo
                        original?.let { full ->
                            CloudFileItem(full.id, "Photo_${message.id shr 20}.jpg", "Photos", full.size, message.date, thumbnail?.id ?: full.id, message.id)
                        }
                    }
                    is TdApi.MessageVideo -> {
                        val video = content.video
                        CloudFileItem(video.video.id, video.fileName.ifBlank { "Video_${message.id shr 20}.mp4" }, "Videos", video.video.size, message.date, messageId = message.id)
                    }
                    is TdApi.MessageAudio -> {
                        val audio = content.audio
                        CloudFileItem(audio.audio.id, audio.fileName.ifBlank { "Audio_${message.id shr 20}.mp3" }, "Audio", audio.audio.size, message.date, messageId = message.id)
                    }
                    is TdApi.MessageAnimation -> {
                        val animation = content.animation
                        CloudFileItem(animation.animation.id, animation.fileName.ifBlank { "Animation_${message.id shr 20}.mp4" }, "Videos", animation.animation.size, message.date, messageId = message.id)
                    }
                    else -> null
                }
                if (item != null) {
                    val previousCount = collected.size
                    val previousItem = collected.values.firstOrNull {
                        it.id == item.id || (item.messageId > 0L && it.messageId == item.messageId)
                    }
                    putCloudFile(collected, item)
                    if (previousCount != collected.size || previousItem != item) pageChangedIndex = true
                }
            }

            // Avoid sorting and rewriting the complete SharedPreferences JSON for
            // history pages that contain no supported files or only known entries.
            val sortedFiles = if (pageChangedIndex || fullReconcile) {
                mergeCloudFiles(collected.values)
            } else {
                mutableCloudFiles.value
            }
            if (fullReconcile) {
                // Keep cached entries visible and merge each newly scanned page into
                // the live list. The final full-reconcile result below removes stale items.
                val visibleFiles = mergeCloudFiles(mutableCloudFiles.value + sortedFiles)
                mutableCloudFiles.value = visibleFiles
                // Checkpoint every five pages so a long first sync can resume
                // from locally saved progress if Android closes the app.
                if (pageNumber % 5 == 0) {
                    persistCloudFilesCache(chatId, visibleFiles)
                    val checkpointCursor = page.lastOrNull()?.id ?: 0L
                    if (checkpointCursor > 0L) {
                        syncPrefsForChat(chatId)?.edit()
                            ?.putLong("${chatId}_full_sync_checkpoint_cursor", checkpointCursor)
                            ?.putString("${chatId}_full_sync_checkpoint_items", encodeCloudFiles(collected.values))
                            ?.apply()
                    }
                }
            } else if (pageChangedIndex) {
                // Publish and persist only when this page adds or updates indexed files.
                // Empty/text-only pages no longer trigger a full list sort and JSON write.
                mutableCloudFiles.value = sortedFiles
                persistCloudFilesCache(chatId, sortedFiles)
            }

            val oldestMessageId = page.lastOrNull()?.id ?: 0L
            // A full reconcile scans the entire channel so externally deleted files
            // disappear and older metadata changes are refreshed. Incremental sync
            // stops as soon as it reaches the previously indexed message range.
            // Telegram can return a short page even when older history still
            // exists. Continue until an actually empty page (or no cursor progress),
            // rather than assuming every page must contain exactly 100 messages.
            val shouldContinue = page.isNotEmpty() &&
                oldestMessageId > 0L &&
                oldestMessageId != fromMessageId &&
                (fullReconcile || newestCachedMessageId <= 0L || oldestMessageId > newestCachedMessageId)

            if (shouldContinue) {
                val liveCounts = formatSyncCategoryCounts(collected.values)
                mutableFilesMessage.value = if (fullReconcile) {
                    "Syncing full library • Page ${pageNumber} • $liveCounts"
                } else if (newestCachedMessageId > 0L) {
                    "Updating • Page ${pageNumber} • $liveCounts"
                } else {
                    "First sync • Page ${pageNumber} • $liveCounts"
                }
                loadStorageFilesPage(activeClient, chatId, oldestMessageId, generation, collected, newestCachedMessageId, fullReconcile, pageNumber + 1)
            } else {
                if (fullReconcile) {
                    mutableCloudFiles.value = sortedFiles
                    persistCloudFilesCache(chatId, sortedFiles)
                    syncPrefsForChat(chatId)?.edit()
                        ?.putLong("${chatId}_full_sync_at", System.currentTimeMillis())
                        ?.putInt("${chatId}_full_sync_version", 4)
                        ?.remove("${chatId}_full_sync_checkpoint_cursor")
                        ?.remove("${chatId}_full_sync_checkpoint_items")
                        ?.apply()
                }
                mutableFilesMessage.value = if (sortedFiles.isEmpty()) {
                    "No uploaded files found in this channel yet."
                } else {
                    "Sync complete • ${formatSyncCategoryCounts(sortedFiles)}"
                }
            }
        }
    }

    fun deleteCloudMessages(chatId: Long, messageIds: List<Long>, onResult: (Boolean, String) -> Unit) {
        val activeClient = client
        val validIds = messageIds.filter { it > 0L }.distinct().toLongArray()
        if (activeClient == null) {
            onResult(false, "Telegram is not connected.")
            return
        }
        if (validIds.isEmpty()) {
            onResult(false, "No valid selected messages were found.")
            return
        }
        activeClient.send(TdApi.DeleteMessages(chatId, validIds, true)) { result ->
            if (result is TdApi.Error) {
                onResult(false, "Could not delete selected files: ${result.message}")
            } else {
                val deletedIds = validIds.toSet()
                val remaining = mutableCloudFiles.value.filterNot { it.messageId in deletedIds }
                mutableCloudFiles.value = remaining
                persistCloudFilesCache(chatId, remaining)
                onResult(true, "Deleted ${validIds.size} selected file(s) from Telegram storage.")
            }
        }
    }

    @Synchronized
    fun signOut() {
        val activeClient = client
        if (activeClient == null) {
            initialized = false
            mutableState.value = TelegramAuthUiState("connecting", "Preparing Telegram login…")
            applicationContext?.let { restartClient(it) }
            return
        }
        mutableState.value = TelegramAuthUiState("connecting", "Signing out from Telegram…")
        activeClient.send(TdApi.LogOut()) { result ->
            when (result) {
                is TdApi.Error -> {
                    mutableState.value = TelegramAuthUiState("ready", "Could not sign out: ${result.message}")
                }
                is TdApi.Ok -> {
                    mutableCloudFiles.value = emptyList()
                    mutableFilesMessage.value = ""
                    mutableImagePreviewPaths.value = emptyMap()
                    // TDLib now closes this client by itself (LoggingOut -> Closing -> Closed).
                    // The Closed update is handled in handleAuthorizationState: it creates a
                    // fresh client and shows the phone-number screen again.
                    mutableState.value = TelegramAuthUiState("connecting", "Signing out from Telegram…")
                }
                else -> {
                    mutableState.value = TelegramAuthUiState("error", "Unexpected response while signing out. Please try again.")
                }
            }
        }
    }

    @Synchronized
    fun submitPhone(phone: String) {
        if (phone.isBlank()) return
        val now = System.currentTimeMillis()
        val remainingMillis = phoneRetryAfterMillis - now
        if (remainingMillis > 0L) {
            val remainingSeconds = (remainingMillis + 999L) / 1000L
            mutableState.value = TelegramAuthUiState(
                "phone",
                "Telegram temporarily limited login requests. Please wait about ${remainingSeconds / 60} min ${remainingSeconds % 60} sec before trying again."
            )
            return
        }
        if (phoneRequestInFlight) return
        val activeClient = client
        if (activeClient == null) {
            mutableState.value = TelegramAuthUiState("phone", "Telegram is still connecting. Please wait and try once.")
            return
        }
        phoneRequestInFlight = true
        mutableState.value = TelegramAuthUiState("connecting", "Requesting Telegram verification code…")
        activeClient.send(TdApi.SetAuthenticationPhoneNumber(phone.trim(), null)) { result ->
            synchronized(this) { phoneRequestInFlight = false }
            if (result is TdApi.Error) {
                val retrySeconds = Regex("retry after\\s+(\\d+)", RegexOption.IGNORE_CASE)
                    .find(result.message)?.groupValues?.getOrNull(1)?.toLongOrNull()
                if (retrySeconds != null && retrySeconds > 0L) {
                    phoneRetryAfterMillis = System.currentTimeMillis() + retrySeconds * 1000L
                    applicationContext?.getSharedPreferences("telegram_login_limits", Context.MODE_PRIVATE)
                        ?.edit()?.putLong("phone_retry_after", phoneRetryAfterMillis)?.apply()
                    val minutes = retrySeconds / 60L
                    val seconds = retrySeconds % 60L
                    mutableState.value = TelegramAuthUiState(
                        "phone",
                        "Telegram temporarily limited login requests. Please wait about ${minutes} min ${seconds} sec. TeleSky will block repeated requests during this period."
                    )
                } else {
                    mutableState.value = TelegramAuthUiState("phone", result.message)
                }
            }
        }
    }

    fun requestQrCodeLogin() {
        val activeClient = client
        if (activeClient == null) {
            mutableState.value = TelegramAuthUiState("phone", "Telegram is still connecting. Please wait and try once.")
            return
        }
        mutableState.value = TelegramAuthUiState("connecting", "Requesting a QR code from Telegram…")
        activeClient.send(TdApi.RequestQrCodeAuthentication(LongArray(0))) { result ->
            if (result is TdApi.Error) {
                mutableState.value = TelegramAuthUiState("phone", result.message)
            }
            // On success, handleAuthorizationState receives AuthorizationStateWaitOtherDeviceConfirmation
            // (with the QR link) via the normal TdApi.UpdateAuthorizationState flow.
        }
    }

    fun cancelPendingLogin() {
        val activeClient = client
        if (activeClient == null) {
            mutableState.value = TelegramAuthUiState("phone", "Enter your Telegram phone number with country code.")
            return
        }
        mutableState.value = TelegramAuthUiState("connecting", "Returning to phone number entry…")
        activeClient.send(TdApi.LogOut()) { result ->
            if (result is TdApi.Error) {
                mutableState.value = TelegramAuthUiState(
                    "error",
                    "Could not return to phone entry: ${result.message}. Please close and reopen Connect Telegram."
                )
            }
        }
    }

    fun resendAuthenticationCode() {
        val activeClient = client
        if (activeClient == null) {
            mutableState.value = mutableState.value.copy(message = "Telegram connection is not ready. Please try again.")
            return
        }
        activeClient.send(TdApi.ResendAuthenticationCode()) { result ->
            if (result is TdApi.Error) {
                mutableState.value = mutableState.value.copy(
                    message = "Telegram could not request another code: ${result.message}"
                )
            }
        }
    }

    fun submitCode(code: String) {
        if (code.isBlank()) return
        mutableState.value = TelegramAuthUiState("connecting", "Verifying code…")
        client?.send(TdApi.CheckAuthenticationCode(code.trim())) { result ->
            if (result is TdApi.Error) mutableState.value = TelegramAuthUiState("code", result.message)
        }
    }

    fun submitPassword(password: String) {
        if (password.isBlank()) return
        mutableState.value = TelegramAuthUiState("connecting", "Verifying 2-Step Verification…")
        client?.send(TdApi.CheckAuthenticationPassword(password)) { result ->
            if (result is TdApi.Error) mutableState.value = TelegramAuthUiState("password", result.message)
        }
    }
}

internal fun classifyCloudFile(fileName: String, mimeType: String): String {
    val extension = fileName.substringAfterLast('.', "").lowercase()
    val mime = mimeType.substringBefore(';').trim().lowercase()

    val imageExtensions = setOf(
        "jpg", "jpeg", "jpe", "png", "gif", "webp", "bmp", "tif", "tiff",
        "heic", "heif", "avif", "svg", "ico", "raw", "dng", "cr2", "cr3",
        "nef", "arw", "orf", "rw2"
    )
    val audioExtensions = setOf(
        "mp3", "m4a", "aac", "ogg", "oga", "opus", "wav", "flac", "alac",
        "aiff", "aif", "wma", "amr", "mid", "midi", "ac3", "ape", "dsf", "dff"
    )
    val videoExtensions = setOf(
        "mp4", "m4v", "mkv", "mov", "avi", "wmv", "flv", "webm", "mpeg",
        "mpg", "mpe", "3gp", "3g2", "ts", "mts", "m2ts", "vob", "ogv"
    )
    val archiveExtensions = setOf(
        "zip", "rar", "7z", "tar", "gz", "gzip", "bz", "bz2", "xz",
        "zst", "lz", "lz4", "lzma", "cab", "tgz", "tbz",
        "tbz2", "txz", "tar.gz", "tar.bz2", "tar.xz"
    )
    val documentExtensions = setOf(
        "pdf", "doc", "docx", "odt", "rtf", "txt", "text", "md", "markdown",
        "xls", "xlsx", "ods", "csv", "ppt", "pptx", "odp", "epub", "mobi",
        "azw", "azw3", "djvu", "djv", "pages", "numbers", "key"
    )

    return when {
        extension in imageExtensions || mime.startsWith("image/") -> "Photos"
        extension in audioExtensions || mime.startsWith("audio/") -> "Audio"
        extension in videoExtensions || mime.startsWith("video/") -> "Videos"
        extension in archiveExtensions || mime in setOf(
            "application/zip", "application/x-rar-compressed", "application/vnd.rar",
            "application/x-7z-compressed", "application/x-tar", "application/gzip",
            "application/x-bzip2", "application/x-xz"
        ) -> "Archives"
        extension in documentExtensions || mime in setOf(
            "application/pdf", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/rtf", "text/plain", "text/csv", "text/markdown",
            "application/epub+zip"
        ) || mime.startsWith("text/") -> "Documents"
        else -> "Other files"
    }
}

private object DatabaseKeyStore {
    private const val alias = "my_tele_cloud_tdlib_db_key"
    private const val prefsName = "tdlib_secure_settings"
    private const val keyName = "encrypted_database_key"

    fun get(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val saved = prefs.getString(keyName, null)
        if (saved != null) {
            val packed = Base64.decode(saved, Base64.NO_WRAP)
            val iv = packed.copyOfRange(0, 12)
            val encrypted = packed.copyOfRange(12, packed.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), GCMParameterSpec(128, iv))
            return cipher.doFinal(encrypted)
        }
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
        val packed = cipher.iv + cipher.doFinal(raw)
        prefs.edit().putString(keyName, Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
        return raw
    }

    private fun getSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(alias, null)
        if (existing is SecretKey) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
