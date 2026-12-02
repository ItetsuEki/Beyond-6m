package com.itetsu.ma.engine

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.*
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import com.itetsu.ma.core.model.MaSettings

@Suppress("DEPRECATION")
fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(AppOpsManager::class.java)
    val mode = if (Build.VERSION.SDK_INT >= 29) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

class IdleMonitor(
    private val context: Context,
    private val engine: BreakEngine,
    private val inMa: () -> Boolean,
    private val screenChanged: () -> Unit,
) {
    private val power = context.getSystemService(PowerManager::class.java)
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val usage = context.getSystemService(UsageStatsManager::class.java)
    private var sampleAt = Long.MIN_VALUE
    private var hasStarted = false
    val interactive get() = power.isInteractive && !keyguard.isKeyguardLocked

    private val screens = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            sampleAt = Long.MIN_VALUE
            syncScreen()
            screenChanged()
        }
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(screens, filter, Context.RECEIVER_NOT_EXPORTED)
        else context.registerReceiver(screens, filter)
        hasStarted = true
        syncScreen()
    }

    fun close() {
        if (hasStarted) context.unregisterReceiver(screens)
        hasStarted = false
    }

    private fun syncScreen() {
        if (interactive) engine.onScreenOn() else engine.onScreenOff()
    }

    @Suppress("DEPRECATION")
    fun sample(settings: MaSettings) {
        syncScreen()
        if (!interactive) return
        if (!settings.idlePauseEnabled) {
            engine.onIdleChanged(false, 0)
            return
        }
        val elapsed = SystemClock.elapsedRealtime()
        if (elapsed < sampleAt) return
        sampleAt = elapsed + 5000
        val inMa = inMa()
        val now = System.currentTimeMillis()
        val allowed = !inMa && settings.idlePauseInOtherApps && hasUsageAccess(context)
        var interaction = 0L
        var foreground: String? = null
        if (allowed) {
            val events = runCatching { usage.queryEvents(now - 600_000, now) }.getOrNull()
            val event = UsageEvents.Event()
            while (events?.hasNextEvent() == true) {
                if (!events.getNextEvent(event)) break
                if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    foreground = event.packageName
                    interaction = event.timeStamp
                }
                val used = if (Build.VERSION.SDK_INT >= 28) {
                    event.eventType == UsageEvents.Event.USER_INTERACTION
                } else {
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (used) interaction = maxOf(interaction, event.timeStamp)
            }
        }
        val usageAge = interaction.takeIf { !inMa && it != 0L }?.let { now - it }
        val seconds = IdleClassifier.secondsSinceActivity(elapsed - engine.lastInputAt, usageAge)
        val status = IdleClassifier.classify(
            screenOn = true, locked = false, permission = inMa || allowed && foreground != null && interaction != 0L,
            mediaPlaying = audio.isMusicActive, contentApp = foreground in settings.contentApps,
            idleForSec = seconds, thresholdSec = settings.idleThresholdSec,
            inMa = inMa, pauseInOtherApps = settings.idlePauseInOtherApps,
        )
        engine.onIdleChanged(status == IdleStatus.IDLE, seconds)
    }
}
