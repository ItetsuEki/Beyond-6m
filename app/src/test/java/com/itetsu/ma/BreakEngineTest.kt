package com.itetsu.ma

import com.itetsu.ma.core.model.*
import com.itetsu.ma.core.time.MonotonicClock
import com.itetsu.ma.engine.BreakEngine
import com.itetsu.ma.engine.IdleClassifier
import com.itetsu.ma.engine.IdleStatus
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.Assert.*
import org.junit.Test

class BreakEngineTest {
    private class FakeClock : MonotonicClock {
        var elapsed = 0L
        var epoch = 0L
        override fun elapsedRealtime() = elapsed
        override fun epochMillis() = epoch
    }

    private val clock = FakeClock()
    private var settings = MaSettings()
    private val due = mutableListOf<BreakKind>()
    private val ended = mutableListOf<Pair<BreakOutcome, BreakKind>>()
    private val warnings = mutableListOf<BreakKind>()
    private var changed = EngineState()
    private val engine = BreakEngine(clock, { settings }, CoroutineScope(EmptyCoroutineContext),
        { kind, _ -> due.add(kind) }, { outcome, kind -> ended.add(outcome to kind) }, { changed = it },
        { warnings.add(it) })

    private fun advance(seconds: Int) = repeat(seconds) {
        clock.elapsed += 1000
        clock.epoch += 1000
        engine.tick()
    }

    private fun atLongBreak() {
        engine.startSession()
        repeat(2) { advance(600); assertTrue(engine.skipActiveBreak()) }
        due.clear()
        advance(600)
    }

    @Test fun defaultMicroBreak() {
        engine.startSession()
        advance(599)
        assertTrue(due.isEmpty())
        advance(1)
        assertEquals(listOf(BreakKind.MICRO), due)
        assertEquals(engine.state.value, changed)
    }

    @Test fun oneMinutePlanTriggersAtSixtySeconds() {
        settings = SettingsValidator.validate(settings.copy(micro = settings.micro.copy(intervalSec = 60)))
        engine.startSession()
        advance(59)
        assertTrue(due.isEmpty())
        advance(1)
        assertEquals(listOf(BreakKind.MICRO), due)
        assertEquals(20, engine.state.value.currentBreak?.durationSec)
    }

    @Test fun aDelayedServiceTickQueuesAnOverdueBreakOnlyOnce() {
        settings = settings.copy(micro = settings.micro.copy(intervalSec = 60, durationSec = 10))
        engine.startSession()
        advance(18)
        clock.elapsed += 50_000
        clock.epoch += 50_000
        engine.tick()
        engine.tick()

        assertEquals(listOf(BreakKind.MICRO), due)
        assertEquals(10, engine.state.value.queuedBreak?.remainingSec)
        assertTrue(ended.isEmpty())
    }

    @Test fun dueBreakWaitsForPresentationAndKeepsItsReminderToken() {
        settings = settings.copy(micro = settings.micro.copy(intervalSec = 60, durationSec = 10))
        engine.startSession()
        advance(60)
        val pending = requireNotNull(engine.state.value.queuedBreak)
        advance(15)
        assertEquals(pending, engine.state.value.queuedBreak)
        assertTrue(ended.isEmpty())

        engine.onBreakPresented()
        val active = requireNotNull(engine.state.value.activeBreak)
        assertEquals(10, active.remainingSec)
        assertEquals(pending.reminderToken, active.reminderToken)
        assertTrue(active.startedAtElapsedMs > pending.startedAtElapsedMs)
    }

    @Test fun longWinsCollision() {
        atLongBreak()
        assertEquals(listOf(BreakKind.LONG), due)
        assertEquals(600, engine.state.value.microRemainingSec)
    }

    @Test fun skipResetsOnlyMicro() {
        engine.startSession()
        advance(600)
        engine.onBreakPresented()
        assertTrue(engine.skipActiveBreak())
        assertEquals(listOf(BreakOutcome.SKIPPED to BreakKind.MICRO), ended)
        assertEquals(600, engine.state.value.microRemainingSec)
        assertEquals(1200, engine.state.value.longRemainingSec)
    }

    @Test fun strictCannotSkip() {
        settings = settings.copy(micro = settings.micro.copy(strict = true))
        engine.startSession()
        advance(600)
        engine.onBreakPresented()
        assertFalse(engine.skipActiveBreak())
        assertNotNull(engine.state.value.activeBreak)
    }

    @Test fun lockedBreakAutoCompletes() {
        engine.startSession()
        advance(600)
        engine.onBreakPresented()
        engine.onScreenOff()
        advance(31)
        assertEquals(listOf(BreakOutcome.COMPLETED_AUTO to BreakKind.MICRO), ended)
    }

    @Test fun idleRestAt300OnlyOnce() {
        engine.startSession()
        advance(123)
        engine.onIdleChanged(true, 299)
        assertEquals(SessionState.PAUSED_IDLE, engine.state.value.session)
        assertTrue(ended.isEmpty())
        engine.onIdleChanged(true, 300)
        engine.onIdleChanged(true, 301)
        assertEquals(listOf(BreakOutcome.RESTED to BreakKind.LONG), ended)
        assertEquals(600, engine.state.value.microRemainingSec)
        assertEquals(1800, engine.state.value.longRemainingSec)
    }

    @Test fun continuingSessionOverridesStaleInteractionSample() {
        engine.startSession()
        advance(75)
        engine.onIdleChanged(true, 75)
        engine.resumeSession()

        val seconds = IdleClassifier.secondsSinceActivity(clock.elapsed - engine.lastInputAt, 75_000)
        val idle = IdleClassifier.classify(true, false, true, false, false, seconds, 60,
            inMa = false, pauseInOtherApps = true)
        engine.onIdleChanged(idle == IdleStatus.IDLE, seconds)
        advance(5)

        assertEquals(SessionState.RUNNING, engine.state.value.session)
        assertEquals(520, engine.state.value.microRemainingSec)
    }

    @Test fun backgroundVideoReachesScheduledBreak() {
        settings = settings.copy(micro = settings.micro.copy(intervalSec = 300, durationSec = 10))
        engine.startSession()
        repeat(300) {
            val idle = IdleClassifier.classify(true, false, true, false, false, it, 60, inMa = false)
            engine.onIdleChanged(idle == IdleStatus.IDLE, it)
            advance(1)
        }
        assertEquals(listOf(BreakKind.MICRO), due)
    }

    @Test fun userPauseFreezes() {
        engine.startSession()
        advance(19)
        assertTrue(engine.pauseSession())
        advance(121)
        assertEquals(581, engine.state.value.microRemainingSec)
    }

    @Test fun strictBlocksPauseAndRestBlocksStop() {
        settings = settings.copy(micro = settings.micro.copy(strict = true))
        engine.startSession()
        advance(600)
        engine.onBreakPresented()
        assertFalse(engine.pauseSession())
        assertFalse(engine.stopSession())
    }

    @Test fun restoresSavedRemaining() {
        engine.startSession()
        advance(100)
        val saved = engine.snapshot()
        clock.epoch += 3_600_000
        engine.restore(saved)
        assertEquals(500, engine.state.value.microRemainingSec)
    }

    @Test fun resetsOvernight() {
        engine.startSession()
        advance(100)
        val saved = engine.snapshot()
        clock.epoch += 13 * 3_600_000
        engine.restore(saved)
        assertEquals(600, engine.state.value.microRemainingSec)
    }

    @Test fun preNoticeCrossesOnlyOnce() {
        engine.startSession()
        advance(589)
        assertTrue(warnings.isEmpty())
        advance(10)
        assertEquals(listOf(BreakKind.MICRO), warnings)
    }

    @Test fun longCompletionResetsBoth() {
        atLongBreak()
        engine.onBreakPresented()
        advance(300)
        assertEquals(listOf(BreakOutcome.COMPLETED to BreakKind.LONG), ended.takeLast(1))
        assertEquals(600, engine.state.value.microRemainingSec)
        assertEquals(1800, engine.state.value.longRemainingSec)
    }

    @Test fun strictReminderRepeatsWithoutMissing() {
        settings = settings.copy(micro = settings.micro.copy(strict = true))
        engine.startSession()
        advance(900)
        assertEquals(6, due.size)
        assertTrue(ended.isEmpty())
    }
}
