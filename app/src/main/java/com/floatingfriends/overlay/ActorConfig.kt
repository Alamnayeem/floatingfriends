package com.floatingfriends.overlay

import android.content.Context
import com.floatingfriends.characters.FlyBehavior
import com.floatingfriends.settings.AppSettings

/** Snapshot of the settings that influence how characters move and look. */
data class ActorConfig(
    val speedMul: Float,
    val sizePx: Int,
    val opacity: Float,
    val random: Boolean,
    val touch: Boolean,
    val landing: Boolean,
    val behavior: FlyBehavior
) {
    companion object {
        fun from(context: Context, s: AppSettings): ActorConfig {
            val density = context.resources.displayMetrics.density
            return ActorConfig(
                speedMul = s.speedPercent / 100f,
                sizePx = (s.sizeDp * density).toInt().coerceAtLeast(24),
                opacity = s.opacityPercent / 100f,
                random = s.randomMovement,
                touch = s.touchEnabled,
                landing = s.landingEnabled,
                behavior = s.behavior
            )
        }
    }
}
