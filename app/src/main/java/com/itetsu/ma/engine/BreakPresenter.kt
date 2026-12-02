package com.itetsu.ma.engine

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.itetsu.ma.core.model.SessionState
import com.itetsu.ma.ma
import com.itetsu.ma.ui.`break`.BreakActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BreakPresenter(
    private val context: Context,
    private val notifications: NotificationFactory,
    private val interactive: () -> Boolean,
) {
    private val app = context.ma
    private val overlay = OverlayBreakController(context, ::dismissed)
    private var notified = false
    private var launchFallback: Job? = null

    fun present(allowActivity: Boolean = true) {
        val pending = app.engine.state.value.queuedBreak ?: return
        if (!interactive() || app.bootPause.value) return
        val foreground = app.mainWindowFocused
        if (allowActivity && foreground) {
            val intent = BreakActivity.intent(context, pending).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                launchFallback?.cancel()
                launchFallback = app.jobs.launch {
                    delay(1200)
                    if (app.engine.state.value.queuedBreak == pending) present(allowActivity = false)
                }
                return
            }
        }
        val posted = notifications.showBreak(pending, repeated = notified)
        notified = notified || posted
        val attached = overlay.show()
        app.recordBackgroundReminder(attached, posted)
    }

    fun activityFocused() {
        launchFallback?.cancel()
        launchFallback = null
        overlay.hide()
        notifications.clearBreak()
    }

    fun dismissed() {
        app.engine.onBreakDismissedBySystem()
        present(allowActivity = false)
    }

    fun poll() {
        if (!Settings.canDrawOverlays(context)) {
            val wasShowing = overlay.showing
            overlay.close()
            if (wasShowing) dismissed()
        } else if (app.mainWindowFocused && interactive() &&
            app.engine.state.value.session == SessionState.RUNNING &&
            app.engine.state.value.currentBreak == null
        ) {
            overlay.prepare()
        }
    }

    fun rotate() {
        if (!overlay.showing) return
        overlay.close()
        if (!overlay.show()) dismissed()
    }

    fun close() {
        clear()
        overlay.close()
    }

    fun clear() {
        launchFallback?.cancel()
        launchFallback = null
        overlay.hide()
        notifications.clearBreak()
        notified = false
    }
}
