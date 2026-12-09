package com.floatingfriends.ui

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.floatingfriends.permissions.PermissionHelper
import com.floatingfriends.settings.AppSettings
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsActivity : AppCompatActivity() {

    private lateinit var settings: AppSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = AppSettings(this)
        setResult(RESULT_OK)
        buildScreen()
    }

    private fun buildScreen() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiKit.dp(this@SettingsActivity, 16), UiKit.dp(this@SettingsActivity, 12),
                UiKit.dp(this@SettingsActivity, 16), UiKit.dp(this@SettingsActivity, 28))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, UiKit.dp(this@SettingsActivity, 10))
        }
        header.addView(UiKit.button(this, "Back", false) { finish() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(this, 44)).apply {
                marginEnd = UiKit.dp(this@SettingsActivity, 12)
            })
        header.addView(UiKit.text(this, "Settings", 22f, UiKit.COLOR_TEXT, true))
        content.addView(header)

        val general = UiKit.section(this, "General")
        general.body.addView(UiKit.switchRow(this, "Floating control panel",
            "A small movable bubble with Pause, Hide, App and Close", settings.controlPanelEnabled) {
            settings.controlPanelEnabled = it
        }.view)
        val boot = UiKit.switchRow(this, "Start after phone restarts",
            "Off by default. Needs the display-over-apps permission", settings.bootEnabled) { }
        boot.switch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && !PermissionHelper.hasOverlay(this)) {
                Toast.makeText(this, "Grant \"Display over other apps\" first (on the home screen)", Toast.LENGTH_LONG).show()
                boot.switch.isChecked = false
            } else {
                settings.bootEnabled = isChecked
            }
        }
        general.body.addView(boot.view)
        content.addView(general.card)

        val perms = UiKit.section(this, "Permissions and battery")
        perms.body.addView(UiKit.text(this,
            "Display over other apps lets the characters appear on top of other apps. " +
                "Notifications show the small status card that lets you pause or stop. " +
                "Battery optimization can stop background apps on some phones; allowing Floating Friends " +
                "to run unrestricted keeps the animation going.",
            13f, UiKit.COLOR_MUTED).apply { setPadding(0, 0, 0, UiKit.dp(this@SettingsActivity, 10)) })
        perms.body.addView(UiKit.button(this, "Overlay permission", false) {
            PermissionHelper.openOverlaySettings(this)
        }, rowParams(0))
        perms.body.addView(UiKit.button(this, "Notification settings", false) {
            PermissionHelper.openNotificationSettings(this)
        }, rowParams(8))
        perms.body.addView(UiKit.button(this, "Battery optimization", false) {
            PermissionHelper.openBatterySettings(this)
        }, rowParams(8))
        content.addView(perms.card)

        val reset = UiKit.section(this, "Reset")
        reset.body.addView(UiKit.button(this, "Restore default settings", false) { confirmReset() }, rowParams(0))
        content.addView(reset.card)

        val about = UiKit.section(this, "About")
        about.body.addView(UiKit.text(this, "Floating Friends 1.0.0", 15f, UiKit.COLOR_TEXT, true))
        about.body.addView(UiKit.text(this,
            "Animated virtual pets that float over your other apps. Tap a butterfly and it flies away, " +
                "tap a bird and it changes direction, double tap for a special trick, drag to move, " +
                "long press for options.\n\n" +
                "All artwork is original and bundled in the app. The app needs no internet access and collects no data.",
            13f, UiKit.COLOR_MUTED).apply { setPadding(0, UiKit.dp(this@SettingsActivity, 4), 0, 0) })
        content.addView(about.card)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(Color.TRANSPARENT)
            addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        setContentView(scroll)
    }

    private fun rowParams(top: Int) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 48)).apply {
            topMargin = UiKit.dp(this@SettingsActivity, top)
        }

    private fun confirmReset() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Restore defaults?")
            .setMessage("All your animation and character settings will go back to how they were at the start.")
            .setPositiveButton("Restore") { _, _ ->
                settings.resetToDefaults()
                buildScreen()
                Toast.makeText(this, "Settings restored", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
