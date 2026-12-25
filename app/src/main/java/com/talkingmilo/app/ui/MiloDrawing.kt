package com.talkingmilo.app.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.talkingmilo.app.animation.Eyes
import com.talkingmilo.app.animation.MiloPose
import com.talkingmilo.app.animation.Mouth
import com.talkingmilo.app.animation.ReactionType
import com.talkingmilo.app.animation.Stage
import com.talkingmilo.app.domain.Accessory
import com.talkingmilo.app.domain.RoomTheme
import kotlin.math.cos
import kotlin.math.sin

private val Fur = Color(0xFFF29A4A)
private val FurDark = Color(0xFFD2762B)
private val Cream = Color(0xFFFFF3E0)
private val Ink = Color(0xFF33261F)
private val Pink = Color(0xFFE8697D)

// Drawing helpers. All coordinates are on the 400 x 600 stage.

private fun DrawScope.oval(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))

private fun DrawScope.shape(color: Color, vararg points: Float) {
    val path = Path().apply {
        moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
        close()
    }
    drawPath(path, color)
}

/** A quadratic curve. */
private fun DrawScope.curve(
    color: Color,
    width: Float,
    x0: Float, y0: Float,
    cx: Float, cy: Float,
    x1: Float, y1: Float,
) {
    val path = Path().apply {
        moveTo(x0, y0)
        quadraticTo(cx, cy, x1, y1)
    }
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round))
}

fun DrawScope.drawRoom(theme: RoomTheme, fit: Stage.Fit) {
    val (top, bottom, floor, rug) = when (theme) {
        RoomTheme.SUNNY -> listOf(Color(0xFFFFE8B0), Color(0xFFFFD58A), Color(0xFFC98B55), Color(0xFFE8697D))
        RoomTheme.MINT -> listOf(Color(0xFFD9F5E8), Color(0xFFAEE3CD), Color(0xFF9C7A5B), Color(0xFF4FA98A))
        RoomTheme.TWILIGHT -> listOf(Color(0xFF45407A), Color(0xFF7B6AAE), Color(0xFF5B4257), Color(0xFFE0A95C))
    }
    val floorY = fit.dy + 470f * fit.scale
    drawRect(Brush.verticalGradient(listOf(top, bottom), endY = floorY))
    drawRect(floor, Offset(0f, floorY), Size(size.width, size.height - floorY))

    // Window
    val s = fit.scale
    val origin = Offset(fit.dx + 20f * s, fit.dy + 30f * s)
    val pane = Size(90f * s, 100f * s)
    val sky = if (theme == RoomTheme.TWILIGHT) Color(0xFF1D1B45) else Color(0xFFA9DCF5)
    drawRoundRect(sky, origin, pane, CornerRadius(12f * s))
    drawCircle(Color(0xFFFFF4B8), 14f * s, origin + Offset(62f * s, 28f * s))
    drawRoundRect(Color.White, origin, pane, CornerRadius(12f * s), style = Stroke(6f * s))
    drawLine(Color.White, origin + Offset(45f * s, 0f), origin + Offset(45f * s, 100f * s), 4f * s)
    drawLine(Color.White, origin + Offset(0f, 50f * s), origin + Offset(90f * s, 50f * s), 4f * s)

    drawOval(rug, Offset(fit.dx + 60f * s, fit.dy + 480f * s), Size(280f * s, 66f * s))
}

fun DrawScope.drawMilo(pose: MiloPose, look: Offset?, equipped: Set<Accessory>) {
    translate(top = -pose.bodyLift) {
        rotate(pose.wiggle, Offset(200f, 500f)) {
            drawTail(pose.tailSway)
            drawBody(pose.breath)
            translate(top = pose.headDip - pose.breath * 2f) {
                if (Accessory.BOW_TIE in equipped) drawBowTie()
                drawHead(pose, look)
                if (Accessory.SUNGLASSES in equipped) drawSunglasses()
                if (Accessory.PARTY_HAT in equipped) drawPartyHat()
                if (Accessory.WIZARD_HAT in equipped) drawWizardHat()
            }
        }
    }
}

private fun DrawScope.drawTail(sway: Float) {
    val tail = Path().apply {
        moveTo(255f, 468f)
        cubicTo(360f, 490f, 385f + sway, 420f, 345f + sway, 345f)
    }
    drawPath(tail, FurDark, style = Stroke(30f, cap = StrokeCap.Round))
    drawCircle(Cream, 15f, Offset(345f + sway, 345f))
}

private fun DrawScope.drawBody(breath: Float) {
    val swell = breath * 3f
    oval(Fur, 200f, 400f, 92f + swell, 105f)
    oval(Cream, 200f, 415f, 56f + swell, 70f + swell)
    // Front paws resting on the belly
    for (x in floatArrayOf(122f, 278f)) {
        oval(Fur, x, 385f, 23f, 44f)
        oval(Cream, x, 420f, 21f, 17f)
    }
    // Feet
    for (x in floatArrayOf(150f, 250f)) {
        oval(FurDark, x, 500f, 43f, 27f)
        oval(Cream, x, 507f, 30f, 16f)
        for (dx in floatArrayOf(-11f, 0f, 11f)) drawCircle(Pink, 4f, Offset(x + dx, 508f))
    }
}

private fun DrawScope.drawHead(pose: MiloPose, look: Offset?) {
    for (side in floatArrayOf(-1f, 1f)) {
        val twitch = if (side > 0) pose.earTwitch else pose.earTwitch * 0.3f
        rotate(side * twitch, Offset(200f + side * 75f, 130f)) {
            shape(Fur, 200f + side * 112f, 165f, 200f + side * 105f, 55f, 200f + side * 30f, 105f)
            shape(Pink, 200f + side * 98f, 140f, 200f + side * 96f, 78f, 200f + side * 52f, 112f)
        }
    }
    oval(Fur, 200f, 195f, 120f, 105f)
    // Forehead stripes
    curve(FurDark, 9f, 200f, 94f, 200f, 108f, 200f, 128f)
    curve(FurDark, 8f, 172f, 98f, 175f, 108f, 180f, 122f)
    curve(FurDark, 8f, 228f, 98f, 225f, 108f, 220f, 122f)
    oval(Cream, 200f, 250f, 72f, 46f)

    drawEye(155f, 188f, pose, look)
    drawEye(245f, 188f, pose, look)
    shape(Pink, 188f, 228f, 212f, 228f, 200f, 240f)

    for (side in floatArrayOf(-1f, 1f)) {
        for (i in -1..1) {
            drawLine(
                Ink,
                Offset(200f + side * 55f, 245f + i * 9f),
                Offset(200f + side * 135f, 240f + i * 22f),
                2.5f,
                StrokeCap.Round,
            )
        }
    }
    drawMouth(pose)
}

private fun DrawScope.drawEye(x: Float, y: Float, pose: MiloPose, look: Offset?) {
    when (pose.eyes) {
        Eyes.BLINK -> drawLine(Ink, Offset(x - 22f, y), Offset(x + 22f, y), 6f, StrokeCap.Round)
        Eyes.HAPPY -> curve(Ink, 7f, x - 22f, y + 8f, x, y - 22f, x + 22f, y + 8f)
        Eyes.ASLEEP -> curve(Ink, 6f, x - 22f, y, x, y + 18f, x + 22f, y)
        Eyes.DIZZY -> {
            oval(Color.White, x, y, 27f, 30f)
            rotate(pose.time * 500f, Offset(x, y)) {
                for (i in 1..3) {
                    drawArc(
                        Ink, i * 100f, 270f, false,
                        Offset(x - i * 7f, y - i * 7f), Size(i * 14f, i * 14f),
                        style = Stroke(3.5f),
                    )
                }
            }
        }
        Eyes.OPEN -> {
            oval(Color.White, x, y, 27f, 30f)
            // Pupils follow the finger, or wander gently when there is none.
            val target = look ?: Offset(x + sin(pose.time * 0.6f) * 40f, y + 20f)
            val delta = target - Offset(x, y)
            val distance = delta.getDistance().coerceAtLeast(1f)
            val centre = Offset(x, y) + delta / distance * minOf(distance / 8f, 11f)
            drawCircle(Color(0xFF4C8C4A), 17f, centre)
            drawCircle(Ink, 11f, centre)
            drawCircle(Color.White, 4.5f, centre + Offset(-5f, -6f))
        }
    }
}

private fun DrawScope.drawMouth(pose: MiloPose) {
    val open = pose.mouthOpen
    when (pose.mouth) {
        Mouth.SMILE -> {
            curve(Ink, 4f, 200f, 240f, 196f, 266f, 172f, 256f)
            curve(Ink, 4f, 200f, 240f, 204f, 266f, 228f, 256f)
        }
        Mouth.SURPRISED -> oval(Ink, 200f, 263f, 13f, 16f)
        Mouth.TALK, Mouth.CHEW, Mouth.YAWN -> {
            val width = if (pose.mouth == Mouth.YAWN) 30f else 26f
            val height = 5f + open * if (pose.mouth == Mouth.YAWN) 30f else 22f
            oval(Ink, 200f, 248f + height, width, height)
            if (height > 12f) oval(Pink, 200f, 248f + height * 1.55f, width * 0.6f, height * 0.4f)
        }
    }
}

private fun DrawScope.drawBowTie() {
    shape(Color(0xFF2F6FD0), 200f, 312f, 150f, 290f, 150f, 336f)
    shape(Color(0xFF2F6FD0), 200f, 312f, 250f, 290f, 250f, 336f)
    drawCircle(Color(0xFF1F4E99), 13f, Offset(200f, 312f))
}

private fun DrawScope.drawSunglasses() {
    for (x in floatArrayOf(155f, 245f)) {
        drawRoundRect(Color(0xEE1B1B22), Offset(x - 35f, 164f), Size(70f, 46f), CornerRadius(18f))
        drawLine(Color(0x99FFFFFF), Offset(x - 20f, 176f), Offset(x - 6f, 172f), 5f, StrokeCap.Round)
    }
    drawLine(Ink, Offset(188f, 178f), Offset(212f, 178f), 6f)
}

private fun DrawScope.drawPartyHat() {
    shape(Color(0xFF8E5BD0), 150f, 112f, 250f, 112f, 200f, 8f)
    shape(Color(0xFFFFD447), 167f, 76f, 233f, 76f, 222f, 54f, 178f, 54f)
    drawCircle(Pink, 13f, Offset(200f, 10f))
}

private fun DrawScope.drawWizardHat() {
    shape(Color(0xFF2E2A72), 135f, 110f, 265f, 110f, 228f, 5f, 190f, 40f)
    oval(Color(0xFF242060), 200f, 110f, 100f, 17f)
    for ((x, y) in listOf(182f to 82f, 221f to 60f, 232f to 90f)) {
        shape(Color(0xFFFFD447), x, y - 9f, x + 3f, y - 3f, x + 9f, y, x + 3f, y + 3f, x, y + 9f, x - 3f, y + 3f, x - 9f, y, x - 3f, y - 3f)
    }
}

/** Props and particles for the current reaction. */
fun DrawScope.drawEffects(pose: MiloPose) {
    val p = pose.progress
    when (pose.reaction) {
        ReactionType.PET -> for (i in 0 until 5) {
            val t = (p * 1.6f + i * 0.2f) % 1f
            drawHeart(Offset(100f + i * 50f, 150f - t * 100f), 12f, Pink.copy(alpha = 1f - t))
        }
        ReactionType.WASH -> for (i in 0 until 22) {
            val t = (p * 1.4f + i * 0.137f) % 1f
            val x = 95f + (i * 67) % 210 + sin(t * 8f + i) * 9f
            val y = 470f - t * 360f
            val radius = 9f + (i % 4) * 5f
            drawCircle(Color(0x88CDEBFF), radius, Offset(x, y))
            drawCircle(Color.White, radius, Offset(x, y), style = Stroke(2f))
        }
        ReactionType.FEED -> {
            // The fish shrinks as it is eaten; crumbs fall.
            val s = 1f - p * 0.85f
            oval(Color(0xFF6FA8DC), 200f, 305f, 46f * s, 22f * s)
            shape(Color(0xFF4D82B8), 200f + 40f * s, 305f, 200f + 72f * s, 305f - 22f * s, 200f + 72f * s, 305f + 22f * s)
            drawCircle(Ink, 4f * s, Offset(200f - 24f * s, 300f))
            for (i in 0 until 8) {
                val t = (p * 3f + i * 0.125f) % 1f
                drawCircle(Color(0xFFB5793A), 4f, Offset(170f + i * 9f, 290f + t * t * 130f))
            }
        }
        ReactionType.DRINK -> {
            val milk = 1f - p
            drawArc(Color(0xFFE05A5A), 0f, 180f, true, Offset(140f, 290f), Size(120f, 80f))
            oval(Color(0xFFB83F3F), 200f, 330f, 60f, 12f)
            oval(Color.White, 200f, 330f, 52f * milk, 9f * milk)
        }
        ReactionType.DIZZY -> for (i in 0 until 3) {
            val angle = pose.time * 6f + i * 2.1f
            drawCircle(Color(0xFFFFD447), 8f, Offset(200f + cos(angle) * 90f, 75f + sin(angle) * 18f))
        }
        ReactionType.SNEEZE -> if (p > 0.5f) {
            for (i in 0 until 10) {
                val spread = (p - 0.5f) * 2f
                drawCircle(
                    Color(0xAAE6F6FF), 6f,
                    Offset(200f + (i - 4.5f) * 26f * spread, 265f + 60f * spread + (i % 3) * 12f),
                )
            }
        }
        else -> Unit
    }
}

private fun DrawScope.drawHeart(centre: Offset, size: Float, color: Color) {
    val path = Path().apply {
        moveTo(centre.x, centre.y + size)
        cubicTo(centre.x - size * 2, centre.y - size * 0.2f, centre.x - size * 0.6f, centre.y - size * 1.5f, centre.x, centre.y - size * 0.4f)
        cubicTo(centre.x + size * 0.6f, centre.y - size * 1.5f, centre.x + size * 2, centre.y - size * 0.2f, centre.x, centre.y + size)
        close()
    }
    drawPath(path, color)
}

fun DrawScope.drawNight() = drawRect(Color(0x99060825))

fun DrawScope.drawSnores(time: Float) {
    for (i in 0 until 3) {
        val t = (time * 0.35f + i / 3f) % 1f
        val x = 285f + t * 60f
        val y = 130f - t * 100f
        val s = 8f + t * 16f
        val z = Path().apply {
            moveTo(x, y)
            lineTo(x + s, y)
            lineTo(x, y + s)
            lineTo(x + s, y + s)
        }
        drawPath(z, Color.White.copy(alpha = 1f - t), style = Stroke(4f, cap = StrokeCap.Round))
    }
}
