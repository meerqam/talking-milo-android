package com.talkingmilo.app.domain

enum class CareAction(
    val hunger: Float = 0f,
    val happiness: Float = 0f,
    val energy: Float = 0f,
    val cleanliness: Float = 0f,
    val coins: Int = 0,
) {
    FEED(hunger = 25f, cleanliness = -3f, coins = 5),
    DRINK(hunger = 12f, happiness = 8f, coins = 3),
    WASH(cleanliness = 30f, coins = 5),
    PET(happiness = 4f, coins = 1),
    TICKLE(happiness = 5f, energy = -1f, coins = 1),
    POKE(),
    FEET(happiness = -2f),
    TALK(happiness = 3f, coins = 2),
}

/** Pure time and care math. No Android types, so it is unit testable. */
object PetRules {
    const val MAX_ELAPSED_MILLIS = 12 * 60 * 60 * 1000L

    /** A long absence alone never drags a stat below this. */
    const val AWAY_FLOOR = 15f
    private const val AWAY_AFTER_MILLIS = 60 * 60 * 1000L

    private const val HUNGER_PER_HOUR = 8f
    private const val HAPPINESS_PER_HOUR = 6f
    private const val ENERGY_PER_HOUR = 5f
    private const val CLEANLINESS_PER_HOUR = 4f
    const val SLEEP_ENERGY_PER_SECOND = 1f

    fun decay(stats: PetStats, elapsedMillis: Long, sleeping: Boolean): PetStats {
        val elapsed = elapsedMillis.coerceIn(0L, MAX_ELAPSED_MILLIS)
        val hours = elapsed / 3_600_000f
        // Needs drop at half speed during sleep.
        val rate = if (sleeping) 0.5f else 1f
        val away = elapsed >= AWAY_AFTER_MILLIS

        fun drop(value: Float, perHour: Float): Float {
            val result = value - perHour * hours * rate
            return if (away) maxOf(result, minOf(value, AWAY_FLOOR)) else result
        }

        val energy =
            if (sleeping) stats.energy + SLEEP_ENERGY_PER_SECOND * (elapsed / 1000f)
            else drop(stats.energy, ENERGY_PER_HOUR)

        return PetStats(
            hunger = drop(stats.hunger, HUNGER_PER_HOUR),
            happiness = drop(stats.happiness, HAPPINESS_PER_HOUR),
            energy = energy,
            cleanliness = drop(stats.cleanliness, CLEANLINESS_PER_HOUR),
        ).clamped()
    }

    fun advance(state: GameState, nowMillis: Long): GameState {
        val elapsed = if (state.lastActiveMillis <= 0L) 0L else nowMillis - state.lastActiveMillis
        return state.copy(
            stats = decay(state.stats, elapsed, state.sleeping),
            lastActiveMillis = nowMillis,
        )
    }

    /** Coins are only paid when the action helped, so a full pet cannot be farmed. */
    fun care(state: GameState, action: CareAction): GameState {
        if (state.sleeping) return state
        val s = state.stats
        fun helps(gain: Float, value: Float) = gain > 0f && value < 95f
        val helped = helps(action.hunger, s.hunger) ||
            helps(action.happiness, s.happiness) ||
            helps(action.cleanliness, s.cleanliness) ||
            action == CareAction.TALK
        return state.copy(
            stats = PetStats(
                s.hunger + action.hunger,
                s.happiness + action.happiness,
                s.energy + action.energy,
                s.cleanliness + action.cleanliness,
            ).clamped(),
            coins = state.coins + if (helped) action.coins else 0,
        )
    }
}
