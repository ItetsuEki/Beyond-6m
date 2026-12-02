package com.itetsu.ma.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.itetsu.ma.core.model.BreakKind
import com.itetsu.ma.core.model.SessionState
import com.itetsu.ma.ma
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.ma
        if (intent.action == SessionService.PAUSE) {
            if (SessionService.running) app.engine.pauseSession()
            return
        }
        if (intent.action != SessionService.SKIP && intent.action != AlarmScheduler.ALARM) return
        if (intent.action == AlarmScheduler.ALARM) {
            val deadline = intent.getLongExtra(AlarmScheduler.DEADLINE, -1L)
            app.recordAlarmDelivery(if (deadline >= 0) (SystemClock.elapsedRealtime() - deadline).coerceAtLeast(0) else null)
        }
        val result = goAsync()
        app.jobs.launch {
            try {
                app.ready.first { it }
                val engine = app.engine
                val notifications = NotificationFactory(context)
                if (intent.action == SessionService.SKIP) {
                    val target = intent.getLongExtra(SessionService.BREAK_TOKEN, Long.MIN_VALUE)
                    if (engine.state.value.currentBreak?.reminderToken == target && engine.skipActiveBreak()) {
                        notifications.clearBreak()
                        if (!SessionService.running) app.stateStore.write(engine.snapshot())
                    }
                } else if (app.breakAlarm != null) {
                    app.breakAlarm?.invoke()
                } else if (!SessionService.running && !app.bootPause.value &&
                    engine.state.value.session == SessionState.RUNNING &&
                    context.getSystemService(android.os.PowerManager::class.java).isInteractive &&
                    !context.getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
                ) {
                    val settings = app.settings.value
                    val needsSnapshot = engine.state.value.currentBreak == null
                    if (needsSnapshot) {
                        val plans = listOf(BreakKind.LONG, BreakKind.MICRO).filter { settings.schedule(it).enabled }
                        val kind = plans.minByOrNull(engine.state.value::remaining) ?: return@launch
                        engine.requestDueBreak(kind)
                    }
                    engine.state.value.currentBreak?.let {
                        app.recordBackgroundReminder(false, notifications.showBreak(it))
                        if (android.provider.Settings.canDrawOverlays(context)) SessionService.recoverFromAlarm(context)
                    }
                    if (needsSnapshot) app.stateStore.write(engine.snapshot())
                }
            } finally {
                result.finish()
            }
        }
    }
}
