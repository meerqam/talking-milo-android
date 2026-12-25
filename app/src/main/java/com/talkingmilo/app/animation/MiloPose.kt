package com.talkingmilo.app.animation

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class Eyes { OPEN, BLINK, HAPPY, ASLEEP, DIZZY }
enum class Mouth { SMILE, TALK, YAWN, CHEW, SURPRISED }

/** Everything the renderer needs for one frame. */
data class MiloPose(
    val time: Float,
    val eyes: Eyes,
    val mouth: Mouth,
    /** 0..1 */
    val mouthOpen: Float,
    val breath: Float,
    val bodyLift: Float,
    val wiggle: Float,
    val headDip: Float,
    val earTwitch: Float,
    val tailSway: Float,
    val reaction: ReactionType?,
    /** 0..1 through the current reaction. */
    val progress: Float,
)

/** Pure mapping from time and state to a pose. */
fun poseAt(
    time: Float,
    reaction: ReactionType?,
    reactionAge: Float,
    sleeping: Boolean,
    talking: Float,
): MiloPose {
    val active = reaction?.takeIf { !sleeping && reactionAge >= 0f && reactionAge < it.seconds }
    val p = if (active == null) 0f else reactionAge / active.seconds
    fun arc(x: Float) = sin(PI.toFloat() * x)

    val eyes = when {
        sleeping -> Eyes.ASLEEP
        active == ReactionType.PET || active == ReactionType.TICKLE -> Eyes.HAPPY
        active == ReactionType.DIZZY -> Eyes.DIZZY
        active == ReactionType.SNEEZE || active == ReactionType.YAWN -> Eyes.BLINK
        time % 3.7f < 0.14f -> Eyes.BLINK
        else -> Eyes.OPEN
    }

    var mouth = Mouth.SMILE
    var open = 0f
    when {
        sleeping -> Unit
        talking > 0.03f -> {
            mouth = Mouth.TALK
            open = talking.coerceAtMost(1f)
        }
        active == ReactionType.YAWN -> {
            mouth = Mouth.YAWN
            open = arc(p)
        }
        active == ReactionType.FEED || active == ReactionType.DRINK -> {
            mouth = Mouth.CHEW
            open = abs(sin(reactionAge * 11f))
        }
        active == ReactionType.DIZZY || active == ReactionType.HOP ||
            active == ReactionType.SNEEZE -> {
            mouth = Mouth.SURPRISED
            open = 1f
        }
        active == ReactionType.TICKLE -> {
            mouth = Mouth.TALK
            open = 0.6f
        }
    }

    return MiloPose(
        time = time,
        eyes = eyes,
        mouth = mouth,
        mouthOpen = open,
        breath = sin(time * if (sleeping) 1.3f else 2.1f),
        bodyLift = when (active) {
            ReactionType.HOP -> arc(p) * 34f
            ReactionType.DIZZY -> abs(sin(p * PI.toFloat() * 2f)) * (1f - p) * 26f
            else -> 0f
        },
        wiggle = if (active == ReactionType.TICKLE) sin(reactionAge * 28f) * 5f * (1f - p) else 0f,
        headDip = when {
            sleeping -> 14f
            active == ReactionType.SNEEZE -> if (p < 0.5f) -8f * p * 2f else 20f * arc((p - 0.5f) * 2f)
            active == ReactionType.FEED || active == ReactionType.DRINK -> 14f * arc(p)
            else -> 0f
        },
        earTwitch = if (time % 5.3f < 0.3f) sin(time % 5.3f / 0.3f * PI.toFloat()) * 9f else 0f,
        tailSway = if (active == ReactionType.HOP) sin(reactionAge * 24f) * 34f
        else sin(time * if (sleeping) 0.7f else 1.6f) * 14f,
        reaction = active,
        progress = p,
    )
}
