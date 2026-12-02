package com.itetsu.ma

import com.itetsu.ma.core.model.BreakKind
import com.itetsu.ma.engine.NotificationSchedule
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class NotificationScheduleTest {
    @Test fun warningsOnlyOnCrossing() {
        assertTrue(NotificationSchedule.crossed(BreakKind.MICRO, 11, 10))
        assertTrue(NotificationSchedule.crossed(BreakKind.LONG, 31, 29))
        assertFalse(NotificationSchedule.crossed(BreakKind.MICRO, 10, 9))
        assertFalse(NotificationSchedule.crossed(BreakKind.LONG, 31, 0))
    }
    @Test fun epochAlarmCrossesMidnight() {
        val start = Instant.parse("2026-12-02T23:59:55Z").toEpochMilli()
        assertEquals(Instant.parse("2026-12-03T00:00:05Z").toEpochMilli(), NotificationSchedule.alarmAt(start, 10))
    }
    @Test fun strictRepeatInterval() {
        assertEquals(60_000L, NotificationSchedule.STRICT_REPEAT_MS)
    }
}
