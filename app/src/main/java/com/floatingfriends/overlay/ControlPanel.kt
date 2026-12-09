package com.floatingfriends.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Optional small floating control panel. Collapsed it is a 44dp bubble; tap it to show the buttons.
 * Drag the bubble to move it. It collapses by itself so it never gets in the way.
 */
class ControlPanel(
    private val context: Context,
    private val wm: WindowManager,
    private val actions: Actions,
    private val boundsProvider: () -> Rect
) {
    interface Actions {
        val isPaused: Boolean
        val isHidden: Boolean
        fun onTogglePause()
        fun onToggleHidden()
        fun onOpenApp()
        fun onClose()
    }

    private val density = context.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private fun dp(v: Int): Int = (v * density).roundToInt()

    private val root = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val bubble = TextView(context).apply {
        text = "FF"
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setTypeface(typeface, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        background = OverlayUi.circle(0xE06C4CF1.toInt())
    }
    private val bar = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = OverlayUi.rounded(0xE6241F3A.toInt(), dp(22).toFloat())
        setPadding(dp(8), 0, dp(8), 0)
        visibility = View.GONE
    }
    private val pauseButton = makeButton { actions.onTogglePause() }
    private val hideButton = makeButton { actions.onToggleHidden() }
    private val openButton = makeButton { actions.onOpenApp() }
    private val closeButton = makeButton { actions.onClose() }

    private val params = OverlayParams.create(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        touchable = true
    ).apply {
        x = dp(8)
        y = dp(180)
    }

    private var attached = false
    private var expanded = false
    private val collapseRunnable = Runnable { setExpanded(false) }

    init {
        root.addView(bubble, LinearLayout.LayoutParams(dp(44), dp(44)))
        val barParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, dp(44)
        ).apply { marginStart = dp(6) }
        root.addView(bar, barParams)
        bar.addView(pauseButton)
        bar.addView(hideButton)
        bar.addView(openButton)
        bar.addView(closeButton)
        openButton.text = "App"
        closeButton.text = "Close"
        refresh()
        installDrag()
    }

    private fun makeButton(onClick: () -> Unit): TextView =
        TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener {
                onClick()
                refresh()
                scheduleCollapse()
            }
        }

    private fun installDrag() {
        bubble.setOnTouchListener(object : View.OnTouchListener {
            private var downX = 0f
            private var downY = 0f
            private var startX = 0
            private var startY = 0
            private var moved = false

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = e.rawX
                        downY = e.rawY
                        startX = params.x
                        startY = params.y
                        moved = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - downX
                        val dy = e.rawY - downY
                        if (!moved && hypot(dx, dy) > slop) moved = true
                        if (moved) {
                            params.x = startX + dx.toInt()
                            params.y = startY + dy.toInt()
                            clampAndPush()
                            scheduleCollapse()
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            v.performClick()
                            setExpanded(!expanded)
                        }
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun clampAndPush() {
        val b = boundsProvider()
        val w = if (root.width > 0) root.width else dp(44)
        val h = if (root.height > 0) root.height else dp(44)
        if (b.width() > 0 && b.height() > 0) {
            params.x = params.x.coerceIn(0, max(0, b.width() - w))
            params.y = params.y.coerceIn(0, max(0, b.height() - h))
        }
        if (attached) {
            try {
                wm.updateViewLayout(root, params)
            } catch (e: IllegalArgumentException) {
                attached = false
            }
        }
    }

    private fun setExpanded(value: Boolean) {
        expanded = value
        bar.visibility = if (value) View.VISIBLE else View.GONE
        refresh()
        if (value) scheduleCollapse() else handler.removeCallbacks(collapseRunnable)
        root.post { clampAndPush() }
    }

    private fun scheduleCollapse() {
        handler.removeCallbacks(collapseRunnable)
        if (expanded) handler.postDelayed(collapseRunnable, COLLAPSE_MS)
    }

    fun refresh() {
        pauseButton.text = if (actions.isPaused) "Resume" else "Pause"
        hideButton.text = if (actions.isHidden) "Show" else "Hide"
    }

    fun show() {
        if (attached) return
        try {
            wm.addView(root, params)
            attached = true
        } catch (e: Exception) {
            attached = false
        }
    }

    fun hide() {
        handler.removeCallbacks(collapseRunnable)
        if (!attached) return
        attached = false
        try {
            wm.removeViewImmediate(root)
        } catch (e: Exception) {
            // already gone
        }
        expanded = false
        bar.visibility = View.GONE
    }

    private companion object {
        const val COLLAPSE_MS = 6000L
    }
}
