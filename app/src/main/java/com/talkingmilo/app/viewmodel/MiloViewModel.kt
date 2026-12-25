package com.talkingmilo.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.talkingmilo.app.animation.Reaction
import com.talkingmilo.app.animation.ReactionType
import com.talkingmilo.app.animation.Zone
import com.talkingmilo.app.audio.Sfx
import com.talkingmilo.app.audio.SfxPlayer
import com.talkingmilo.app.audio.VoiceEngine
import com.talkingmilo.app.data.PetRepository
import com.talkingmilo.app.domain.Accessory
import com.talkingmilo.app.domain.CareAction
import com.talkingmilo.app.domain.GameState
import com.talkingmilo.app.domain.ListenMode
import com.talkingmilo.app.domain.PetRules
import com.talkingmilo.app.domain.RoomTheme
import com.talkingmilo.app.domain.Settings
import com.talkingmilo.app.domain.Shop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MiloUiState(
    val loaded: Boolean = false,
    val game: GameState = GameState(),
    val micGranted: Boolean = false,
    val reaction: Reaction? = null,
)

class MiloViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PetRepository(application)
    private val sfx = SfxPlayer()

    private val _state = MutableStateFlow(MiloUiState())
    val state: StateFlow<MiloUiState> = _state.asStateFlow()

    private val voice = VoiceEngine(
        application,
        settings = { _state.value.game.settings },
        onClipPlayed = { viewModelScope.launch { onTalked() } },
    )
    val voicePhase = voice.phase
    val mouth = voice.mouth

    private var resumed = false
    private var ticker: Job? = null
    private var reactionId = 0L
    private var lastTalkReward = 0L
    private var lastPurr = 0L

    init {
        viewModelScope.launch {
            val saved = repository.load()
            _state.update {
                it.copy(loaded = true, game = PetRules.advance(saved, System.currentTimeMillis()))
            }
            syncVoice()
        }
    }

    fun onResume(micGranted: Boolean) {
        resumed = true
        _state.update { it.copy(micGranted = micGranted) }
        ticker?.cancel()
        ticker = viewModelScope.launch {
            var ticks = 0
            while (isActive) {
                if (_state.value.loaded) {
                    updateGame(save = ticks % 15 == 14) { PetRules.advance(it, System.currentTimeMillis()) }
                    if (_state.value.game.sleeping && ticks % 4 == 0) playSfx(Sfx.SNORE)
                    val stats = _state.value.game.stats
                    if (!_state.value.game.sleeping && stats.energy < 30f && ticks % 20 == 10) {
                        react(ReactionType.YAWN)
                        playSfx(Sfx.YAWN)
                    }
                    ticks++
                }
                delay(1000)
            }
        }
        syncVoice()
    }

    fun onPause() {
        resumed = false
        ticker?.cancel()
        voice.stop()
        sfx.releaseAll()
        if (_state.value.loaded) {
            updateGame(save = true) { PetRules.advance(it, System.currentTimeMillis()) }
        }
    }

    override fun onCleared() {
        voice.stop()
        sfx.releaseAll()
    }

    // Touch

    fun onTap(zone: Zone) {
        if (!_state.value.loaded) return
        if (_state.value.game.sleeping) {
            if (zone != Zone.NONE) wake()
            return
        }
        when (zone) {
            Zone.HEAD -> pet()
            Zone.BELLY -> tickle()
            Zone.FACE -> {
                val sneeze = reactionId % 2 == 1L
                react(if (sneeze) ReactionType.SNEEZE else ReactionType.DIZZY)
                playSfx(if (sneeze) Sfx.SNEEZE else Sfx.SQUEAK)
                care(CareAction.POKE)
            }
            Zone.FEET_TAIL -> {
                react(ReactionType.HOP)
                playSfx(Sfx.GRUMBLE)
                care(CareAction.FEET)
            }
            Zone.NONE -> Unit
        }
    }

    /** Called repeatedly while a finger rubs Milo. */
    fun onRub(zone: Zone) {
        if (!_state.value.loaded || _state.value.game.sleeping) return
        when (zone) {
            Zone.HEAD, Zone.FACE -> pet()
            Zone.BELLY -> tickle()
            else -> Unit
        }
    }

    private fun pet() {
        val now = System.currentTimeMillis()
        if (now - lastPurr < 1200) return
        lastPurr = now
        react(ReactionType.PET)
        playSfx(Sfx.PURR)
        care(CareAction.PET)
    }

    private fun tickle() {
        val current = _state.value.reaction
        val now = System.currentTimeMillis()
        if (current?.type == ReactionType.TICKLE && now - lastPurr < 800) return
        lastPurr = now
        react(ReactionType.TICKLE)
        playSfx(Sfx.GIGGLE)
        care(CareAction.TICKLE)
    }

    // Care

    fun feed() = careWithShow(CareAction.FEED, ReactionType.FEED, Sfx.CRUNCH)
    fun drink() = careWithShow(CareAction.DRINK, ReactionType.DRINK, Sfx.SLURP)
    fun wash() = careWithShow(CareAction.WASH, ReactionType.WASH, Sfx.BUBBLES)

    fun toggleSleep() {
        if (!_state.value.loaded) return
        if (_state.value.game.sleeping) {
            wake()
        } else {
            updateGame(save = true) { it.copy(sleeping = true) }
            _state.update { it.copy(reaction = null) }
            syncVoice()
            playSfx(Sfx.SNORE)
        }
    }

    private fun wake() {
        updateGame(save = true) { it.copy(sleeping = false) }
        react(ReactionType.YAWN)
        syncVoice()
        playSfx(Sfx.YAWN)
    }

    private fun careWithShow(action: CareAction, reaction: ReactionType, sound: Sfx) {
        if (!_state.value.loaded || _state.value.game.sleeping) return
        react(reaction)
        playSfx(sound)
        care(action)
    }

    private fun care(action: CareAction) {
        val before = _state.value.game.coins
        updateGame(save = true) { PetRules.care(it, action) }
        // The coin chime only for the bigger rewards, so rubbing is not noisy.
        if (_state.value.game.coins - before >= 3) playSfx(Sfx.COIN)
    }

    private fun onTalked() {
        val now = System.currentTimeMillis()
        if (now - lastTalkReward < 10_000) return
        lastTalkReward = now
        updateGame(save = true) { PetRules.care(it, CareAction.TALK) }
    }

    // Voice

    fun onMicPermission(granted: Boolean) {
        _state.update { it.copy(micGranted = granted) }
        syncVoice()
    }

    fun onTalkPressed() {
        val s = _state.value
        if (!resumed || !s.loaded || !s.micGranted || s.game.sleeping) return
        sfx.releaseAll()
        voice.startPushToTalk()
    }

    fun onTalkReleased() = voice.releasePushToTalk()

    private fun syncVoice() {
        val s = _state.value
        val allowed = resumed && s.loaded && s.micGranted && !s.game.sleeping
        when {
            !allowed -> voice.stop()
            s.game.settings.listenMode == ListenMode.AMBIENT -> voice.startListening()
            else -> voice.stopListening()
        }
    }

    // Wardrobe and settings

    fun select(item: Accessory) = updateGame(save = true) { Shop.select(it, item) }
    fun select(theme: RoomTheme) = updateGame(save = true) { Shop.select(it, theme) }

    fun updateSettings(transform: (Settings) -> Settings) {
        updateGame(save = true) { it.copy(settings = transform(it.settings)) }
        if (!_state.value.game.settings.sfxEnabled) sfx.releaseAll()
        syncVoice()
    }

    fun resetProgress() {
        updateGame(save = true) { Shop.reset(it, System.currentTimeMillis()) }
        _state.update { it.copy(reaction = null) }
        syncVoice()
    }

    private fun react(type: ReactionType) {
        _state.update { it.copy(reaction = Reaction(type, ++reactionId)) }
    }

    private fun playSfx(sound: Sfx) {
        if (!resumed || !_state.value.game.settings.sfxEnabled) return
        val millis = sfx.play(sound)
        if (millis > 0) voice.deafen(millis + 250)
    }

    private fun updateGame(save: Boolean, transform: (GameState) -> GameState) {
        if (!_state.value.loaded) return
        _state.update { it.copy(game = transform(it.game)) }
        if (save) {
            val snapshot = _state.value.game
            viewModelScope.launch { repository.save(snapshot) }
        }
    }
}
