package com.itetsu.ma.data

import android.content.Context
import java.util.UUID
import com.itetsu.ma.engine.NotificationFactory
import com.itetsu.ma.engine.SetupVerificationStatus
import com.itetsu.ma.i18n.LocaleController
import com.itetsu.ma.core.model.*
import com.itetsu.ma.core.time.AndroidClock
import com.itetsu.ma.engine.BreakEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

data class BackgroundStatus(
    val longestTickGapMs: Long = 0,
    val alarmDeliveries: Int = 0,
    val lastAlarmDelayMs: Long? = null,
    val overlayAttached: Boolean? = null,
    val reminderPosted: Boolean? = null,
)

class AppContainer(context: Context) {
    private val background = MutableStateFlow(BackgroundStatus())
    val backgroundStatus = background.asStateFlow()

    fun recordBackgroundTickGap(gapMs: Long) {
        background.update { it.copy(longestTickGapMs = maxOf(it.longestTickGapMs, gapMs)) }
    }

    fun recordAlarmDelivery(delayMs: Long?) {
        background.update { it.copy(alarmDeliveries = it.alarmDeliveries + 1, lastAlarmDelayMs = delayMs) }
    }

    fun recordBackgroundReminder(attached: Boolean, posted: Boolean) {
        background.update { it.copy(overlayAttached = attached, reminderPosted = posted) }
    }

    val jobs = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val exercises = ExerciseRepository(context)
    val stats = StatsStore(context)
    val sound by lazy { SoundPlayer(context) }
    val settingsStore = SettingsStore(context)
    val stateStore = EngineStateStore(context)
    private val mutableSettings = MutableStateFlow(MaSettings())
    val settings = mutableSettings.asStateFlow()
    private val mutableReady = MutableStateFlow(false)
    val ready = mutableReady.asStateFlow()
    private val mutableBootPause = MutableStateFlow(false)
    val bootPause = mutableBootPause.asStateFlow()
    private val previews = MutableSharedFlow<BreakKind>(extraBufferCapacity = 1)
    val previewEvents = previews.asSharedFlow()

    private val snapshots = Channel<PersistedEngineState>(Channel.CONFLATED)
    private val statsWork = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private var lastState = EngineState()
    val setupVerification = MutableStateFlow(SetupVerificationStatus.NOT_STARTED)
    var mainActivityVisible = false
    var mainWindowFocused = false
    var breakAlarm: (() -> Unit)? = null
    var breakActivityFocused: (() -> Unit)? = null
    var breakHidden: (() -> Unit)? = null
    var breakDue: ((BreakKind, Boolean) -> Unit)? = null
    var breakEnded: ((BreakOutcome, BreakKind) -> Unit)? = null
    var preNotice: ((BreakKind) -> Unit)? = null
    val engine = BreakEngine(
        AndroidClock, { settings.value }, jobs,
        { kind, strict -> breakDue?.invoke(kind, strict) },
        ::recordOutcome,
        ::stateChanged,
        { kind ->
            previews.tryEmit(kind)
            preNotice?.invoke(kind)
        },
    )

    init {
        jobs.launch {
            mutableSettings.value = settingsStore.settings.first()
            val initialLocale = settings.value.locale
            LocaleController.apply(initialLocale)
            NotificationFactory(context).createChannels()
            val saved = runCatching { stateStore.read() }.getOrNull()
            mutableBootPause.value = saved?.pausedByBoot == true
            engine.restore(saved)
            mutableReady.value = true
            settingsStore.settings.collect { next ->
                val before = settings.value
                mutableSettings.value = next
                engine.settingsChanged(before, next)
                if (before.locale != next.locale) {
                    LocaleController.apply(next.locale)
                    NotificationFactory(context).createChannels()
                }
            }
        }
        jobs.launch {
            stats.prune()
            for (work in statsWork) work()
        }
        jobs.launch {
            for (snapshot in snapshots) runCatching { stateStore.write(snapshot) }
        }
    }

    private fun stateChanged(value: EngineState) {
        val previous = lastState
        lastState = value
        if (!ready.value) return
        val activeSeconds = value.activeAccumSec - previous.activeAccumSec
        if (activeSeconds > 0) {
            val at = AndroidClock.epochMillis()
            statsWork.trySend { stats.addActive(at, activeSeconds) }
        }
        val active = value.activeBreak
        if (active != null && previous.activeBreak == null && active.durationSec == active.remainingSec) {
            sound.play(settings.value.startSound, settings.value)
            sound.vibrate(settings.value)
        }
        saveSnapshot()
    }

    private fun recordOutcome(outcome: BreakOutcome, kind: BreakKind) {
        val active = lastState.currentBreak
        val elapsed = active?.let { (AndroidClock.elapsedRealtime() - it.startedAtElapsedMs).coerceAtLeast(0) } ?: 0L
        val now = AndroidClock.epochMillis()
        val event = BreakEventEntity(
            UUID.randomUUID().toString(), kind.name, now - elapsed, now,
            active?.durationSec ?: 0, outcome.name, active?.strict == true,
        )
        statsWork.trySend { stats.record(event) }
        if (outcome == BreakOutcome.COMPLETED || outcome == BreakOutcome.COMPLETED_AUTO) {
            sound.play(settings.value.endSound, settings.value)
            sound.vibrate(settings.value)
        }
        breakEnded?.invoke(outcome, kind)
    }

    fun resetAll() {
        jobs.launch {
            if (engine.state.value.currentBreak?.strict == true) return@launch
            engine.reset()
            setupVerification.value = SetupVerificationStatus.NOT_STARTED
            mutableBootPause.value = false
            settingsStore.clear()
            stateStore.clear()
            statsWork.trySend { stats.clear() }
        }
    }

    fun saveSnapshot() {
        snapshots.trySend(engine.snapshot().copy(pausedByBoot = bootPause.value))
    }

    suspend fun markBootPause() {
        ready.first { it }
        val saved = engine.snapshot()
        if (saved.state.session != SessionState.STOPPED) {
            mutableBootPause.value = true
            engine.restore(saved.copy(pausedByBoot = true))
            stateStore.pauseAtBoot()
        }
    }

    fun acknowledgeBoot() {
        mutableBootPause.value = false
        saveSnapshot()
    }

    fun edit(transform: (MaSettings) -> MaSettings) {
        jobs.launch { settingsStore.update(transform) }
    }
}
