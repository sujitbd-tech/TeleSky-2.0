package com.mytelecloud.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class TransferForegroundService : Service() {
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "File transfers", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows ongoing TeleSky uploads and downloads"
                setShowBadge(false)
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val uploads = TelegramAuthManager.uploadTransfers.value
        val downloads = TelegramAuthManager.downloadTransfers.value
        val activeUploads = uploads.filter { it.status in ACTIVE_UPLOAD_STATUSES }
        val activeDownloads = downloads.filter { it.status in ACTIVE_DOWNLOAD_STATUSES }
        val total = activeUploads.size + activeDownloads.size

        if (total == 0) {
            // A service started with startForegroundService() must call startForeground()
            // before it stops, otherwise Android can crash the app.
            try {
                enterForeground(
                    NotificationCompat.Builder(this, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.stat_sys_upload)
                        .setContentTitle("TeleSky")
                        .setContentText("Transfers finished")
                        .build()
                )
            } catch (_: Exception) { }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val uploadPercent = activeUploads.map { it.progress }
        val downloadPercent = activeDownloads.map { it.progress }
        val percentages = uploadPercent + downloadPercent
        val average = percentages.takeIf { it.isNotEmpty() }?.average()?.toInt() ?: 0
        val title = "TeleSky — $total active transfer(s)"
        val transferNames = (activeUploads.map { it.fileName } + activeDownloads.map { it.fileName })
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString(", ")
        val detail = buildString {
            if (activeUploads.isNotEmpty()) append("Uploading: ${activeUploads.size}")
            if (activeDownloads.isNotEmpty()) {
                if (isNotEmpty()) append("  •  ")
                append("Downloading: ${activeDownloads.size}")
            }
            if (transferNames.isNotBlank()) append("\n$transferNames")
            append("\nOverall progress: $average%")
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this, 0, it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$detail\nTransfers continue while you use other apps."))
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, average.coerceIn(0, 100), false)
            .build()

        try {
            enterForeground(notification)
        } catch (_: Exception) {
            // Android refused to start a foreground service from the background.
            stopSelf(startId)
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    private fun enterForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "my_tele_cloud_transfers"
        private const val NOTIFICATION_ID = 4207
        private val ACTIVE_UPLOAD_STATUSES = setOf("Preparing upload", "Uploading", "Waiting", "Waiting for Internet")
        private val ACTIVE_DOWNLOAD_STATUSES = setOf("Starting download", "Downloading", "Saving to device", "Waiting for Internet")

        fun refresh(context: Context) {
            val uploads = TelegramAuthManager.uploadTransfers.value
            val downloads = TelegramAuthManager.downloadTransfers.value
            val active = uploads.any { it.status in ACTIVE_UPLOAD_STATUSES } ||
                downloads.any { it.status in ACTIVE_DOWNLOAD_STATUSES }
            val intent = Intent(context, TransferForegroundService::class.java)
            if (active) {
                try {
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                } catch (_: Exception) {
                    // Not allowed while the app is in the background on some Android versions.
                }
            } else {
                context.applicationContext.stopService(intent)
            }
        }
    }
}
