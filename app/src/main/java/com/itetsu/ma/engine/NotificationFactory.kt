package com.itetsu.ma.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.itetsu.ma.MainActivity
import com.itetsu.ma.R
import com.itetsu.ma.core.model.*
import com.itetsu.ma.core.format.DurationFormat
import com.itetsu.ma.ma
import com.itetsu.ma.i18n.LocaleController

class NotificationFactory(private val context: Context) {
    private val language get() = LocaleController.context(context)
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun reminderPermissionsGranted(): Boolean =
        manager.areNotificationsEnabled() && listOf(BREAKS, STRICT).all { channel ->
            (manager.getNotificationChannel(channel)?.importance ?: NotificationManager.IMPORTANCE_NONE) >
                NotificationManager.IMPORTANCE_NONE
        }

    fun setupVerification(): Notification = base(SESSION)
        .setContentTitle(language.getString(R.string.app_name))
        .setContentText(language.getString(R.string.onboarding_background_test))
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setOngoing(true)
        .build()

    fun createChannels() {
        val breaks = language.getString(R.string.notif_channel_breaks)
        val session = language.getString(R.string.notif_channel_session)
        manager.createNotificationChannels(listOf(
            NotificationChannel(BREAKS, breaks, NotificationManager.IMPORTANCE_HIGH).apply { description = breaks },
            NotificationChannel(STRICT, breaks, NotificationManager.IMPORTANCE_HIGH).apply { description = breaks },
            NotificationChannel(SESSION, session, NotificationManager.IMPORTANCE_LOW).apply { description = session },
        ))
    }

    private fun open(request: Int, action: String? = null): PendingIntent =
        PendingIntent.getActivity(context, request, Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            this.action = action
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun base(channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(ContextCompat.getColor(context, R.color.beyond6m_moss))

    fun session(notice: SessionNotice): Notification {
        val body = when {
            notice.inBreak -> R.string.home_break_in_progress
            notice.session == SessionState.PAUSED_USER -> R.string.home_status_paused
            !notice.interactive -> R.string.notif_screen_paused
            notice.session == SessionState.PAUSED_IDLE -> R.string.home_status_idle
            notice.kind == BreakKind.MICRO -> R.string.notif_next_micro
            notice.kind == BreakKind.LONG -> R.string.notif_next_long
            notice.session == SessionState.RUNNING -> R.string.home_no_schedule
            else -> R.string.home_status_paused
        }
        val text = if (notice.remainingSec != null) {
            val locale = language.resources.configuration.locales[0]
            language.getString(body, DurationFormat.countdown(notice.remainingSec, locale))
        } else language.getString(body)
        val builder = base(SESSION)
            .setContentTitle(language.getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(open(2))
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (notice.canPause) {
            builder.addAction(action(R.string.home_pause, command(SessionService.PAUSE, 4)))
        }
        return builder.build()
    }

    fun showBreak(value: ActiveBreak, repeated: Boolean = false): Boolean {
        val channel = if (value.strict) STRICT else BREAKS
        if (!context.ma.settings.value.notifications || !manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return false
        val micro = value.kind == BreakKind.MICRO
        val title = language.getString(if (micro) R.string.notif_micro_title else R.string.notif_long_title)
        val body = language.getString(when {
            value.strict && repeated -> R.string.notif_strict_body
            micro -> R.string.notif_micro_body
            else -> R.string.notif_long_body
        })
        val start = open(3, SessionService.OPEN_BREAK)
        val builder = base(channel)
            .setContentTitle(title).setContentText(body)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setPriority(Notification.PRIORITY_HIGH)
            .setContentIntent(start).setAutoCancel(!value.strict).setOngoing(value.strict)
            .addAction(action(R.string.notif_action_start, start))
        if (!value.strict) builder.addAction(action(R.string.notif_action_skip, command(SessionService.SKIP, 5, value.reminderToken)))
        manager.cancel(PRE_ID)
        manager.notify(BREAK_ID, builder.build())
        return true
    }

    fun preNotice(kind: BreakKind) {
        if (!context.ma.settings.value.notifications || !manager.areNotificationsEnabled()) return
        val body = if (kind == BreakKind.MICRO) R.string.notif_pre_micro else R.string.notif_pre_long
        manager.notify(PRE_ID, base(BREAKS)
            .setContentTitle(language.getString(R.string.app_name))
            .setContentText(language.getString(body)).setContentIntent(open(6))
            .setSilent(true).setAutoCancel(true).build())
    }

    fun updateSession(notice: SessionNotice) = manager.notify(SESSION_ID, session(notice))
    fun clearBreak() { manager.cancel(BREAK_ID); manager.cancel(PRE_ID) }

    private fun action(label: Int, pending: PendingIntent) =
        NotificationCompat.Action.Builder(0, language.getString(label), pending).build()

    private fun command(name: String, request: Int, token: Long? = null) = PendingIntent.getBroadcast(
        context, request + (token?.hashCode() ?: 0), Intent(context, AlarmReceiver::class.java).setAction(name).apply {
            if (token != null) putExtra(SessionService.BREAK_TOKEN, token)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val SESSION_ID = 1000
        private const val BREAK_ID = 1002
        private const val PRE_ID = 1003
        private const val BREAKS = "breaks"
        private const val STRICT = "breaks_strict"
        private const val SESSION = "session"
    }
}
