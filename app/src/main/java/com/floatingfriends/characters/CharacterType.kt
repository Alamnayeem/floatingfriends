package com.floatingfriends.characters

/** What a character does when tapped. */
enum class TapAction { FLY_AWAY, CHANGE_DIRECTION, BUZZ_BOOST, HOP }

enum class FlyBehavior(val id: String, val label: String, val description: String, val turnRate: Float,
    val wobbleAmp: Float, val speedFactor: Float, val retargetScale: Float) {
    GENTLE("gentle", "Gentle glide", "Slow, smooth, relaxed curves", 1.6f, 0.25f, 1f, 1f),
    ZIGZAG("zigzag", "Playful zigzag", "Bouncy, wiggly flight paths", 2.6f, 0.85f, 1.1f, 0.8f),
    ENERGETIC("energetic", "Energetic dash", "Fast and full of energy", 3.6f, 0.35f, 1.6f, 0.5f);
    companion object { fun fromId(id: String?): FlyBehavior = values().firstOrNull { it.id == id } ?: GENTLE }
}
typealias CharacterType = CharacterDefinition
