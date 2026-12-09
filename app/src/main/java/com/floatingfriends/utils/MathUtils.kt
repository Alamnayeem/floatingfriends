package com.floatingfriends.utils

import kotlin.math.PI
import kotlin.random.Random

const val TWO_PI = (2.0 * PI).toFloat()
const val PI_F = PI.toFloat()

/** Random float in [from, until). */
fun rnd(from: Float, until: Float): Float = from + Random.nextFloat() * (until - from)

/** Wraps an angle in radians to the range -PI..PI. */
fun normalizeAngle(a: Float): Float {
    var r = a
    while (r > PI_F) r -= TWO_PI
    while (r < -PI_F) r += TWO_PI
    return r
}
