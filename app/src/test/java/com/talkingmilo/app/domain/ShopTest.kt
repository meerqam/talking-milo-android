package com.talkingmilo.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopTest {
    @Test fun buyingSpendsCoinsAndEquips() {
        val result = Shop.select(GameState(coins = 50), Accessory.PARTY_HAT)
        assertEquals(10, result.coins)
        assertTrue(Accessory.PARTY_HAT in result.owned)
        assertTrue(Accessory.PARTY_HAT in result.equipped)
    }

    @Test fun cannotBuyWithoutEnoughCoins() {
        val state = GameState(coins = 39)
        assertSame(state, Shop.select(state, Accessory.PARTY_HAT))
    }

    @Test fun ownedItemsToggleForFree() {
        val bought = Shop.select(GameState(coins = 30), Accessory.BOW_TIE)
        val off = Shop.select(bought, Accessory.BOW_TIE)
        assertFalse(Accessory.BOW_TIE in off.equipped)
        val on = Shop.select(off, Accessory.BOW_TIE)
        assertTrue(Accessory.BOW_TIE in on.equipped)
        assertEquals(0, on.coins)
    }

    @Test fun onlyOneHatAtATime() {
        var state = GameState(coins = 200)
        state = Shop.select(state, Accessory.PARTY_HAT)
        state = Shop.select(state, Accessory.WIZARD_HAT)
        assertEquals(setOf(Accessory.WIZARD_HAT), state.equipped)
        assertEquals(2, state.owned.size)
    }

    @Test fun themesUnlockOnce() {
        var state = Shop.select(GameState(coins = 60), RoomTheme.MINT)
        state = Shop.select(state, RoomTheme.SUNNY)
        state = Shop.select(state, RoomTheme.MINT)
        assertEquals(10, state.coins)
        assertEquals(RoomTheme.MINT, state.theme)
    }

    @Test fun resetKeepsSettings() {
        val settings = Settings(filter = VoiceFilter.ROBOT, sfxEnabled = false)
        val state = GameState(coins = 500, owned = setOf(Accessory.BOW_TIE), settings = settings)
        val result = Shop.reset(state, 123L)
        assertEquals(GameState(settings = settings, lastActiveMillis = 123L), result)
    }
}
