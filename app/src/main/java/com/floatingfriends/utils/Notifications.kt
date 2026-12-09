package com.floatingfriends.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.floatingfriends.R
import com.floatingfriends.service.FloatingService
import com.floatingfriends.ui.MainActivity

object Notifications {
    private const val TAG = "FloatingFriendsNotif"
    const val CHANNEL_ID = "floating_friends_channel"
    const val NOTIFICATION_ID = 4201

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
            ?: throw IllegalStateException("NotificationManager is unavailable")
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Floating Friends", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shown while your floating friends are on the screen"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
            Log.i(TAG, "Created notification channel $CHANNEL_ID")
        }
    }

    fun build(context: Context, paused: Boolean): Notification {
        try {
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val toggle = PendingIntent.getService(
                context, 1,
                Intent(context, FloatingService::class.java).setAction(FloatingService.ACTION_TOGGLE_PAUSE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val stop = PendingIntent.getService(
                context, 2,
                Intent(context, FloatingService::class.java).setAction(FloatingService.ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val builder = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Floating Friends")
                .setContentText(if (paused) "Paused - your friends are resting" else "Your friends are floating on screen")
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(Notification.Action.Builder(null, if (paused) "Resume" else "Pause", toggle).build())
                .addAction(Notification.Action.Builder(null, "Stop", stop).build())

            // Added in API 31. Calling this unconditionally on Android 11 (API 30)
            // throws NoSuchMethodError and kills FloatingService during startup.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            }
            return builder.build()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to build foreground notification (API ${Build.VERSION.SDK_INT})", e)
            throw e
        }
    }
}
