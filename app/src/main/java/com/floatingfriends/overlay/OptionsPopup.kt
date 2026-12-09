package com.floatingfriends.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.max
import kotlin.math.roundToInt

/** Small menu shown when a character is long-pressed. Closes by itself after a few seconds. */
class OptionsPopup(private val context: Context, private val wm: WindowManager) {

    private val density = context.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private var root: LinearLayout? = null
    private val dismissRunnable = Runnable { dismiss() }

    private fun dp(v: Int): Int = (v * density).roundToInt()

    fun show(
        title: String,
        items: List<Pair<String, () -> Unit>>,
        anchorX: Int,
        anchorY: Int,
        anchorSize: Int,
        bounds: Rect
    ) {
        dismiss()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = OverlayUi.rounded(0xF0241F3A.toInt(), dp(16).toFloat())
            setPadding(dp(6), dp(8), dp(6), dp(6))
        }
        box.addView(TextView(context).apply {
            text = title
            setTextColor(0xFFB9AEF5.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(12), dp(2), dp(12), dp(4))
        })
        for ((label, action) in items) {
            box.addView(TextView(context).apply {
                text = label
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setPadding(dp(12), dp(10), dp(24), dp(10))
                setOnClickListener {
                    dismiss()
                    action()
                }
            })
        }
        box.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                dismiss()
                true
            } else {
                false
            }
        }

        box.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val w = box.measuredWidth
        val h = box.measuredHeight
        val px = (anchorX - w / 2).coerceIn(0, max(0, bounds.width() - w))
        var py = anchorY + anchorSize / 2 + dp(8)
        if (py + h > bounds.height()) py = anchorY - anchorSize / 2 - dp(8) - h
        py = py.coerceIn(0, max(0, bounds.height() - h))

        val params = OverlayParams.create(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            touchable = true,
            watchOutside = true
        ).apply {
            x = px
            y = py
        }
        try {
            wm.addView(box, params)
            root = box
            handler.postDelayed(dismissRunnable, AUTO_DISMISS_MS)
        } catch (e: Exception) {
            root = null
        }
    }

    fun dismiss() {
        handler.removeCallbacks(dismissRunnable)
        val r = root ?: return
        root = null
        try {
            wm.removeViewImmediate(r)
        } catch (e: Exception) {
            // already gone
        }
    }

    private companion object {
        const val AUTO_DISMISS_MS = 6000L
    }
}
