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

/**
 * Keeps the app-update download alive while the app is in the background or the user
 * briefly leaves it — without this, Android can kill the plain download thread the
 * moment the app is no longer in the foreground.
 */
class UpdateForegroundService : Service() {
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows the TeleSky update download progress"
                setShowBadge(false)
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val state = TeleSkyUpdateManager.state.value
        if (!state.downloading) {
            try {
                enterForeground(
                    NotificationCompat.Builder(this, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.stat_sys_download)
                        .setContentTitle("TeleSky")
                        .setContentText("Update download finished")
                        .build()
                )
            } catch (_: Exception) { }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading TeleSky update — ${state.progress}%")
            .setContentText("Keep the app running in the background to finish this.")
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, state.progress.coerceIn(0, 100), false)
            .build()

        try {
            enterForeground(notification)
        } catch (_: Exception) {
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
        private const val CHANNEL_ID = "my_tele_cloud_update"
        private const val NOTIFICATION_ID = 4310

        /** Call after every state change during a download so the notification/service tracks it. */
        fun refresh(context: Context) {
            val downloading = TeleSkyUpdateManager.state.value.downloading
            val intent = Intent(context, UpdateForegroundService::class.java)
            if (downloading) {
                try {
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                } catch (_: Exception) { }
            } else {
                context.applicationContext.stopService(intent)
            }
        }
    }
}
