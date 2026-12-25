package com.talkingmilo.app.animation

enum class Zone { HEAD, FACE, BELLY, FEET_TAIL, NONE }

/** Milo is drawn on a fixed 400 x 600 stage that is scaled to fit the screen. */
object Stage {
    const val WIDTH = 400f
    const val HEIGHT = 600f

    data class Fit(val scale: Float, val dx: Float, val dy: Float) {
        fun toStageX(x: Float) = (x - dx) / scale
        fun toStageY(y: Float) = (y - dy) / scale
    }

    fun fit(width: Float, height: Float): Fit {
        val scale = minOf(width / WIDTH, height / HEIGHT).coerceAtLeast(0.001f)
        return Fit(scale, (width - WIDTH * scale) / 2f, (height - HEIGHT * scale) / 2f)
    }

    /** Takes stage coordinates. Checked front to back, matching the draw order. */
    fun zoneAt(x: Float, y: Float): Zone = when {
        inEllipse(x, y, 200f, 240f, 55f, 45f) -> Zone.FACE
        inEllipse(x, y, 200f, 200f, 120f, 110f) -> Zone.HEAD
        inEllipse(x, y, 150f, 500f, 45f, 32f) -> Zone.FEET_TAIL
        inEllipse(x, y, 250f, 500f, 45f, 32f) -> Zone.FEET_TAIL
        inEllipse(x, y, 200f, 400f, 75f, 90f) -> Zone.BELLY
        x in 285f..390f && y in 320f..500f -> Zone.FEET_TAIL
        else -> Zone.NONE
    }

    private fun inEllipse(x: Float, y: Float, cx: Float, cy: Float, rx: Float, ry: Float): Boolean {
        val nx = (x - cx) / rx
        val ny = (y - cy) / ry
        return nx * nx + ny * ny <= 1f
    }
}
