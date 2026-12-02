package com.itetsu.ma

import com.itetsu.ma.core.model.BreakKind
import com.itetsu.ma.core.model.EngineState
import com.itetsu.ma.core.model.MaSettings
import com.itetsu.ma.core.model.SessionState
import com.itetsu.ma.engine.SessionNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SessionNoticeTest {
    private val running = EngineState(session = SessionState.RUNNING, microRemainingSec = 292)
    private val settings = MaSettings()

    @Test fun countdownOnlyDisplaysWhileSessionIsRunningAndInteractive() {
        val live = SessionNotice.from(running, settings, interactive = true)
        assertEquals(BreakKind.MICRO, live.kind)
        assertEquals(292, live.remainingSec)
        val next = SessionNotice.from(running.copy(microRemainingSec = 291), settings, true)
        assertEquals(291, next.remainingSec)
        assertFalse(next == live)

        val idle = SessionNotice.from(running.copy(session = SessionState.PAUSED_IDLE), settings, true)
        assertNull(idle.remainingSec)
        assertFalse(idle.canPause)
        assertFalse(idle == live)

        val locked = SessionNotice.from(running, settings, false)
        assertNull(locked.remainingSec)
        assertFalse(locked == live)
    }

    @Test fun longBreakIsShownWhenMicroBreakIsDisabled() {
        val notice = SessionNotice.from(running, settings.copy(micro = settings.micro.copy(enabled = false)), true)
        assertEquals(BreakKind.LONG, notice.kind)
        assertEquals(running.longRemainingSec, notice.remainingSec)
    }
}
