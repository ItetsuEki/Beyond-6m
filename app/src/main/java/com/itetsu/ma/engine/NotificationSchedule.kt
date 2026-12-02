package com.itetsu.ma.engine

import com.itetsu.ma.core.model.BreakKind

object NotificationSchedule {
    const val STRICT_REPEAT_MS = 60_000L
    const val MISSED_MS = 300_000L

    fun preNoticeThreshold(kind: BreakKind) = if (kind == BreakKind.MICRO) 10 else 30

    fun crossed(kind: BreakKind, before: Int, after: Int): Boolean {
        val threshold = preNoticeThreshold(kind)
        return before > threshold && after in 1..threshold
    }

    fun alarmAt(nowMs: Long, remainingSec: Int) = nowMs + remainingSec.coerceAtLeast(0) * 1000L
}
