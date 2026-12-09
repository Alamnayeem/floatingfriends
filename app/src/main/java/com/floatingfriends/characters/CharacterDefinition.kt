package com.floatingfriends.characters

/**
 * Data-driven description of a floating character.
 * Identity and behavior live in data instead of an enum.
 */
data class CharacterDefinition(
    val id: String,
    val displayName: String,
    val description: String,
    val assetFolder: String,
    val speedFactor: Float,
    val sizeFactor: Float,
    val orientsToHeading: Boolean,
    val tapAction: TapAction,
    val specialTurns: Int,
    val accentColor: Int
) {
    init {
        require(id.matches(Regex("[a-z0-9][a-z0-9_-]*")))
        require(assetFolder.matches(Regex("[a-zA-Z0-9_-]+")))
        require(displayName.isNotBlank())
        require(speedFactor > 0f && speedFactor.isFinite())
        require(sizeFactor > 0f && sizeFactor.isFinite())
        require(specialTurns >= 0)
    }

    companion object {
        val BUTTERFLY: CharacterDefinition get() = requireNotNull(CharacterRegistry.findById("butterfly"))
        val BIRD: CharacterDefinition get() = requireNotNull(CharacterRegistry.findById("bird"))
        val BEE: CharacterDefinition get() = requireNotNull(CharacterRegistry.findById("bee"))
        val LADYBUG: CharacterDefinition get() = requireNotNull(CharacterRegistry.findById("ladybug"))
        fun values(): Array<CharacterDefinition> = CharacterRegistry.all.toTypedArray()
        fun fromId(id: String?): CharacterDefinition? = CharacterRegistry.findById(id)
    }
}
