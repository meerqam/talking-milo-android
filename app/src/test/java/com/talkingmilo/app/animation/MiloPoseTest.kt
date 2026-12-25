package com.talkingmilo.app.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MiloPoseTest {
    @Test fun lipSyncFollowsLevel() {
        val pose = poseAt(1f, null, 0f, sleeping = false, talking = 0.7f)
        assertEquals(Mouth.TALK, pose.mouth)
        assertEquals(0.7f, pose.mouthOpen, 0f)
    }

    @Test fun reactionsExpire() {
        val pose = poseAt(1f, ReactionType.PET, 5f, sleeping = false, talking = 0f)
        assertNull(pose.reaction)
        assertEquals(Mouth.SMILE, pose.mouth)
    }

    @Test fun sleepingOverridesReactions() {
        val pose = poseAt(1f, ReactionType.FEED, 0.5f, sleeping = true, talking = 0f)
        assertEquals(Eyes.ASLEEP, pose.eyes)
        assertNull(pose.reaction)
    }
}
