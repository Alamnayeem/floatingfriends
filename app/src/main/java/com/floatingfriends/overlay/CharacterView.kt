package com.floatingfriends.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.floatingfriends.animation.SpriteAnimation
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** Draws one character frame (with rotation, mirroring, spin and pulse) and detects touch gestures. */
class CharacterView(context: Context) : View(context) {

    interface Interaction {
        fun onTap()
        fun onDoubleTap()
        fun onLongPress()
        fun onDragStart()
        fun onDragMove(dx: Float, dy: Float)
        fun onDragEnd()
    }

    var animation: SpriteAnimation? = null
        set(value) {
            field = value
            invalidate()
        }
    var interaction: Interaction? = null

    var opacity: Float = 1f
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private var frameIndex = 0
    private var rotationDeg = 0f
    private var flipX = false
    private var spinDeg = 0f
    private var pulse = 1f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()

    // touch tracking
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var longPressFired = false
    private var lastTapTime = 0L
    private val longPressRunnable = Runnable {
        if (!dragging) {
            longPressFired = true
            interaction?.onLongPress()
        }
    }

    fun setFrame(index: Int) {
        if (index != frameIndex) {
            frameIndex = index
            invalidate()
        }
    }

    fun setPose(rotation: Float, flip: Boolean, spin: Float, pulseScale: Float) {
        if (abs(rotation - rotationDeg) > 0.4f || flip != flipX ||
            abs(spin - spinDeg) > 0.4f || abs(pulseScale - pulse) > 0.005f
        ) {
            rotationDeg = rotation
            flipX = flip
            spinDeg = spin
            pulse = pulseScale
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val frames = animation?.frames ?: return
        if (frames.isEmpty()) return
        val bmp = frames[frameIndex.coerceIn(0, frames.size - 1)]
        val half = min(width, height) / 2f
        paint.alpha = (opacity * 255f).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.rotate(rotationDeg + spinDeg)
        if (flipX) canvas.scale(-1f, 1f)
        canvas.scale(pulse, pulse)
        dst.set(-half, -half, half, half)
        canvas.drawBitmap(bmp, null, dst, paint)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                dragging = false
                longPressFired = false
                postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                if (!dragging && hypot(dx, dy) > slop) {
                    dragging = true
                    removeCallbacks(longPressRunnable)
                    interaction?.onDragStart()
                }
                if (dragging) interaction?.onDragMove(dx, dy)
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                if (dragging) {
                    dragging = false
                    interaction?.onDragEnd()
                } else if (!longPressFired) {
                    performClick()
                    val now = SystemClock.uptimeMillis()
                    if (lastTapTime != 0L && now - lastTapTime <= ViewConfiguration.getDoubleTapTimeout()) {
                        lastTapTime = 0L
                        interaction?.onDoubleTap()
                    } else {
                        lastTapTime = now
                        interaction?.onTap()
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
                if (dragging) {
                    dragging = false
                    interaction?.onDragEnd()
                }
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(longPressRunnable)
        super.onDetachedFromWindow()
    }
}
