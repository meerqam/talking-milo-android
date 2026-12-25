package com.talkingmilo.app.domain

/** All four stats run 0..100 and higher is always better (hunger 100 means well fed). */
data class PetStats(
    val hunger: Float = 80f,
    val happiness: Float = 80f,
    val energy: Float = 80f,
    val cleanliness: Float = 80f,
) {
    fun clamped() = PetStats(
        hunger.coerceIn(0f, 100f),
        happiness.coerceIn(0f, 100f),
        energy.coerceIn(0f, 100f),
        cleanliness.coerceIn(0f, 100f),
    )
}

enum class VoiceFilter(val label: String, val basePitch: Float) {
    SQUEAKY_CAT("Squeaky Cat", 1.5f),
    DEEP_BEAR("Deep Bear", 0.75f),
    ROBOT("Robot", 1.0f),
}

enum class ListenMode { AMBIENT, PUSH_TO_TALK }

enum class Slot { HAT, EYES, NECK }

enum class Accessory(val label: String, val price: Int, val slot: Slot) {
    PARTY_HAT("Party Hat", 40, Slot.HAT),
    SUNGLASSES("Sunglasses", 60, Slot.EYES),
    BOW_TIE("Bow Tie", 30, Slot.NECK),
    WIZARD_HAT("Wizard Hat", 100, Slot.HAT),
}

enum class RoomTheme(val label: String, val price: Int) {
    SUNNY("Sunny", 0),
    MINT("Mint", 50),
    TWILIGHT("Twilight", 80),
}

data class Settings(
    val filter: VoiceFilter = VoiceFilter.SQUEAKY_CAT,
    /** Fine adjustment multiplied onto the filter's base pitch. */
    val pitch: Float = 1f,
    val listenMode: ListenMode = ListenMode.AMBIENT,
    val sfxEnabled: Boolean = true,
)

data class GameState(
    val stats: PetStats = PetStats(),
    val coins: Int = 20,
    val owned: Set<Accessory> = emptySet(),
    val equipped: Set<Accessory> = emptySet(),
    val ownedThemes: Set<RoomTheme> = setOf(RoomTheme.SUNNY),
    val theme: RoomTheme = RoomTheme.SUNNY,
    val sleeping: Boolean = false,
    val settings: Settings = Settings(),
    val lastActiveMillis: Long = 0L,
)
