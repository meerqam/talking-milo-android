package com.talkingmilo.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.talkingmilo.app.animation.Reaction
import com.talkingmilo.app.animation.Stage
import com.talkingmilo.app.animation.Zone
import com.talkingmilo.app.animation.poseAt
import com.talkingmilo.app.domain.GameState

/** The room and Milo: runs the frame clock, handles touch, and draws. */
@Composable
fun MiloStage(
    game: GameState,
    reaction: Reaction?,
    mouth: State<Float>,
    onTap: (Zone) -> Unit,
    onRub: (Zone) -> Unit,
    modifier: Modifier = Modifier,
) {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { time.floatValue = ((it - start) / 1_000_000L % 3_600_000L) / 1000f }
        }
    }
    val reactionStart = remember(reaction?.id) { Snapshot.withoutReadObservation { time.floatValue } }
    var look by remember { mutableStateOf<Offset?>(null) }

    val view = LocalView.current
    val tap by rememberUpdatedState(onTap)
    val rub by rememberUpdatedState(onRub)

    Canvas(
        modifier
            .semantics { contentDescription = "Milo the cat. Tap or rub him." }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val fit = Stage.fit(size.width.toFloat(), size.height.toFloat())
                    fun stagePoint(p: Offset) = Offset(fit.toStageX(p.x), fit.toStageY(p.y))

                    var last = stagePoint(down.position)
                    look = last
                    var rubbing = false
                    var travel = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!rubbing) {
                                val zone = Stage.zoneAt(last.x, last.y)
                                if (zone != Zone.NONE) {
                                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                }
                                tap(zone)
                            }
                            break
                        }
                        val point = stagePoint(change.position)
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            rubbing = true
                        }
                        travel += (point - last).getDistance()
                        last = point
                        look = point
                        if (rubbing && travel > 60f) {
                            travel = 0f
                            val zone = Stage.zoneAt(point.x, point.y)
                            if (zone != Zone.NONE) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                rub(zone)
                            }
                        }
                        change.consume()
                    }
                    look = null
                }
            },
    ) {
        val now = time.floatValue
        val pose = poseAt(
            time = now,
            reaction = reaction?.type,
            reactionAge = now - reactionStart,
            sleeping = game.sleeping,
            talking = mouth.value,
        )
        val fit = Stage.fit(size.width, size.height)
        drawRoom(game.theme, fit)
        withTransform({
            translate(fit.dx, fit.dy)
            scale(fit.scale, fit.scale, Offset.Zero)
        }) {
            drawMilo(pose, look, game.equipped)
            drawEffects(pose)
        }
        if (game.sleeping) {
            drawNight()
            withTransform({
                translate(fit.dx, fit.dy)
                scale(fit.scale, fit.scale, Offset.Zero)
            }) {
                drawSnores(now)
            }
        }
    }
}
