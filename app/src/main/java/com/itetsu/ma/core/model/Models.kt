package com.itetsu.ma.core.model

import kotlinx.serialization.Serializable

@Serializable enum class BreakKind { MICRO, LONG }
@Serializable enum class SessionState { STOPPED, RUNNING, PAUSED_USER, PAUSED_IDLE }
enum class BreakOutcome { COMPLETED, COMPLETED_AUTO, SKIPPED, MISSED, RESTED }
@Serializable enum class DisplayMode { WINDOW, FULLSCREEN }
@Serializable enum class ThemeMode { PAPER, SUMI, SYSTEM }

@Serializable
data class Schedule(
    val enabled: Boolean = true,
    val intervalSec: Int = 600,
    val durationSec: Int = 20,
    val strict: Boolean = false,
)

@Serializable
data class MaSettings(
    val schemaVersion: Int = 1,
    val locale: String = "system",
    val theme: ThemeMode = ThemeMode.PAPER,
    val displayMode: DisplayMode = DisplayMode.WINDOW,
    val reduceMotion: Boolean = false,
    val startSessionOnOpen: Boolean = true,
    val keepScreenOn: Boolean = true,
    val preNotice: Boolean = true,
    val notifications: Boolean = true,
    val soundEnabled: Boolean = true,
    val startSound: String = "wood",
    val endSound: String = "drop",
    val volume: Float = 0.7f,
    val haptics: Boolean = true,
    val idlePauseEnabled: Boolean = true,
    val idlePauseInOtherApps: Boolean = false,
    val idleThresholdSec: Int = 60,
    val contentApps: Set<String> = emptySet(),
    val micro: Schedule = Schedule(),
    val long: Schedule = Schedule(intervalSec = 1800, durationSec = 300),
    val onboardingComplete: Boolean = false,
    val dismissedNotificationBanner: Boolean = false,
) {
    fun schedule(kind: BreakKind) = if (kind == BreakKind.MICRO) micro else long
}

@Serializable
data class EngineState(
    val session: SessionState = SessionState.STOPPED,
    val microRemainingSec: Int = 600,
    val longRemainingSec: Int = 1800,
    val activeAccumSec: Int = 0,
    val pendingBreak: BreakKind? = null,
    val activeBreak: ActiveBreak? = null,
    val lastRestAt: Long? = null,
    val queuedBreak: ActiveBreak? = null,
    val manualBreak: Boolean = false,
    val microNotified: Boolean = false,
    val longNotified: Boolean = false,
) {
    val currentBreak get() = activeBreak ?: queuedBreak
    fun remaining(kind: BreakKind) = if (kind == BreakKind.MICRO) microRemainingSec else longRemainingSec
}

@Serializable
data class ActiveBreak(
    val kind: BreakKind,
    val durationSec: Int,
    val remainingSec: Int,
    val strict: Boolean,
    val startedAtElapsedMs: Long,
    val reminderToken: Long = startedAtElapsedMs,
)

@Serializable
data class PersistedEngineState(
    val state: EngineState,
    val savedAtEpochMs: Long,
    val savedAtElapsedMs: Long,
    val pausedByBoot: Boolean = false,
)
