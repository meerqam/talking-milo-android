package com.talkingmilo.app.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.talkingmilo.app.domain.Accessory
import com.talkingmilo.app.domain.GameState
import com.talkingmilo.app.domain.ListenMode
import com.talkingmilo.app.domain.PetStats
import com.talkingmilo.app.domain.RoomTheme
import com.talkingmilo.app.domain.Settings
import com.talkingmilo.app.domain.VoiceFilter
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException

private val Context.dataStore by preferencesDataStore(
    name = "milo",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Stores game progress and settings. Audio never passes through here. */
class PetRepository(private val context: Context) {

    suspend fun load(): GameState {
        val p = context.dataStore.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .first()
        return p.toGameState()
    }

    suspend fun save(state: GameState) {
        try {
            context.dataStore.edit { p ->
                p[HUNGER] = state.stats.hunger
                p[HAPPINESS] = state.stats.happiness
                p[ENERGY] = state.stats.energy
                p[CLEANLINESS] = state.stats.cleanliness
                p[COINS] = state.coins
                p[OWNED] = state.owned.map { it.name }.toSet()
                p[EQUIPPED] = state.equipped.map { it.name }.toSet()
                p[OWNED_THEMES] = state.ownedThemes.map { it.name }.toSet()
                p[THEME] = state.theme.name
                p[SLEEPING] = state.sleeping
                p[FILTER] = state.settings.filter.name
                p[PITCH] = state.settings.pitch
                p[LISTEN_MODE] = state.settings.listenMode.name
                p[SFX] = state.settings.sfxEnabled
                p[LAST_ACTIVE] = state.lastActiveMillis
            }
        } catch (_: IOException) {
            // Keep playing; the next save retries.
        }
    }

    private fun Preferences.toGameState(): GameState {
        val defaults = GameState()
        return GameState(
            stats = PetStats(
                this[HUNGER] ?: defaults.stats.hunger,
                this[HAPPINESS] ?: defaults.stats.happiness,
                this[ENERGY] ?: defaults.stats.energy,
                this[CLEANLINESS] ?: defaults.stats.cleanliness,
            ).clamped(),
            coins = this[COINS] ?: defaults.coins,
            owned = parseSet<Accessory>(this[OWNED]),
            equipped = parseSet<Accessory>(this[EQUIPPED]),
            ownedThemes = parseSet<RoomTheme>(this[OWNED_THEMES]) + RoomTheme.SUNNY,
            theme = parse(this[THEME], defaults.theme),
            sleeping = this[SLEEPING] ?: false,
            settings = Settings(
                filter = parse(this[FILTER], defaults.settings.filter),
                pitch = this[PITCH] ?: defaults.settings.pitch,
                listenMode = parse(this[LISTEN_MODE], defaults.settings.listenMode),
                sfxEnabled = this[SFX] ?: defaults.settings.sfxEnabled,
            ),
            lastActiveMillis = this[LAST_ACTIVE] ?: 0L,
        )
    }

    private inline fun <reified T : Enum<T>> parse(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

    private inline fun <reified T : Enum<T>> parseSet(names: Set<String>?): Set<T> =
        enumValues<T>().filter { it.name in names.orEmpty() }.toSet()

    private companion object {
        val HUNGER = floatPreferencesKey("hunger")
        val HAPPINESS = floatPreferencesKey("happiness")
        val ENERGY = floatPreferencesKey("energy")
        val CLEANLINESS = floatPreferencesKey("cleanliness")
        val COINS = intPreferencesKey("coins")
        val OWNED = stringSetPreferencesKey("owned")
        val EQUIPPED = stringSetPreferencesKey("equipped")
        val OWNED_THEMES = stringSetPreferencesKey("owned_themes")
        val THEME = stringPreferencesKey("theme")
        val SLEEPING = booleanPreferencesKey("sleeping")
        val FILTER = stringPreferencesKey("voice_filter")
        val PITCH = floatPreferencesKey("voice_pitch")
        val LISTEN_MODE = stringPreferencesKey("listen_mode")
        val SFX = booleanPreferencesKey("sfx_enabled")
        val LAST_ACTIVE = longPreferencesKey("last_active")
    }
}
