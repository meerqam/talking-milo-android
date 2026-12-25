package com.talkingmilo.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 3_600_000L

class PetRulesTest {
    private val full = PetStats(100f, 100f, 100f, 100f)

    @Test fun decaysByElapsedTime() {
        val result = PetRules.decay(full, 2 * HOUR, sleeping = false)
        assertEquals(84f, result.hunger, 0.01f)
        assertEquals(88f, result.happiness, 0.01f)
        assertEquals(90f, result.energy, 0.01f)
        assertEquals(92f, result.cleanliness, 0.01f)
    }

    @Test fun clampsAtZeroAndHundred() {
        val low = PetRules.decay(PetStats(1f, 1f, 1f, 1f), HOUR / 2, sleeping = false)
        assertEquals(0f, low.hunger, 0f)
        val high = PetRules.decay(full, HOUR, sleeping = true)
        assertEquals(100f, high.energy, 0f)
    }

    @Test fun longAbsenceIsCappedAndFloored() {
        val week = PetRules.decay(full, 7 * 24 * HOUR, sleeping = false)
        val halfDay = PetRules.decay(full, 12 * HOUR, sleeping = false)
        assertEquals(halfDay, week)
        assertEquals(PetRules.AWAY_FLOOR, week.hunger, 0f)
    }

    @Test fun floorNeverRaisesALowStat() {
        val result = PetRules.decay(PetStats(hunger = 5f), 5 * HOUR, sleeping = false)
        assertEquals(5f, result.hunger, 0f)
    }

    @Test fun sleepRecoversEnergyAndSlowsNeeds() {
        val tired = PetStats(100f, 100f, 20f, 100f)
        val result = PetRules.decay(tired, 30_000, sleeping = true)
        assertEquals(50f, result.energy, 0.01f)
        assertTrue(result.hunger > 99.9f)
    }

    @Test fun clockMovingBackwardsChangesNothing() {
        val state = GameState(lastActiveMillis = 10 * HOUR)
        assertEquals(state.stats, PetRules.advance(state, HOUR).stats)
    }

    @Test fun careEarnsCoinsOnlyWhenItHelps() {
        val hungry = GameState(stats = PetStats(hunger = 40f))
        val fed = PetRules.care(hungry, CareAction.FEED)
        assertEquals(65f, fed.stats.hunger, 0f)
        assertEquals(hungry.coins + 5, fed.coins)

        val stuffed = GameState(stats = full)
        assertEquals(stuffed.coins, PetRules.care(stuffed, CareAction.FEED).coins)
    }

    @Test fun talkingEarnsCoins() {
        val state = GameState()
        assertEquals(state.coins + 2, PetRules.care(state, CareAction.TALK).coins)
    }

    @Test fun sleepingPetIgnoresCare() {
        val state = GameState(sleeping = true)
        assertEquals(state, PetRules.care(state, CareAction.FEED))
    }
}
