package com.itetsu.ma

import com.itetsu.ma.engine.IdleClassifier
import com.itetsu.ma.engine.IdleStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class IdleClassifierTest {
    private fun classify(screen: Boolean = true, locked: Boolean = false, permission: Boolean = true,
        media: Boolean = false, content: Boolean = false, idleForSec: Int = 60,
    ) = IdleClassifier.classify(screen, locked, permission, media, content, idleForSec, 60)

    @Test fun screenOffOrLocked() {
        assertEquals(IdleStatus.SCREEN_OFF, classify(screen = false))
        assertEquals(IdleStatus.SCREEN_OFF, classify(locked = true))
    }
    @Test fun playbackAndContentExempt() {
        assertEquals(IdleStatus.ACTIVE, classify(media = true))
        assertEquals(IdleStatus.ACTIVE, classify(content = true))
    }
    @Test fun unattendedBackgroundVideoKeepsCountingByDefault() {
        assertEquals(IdleStatus.ACTIVE, IdleClassifier.classify(
            true, false, true, false, false, 300, 60, inMa = false,
        ))
        assertEquals(IdleStatus.IDLE, IdleClassifier.classify(
            true, false, true, false, false, 300, 60, inMa = false, pauseInOtherApps = true,
        ))
    }

    @Test fun permissionAndThreshold() {
        assertEquals(IdleStatus.UNAVAILABLE, classify(permission = false))
        assertEquals(IdleStatus.ACTIVE, classify(idleForSec = 59))
        assertEquals(IdleStatus.IDLE, classify())
    }
}
