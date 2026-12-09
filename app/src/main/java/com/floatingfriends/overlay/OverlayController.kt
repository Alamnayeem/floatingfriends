package com.floatingfriends.overlay

import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Choreographer
import android.view.WindowManager
import android.widget.Toast
import com.floatingfriends.animation.SpriteLoader
import com.floatingfriends.characters.CharacterType
import com.floatingfriends.service.ServiceState
import com.floatingfriends.settings.AppSettings
import kotlin.math.max

/**
 * Owns every floating character and the single animation loop that drives them.
 * Must be used from the main thread only.
 */
class OverlayController(
    private val context: Context,
    private val settings: AppSettings,
    private val callbacks: Callbacks
) : FriendActor.Host {

    interface Callbacks {
        fun onStateChanged()
        fun onOpenApp()
        fun onCloseRequested()
    }

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val loader = SpriteLoader(context)
    private val choreographer = Choreographer.getInstance()
    private val handler = Handler(Looper.getMainLooper())
    private val actors = ArrayList<FriendActor>()

    override val bounds = Rect()

    var userPaused = false
        private set
    var hidden = false
        private set

    private var screenOn = true
    private var started = false
    private var looping = false
    private var lastFrameNanos = 0L
    private var boundsTimer = 0f

    private val popup = OptionsPopup(context, wm)

    private val panel = ControlPanel(
        context,
        wm,
        object : ControlPanel.Actions {
            override val isPaused: Boolean get() = userPaused
            override val isHidden: Boolean get() = hidden
            override fun onTogglePause() = togglePause()
            override fun onToggleHidden() = setHidden(!hidden)
            override fun onOpenApp() = callbacks.onOpenApp()
            override fun onClose() = callbacks.onCloseRequested()
        },
        { bounds }
    )

    private val frameCallback = Choreographer.FrameCallback { nanos -> onFrame(nanos) }

    // ------------------------------------------------------------------ lifecycle

    fun start() {
        if (started) return
        started = true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        screenOn = pm?.isInteractive ?: true
        refreshBounds()
        applySettings()
    }

    fun stop() {
        started = false
        stopLoop()
        handler.removeCallbacksAndMessages(null)
        popup.dismiss()
        panel.hide()
        for (a in actors) a.detach()
        actors.clear()
        loader.clear()
    }

    // ------------------------------------------------------------------ settings

    /** Brings the on-screen characters in line with the saved settings. Safe to call at any time. */
    fun applySettings() {
        if (!started) return
        val cfg = ActorConfig.from(context, settings)
        val types = settings.enabledTypes()
        val count = settings.characterCount

        val desired = HashMap<CharacterType, Int>()
        for (i in 0 until count) {
            val t = types[i % types.size]
            desired[t] = (desired[t] ?: 0) + 1
        }
        for (t in CharacterType.values()) {
            val want = desired[t] ?: 0
            val mine = actors.filter { it.type == t }
            var surplus = mine.size - want
            var index = mine.size - 1
            while (surplus > 0 && index >= 0) {
                val victim = mine[index]
                victim.detach()
                actors.remove(victim)
                index--
                surplus--
            }
            for (k in mine.size until want) addActor(t, cfg)
        }
        for (a in actors) a.applyConfig(cfg)

        if (settings.controlPanelEnabled) panel.show() else panel.hide()
        ensureLooping()
        publish()
    }

    private fun addActor(type: CharacterType, cfg: ActorConfig) {
        val actor = FriendActor(context, wm, type, loader.get(type), this, cfg)
        actor.placeRandomly()
        if (!hidden && !actor.attach() && !Settings.canDrawOverlays(context)) {
            callbacks.onCloseRequested()
        }
        actors.add(actor)
    }

    // ------------------------------------------------------------------ user / system controls

    fun togglePause() {
        userPaused = !userPaused
        if (userPaused) stopLoop() else ensureLooping()
        publish()
    }

    fun setHidden(value: Boolean) {
        if (hidden == value) return
        hidden = value
        if (hidden) {
            popup.dismiss()
            stopLoop()
            for (a in actors) a.detach()
        } else {
            for (a in actors) a.attach()
            ensureLooping()
        }
        publish()
    }

    fun setScreenOn(on: Boolean) {
        screenOn = on
        if (on) {
            ensureLooping()
        } else {
            popup.dismiss()
            stopLoop()
        }
    }

    private fun publish() {
        ServiceState.paused = userPaused
        ServiceState.hidden = hidden
        ServiceState.activeCount = actors.size
        panel.refresh()
        callbacks.onStateChanged()
    }

    // ------------------------------------------------------------------ FriendActor.Host

    override fun onLongPress(actor: FriendActor) {
        val items = listOf<Pair<String, () -> Unit>>(
            "Do a trick" to { actor.doTrick() },
            "Rest here" to { actor.rest() },
            "Fly away" to { actor.flyAway() },
            "Disable ${actor.type.displayName}" to { disableType(actor.type) }
        )
        popup.show(actor.type.displayName, items, actor.centerX, actor.centerY, actor.windowSize, bounds)
    }

    private fun disableType(type: CharacterType) {
        if (!settings.setTypeEnabled(type, false)) {
            Toast.makeText(context, "Keep at least one friend enabled", Toast.LENGTH_SHORT).show()
        }
        // The settings listener in the service re-applies the settings.
    }

    // ------------------------------------------------------------------ animation loop

    private fun shouldRun(): Boolean = started && !userPaused && !hidden && screenOn && actors.isNotEmpty()

    private fun ensureLooping() {
        if (looping || !shouldRun()) return
        looping = true
        lastFrameNanos = 0L
        choreographer.postFrameCallback(frameCallback)
    }

    private fun stopLoop() {
        choreographer.removeFrameCallback(frameCallback)
        looping = false
    }

    private fun onFrame(nanos: Long) {
        if (!shouldRun()) {
            looping = false
            return
        }
        var dt = if (lastFrameNanos == 0L) 0.033f else (nanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = nanos
        dt = dt.coerceIn(0.001f, 0.1f)

        boundsTimer += dt
        if (boundsTimer >= 1f || bounds.width() <= 0) {
            boundsTimer = 0f
            refreshBounds()
        }

        var allIdle = true
        for (i in actors.indices) {
            val a = actors[i]
            a.update(dt)
            if (!a.isIdle) allIdle = false
        }
        val interval = if (allIdle) IDLE_INTERVAL_MS else ACTIVE_INTERVAL_MS
        choreographer.postFrameCallbackDelayed(frameCallback, max(0L, interval - 16L))
    }

    private fun refreshBounds() {
        try {
            bounds.set(wm.currentWindowMetrics.bounds)
        } catch (e: Exception) {
            val dm = context.resources.displayMetrics
            bounds.set(0, 0, dm.widthPixels, dm.heightPixels)
        }
        if (bounds.width() <= 0 || bounds.height() <= 0) {
            val dm = context.resources.displayMetrics
            bounds.set(0, 0, dm.widthPixels, dm.heightPixels)
        }
    }

    private companion object {
        const val ACTIVE_INTERVAL_MS = 33L   // ~30 frames per second while something moves
        const val IDLE_INTERVAL_MS = 100L    // ~10 frames per second while everyone is resting
    }
}
