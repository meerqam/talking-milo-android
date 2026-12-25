package com.talkingmilo.app.animation

enum class ReactionType(val seconds: Float) {
    PET(1.5f),
    TICKLE(1.2f),
    DIZZY(1.4f),
    SNEEZE(0.9f),
    HOP(0.8f),
    FEED(2.2f),
    DRINK(2.2f),
    WASH(2.5f),
    YAWN(1.6f),
}

/** [id] changes on every trigger so that a repeated reaction restarts. */
data class Reaction(val type: ReactionType, val id: Long)
