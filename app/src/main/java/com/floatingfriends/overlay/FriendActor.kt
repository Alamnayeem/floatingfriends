package com.floatingfriends.overlay

import android.content.Context
import android.graphics.Rect
import android.util.Log
import android.view.WindowManager
import com.floatingfriends.animation.SpriteAnimation
import com.floatingfriends.characters.CharacterType
import com.floatingfriends.characters.TapAction
import com.floatingfriends.utils.PI_F
import com.floatingfriends.utils.TWO_PI
import com.floatingfriends.utils.normalizeAngle
import com.floatingfriends.utils.rnd
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * One floating character: its overlay window, its movement "brain" and its reactions to touch.
 * Positions (x, y) are the window's top-left corner in screen pixels.
 */
class FriendActor(
    context: Context,
    private val wm: WindowManager,
    val type: CharacterType,
    private val sprite: SpriteAnimation,
    private val host: Host,
    initialConfig: ActorConfig
) : CharacterView.Interaction {

    interface Host {
        val bounds: Rect
        fun onLongPress(actor: FriendActor)
    }

    private enum class State { FLYING, LANDING, RESTING, SPECIAL, DRAGGED }

    private val density = context.resources.displayMetrics.density
    private var config = initialConfig
    private val view = CharacterView(context)
    private var size = computeSize(initialConfig)
    private val params = OverlayParams.create(size, size, initialConfig.touch)
    private var attached = false

    // position & motion
    private var x = 0f
    private var y = 0f
    private var heading = rnd(0f, TWO_PI)
    private var visHeading = heading
    private var targetX = 0f
    private var targetY = 0f
    private var state = State.FLYING
    private var retargetTimer = 0f
    private var landTimer = rnd(10f, 24f)
    private var restTimer = 0f
    private var twitchTimer = 0f
    private var twitchLeft = 0f
    private var twitching = false
    private var noisePhase = rnd(0f, TWO_PI)
    private var wobblePhase = rnd(0f, TWO_PI)
    private var animTime = 0f

    // temporary boosts (tap reactions)
    private var boostTimer = 0f
    private var boostDur = 0f
    private var boostPeak = 1f
    private var boostWobble = 0f

    // special trick
    private var specialTimer = 0f

    // visual pose
    private var poseRotation = 0f
    private var poseFlip = false
    private var facingRight = true
    private var spin = 0f
    private var pulse = 1f

    // dragging
    private var dragStartX = 0f
    private var dragStartY = 0f

    init {
        view.animation = sprite
        view.opacity = initialConfig.opacity
        view.interaction = this
        view.setFrame(0)
    }

    val centerX: Int get() = (x + size / 2f).roundToInt()
    val centerY: Int get() = (y + size / 2f).roundToInt()
    val windowSize: Int get() = size

    /** True while landed and not twitching - lets the controller slow the frame loop down. */
    val isIdle: Boolean get() = state == State.RESTING && !twitching

    // ------------------------------------------------------------------ window handling

    fun attach(): Boolean {
        if (attached) return true
        params.x = x.roundToInt()
        params.y = y.roundToInt()
        return try {
            wm.addView(view, params)
            attached = true
            true
        } catch (e: Exception) {
            Log.w(TAG, "Could not add overlay window for ${type.id}", e)
            false
        }
    }

    fun detach() {
        if (!attached) return
        try {
            wm.removeViewImmediate(view)
        } catch (e: Exception) {
            Log.w(TAG, "Could not remove overlay window for ${type.id}", e)
        }
        attached = false
    }

    fun placeRandomly() {
        val b = host.bounds
        val rangeX = (b.width() - size).coerceAtLeast(1)
        val rangeY = (b.height() - size).coerceAtLeast(1)
        x = Random.nextInt(rangeX).toFloat()
        y = Random.nextInt(rangeY).toFloat()
        heading = rnd(0f, TWO_PI)
        visHeading = heading
        retargetTimer = 0f
    }

    fun applyConfig(c: ActorConfig) {
        val old = config
        config = c
        view.opacity = c.opacity
        var changed = false
        val newSize = computeSize(c)
        if (newSize != size) {
            val cx = x + size / 2f
            val cy = y + size / 2f
            size = newSize
            x = cx - size / 2f
            y = cy - size / 2f
            params.width = size
            params.height = size
            changed = true
        }
        if (c.touch != old.touch) {
            params.flags = if (c.touch) {
                params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            } else {
                params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
            changed = true
        }
        clampToBounds()
        if (changed) pushLayout(true)
    }

    private fun computeSize(c: ActorConfig): Int = (c.sizePx * type.sizeFactor).toInt().coerceAtLeast(24)

    private fun clampToBounds() {
        val b = host.bounds
        if (b.width() <= 0 || b.height() <= 0) return
        x = x.coerceIn(0f, max(0f, (b.width() - size).toFloat()))
        y = y.coerceIn(0f, max(0f, (b.height() - size).toFloat()))
    }

    private fun pushLayout(force: Boolean) {
        if (!attached) return
        val px = x.roundToInt()
        val py = y.roundToInt()
        if (!force && px == params.x && py == params.y) return
        params.x = px
        params.y = py
        try {
            wm.updateViewLayout(view, params)
        } catch (e: IllegalArgumentException) {
            attached = false
        }
    }

    // ------------------------------------------------------------------ per-frame update

    fun update(dt: Float) {
        if (boostTimer > 0f) boostTimer = max(0f, boostTimer - dt)
        when (state) {
            State.DRAGGED -> {
                animate(dt, 1.8f)
                applyPose()
            }
            State.RESTING -> updateResting(dt)
            else -> {
                if (state == State.SPECIAL) updateSpecial(dt)
                move(dt)
            }
        }
        pushLayout(false)
    }

    private fun boostFraction(): Float = if (boostDur > 0f) (boostTimer / boostDur).coerceIn(0f, 1f) else 0f

    private fun baseSpeed(): Float =
        BASE_SPEED_DP * density * config.speedMul * type.speedFactor * config.behavior.speedFactor

    private fun move(dt: Float) {
        val b = host.bounds
        val bw = b.width()
        val bh = b.height()
        if (bw <= size || bh <= size) return
        val maxX = (bw - size).toFloat()
        val maxY = (bh - size).toFloat()
        val beh = config.behavior
        val cx = x + size / 2f
        val cy = y + size / 2f

        if (state == State.FLYING && config.landing) {
            landTimer -= dt
            if (landTimer <= 0f) startLanding(bw, bh)
        }

        if (state == State.LANDING || config.random) {
            if (state != State.LANDING) {
                retargetTimer -= dt
                if (retargetTimer <= 0f || hypot(targetX - cx, targetY - cy) < size * 0.6f) {
                    pickTarget(bw, bh)
                }
            }
            val desired = atan2(targetY - cy, targetX - cx)
            val maxTurn = beh.turnRate * dt * (1f + boostFraction())
            heading += normalizeAngle(desired - heading).coerceIn(-maxTurn, maxTurn)
        }

        var dist = 0f
        if (state == State.LANDING) {
            dist = hypot(targetX - cx, targetY - cy)
            if (dist < size * 0.3f) {
                startRest(rnd(3f, 8f))
                return
            }
        }

        val bf = boostFraction()
        noisePhase += dt * 1.3f
        wobblePhase += dt * (3f + 5f * bf)
        var speed = baseSpeed() * (1f + 0.3f * sin(noisePhase)) * (1f + (boostPeak - 1f) * bf)
        if (state == State.LANDING) speed *= (dist / (size * 3f)).coerceIn(0.25f, 1f)
        if (state == State.SPECIAL) speed *= 0.4f
        var wobble = (beh.wobbleAmp + boostWobble * bf) * sin(wobblePhase)
        if (state == State.LANDING) wobble *= 0.3f
        val moveAngle = heading + wobble

        x += cos(moveAngle) * speed * dt
        y += sin(moveAngle) * speed * dt

        // stay inside the screen: bounce off the edges
        var bounced = false
        if (x < 0f) {
            x = 0f
            heading = atan2(sin(heading), abs(cos(heading)))
            bounced = true
        } else if (x > maxX) {
            x = maxX
            heading = atan2(sin(heading), -abs(cos(heading)))
            bounced = true
        }
        if (y < 0f) {
            y = 0f
            heading = atan2(abs(sin(heading)), cos(heading))
            bounced = true
        } else if (y > maxY) {
            y = maxY
            heading = atan2(-abs(sin(heading)), cos(heading))
            bounced = true
        }
        if (bounced && state != State.LANDING) retargetTimer = 0f

        // visuals
        if (type.orientsToHeading) {
            visHeading += normalizeAngle(moveAngle - visHeading) * min(1f, dt * 8f)
            poseRotation = Math.toDegrees(visHeading.toDouble()).toFloat() + 90f
            poseFlip = false
        } else {
            val dirX = cos(moveAngle)
            if (abs(dirX) > 0.2f) facingRight = dirX > 0f
            val tilt = sin(moveAngle) * 22f
            poseRotation = if (facingRight) tilt else -tilt
            poseFlip = !facingRight
        }
        val flapRate = if (state == State.LANDING) 0.8f
        else (0.8f + 0.4f * config.speedMul).coerceIn(0.8f, 1.6f) * (1f + 0.6f * bf)
        animate(dt, flapRate)
        applyPose()
    }

    private fun updateSpecial(dt: Float) {
        specialTimer -= dt
        val p = (1f - specialTimer / SPECIAL_SECONDS).coerceIn(0f, 1f)
        val eased = p * p * (3f - 2f * p)
        spin = 360f * type.specialTurns * eased
        pulse = 1f + 0.3f * sin(PI_F * p)
        if (specialTimer <= 0f) {
            state = State.FLYING
            spin = 0f
            pulse = 1f
            boost(1.5f, 0.6f, 0f)
        }
    }

    private fun updateResting(dt: Float) {
        restTimer -= dt
        if (twitching) {
            twitchLeft -= dt
            animate(dt, 1f)
            if (twitchLeft <= 0f) {
                twitching = false
                animTime = sprite.restFrame.toFloat()
                view.setFrame(sprite.restFrame)
            }
        } else {
            twitchTimer -= dt
            if (twitchTimer <= 0f) {
                twitching = true
                twitchLeft = 0.7f
                twitchTimer = rnd(2f, 4.5f)
            }
        }
        applyPose()
        if (restTimer <= 0f) wake()
    }

    private fun animate(dt: Float, rate: Float) {
        val n = sprite.frames.size
        if (n <= 0) return
        animTime += dt * sprite.fps * rate
        if (animTime >= n) animTime %= n.toFloat()
        view.setFrame(animTime.toInt().coerceIn(0, n - 1))
    }

    private fun applyPose() {
        view.setPose(poseRotation, poseFlip, spin, pulse)
    }

    // ------------------------------------------------------------------ behaviour helpers

    private fun boost(peak: Float, seconds: Float, wobble: Float) {
        boostPeak = peak
        boostDur = seconds
        boostTimer = seconds
        boostWobble = wobble
    }

    private fun pickTarget(bw: Int, bh: Int) {
        val margin = size / 2f
        targetX = margin + Random.nextFloat() * max(1f, bw - size.toFloat())
        targetY = margin + Random.nextFloat() * max(1f, bh - size.toFloat())
        retargetTimer = rnd(2.5f, 6f) * config.behavior.retargetScale
    }

    private fun targetAlong(angle: Float) {
        val b = host.bounds
        val far = max(b.width(), b.height()).toFloat()
        val cx = x + size / 2f
        val cy = y + size / 2f
        val half = size / 2f
        targetX = (cx + cos(angle) * far).coerceIn(half, max(half, b.width() - half))
        targetY = (cy + sin(angle) * far).coerceIn(half, max(half, b.height() - half))
    }

    private fun startLanding(bw: Int, bh: Int) {
        val half = size / 2f
        when (Random.nextInt(3)) {
            0 -> { // bottom of the screen, above the navigation bar
                targetX = rnd(size.toFloat(), max(size + 1f, bw - size.toFloat()))
                targetY = bh - size * 0.75f - 56f * density
            }
            1 -> { // left edge
                targetX = half + size * 0.05f
                targetY = rnd(bh * 0.2f, bh * 0.8f)
            }
            else -> { // right edge
                targetX = bw - half - size * 0.05f
                targetY = rnd(bh * 0.2f, bh * 0.8f)
            }
        }
        targetY = targetY.coerceIn(half, max(half, bh - half))
        state = State.LANDING
    }

    private fun startRest(seconds: Float) {
        state = State.RESTING
        restTimer = seconds
        landTimer = rnd(14f, 30f)
        twitchTimer = rnd(1.5f, 3.5f)
        twitching = false
        spin = 0f
        pulse = 1f
        animTime = sprite.restFrame.toFloat()
        view.setFrame(sprite.restFrame)
        applyPose()
    }

    private fun wake() {
        state = State.FLYING
        retargetTimer = 0f
        landTimer = rnd(10f, 25f)
        twitching = false
    }

    // ------------------------------------------------------------------ public reactions (also used by the options popup)

    fun rest() = startRest(rnd(5f, 9f))

    fun flyAway() {
        wake()
        heading = rnd(0f, TWO_PI)
        targetAlong(heading)
        boost(3.2f, 1.6f, 0.15f)
        retargetTimer = 2.5f
    }

    fun doTrick() {
        wake()
        state = State.SPECIAL
        specialTimer = SPECIAL_SECONDS
    }

    // ------------------------------------------------------------------ touch callbacks

    override fun onTap() {
        if (state == State.SPECIAL || state == State.DRAGGED) return
        if (state == State.RESTING || state == State.LANDING) wake()
        when (type.tapAction) {
            TapAction.FLY_AWAY -> flyAway()
            TapAction.CHANGE_DIRECTION -> {
                heading += (if (Random.nextBoolean()) 1f else -1f) * rnd(1.2f, 2.6f)
                targetAlong(heading)
                boost(1.7f, 0.8f, 0f)
                retargetTimer = rnd(2.5f, 4f)
            }
            TapAction.BUZZ_BOOST -> {
                heading += rnd(-0.8f, 0.8f)
                targetAlong(heading)
                boost(2.6f, 1.3f, 1.0f)
                retargetTimer = rnd(2.5f, 4f)
            }
            TapAction.HOP -> {
                heading = rnd(0f, TWO_PI)
                targetAlong(heading)
                boost(2.2f, 0.9f, 0.1f)
                retargetTimer = rnd(2f, 3.5f)
            }
        }
    }

    override fun onDoubleTap() {
        if (state == State.DRAGGED) return
        doTrick()
    }

    override fun onLongPress() {
        if (state == State.DRAGGED) return
        startRest(6f)
        host.onLongPress(this)
    }

    override fun onDragStart() {
        state = State.DRAGGED
        dragStartX = x
        dragStartY = y
        spin = 0f
        pulse = 1.12f
        twitching = false
        applyPose()
    }

    override fun onDragMove(dx: Float, dy: Float) {
        val b = host.bounds
        x = (dragStartX + dx).coerceIn(0f, max(0f, (b.width() - size).toFloat()))
        y = (dragStartY + dy).coerceIn(0f, max(0f, (b.height() - size).toFloat()))
        pushLayout(false)
    }

    override fun onDragEnd() {
        state = State.FLYING
        pulse = 1f
        heading = rnd(0f, TWO_PI)
        retargetTimer = 0f
        landTimer = rnd(8f, 18f)
        applyPose()
    }

    private companion object {
        const val TAG = "FriendActor"
        const val BASE_SPEED_DP = 70f
        const val SPECIAL_SECONDS = 1.3f
    }
}
