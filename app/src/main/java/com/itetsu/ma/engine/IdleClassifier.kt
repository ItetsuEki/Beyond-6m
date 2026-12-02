package com.itetsu.ma.engine

enum class IdleStatus { ACTIVE, IDLE, SCREEN_OFF, UNAVAILABLE }

object IdleClassifier {
    fun secondsSinceActivity(localAgeMs: Long, usageAgeMs: Long?): Int {
        val age = if (usageAgeMs == null) localAgeMs else minOf(localAgeMs, usageAgeMs)
        return (age.coerceAtLeast(0) / 1000).coerceAtMost(600).toInt()
    }

    fun classify(
        screenOn: Boolean,
        locked: Boolean,
        permission: Boolean,
        mediaPlaying: Boolean,
        contentApp: Boolean,
        idleForSec: Int,
        thresholdSec: Int,
        inMa: Boolean = true,
        pauseInOtherApps: Boolean = false,
    ): IdleStatus = when {
        !screenOn || locked -> IdleStatus.SCREEN_OFF
        mediaPlaying || contentApp -> IdleStatus.ACTIVE
        !inMa && !pauseInOtherApps -> IdleStatus.ACTIVE
        !permission -> IdleStatus.UNAVAILABLE
        idleForSec >= thresholdSec -> IdleStatus.IDLE
        else -> IdleStatus.ACTIVE
    }
}
