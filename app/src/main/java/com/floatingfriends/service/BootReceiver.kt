package com.floatingfriends.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import com.floatingfriends.settings.AppSettings

/** Starts the floating friends after the phone boots - only if the user turned that option on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!AppSettings(context).bootEnabled) return
        if (!Settings.canDrawOverlays(context)) return
        try {
            context.startForegroundService(Intent(context, FloatingService::class.java))
        } catch (e: Exception) {
            Log.w("BootReceiver", "Could not start after boot", e)
        }
    }
}
