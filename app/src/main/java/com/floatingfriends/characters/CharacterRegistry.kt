package com.floatingfriends.characters

/** Process-wide character catalog; imported and built-in characters share this API. */
object CharacterRegistry {
    private val definitions = mutableListOf(
        CharacterDefinition("butterfly", "Butterfly", "Flutters gently and flies away when tapped", "butterfly", 0.9f, 1.1f, true, TapAction.FLY_AWAY, 1, 0xFFFF8A3D.toInt()),
        CharacterDefinition("bird", "Little Bird", "Quick and curious, changes direction when tapped", "bird", 1.3f, 1.2f, false, TapAction.CHANGE_DIRECTION, 2, 0xFF4A90E2.toInt()),
        CharacterDefinition("bee", "Busy Bee", "Buzzes around and zooms when tapped", "bee", 1.1f, 0.85f, false, TapAction.BUZZ_BOOST, 3, 0xFFF5B800.toInt()),
        CharacterDefinition("ladybug", "Ladybug", "Small and cute, hops away when tapped", "ladybug", 0.6f, 0.8f, true, TapAction.HOP, 1, 0xFFE53935.toInt())
    )

    val all: List<CharacterDefinition>
        @Synchronized get() = definitions.toList()

    @Synchronized
    fun findById(id: String?): CharacterDefinition? =
        id?.let { key -> definitions.firstOrNull { it.id == key } }

    @Synchronized
    fun register(definition: CharacterDefinition): Boolean {
        if (definitions.any { it.id == definition.id }) return false
        definitions.add(definition)
        return true
    }

    @Synchronized
    fun unregisterLocal(id: String): Boolean {
        if (id in BUILT_IN_IDS) return false
        return definitions.removeAll { it.id == id }
    }

    private val BUILT_IN_IDS = setOf("butterfly", "bird", "bee", "ladybug")
}
