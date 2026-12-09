package com.floatingfriends.characters

/** All user settings, stored in SharedPreferences. */
class AppSettings(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var speedPercent: Int get() = prefs.getInt(K_SPEED, 100).coerceIn(25, 250); set(v) = prefs.edit().putInt(K_SPEED, v.coerceIn(25, 250)).apply()
    var sizeDp: Int get() = prefs.getInt(K_SIZE, 72).coerceIn(40, 140); set(v) = prefs.edit().putInt(K_SIZE, v.coerceIn(40, 140)).apply()
    var characterCount: Int get() = prefs.getInt(K_COUNT, 3).coerceIn(1, 8); set(v) = prefs.edit().putInt(K_COUNT, v.coerceIn(1, 8)).apply()
    var opacityPercent: Int get() = prefs.getInt(K_OPACITY, 100).coerceIn(30, 100); set(v) = prefs.edit().putInt(K_OPACITY, v.coerceIn(30, 100)).apply()
    var randomMovement: Boolean get() = prefs.getBoolean(K_RANDOM, true); set(v) = prefs.edit().putBoolean(K_RANDOM, v).apply()
    var touchEnabled: Boolean get() = prefs.getBoolean(K_TOUCH, true); set(v) = prefs.edit().putBoolean(K_TOUCH, v).apply()
    var landingEnabled: Boolean get() = prefs.getBoolean(K_LANDING, true); set(v) = prefs.edit().putBoolean(K_LANDING, v).apply()
    var behavior: FlyBehavior get() = FlyBehavior.fromId(prefs.getString(K_BEHAVIOR, null)); set(v) = prefs.edit().putString(K_BEHAVIOR, v.id).apply()
    var controlPanelEnabled: Boolean get() = prefs.getBoolean(K_PANEL, false); set(v) = prefs.edit().putBoolean(K_PANEL, v).apply()
    var bootEnabled: Boolean get() = prefs.getBoolean(K_BOOT, false); set(v) = prefs.edit().putBoolean(K_BOOT, v).apply()

    /** Enabled character IDs. Missing/new definitions are enabled automatically. */
    fun enabledTypes(): List<CharacterType> {
        val registered = CharacterRegistry.all
        val stored = prefs.getStringSet(K_TYPES, null)
        val list = if (stored == null) registered
        else registered.filter { it.id in stored }.toMutableList().also { result ->
            // Newly installed characters dynamically join the enabled set.
            registered.filter { it.id !in stored && it.id !in BUILT_IN_IDS }.forEach { result.add(it) }
        }
        return list.ifEmpty { registered }
    }

    fun isTypeEnabled(type: CharacterType): Boolean = type in enabledTypes()

    fun setTypeEnabled(type: CharacterType, enabled: Boolean): Boolean {
        val current = enabledTypes().toMutableSet()
        if (enabled) current.add(type) else {
            if (type in current && current.size <= 1) return false
            current.remove(type)
        }
        prefs.edit().putStringSet(K_TYPES, current.map { it.id }.toSet()).apply()
        return true
    }

    fun resetToDefaults() = prefs.edit().clear().apply()
    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = prefs.registerOnSharedPreferenceChangeListener(listener)
    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = prefs.unregisterOnSharedPreferenceChangeListener(listener)

    private companion object {
        const val FILE = "floating_friends_settings"
        const val K_SPEED = "speed_percent"; const val K_SIZE = "size_dp"; const val K_COUNT = "count"
        const val K_OPACITY = "opacity_percent"; const val K_RANDOM = "random_movement"; const val K_TOUCH = "touch_enabled"
        const val K_LANDING = "landing_enabled"; const val K_BEHAVIOR = "behavior"; const val K_PANEL = "control_panel"
        const val K_BOOT = "boot_enabled"; const val K_TYPES = "enabled_types"
        val BUILT_IN_IDS = setOf("butterfly", "bird", "bee", "ladybug")
    }
}
