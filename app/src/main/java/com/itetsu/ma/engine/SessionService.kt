package com.itetsu.ma.engine

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.lifecycle.LifecycleService
import com.itetsu.ma.core.model.BreakKind
import com.itetsu.ma.core.model.SessionState
import com.itetsu.ma.ma
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SessionService : LifecycleService() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var monitor: IdleMonitor
    private lateinit var notifications: NotificationFactory
    private lateinit var alarms: AlarmScheduler
    private var lastNotification = 0L
    private var displayedNotice: SessionNotice? = null
    private data class ScheduledAlarm(val atElapsedMs: Long, val exact: Boolean)
    private var lastAlarm: ScheduledAlarm? = null
    private var nextWakeRenewal = 0L
    private var lastStepAt: Long? = null
    private lateinit var sessionWakeLock: PowerManager.WakeLock
    private var prepared = false
    private var setupCheck: SetupReminderCheck? = null
    private lateinit var presenter: BreakPresenter

    private val step = object : Runnable {
        override fun run() {
            val engine = ma.engine
            val now = SystemClock.elapsedRealtime()
            if (monitor.interactive && engine.state.value.session == SessionState.RUNNING) {
                lastStepAt?.let { ma.recordBackgroundTickGap(now - it) }
                lastStepAt = now
            } else lastStepAt = null
            monitor.sample(ma.settings.value)
            presenter.poll()
            engine.tick()
            updateWakeLock()
            updateAlarm()
            refreshNotification()
            if (engine.state.value.session == SessionState.STOPPED && engine.state.value.currentBreak == null) {
                stopSelf()
                return
            }
            handler.postDelayed(this, if (monitor.interactive) 1000 else 5000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        notifications = NotificationFactory(this)
        alarms = AlarmScheduler(this)
        sessionWakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:session").apply {
                setReferenceCounted(false)
            }
        monitor = IdleMonitor(this, ma.engine, { ma.mainWindowFocused }, ::screenChanged)
        val notification = if (ma.setupVerification.value.inProgress) {
            notifications.setupVerification()
        } else notifications.session(currentNotice())
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NotificationFactory.SESSION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NotificationFactory.SESSION_ID, notification)
        }
        running = true
        presenter = BreakPresenter(this, notifications) { monitor.interactive }
        ma.breakDue = { _, _ -> presenter.present() }
        ma.breakEnded = { _, _ -> presenter.clear() }
        ma.breakHidden = presenter::dismissed
        ma.preNotice = notifications::preNotice
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        ma.jobs.launch {
            ma.ready.first { it }
            if (!running) return@launch
            if (intent?.action == VERIFY_SETUP) {
                if (!ma.settings.value.onboardingComplete && !prepared && setupCheck == null) {
                    sessionWakeLock.acquire(100_000L)
                    SetupReminderCheck(this@SessionService, handler) { monitor.interactive }.also {
                        setupCheck = it
                        it.start()
                    }
                }
                return@launch
            }
            if (!ma.settings.value.onboardingComplete) {
                if (setupCheck == null) stopSelf()
                return@launch
            }
            setupCheck?.close()
            setupCheck = null
            val engine = ma.engine
            if (intent?.action == START && engine.state.value.session == SessionState.STOPPED) engine.startSession()
            if (!prepared) {
                prepared = true
                monitor.start()
                ma.breakAlarm = ::checkAlarm
                ma.breakActivityFocused = presenter::activityFocused
                engine.state.value.queuedBreak?.let { ma.breakDue?.invoke(it.kind, it.strict) }
                refreshNotification()
                handler.post(step)
            }
        }
        return if (intent?.action == VERIFY_SETUP) START_NOT_STICKY else START_STICKY
    }

    private fun currentNotice() = SessionNotice.from(ma.engine.state.value, ma.settings.value, monitor.interactive)

    private fun refreshNotification() {
        val notice = currentNotice()
        val now = SystemClock.elapsedRealtime()
        if (notice == displayedNotice && now - lastNotification < 15_000L) return
        notifications.updateSession(notice)
        lastNotification = now
        displayedNotice = notice
    }

    private fun screenChanged() {
        lastStepAt = null
        handler.removeCallbacks(step)
        handler.post(step)
    }

    private fun updateWakeLock() {
        val state = ma.engine.state.value
        val needsTime = monitor.interactive &&
            (state.activeBreak != null || state.session == SessionState.RUNNING && state.currentBreak == null &&
                BreakKind.entries.any { ma.settings.value.schedule(it).enabled })
        if (!needsTime) {
            if (sessionWakeLock.isHeld) sessionWakeLock.release()
            nextWakeRenewal = 0
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (now >= nextWakeRenewal || !sessionWakeLock.isHeld) {
            sessionWakeLock.acquire(25_000L)
            nextWakeRenewal = now + 15_000L
        }
    }

    private fun checkAlarm() {
        lastAlarm = null
        handler.removeCallbacks(step)
        step.run()
    }

    private fun updateAlarm() {
        val state = ma.engine.state.value
        val settings = ma.settings.value
        val seconds = if (state.session == SessionState.RUNNING && monitor.interactive && state.currentBreak == null) {
            BreakKind.entries.filter { settings.schedule(it).enabled }.minOfOrNull(state::remaining)
        } else null
        if (seconds == null) {
            if (lastAlarm != null) alarms.cancel()
            lastAlarm = null
            return
        }
        val at = NotificationSchedule.alarmAt(SystemClock.elapsedRealtime(), seconds)
        val exact = alarms.exactAllowed
        if (lastAlarm?.let { exact == it.exact && kotlin.math.abs(at - it.atElapsedMs) < 1500 } == true) return
        lastAlarm = ScheduledAlarm(at, alarms.schedule(at))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        presenter.rotate()
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(step)
        setupCheck?.close()
        if (ma.setupVerification.value.inProgress) {
            ma.setupVerification.value = SetupVerificationStatus.FAILED
        }
        monitor.close()
        if (sessionWakeLock.isHeld) sessionWakeLock.release()
        alarms.cancel()
        presenter.close()
        ma.breakAlarm = null
        ma.breakActivityFocused = null
        ma.breakHidden = null
        ma.breakDue = null
        ma.breakEnded = null
        ma.preNotice = null
        ma.saveSnapshot()
        if (ma.engine.state.value.currentBreak == null) notifications.clearBreak()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val START = "com.itetsu.ma.SESSION_START"
        private const val VERIFY_SETUP = "com.itetsu.ma.VERIFY_SETUP"
        const val PAUSE = "com.itetsu.ma.SESSION_PAUSE"
        const val SKIP = "com.itetsu.ma.BREAK_SKIP"
        const val BREAK_TOKEN = "break_token"
        const val OPEN_BREAK = "com.itetsu.ma.BREAK_OPEN"
        var running = false
            private set

        fun recoverFromAlarm(context: Context) {
            try {
                context.startForegroundService(Intent(context, SessionService::class.java))
            } catch (_: IllegalStateException) {
                // Android may block starts after an inexact alarm. The receiver already posted the reminder.
            } catch (_: SecurityException) {
                // Keep the posted reminder available when system policy denies a foreground service.
            }
        }

        fun verifySetup(context: Context) {
            val app = context.ma
            if (app.settings.value.onboardingComplete || app.setupVerification.value.inProgress) return
            if (!setupRequirements(context).granted) {
                app.setupVerification.value = SetupVerificationStatus.FAILED
                return
            }
            app.setupVerification.value = SetupVerificationStatus.RUNNING
            try {
                context.startForegroundService(Intent(context, SessionService::class.java).setAction(VERIFY_SETUP))
            } catch (_: IllegalStateException) {
                app.setupVerification.value = SetupVerificationStatus.FAILED
            } catch (_: SecurityException) {
                app.setupVerification.value = SetupVerificationStatus.FAILED
            }
        }

        fun goHomeForSetup(context: Context) {
            val app = context.ma
            if (!app.setupVerification.compareAndSet(
                    SetupVerificationStatus.READY_TO_LEAVE, SetupVerificationStatus.RUNNING,
                )) return
            try {
                context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: ActivityNotFoundException) {
                app.setupVerification.value = SetupVerificationStatus.FAILED
                context.stopService(Intent(context, SessionService::class.java))
            } catch (_: SecurityException) {
                app.setupVerification.value = SetupVerificationStatus.FAILED
                context.stopService(Intent(context, SessionService::class.java))
            }
        }

        fun ensure(context: Context, newSession: Boolean = false) {
            if (running && !newSession) return
            val intent = Intent(context, SessionService::class.java)
            if (newSession) intent.action = START
            context.startForegroundService(intent)
        }
    }
}
