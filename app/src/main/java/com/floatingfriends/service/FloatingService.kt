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

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        handler.removeCallbacks(applyRunnable)
        handler.postDelayed(applyRunnable, 150L)
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> controller?.setScreenOn(false)
                Intent.ACTION_SCREEN_ON -> controller?.setScreenOn(true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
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
            Log.w(TAG, "Could not register screen receiver", e)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_TOGGLE_PAUSE) {
            controller?.togglePause()
        }

        if (!promoteToForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Floating Friends needs the \"Display over other apps\" permission.",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
            return START_NOT_STICKY
        }

        if (controller == null) {
            val c = OverlayController(this, settings, this)
            controller = c
            ServiceState.running = true
            settings.registerListener(prefListener)
            listenerRegistered = true
            c.start()
        }
        ServiceState.running = true
        refreshNotification()
        return START_NOT_STICKY
    }

    private fun promoteToForeground(): Boolean {
        val notification = Notifications.build(this, controller?.userPaused == true)
        return try {
            if (Build.VERSION.SDK_INT >= 34) {
                // 0x40000000 = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                startForeground(Notifications.NOTIFICATION_ID, notification, 0x40000000)
            } else {
                startForeground(Notifications.NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not start foreground service", e)
            false
        }
    }

    private fun refreshNotification() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(Notifications.NOTIFICATION_ID, Notifications.build(this, controller?.userPaused == true))
        } catch (e: Exception) {
            Log.w(TAG, "Could not update notification", e)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (listenerRegistered) {
            settings.unregisterListener(prefListener)
            listenerRegistered = false
        }
        if (receiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (e: Exception) {
                Log.w(TAG, "Receiver was not registered", e)
            }
            receiverRegistered = false
        }
        controller?.stop()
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
            Log.w(TAG, "Could not open the app from the overlay", e)
        }
    }

    override fun onCloseRequested() {
        stopSelf()
    }

    companion object {
        private const val TAG = "FloatingService"
        const val ACTION_STOP = "com.floatingfriends.action.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.floatingfriends.action.TOGGLE_PAUSE"
    }
}
