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

/** The available characters. Artwork lives in assets/characters/<assetFolder>/. */
enum class CharacterType(
    val id: String,
    val displayName: String,
    val description: String,
    val assetFolder: String,
    val speedFactor: Float,
    val sizeFactor: Float,
    /** true: sprite is drawn head-up and rotated toward the flight direction. false: side view, mirrored left/right. */
    val orientsToHeading: Boolean,
    val tapAction: TapAction,
    val specialTurns: Int,
    val accentColor: Int
) {
    BUTTERFLY(
        "butterfly", "Butterfly", "Flutters gently and flies away when tapped",
        "butterfly", 0.9f, 1.1f, true, TapAction.FLY_AWAY, 1, 0xFFFF8A3D.toInt()
    ),
    BIRD(
        "bird", "Little Bird", "Quick and curious, changes direction when tapped",
        "bird", 1.3f, 1.2f, false, TapAction.CHANGE_DIRECTION, 2, 0xFF4A90E2.toInt()
    ),
    BEE(
        "bee", "Busy Bee", "Buzzes around and zooms when tapped",
        "bee", 1.1f, 0.85f, false, TapAction.BUZZ_BOOST, 3, 0xFFF5B800.toInt()
    ),
    LADYBUG(
        "ladybug", "Ladybug", "Small and cute, hops away when tapped",
        "ladybug", 0.6f, 0.8f, true, TapAction.HOP, 1, 0xFFE53935.toInt()
    );

    companion object {
        fun fromId(id: String?): CharacterType? = values().firstOrNull { it.id == id }
    }
}
