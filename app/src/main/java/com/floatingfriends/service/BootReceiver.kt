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
        Log.i(TAG, "Boot completed")
        if (!AppSettings(context).bootEnabled) {
            Log.i(TAG, "Auto-start is disabled")
            return
        }
        if (!Settings.canDrawOverlays(context)) {
            Log.w(TAG, "Auto-start skipped: overlay permission is missing")
            return
        }
        try {
            context.startForegroundService(Intent(context, FloatingService::class.java))
            Log.i(TAG, "Requested foreground service start after boot")
        } catch (e: Exception) {
            Log.e(TAG, "Could not start after boot", e)
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
