package com.floatingfriends.ui

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.floatingfriends.animation.SpriteLoader
import com.floatingfriends.characters.CharacterType
import com.floatingfriends.characters.FlyBehavior
import com.floatingfriends.permissions.PermissionHelper
import com.floatingfriends.service.FloatingService
import com.floatingfriends.service.ServiceState
import com.floatingfriends.settings.AppSettings
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var settings: AppSettings
    private lateinit var loader: SpriteLoader
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var overlayRow: UiKit.StatusRow
    private lateinit var notificationRow: UiKit.StatusRow
    private lateinit var batteryRow: UiKit.StatusRow
    private lateinit var activeRow: UiKit.StatusRow
    private lateinit var startButton: MaterialButton
    private lateinit var stopButton: MaterialButton
    private val typeSwitches = HashMap<CharacterType, MaterialSwitch>()
    private var suppressSwitchEvents = false

    private val ticker = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 1000L)
        }
    }

    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Start either way - the app works without the notification permission.
            startFriends()
        }

    private val settingsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            buildScreen()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = AppSettings(this)
        loader = SpriteLoader(this)
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        refreshTypeSwitches()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    // ------------------------------------------------------------------ screen

    private fun buildScreen() {
        typeSwitches.clear()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 16),
                UiKit.dp(this@MainActivity, 16), UiKit.dp(this@MainActivity, 28))
        }
        content.addView(buildHeader())
        content.addView(buildStatusCard())
        content.addView(buildControlCard())
        content.addView(buildCharactersCard())
        content.addView(buildAnimationCard())
        content.addView(buildFooter())

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        setContentView(scroll)
        refreshStatus()
    }

    private fun buildHeader(): View {
        val section = UiKit.section(this, null)
        val gradient = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#7C5CFF"), Color.parseColor("#4A8CF0"))
        ).apply { cornerRadius = UiKit.dp(this@MainActivity, 20).toFloat() }
        section.card.setCardBackgroundColor(Color.parseColor("#7C5CFF"))
        section.body.background = gradient
        section.body.orientation = LinearLayout.HORIZONTAL
        section.body.gravity = Gravity.CENTER_VERTICAL

        val logo = ImageView(this).apply {
            setImageBitmap(loader.get(CharacterType.BUTTERFLY).frames.firstOrNull())
            contentDescription = "Floating Friends logo"
        }
        section.body.addView(logo, LinearLayout.LayoutParams(UiKit.dp(this, 72), UiKit.dp(this, 72)).apply {
            marginEnd = UiKit.dp(this@MainActivity, 14)
        })
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(UiKit.text(this, "Floating Friends", 24f, Color.WHITE, true))
        texts.addView(UiKit.text(this, "Tiny pets that live on your screen", 14f, Color.parseColor("#F0EBFF")))
        section.body.addView(texts)
        return section.card
    }

    private fun buildStatusCard(): View {
        val section = UiKit.section(this, "Status")
        overlayRow = UiKit.statusRow(this, "Display over other apps", "Grant") { showOverlayDialog() }
        notificationRow = UiKit.statusRow(this, "Notifications", "Allow") { requestNotifications() }
        batteryRow = UiKit.statusRow(this, "Battery optimization", "Settings") {
            PermissionHelper.openBatterySettings(this)
        }
        activeRow = UiKit.statusRow(this, "Active characters", null, null)
        section.body.addView(overlayRow.view)
        section.body.addView(notificationRow.view)
        section.body.addView(batteryRow.view)
        section.body.addView(activeRow.view)
        return section.card
    }

    private fun buildControlCard(): View {
        val section = UiKit.section(this, null)
        startButton = UiKit.button(this, "Start Animation", true) { onStartClicked() }
        stopButton = UiKit.button(this, "Stop Animation", false) { onStopClicked() }
        val lp = { top: Int ->
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 52)).apply {
                topMargin = UiKit.dp(this@MainActivity, top)
            }
        }
        section.body.addView(startButton, lp(0))
        section.body.addView(stopButton, lp(10))
        return section.card
    }

    private fun buildCharactersCard(): View {
        val section = UiKit.section(this, "Characters")
        for (type in CharacterType.values()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, UiKit.dp(this@MainActivity, 6), 0, UiKit.dp(this@MainActivity, 6))
            }
            val preview = ImageView(this).apply {
                setImageBitmap(loader.get(type).frames.getOrNull(0))
                contentDescription = type.displayName
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor((type.accentColor and 0x00FFFFFF) or 0x22000000)
                }
                val pad = UiKit.dp(this@MainActivity, 4)
                setPadding(pad, pad, pad, pad)
            }
            row.addView(preview, LinearLayout.LayoutParams(UiKit.dp(this, 52), UiKit.dp(this, 52)).apply {
                marginEnd = UiKit.dp(this@MainActivity, 12)
            })
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(UiKit.text(this, type.displayName, 15f, UiKit.COLOR_TEXT, true))
            texts.addView(UiKit.text(this, type.description, 12.5f, UiKit.COLOR_MUTED))
            row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val sw = MaterialSwitch(this)
            sw.isChecked = settings.isTypeEnabled(type)
            sw.setOnCheckedChangeListener { _, isChecked ->
                if (!suppressSwitchEvents && !settings.setTypeEnabled(type, isChecked)) {
                    Toast.makeText(this, "Keep at least one character turned on", Toast.LENGTH_SHORT).show()
                    suppressSwitchEvents = true
                    sw.isChecked = true
                    suppressSwitchEvents = false
                }
            }
            typeSwitches[type] = sw
            row.addView(sw)
            section.body.addView(row)
        }
        return section.card
    }

    private fun buildAnimationCard(): View {
        val section = UiKit.section(this, "Animation settings")
        section.body.addView(UiKit.sliderRow(this, "Speed", 25, 250, 5, settings.speedPercent,
            { "$it%" }) { settings.speedPercent = it })
        section.body.addView(UiKit.sliderRow(this, "Character size", 40, 140, 2, settings.sizeDp,
            { "$it dp" }) { settings.sizeDp = it })
        section.body.addView(UiKit.sliderRow(this, "Number of characters", 1, 8, 1, settings.characterCount,
            { "$it" }) { settings.characterCount = it })
        section.body.addView(UiKit.sliderRow(this, "Opacity", 30, 100, 5, settings.opacityPercent,
            { "$it%" }) { settings.opacityPercent = it })

        section.body.addView(UiKit.text(this, "Flying behavior", 15f, UiKit.COLOR_TEXT, true).apply {
            setPadding(0, UiKit.dp(this@MainActivity, 10), 0, UiKit.dp(this@MainActivity, 2))
        })
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val idToBehavior = HashMap<Int, FlyBehavior>()
        for (b in FlyBehavior.values()) {
            val rb = RadioButton(this).apply {
                id = View.generateViewId()
                text = "${b.label} - ${b.description}"
                setTextColor(UiKit.COLOR_TEXT)
            }
            idToBehavior[rb.id] = b
            group.addView(rb)
            if (b == settings.behavior) rb.isChecked = true
        }
        group.setOnCheckedChangeListener { _, checkedId ->
            idToBehavior[checkedId]?.let { settings.behavior = it }
        }
        section.body.addView(group)

        section.body.addView(UiKit.switchRow(this, "Random movement",
            "Wander to new places instead of straight lines", settings.randomMovement) {
            settings.randomMovement = it
        }.view)
        section.body.addView(UiKit.switchRow(this, "Touch interactions",
            "Tap, double tap, drag and long press", settings.touchEnabled) {
            settings.touchEnabled = it
        }.view)
        section.body.addView(UiKit.switchRow(this, "Landing behavior",
            "Land and rest now and then", settings.landingEnabled) {
            settings.landingEnabled = it
        }.view)
        return section.card
    }

    private fun buildFooter(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val settingsButton = UiKit.button(this, "Settings", false) {
            settingsLauncher.launch(Intent(this, SettingsActivity::class.java))
        }
        val aboutButton = UiKit.button(this, "About", false) { showAbout() }
        val lp = { start: Int ->
            LinearLayout.LayoutParams(0, UiKit.dp(this, 48), 1f).apply {
                marginStart = UiKit.dp(this@MainActivity, start)
            }
        }
        row.addView(settingsButton, lp(0))
        row.addView(aboutButton, lp(10))
        return row
    }

    // ------------------------------------------------------------------ status & actions

    private fun refreshStatus() {
        if (!::overlayRow.isInitialized) return
        val overlay = PermissionHelper.hasOverlay(this)
        UiKit.setStatus(overlayRow,
            if (overlay) "Granted" else "Required - tap Grant to allow",
            if (overlay) UiKit.COLOR_GOOD else UiKit.COLOR_BAD, !overlay)

        val notif = PermissionHelper.hasNotifications(this)
        UiKit.setStatus(notificationRow,
            if (notif) "Allowed" else "Not allowed - the app still works, but its status notification is hidden",
            if (notif) UiKit.COLOR_GOOD else UiKit.COLOR_WARN, !notif)

        val battery = PermissionHelper.isIgnoringBatteryOptimizations(this)
        UiKit.setStatus(batteryRow,
            if (battery) "Unrestricted" else "Optimized - fine for most phones; open settings if animation stops",
            if (battery) UiKit.COLOR_GOOD else UiKit.COLOR_WARN, true)

        val running = ServiceState.running
        val count = ServiceState.activeCount
        val message = when {
            !running -> "0 - animation is stopped"
            ServiceState.paused -> "$count (paused)"
            ServiceState.hidden -> "$count (hidden)"
            else -> "$count on screen"
        }
        UiKit.setStatus(activeRow, message, if (running) UiKit.COLOR_GOOD else UiKit.COLOR_MUTED, false)

        startButton.isEnabled = !running
        stopButton.isEnabled = running
    }

    private fun refreshTypeSwitches() {
        suppressSwitchEvents = true
        for ((type, sw) in typeSwitches) sw.isChecked = settings.isTypeEnabled(type)
        suppressSwitchEvents = false
    }

    private fun onStartClicked() {
        if (!PermissionHelper.hasOverlay(this)) {
            showOverlayDialog()
            return
        }
        if (!PermissionHelper.hasNotifications(this)) {
            requestNotifications()
        } else {
            startFriends()
        }
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            PermissionHelper.openNotificationSettings(this)
        }
    }

    private fun startFriends() {
        if (!PermissionHelper.hasOverlay(this)) return
        try {
            startForegroundService(Intent(this, FloatingService::class.java))
        } catch (e: Exception) {
            Toast.makeText(this, "Could not start the animation: ${e.message}", Toast.LENGTH_LONG).show()
        }
        handler.postDelayed({ refreshStatus() }, 500L)
    }

    private fun onStopClicked() {
        stopService(Intent(this, FloatingService::class.java))
        handler.postDelayed({ refreshStatus() }, 300L)
    }

    private fun showOverlayDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Allow display over other apps")
            .setMessage(
                "Floating Friends needs this permission to draw the characters on top of other apps.\n\n" +
                    "1. Tap \"Open settings\".\n" +
                    "2. Find Floating Friends and switch on \"Allow display over other apps\".\n" +
                    "3. Come back here and press Start Animation."
            )
            .setPositiveButton("Open settings") { _, _ -> PermissionHelper.openOverlaySettings(this) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAbout() {
        MaterialAlertDialogBuilder(this)
            .setTitle("About Floating Friends")
            .setMessage(
                "Version 1.0.0\n\n" +
                    "Little animated friends - a butterfly, a bird, a bee and a ladybug - that float over your " +
                    "other apps. Tap, double tap, drag or long press them.\n\n" +
                    "All artwork is original and included in the app. No ads, no internet access, no data collected."
            )
            .setPositiveButton("OK", null)
            .show()
    }
}
