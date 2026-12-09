package com.floatingfriends.characters

/** What a character does when the user taps it. */
enum class TapAction { FLY_AWAY, CHANGE_DIRECTION, BUZZ_BOOST, HOP }

/** How the characters fly around the screen. */
enum class FlyBehavior(
    val id: String,
    val label: String,
    val description: String,
    val turnRate: Float,      // radians per second the heading may change
    val wobbleAmp: Float,     // sideways flutter (radians)
    val speedFactor: Float,
    val retargetScale: Float  // smaller = picks new destinations more often
) {
    GENTLE("gentle", "Gentle glide", "Slow, smooth, relaxed curves", 1.6f, 0.25f, 1.0f, 1.0f),
    ZIGZAG("zigzag", "Playful zigzag", "Bouncy, wiggly flight paths", 2.6f, 0.85f, 1.1f, 0.8f),
    ENERGETIC("energetic", "Energetic dash", "Fast and full of energy", 3.6f, 0.35f, 1.6f, 0.5f);

    companion object {
        fun fromId(id: String?): FlyBehavior = values().firstOrNull { it.id == id } ?: GENTLE
    }
}

/**
 * Source-compatible name used by V1 classes. This is now a data model, not an enum.
 * All values()/fromId() calls resolve to the live CharacterRegistry.
 */
typealias CharacterType = CharacterDefinition
