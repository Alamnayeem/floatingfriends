package com.floatingfriends.service

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import com.floatingfriends.overlay.OverlayController
import com.floatingfriends.settings.AppSettings
import com.floatingfriends.ui.MainActivity
import com.floatingfriends.utils.Notifications

/**
 * Foreground service that keeps the floating characters alive while other apps are in use.
 * It does nothing in the background except draw the characters, and it pauses everything while the screen is off.
 */
class FloatingService : Service(), OverlayController.Callbacks {

    private var controller: OverlayController? = null
    private lateinit var settings: AppSettings
    private val handler = Handler(Looper.getMainLooper())
    private var receiverRegistered = false
    private var listenerRegistered = false

    private val applyRunnable = Runnable { controller?.applySettings() }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        Log.d(TAG, "Preference changed: $key")
        handler.removeCallbacks(applyRunnable)
        handler.postDelayed(applyRunnable, 150L)
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            Log.d(TAG, "Screen event: ${intent?.action}")
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> controller?.setScreenOn(false)
                Intent.ACTION_SCREEN_ON -> controller?.setScreenOn(true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "Service created on API ${Build.VERSION.SDK_INT}")
        settings = AppSettings(this)
        Notifications.ensureChannel(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenReceiver, filter)
            }
            receiverRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register screen receiver", e)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "onStartCommand action=${intent?.action} startId=$startId")
        if (intent?.action == ACTION_STOP) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_TOGGLE_PAUSE) {
            controller?.togglePause()
        }

        if (!promoteToForeground()) {
            Log.e(TAG, "Foreground promotion failed; stopping service")
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Log.e(TAG, "Overlay permission is missing; service cannot create character windows")
            Toast.makeText(
                this,
                "Floating Friends needs the \"Display over other apps\" permission.",
                Toast.LENGTH_LONG
            ).show()
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (controller == null) {
            try {
                val c = OverlayController(this, settings, this)
                c.start()
                controller = c
                settings.registerListener(prefListener)
                listenerRegistered = true
                Log.i(TAG, "OverlayController started successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Failed while starting OverlayController", e)
                controller?.stop()
                controller = null
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }
        ServiceState.running = true
        refreshNotification()
        return START_NOT_STICKY
    }

    private fun promoteToForeground(): Boolean {
        return try {
            val notification = Notifications.build(this, controller?.userPaused == true)
            if (Build.VERSION.SDK_INT >= 34) {
                // Special-use foreground service type is available starting with Android 14.
                startForeground(Notifications.NOTIFICATION_ID, notification, 0x40000000)
            } else {
                // The two-argument overload is compatible with Android 11 (API 30).
                startForeground(Notifications.NOTIFICATION_ID, notification)
            }
            Log.i(TAG, "Foreground promotion succeeded")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not promote service to foreground (API ${Build.VERSION.SDK_INT})", e)
            false
        }
    }

    private fun refreshNotification() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(Notifications.NOTIFICATION_ID, Notifications.build(this, controller?.userPaused == true))
        } catch (e: Exception) {
            Log.e(TAG, "Could not update foreground notification", e)
        }
    }

    override fun onDestroy() {
        Log.i(TAG, "Service destroying")
        handler.removeCallbacksAndMessages(null)
        if (listenerRegistered) {
            settings.unregisterListener(prefListener)
            listenerRegistered = false
        }
        if (receiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to unregister screen receiver", e)
            }
            receiverRegistered = false
        }
        try {
            controller?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Error while stopping overlay controller", e)
        }
        controller = null
        ServiceState.reset()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    // ------------------------------------------------------------------ OverlayController.Callbacks

    override fun onStateChanged() = refreshNotification()

    override fun onOpenApp() {
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Log.e(TAG, "Could not open the app from the overlay", e)
        }
    }

    override fun onCloseRequested() {
        Log.i(TAG, "Overlay requested service shutdown")
        stopSelf()
    }

    companion object {
        private const val TAG = "FloatingService"
        const val ACTION_STOP = "com.floatingfriends.action.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.floatingfriends.action.TOGGLE_PAUSE"
    }
}
