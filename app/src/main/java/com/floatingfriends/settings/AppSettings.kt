package com.floatingfriends.settings

import android.content.Context
import android.content.SharedPreferences
import com.floatingfriends.characters.CharacterType
import com.floatingfriends.characters.FlyBehavior

/** All user settings, stored in SharedPreferences. */
class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Animation speed in percent (25..250). */
    var speedPercent: Int
        get() = prefs.getInt(K_SPEED, 100).coerceIn(25, 250)
        set(v) = prefs.edit().putInt(K_SPEED, v.coerceIn(25, 250)).apply()

    /** Base character size in dp (40..140). */
    var sizeDp: Int
        get() = prefs.getInt(K_SIZE, 72).coerceIn(40, 140)
        set(v) = prefs.edit().putInt(K_SIZE, v.coerceIn(40, 140)).apply()

    /** How many characters appear (1..8). */
    var characterCount: Int
        get() = prefs.getInt(K_COUNT, 3).coerceIn(1, 8)
        set(v) = prefs.edit().putInt(K_COUNT, v.coerceIn(1, 8)).apply()

    /** Opacity in percent (30..100). */
    var opacityPercent: Int
        get() = prefs.getInt(K_OPACITY, 100).coerceIn(30, 100)
        set(v) = prefs.edit().putInt(K_OPACITY, v.coerceIn(30, 100)).apply()

    var randomMovement: Boolean
        get() = prefs.getBoolean(K_RANDOM, true)
        set(v) = prefs.edit().putBoolean(K_RANDOM, v).apply()

    var touchEnabled: Boolean
        get() = prefs.getBoolean(K_TOUCH, true)
        set(v) = prefs.edit().putBoolean(K_TOUCH, v).apply()

    var landingEnabled: Boolean
        get() = prefs.getBoolean(K_LANDING, true)
        set(v) = prefs.edit().putBoolean(K_LANDING, v).apply()

    var behavior: FlyBehavior
        get() = FlyBehavior.fromId(prefs.getString(K_BEHAVIOR, null))
        set(v) = prefs.edit().putString(K_BEHAVIOR, v.id).apply()

    var controlPanelEnabled: Boolean
        get() = prefs.getBoolean(K_PANEL, false)
        set(v) = prefs.edit().putBoolean(K_PANEL, v).apply()

    /** Start automatically after the phone boots. Off unless the user turns it on. */
    var bootEnabled: Boolean
        get() = prefs.getBoolean(K_BOOT, false)
        set(v) = prefs.edit().putBoolean(K_BOOT, v).apply()

    /** Enabled characters, in enum order. Never empty. */
    fun enabledTypes(): List<CharacterType> {
        val stored = prefs.getStringSet(K_TYPES, null)
        val list = if (stored == null) {
            CharacterType.values().toList()
        } else {
            CharacterType.values().filter { it.id in stored }
        }
        return if (list.isEmpty()) CharacterType.values().toList() else list
    }

    fun isTypeEnabled(type: CharacterType): Boolean = type in enabledTypes()

    /** Returns false if the change was refused because at least one character must stay enabled. */
    fun setTypeEnabled(type: CharacterType, enabled: Boolean): Boolean {
        val current = enabledTypes().toMutableSet()
        if (enabled) {
            current.add(type)
        } else {
            if (type in current && current.size <= 1) return false
            current.remove(type)
        }
        prefs.edit().putStringSet(K_TYPES, current.map { it.id }.toSet()).apply()
        return true
    }

    fun resetToDefaults() {
        prefs.edit().clear().apply()
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private companion object {
        const val FILE = "floating_friends_settings"
        const val K_SPEED = "speed_percent"
        const val K_SIZE = "size_dp"
        const val K_COUNT = "count"
        const val K_OPACITY = "opacity_percent"
        const val K_RANDOM = "random_movement"
        const val K_TOUCH = "touch_enabled"
        const val K_LANDING = "landing_enabled"
        const val K_BEHAVIOR = "behavior"
        const val K_PANEL = "control_panel"
        const val K_BOOT = "boot_enabled"
        const val K_TYPES = "enabled_types"
    }
}
