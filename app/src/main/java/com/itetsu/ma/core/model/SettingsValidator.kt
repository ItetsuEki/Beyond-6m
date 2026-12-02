package com.itetsu.ma.core.model

object SettingsValidator {
    private const val MIN_INTERVAL_SECONDS = 60
    private const val MAX_INTERVAL_SECONDS = 18_000
    private const val MIN_GAP_SECONDS = 10

    val locales = listOf("system", "en", "zh-Hans", "fr", "es", "ru", "ar")
    val sounds = listOf("bowl", "wood", "drop", "chime", "breath", "koto", "none")
    val idleThresholds = listOf(30, 60, 120, 300)

    fun duration(seconds: Int) = seconds.coerceIn(10, 3600)
    fun interval(seconds: Int) = seconds.coerceIn(MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS)

    fun minimumInterval(durationSec: Int) =
        maxOf(MIN_INTERVAL_SECONDS, duration(durationSec) + MIN_GAP_SECONDS)

    fun isValid(schedule: Schedule) =
        schedule.intervalSec in minimumInterval(schedule.durationSec)..MAX_INTERVAL_SECONDS

    fun schedule(value: Schedule): Schedule {
        val duration = duration(value.durationSec)
        return value.copy(
            durationSec = duration,
            intervalSec = interval(value.intervalSec).coerceAtLeast(minimumInterval(duration)),
        )
    }

    fun validate(value: MaSettings): MaSettings {
        val defaults = MaSettings()
        return value.copy(
            locale = value.locale.takeIf(locales::contains) ?: defaults.locale,
            startSound = value.startSound.takeIf(sounds::contains) ?: defaults.startSound,
            endSound = value.endSound.takeIf(sounds::contains) ?: defaults.endSound,
            volume = value.volume.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: defaults.volume,
            idleThresholdSec = value.idleThresholdSec.takeIf(idleThresholds::contains) ?: defaults.idleThresholdSec,
            micro = schedule(value.micro),
            long = schedule(value.long),
        )
    }
}
