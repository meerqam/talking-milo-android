package com.talkingmilo.app.animation

import org.junit.Assert.assertEquals
import org.junit.Test

class HitZonesTest {
    @Test fun mapsBodyParts() {
        assertEquals(Zone.FACE, Stage.zoneAt(200f, 245f))
        assertEquals(Zone.HEAD, Stage.zoneAt(200f, 120f))
        assertEquals(Zone.BELLY, Stage.zoneAt(200f, 400f))
        assertEquals(Zone.FEET_TAIL, Stage.zoneAt(150f, 500f))
        assertEquals(Zone.FEET_TAIL, Stage.zoneAt(340f, 400f))
        assertEquals(Zone.NONE, Stage.zoneAt(10f, 10f))
    }

    @Test fun fitCentersTheStage() {
        val fit = Stage.fit(1000f, 1200f)
        assertEquals(2f, fit.scale, 0f)
        assertEquals(200f, fit.toStageX(500f), 0f)
        assertEquals(300f, fit.toStageY(600f), 0f)
    }
}
