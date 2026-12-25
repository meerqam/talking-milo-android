package com.talkingmilo.app.domain

/** Each function returns the new state, or the same instance when nothing is allowed to change. */
object Shop {
    /** Buys and wears an accessory, or toggles one that is already owned. */
    fun select(state: GameState, item: Accessory): GameState {
        if (item in state.owned) {
            return if (item in state.equipped) {
                state.copy(equipped = state.equipped - item)
            } else {
                state.copy(equipped = wear(state.equipped, item))
            }
        }
        if (state.coins < item.price) return state
        return state.copy(
            coins = state.coins - item.price,
            owned = state.owned + item,
            equipped = wear(state.equipped, item),
        )
    }

    fun select(state: GameState, theme: RoomTheme): GameState {
        if (theme in state.ownedThemes) return state.copy(theme = theme)
        if (state.coins < theme.price) return state
        return state.copy(
            coins = state.coins - theme.price,
            ownedThemes = state.ownedThemes + theme,
            theme = theme,
        )
    }

    /** One accessory per slot. */
    private fun wear(equipped: Set<Accessory>, item: Accessory): Set<Accessory> =
        equipped.filterNot { it.slot == item.slot }.toSet() + item

    /** Wipes pet progress but keeps the person's settings. */
    fun reset(state: GameState, nowMillis: Long) =
        GameState(settings = state.settings, lastActiveMillis = nowMillis)
}
