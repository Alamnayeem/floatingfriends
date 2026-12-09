package com.floatingfriends.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import kotlin.math.roundToInt

/** Small helpers that build the screens in code (no XML layouts to get out of sync). */
object UiKit {
    val COLOR_PRIMARY: Int = Color.parseColor("#6C4CF1")
    val COLOR_TEXT: Int = Color.parseColor("#241F3A")
    val COLOR_MUTED: Int = Color.parseColor("#6E6A85")
    val COLOR_GOOD: Int = Color.parseColor("#2EAD6B")
    val COLOR_WARN: Int = Color.parseColor("#E08A00")
    val COLOR_BAD: Int = Color.parseColor("#D93A4A")

    fun dp(context: Context, v: Int): Int = (v * context.resources.displayMetrics.density).roundToInt()

    fun text(
        context: Context,
        value: String,
        sizeSp: Float = 14f,
        color: Int = COLOR_TEXT,
        bold: Boolean = false
    ): TextView = TextView(context).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    /** A rounded white card with an optional title. Returns the card and the vertical body to add content to. */
    class Section(val card: MaterialCardView, val body: LinearLayout)

    fun section(context: Context, title: String?): Section {
        val card = MaterialCardView(context).apply {
            radius = dp(context, 20).toFloat()
            cardElevation = dp(context, 2).toFloat()
            strokeWidth = 0
            setCardBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(context, 14) }
        }
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 18), dp(context, 16), dp(context, 18), dp(context, 16))
        }
        card.addView(body)
        if (title != null) {
            body.addView(text(context, title, 17f, COLOR_TEXT, true).apply {
                setPadding(0, 0, 0, dp(context, 8))
            })
        }
        return Section(card, body)
    }

    fun button(context: Context, label: String, filled: Boolean, onClick: () -> Unit): MaterialButton {
        val b = if (filled) {
            MaterialButton(context)
        } else {
            MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
        }
        b.text = label
        b.isAllCaps = false
        b.cornerRadius = dp(context, 14)
        b.setOnClickListener { onClick() }
        return b
    }

    fun smallButton(context: Context, label: String, onClick: () -> Unit): MaterialButton {
        val b = button(context, label, false, onClick)
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        b.insetTop = 0
        b.insetBottom = 0
        b.minHeight = dp(context, 36)
        b.minimumHeight = dp(context, 36)
        return b
    }

    /** Title + optional subtitle on the left, a switch on the right. */
    class SwitchRow(val view: View, val switch: MaterialSwitch)

    fun switchRow(
        context: Context,
        title: String,
        subtitle: String?,
        checked: Boolean,
        onChange: (Boolean) -> Unit
    ): SwitchRow {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 6), 0, dp(context, 6))
        }
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(text(context, title, 15f, COLOR_TEXT, true))
        if (subtitle != null) texts.addView(text(context, subtitle, 12.5f, COLOR_MUTED))
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sw = MaterialSwitch(context)
        sw.isChecked = checked
        sw.setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        row.addView(sw)
        return SwitchRow(row, sw)
    }

    /** A labelled slider that stores whole numbers. */
    fun sliderRow(
        context: Context,
        title: String,
        from: Int,
        to: Int,
        step: Int,
        value: Int,
        format: (Int) -> String,
        onChange: (Int) -> Unit
    ): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(context, 6), 0, dp(context, 2))
        }
        val head = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val valueView = text(context, format(value), 14f, COLOR_PRIMARY, true)
        head.addView(text(context, title, 15f, COLOR_TEXT, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(valueView)
        wrap.addView(head)

        val slider = Slider(context)
        slider.valueFrom = from.toFloat()
        slider.valueTo = to.toFloat()
        slider.stepSize = step.toFloat()
        val aligned = (((value - from).toFloat() / step).roundToInt() * step + from).coerceIn(from, to)
        slider.value = aligned.toFloat()
        slider.setLabelFormatter { v -> format(v.roundToInt()) }
        slider.addOnChangeListener { _, v, fromUser ->
            val iv = v.roundToInt()
            valueView.text = format(iv)
            if (fromUser) onChange(iv)
        }
        wrap.addView(slider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return wrap
    }

    /** Coloured dot + label + status text (+ optional action button), used for permission status. */
    class StatusRow(val view: View, val dot: View, val status: TextView, val action: MaterialButton?)

    fun statusRow(context: Context, label: String, actionLabel: String?, onAction: (() -> Unit)?): StatusRow {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 6), 0, dp(context, 6))
        }
        val dot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(COLOR_MUTED)
            }
        }
        row.addView(dot, LinearLayout.LayoutParams(dp(context, 12), dp(context, 12)).apply { marginEnd = dp(context, 12) })
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(text(context, label, 15f, COLOR_TEXT, true))
        val status = text(context, "", 12.5f, COLOR_MUTED)
        texts.addView(status)
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        var actionButton: MaterialButton? = null
        if (actionLabel != null && onAction != null) {
            actionButton = smallButton(context, actionLabel, onAction)
            row.addView(actionButton)
        }
        return StatusRow(row, dot, status, actionButton)
    }

    fun setStatus(row: StatusRow, message: String, color: Int, showAction: Boolean) {
        row.status.text = message
        row.status.setTextColor(color)
        (row.dot.background as? GradientDrawable)?.setColor(color)
        row.action?.visibility = if (showAction) View.VISIBLE else View.GONE
    }
}
