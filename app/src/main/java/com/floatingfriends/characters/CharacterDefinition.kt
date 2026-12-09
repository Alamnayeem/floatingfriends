package com.floatingfriends.characters

/**
 * Data-driven description of a floating character.
 *
 * Character identity and behaviour live here rather than in an enum. New characters can be
 * registered with [CharacterRegistry.register] without adding a CharacterType entry.
 * Artwork is read from assets/characters/<assetFolder>/.
 */
data class CharacterDefinition(
    val id: String,
    val displayName: String,
    val description: String,
    val assetFolder: String,
    val speedFactor: Float,
    val sizeFactor: Float,
    /** true: sprite art faces up and rotates toward the heading; false: side-facing art is mirrored. */
    val orientsToHeading: Boolean,
    val tapAction: TapAction,
    val specialTurns: Int,
    val accentColor: Int
) {
    init {
        require(id.matches(Regex("[a-z0-9][a-z0-9_-]*"))) {
            "Character id must contain only lowercase letters, digits, '_' or '-': $id"
        }
        require(assetFolder.matches(Regex("[a-zA-Z0-9_-]+"))) {
            "Asset folder must be a single safe folder name: $assetFolder"
        }
        require(displayName.isNotBlank()) { "Character displayName cannot be blank" }
        require(speedFactor > 0f && speedFactor.isFinite()) { "speedFactor must be finite and positive" }
        require(sizeFactor > 0f && sizeFactor.isFinite()) { "sizeFactor must be finite and positive" }
        require(specialTurns >= 0) { "specialTurns cannot be negative" }
    }

    companion object {
        /** Dynamic compatibility accessors for the four original IDs. */
        val BUTTERFLY: CharacterDefinition
            get() = requireNotNull(CharacterRegistry.findById("butterfly"))
        val BIRD: CharacterDefinition
            get() = requireNotNull(CharacterRegistry.findById("bird"))
        val BEE: CharacterDefinition
            get() = requireNotNull(CharacterRegistry.findById("bee"))
        val LADYBUG: CharacterDefinition
            get() = requireNotNull(CharacterRegistry.findById("ladybug"))

        /** Returns a snapshot of all registered definitions in registration order. */
        fun values(): Array<CharacterDefinition> = CharacterRegistry.all.toTypedArray()

        fun fromId(id: String?): CharacterDefinition? = CharacterRegistry.findById(id)
    }
}

/**
 * Process-wide character catalog. The built-ins retain their original IDs, asset folders and values.
 * Register additional definitions at app startup before settings and overlays are created.
 */
object CharacterRegistry {
    private val definitions = mutableListOf(
        CharacterDefinition(
            id = "butterfly",
            displayName = "Butterfly",
            description = "Flutters gently and flies away when tapped",
            assetFolder = "butterfly",
            speedFactor = 0.9f,
            sizeFactor = 1.1f,
            orientsToHeading = true,
            tapAction = TapAction.FLY_AWAY,
            specialTurns = 1,
            accentColor = 0xFFFF8A3D.toInt()
        ),
        CharacterDefinition(
            id = "bird",
            displayName = "Little Bird",
            description = "Quick and curious, changes direction when tapped",
            assetFolder = "bird",
            speedFactor = 1.3f,
            sizeFactor = 1.2f,
            orientsToHeading = false,
            tapAction = TapAction.CHANGE_DIRECTION,
            specialTurns = 2,
            accentColor = 0xFF4A90E2.toInt()
        ),
        CharacterDefinition(
            id = "bee",
            displayName = "Busy Bee",
            description = "Buzzes around and zooms when tapped",
            assetFolder = "bee",
            speedFactor = 1.1f,
            sizeFactor = 0.85f,
            orientsToHeading = false,
            tapAction = TapAction.BUZZ_BOOST,
            specialTurns = 3,
            accentColor = 0xFFF5B800.toInt()
        ),
        CharacterDefinition(
            id = "ladybug",
            displayName = "Ladybug",
            description = "Small and cute, hops away when tapped",
            assetFolder = "ladybug",
            speedFactor = 0.6f,
            sizeFactor = 0.8f,
            orientsToHeading = true,
            tapAction = TapAction.HOP,
            specialTurns = 1,
            accentColor = 0xFFE53935.toInt()
        )
    )

    /** Registered definitions in stable registration order. The returned list is a safe snapshot. */
    val all: List<CharacterDefinition>
        @Synchronized get() = definitions.toList()

    @Synchronized
    fun findById(id: String?): CharacterDefinition? =
        id?.let { wanted -> definitions.firstOrNull { it.id == wanted } }

    /**
     * Adds a definition when its ID is not already registered.
     * Returns false for duplicate IDs so saved character IDs can never be silently rebound.
     */
    @Synchronized
    fun register(definition: CharacterDefinition): Boolean {
        if (definitions.any { it.id == definition.id }) return false
        definitions.add(definition)
        return true
    }
}
