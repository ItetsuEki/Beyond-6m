package com.itetsu.ma.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

class AlarmScheduler(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)
    val exactAllowed get() = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()

    private fun pending(atElapsedMs: Long? = null) = PendingIntent.getBroadcast(
        context, 1001, Intent(context, AlarmReceiver::class.java).setAction(ALARM).apply {
            if (atElapsedMs != null) putExtra(DEADLINE, atElapsedMs)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(atElapsedMs: Long): Boolean {
        val intent = pending(atElapsedMs)
        if (exactAllowed) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, atElapsedMs, intent)
                return true
            } catch (_: SecurityException) {
                // The user may revoke access between the check and the call.
            }
        }
        manager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, atElapsedMs, intent)
        return false
    }

    fun cancel() = manager.cancel(pending())

    companion object {
        const val ALARM = "com.itetsu.ma.BREAK_ALARM"
        const val DEADLINE = "break_deadline_elapsed"
    }
}
