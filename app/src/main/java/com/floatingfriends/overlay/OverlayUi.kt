package com.floatingfriends.overlay

import android.graphics.drawable.GradientDrawable

/** Small drawing helpers for the overlay panels. */
object OverlayUi {
    fun rounded(color: Int, radiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = radiusPx
        }

    fun circle(color: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
}
