package com.itetsu.ma.engine

import com.itetsu.ma.core.model.*
import com.itetsu.ma.core.time.MonotonicClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Mutations are serialized by the main-thread owner. */
class BreakEngine(
    private val clock: MonotonicClock,
    private val settings: () -> MaSettings,
    @Suppress("UNUSED_PARAMETER") scope: CoroutineScope,
    private val onBreakDue: (BreakKind, Boolean) -> Unit,
    private val onBreakEnded: (BreakOutcome, BreakKind) -> Unit,
    private val onStateChanged: (EngineState) -> Unit,
    private val onPreNotice: (BreakKind) -> Unit = {},
) {
    private val mutableState = MutableStateFlow(initialState())
    val state = mutableState.asStateFlow()
    private val returned = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val welcomeBack = returned.asSharedFlow()
    private var lastTick = clock.elapsedRealtime()
    var lastInputAt = lastTick
        private set

    fun recordInteraction() {
        lastInputAt = clock.elapsedRealtime()
    }
    private var fraction = 0L
    private var screenOffAt: Long? = null
    private var lockedRestRecorded = false
    private var idleRestRecorded = false
    private var pendingAt = lastTick
    private var lastReminder = lastTick

    private fun initialState() = EngineState(
        microRemainingSec = settings().micro.intervalSec,
        longRemainingSec = settings().long.intervalSec,
    )

    private fun update(value: EngineState) {
        if (value == state.value) return
        mutableState.value = value
        onStateChanged(value)
    }

    private fun rebase() {
        lastTick = clock.elapsedRealtime()
        fraction = 0
    }

    fun startSession() {
        if (state.value.session != SessionState.STOPPED) return
        rebase()
        recordInteraction()
        update(initialState().copy(session = SessionState.RUNNING))
    }

    fun pauseSession(): Boolean {
        val current = state.value
        if (current.currentBreak?.strict == true || current.session == SessionState.STOPPED) return false
        rebase()
        update(current.copy(session = SessionState.PAUSED_USER))
        return true
    }

    fun resumeSession() {
        val current = state.value
        if (current.session !in setOf(SessionState.PAUSED_USER, SessionState.PAUSED_IDLE)) return
        recordInteraction()
        rebase()
        update(current.copy(session = SessionState.RUNNING))
    }

    fun stopSession(): Boolean {
        if (state.value.currentBreak != null) return false
        rebase()
        update(initialState())
        return true
    }

    fun reset() {
        rebase()
        update(initialState())
    }

    fun resetCycles() {
        if (state.value.currentBreak == null) update(resetCycles(state.value))
    }

    private fun resetCycles(value: EngineState) = value.copy(
        microRemainingSec = settings().micro.intervalSec,
        longRemainingSec = settings().long.intervalSec,
        microNotified = false,
        longNotified = false,
    )

    fun settingsChanged(before: MaSettings, after: MaSettings) {
        var current = state.value
        if (before.micro.intervalSec != after.micro.intervalSec || before.micro.enabled != after.micro.enabled) {
            current = current.copy(microRemainingSec = after.micro.intervalSec, microNotified = false)
        }
        if (before.long.intervalSec != after.long.intervalSec || before.long.enabled != after.long.enabled) {
            current = current.copy(longRemainingSec = after.long.intervalSec, longNotified = false)
        }
        update(current)
    }

    fun requestBreak(kind: BreakKind) {
        if (state.value.currentBreak == null) openBreak(state.value, kind, manual = true)
    }

    fun requestDueBreak(kind: BreakKind) {
        val current = state.value
        if (current.currentBreak == null && settings().schedule(kind).enabled) openBreak(current, kind)
    }

    fun skipActiveBreak(): Boolean {
        val current = state.value.currentBreak ?: return false
        if (current.strict) return false
        end(BreakOutcome.SKIPPED, current)
        return true
    }

    fun onBreakPresented() {
        val current = state.value
        val queued = current.queuedBreak ?: return
        rebase()
        update(current.copy(
            activeBreak = queued.copy(startedAtElapsedMs = clock.elapsedRealtime()),
            queuedBreak = null,
            pendingBreak = null,
        ))
    }

    fun onBreakDismissedBySystem() {
        val current = state.value
        val active = current.activeBreak ?: return
        pendingAt = clock.elapsedRealtime()
        lastReminder = pendingAt
        update(current.copy(activeBreak = null, pendingBreak = active.kind, queuedBreak = active))
    }

    fun onScreenOff() {
        if (screenOffAt != null) return
        screenOffAt = clock.elapsedRealtime()
        lockedRestRecorded = false
        rebase()
    }

    fun onScreenOn() {
        if (screenOffAt == null) return
        checkLocked(clock.elapsedRealtime())
        screenOffAt = null
        recordInteraction()
        rebase()
        state.value.queuedBreak?.let {
            pendingAt = clock.elapsedRealtime()
            lastReminder = pendingAt
            onBreakDue(it.kind, it.strict)
        }
    }

    fun onIdleChanged(idle: Boolean, idleForSec: Int) {
        val current = state.value
        if (screenOffAt != null || current.currentBreak != null) return
        if (!idle) {
            idleRestRecorded = false
            if (current.session == SessionState.PAUSED_IDLE) {
                resumeSession()
                returned.tryEmit(Unit)
            }
        } else if (current.session in setOf(SessionState.RUNNING, SessionState.PAUSED_IDLE)) {
            if (current.session == SessionState.RUNNING) {
                rebase()
                update(current.copy(session = SessionState.PAUSED_IDLE))
            }
            if (idleForSec >= 300 && !idleRestRecorded) {
                idleRestRecorded = true
                naturalRest()
            }
        }
    }

    fun snapshot() = PersistedEngineState(state.value, clock.epochMillis(), clock.elapsedRealtime())

    fun restore(persisted: PersistedEngineState?) {
        recordInteraction()
        rebase()
        if (persisted == null) {
            update(initialState())
            return
        }
        var value = persisted.state
        if (clock.epochMillis() - persisted.savedAtEpochMs > 12 * 60 * 60_000L) {
            value = resetCycles(value).copy(activeBreak = null, queuedBreak = null, pendingBreak = null, manualBreak = false)
        }
        val active = value.currentBreak
        if (active != null) {
            value = value.copy(activeBreak = null, queuedBreak = active, pendingBreak = active.kind)
            lastReminder = lastTick
            pendingAt = lastTick
        }
        if (persisted.pausedByBoot) value = value.copy(session = SessionState.PAUSED_USER)
        update(value)
    }

    fun tick() {
        val now = clock.elapsedRealtime()
        val elapsed = (now - lastTick).coerceAtLeast(0)
        lastTick = now
        if (screenOffAt != null) {
            checkLocked(now)
            return
        }
        val current = state.value
        current.queuedBreak?.let { queued ->
            if (queued.strict && now - lastReminder >= NotificationSchedule.STRICT_REPEAT_MS) {
                lastReminder = now
                onBreakDue(queued.kind, true)
            } else if (!queued.strict && now - pendingAt >= NotificationSchedule.MISSED_MS) {
                end(BreakOutcome.MISSED, queued)
            }
            return
        }
        if (current.activeBreak == null && current.session != SessionState.RUNNING) return
        fraction += elapsed
        val seconds = (fraction / 1000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        fraction %= 1000
        if (seconds == 0) return
        current.activeBreak?.let { active ->
            val remaining = active.remainingSec - seconds
            if (remaining <= 0) end(BreakOutcome.COMPLETED, active)
            else update(current.copy(activeBreak = active.copy(remainingSec = remaining)))
            return
        }

        val config = settings()
        var next = current.copy(
            microRemainingSec = if (config.micro.enabled) (current.microRemainingSec - seconds).coerceAtLeast(0) else current.microRemainingSec,
            longRemainingSec = if (config.long.enabled) (current.longRemainingSec - seconds).coerceAtLeast(0) else current.longRemainingSec,
            activeAccumSec = (current.activeAccumSec.toLong() + seconds).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        )
        if (config.preNotice) {
            if (config.micro.enabled && !current.microNotified && NotificationSchedule.crossed(
                    BreakKind.MICRO, current.microRemainingSec, next.microRemainingSec,
                )
            ) {
                next = next.copy(microNotified = true)
                onPreNotice(BreakKind.MICRO)
            }
            if (config.long.enabled && !current.longNotified && NotificationSchedule.crossed(
                    BreakKind.LONG, current.longRemainingSec, next.longRemainingSec,
                )
            ) {
                next = next.copy(longNotified = true)
                onPreNotice(BreakKind.LONG)
            }
        }

        when {
            config.long.enabled && next.longRemainingSec == 0 -> {
                if (next.microRemainingSec <= 60) {
                    next = next.copy(microRemainingSec = config.micro.intervalSec, microNotified = false)
                }
                openBreak(next, BreakKind.LONG)
            }
            config.micro.enabled && next.microRemainingSec == 0 -> openBreak(next, BreakKind.MICRO)
            else -> update(next)
        }
    }

    private fun openBreak(current: EngineState, kind: BreakKind, manual: Boolean = false) {
        val plan = settings().schedule(kind)
        rebase()
        pendingAt = lastTick
        lastReminder = lastTick
        val queued = ActiveBreak(kind, plan.durationSec, plan.durationSec, plan.strict, lastTick)
        update(current.copy(pendingBreak = kind, queuedBreak = queued, manualBreak = manual))
        if (screenOffAt == null) onBreakDue(kind, plan.strict)
    }

    private fun checkLocked(now: Long) {
        val lockedFor = now - (screenOffAt ?: return)
        val current = state.value
        val active = current.activeBreak
        if (active != null && lockedFor >= 30_000) {
            lockedRestRecorded = true
            end(BreakOutcome.COMPLETED_AUTO, active)
        } else if (current.currentBreak == null && current.session in setOf(SessionState.RUNNING, SessionState.PAUSED_IDLE) &&
            lockedFor >= 180_000 && !lockedRestRecorded
        ) {
            lockedRestRecorded = true
            naturalRest()
        }
    }

    private fun naturalRest() {
        onBreakEnded(BreakOutcome.RESTED, BreakKind.LONG)
        update(resetCycles(state.value).copy(lastRestAt = clock.epochMillis()))
    }

    private fun end(outcome: BreakOutcome, active: ActiveBreak) {
        val current = state.value
        onBreakEnded(outcome, active.kind)
        val cleared = current.copy(
            pendingBreak = null, activeBreak = null, queuedBreak = null, manualBreak = false,
            lastRestAt = if (outcome in setOf(BreakOutcome.COMPLETED, BreakOutcome.COMPLETED_AUTO)) clock.epochMillis() else current.lastRestAt,
        )
        val next = when {
            current.manualBreak -> cleared
            active.kind == BreakKind.LONG -> resetCycles(cleared)
            else -> cleared.copy(microRemainingSec = settings().micro.intervalSec, microNotified = false)
        }
        rebase()
        update(next)
    }
}
