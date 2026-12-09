package com.floatingfriends.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.floatingfriends.R
import com.floatingfriends.service.FloatingService
import com.floatingfriends.ui.MainActivity

object Notifications {
    const val CHANNEL_ID = "floating_friends_channel"
    const val NOTIFICATION_ID = 4201

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Floating Friends", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shown while your floating friends are on the screen"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun build(context: Context, paused: Boolean): Notification {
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
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Floating Friends")
            .setContentText(if (paused) "Paused - your friends are resting" else "Your friends are floating on screen")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(Notification.Action.Builder(null, if (paused) "Resume" else "Pause", toggle).build())
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .build()
    }
}
