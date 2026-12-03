package com.itetsu.ma

import com.itetsu.ma.engine.SetupRequirements
import com.itetsu.ma.engine.SetupVerificationStatus
import com.itetsu.ma.engine.SetupVerificationStep
import com.itetsu.ma.engine.SetupVerificationTimer
import org.junit.Assert.*
import org.junit.Test

class SetupVerificationTest {
    @Test fun finishRequiresEveryPermissionAndAConfirmedWindow() {
        val granted = SetupRequirements(notifications = true, overlay = true, exactAlarm = true)
        assertTrue(granted.canFinish(SetupVerificationStatus.PASSED))
        assertFalse(granted.canFinish(SetupVerificationStatus.RUNNING))
        assertFalse(granted.canFinish(SetupVerificationStatus.READY_TO_LEAVE))
        assertFalse(granted.copy(notifications = false).canFinish(SetupVerificationStatus.PASSED))
        assertFalse(granted.copy(overlay = false).canFinish(SetupVerificationStatus.PASSED))
        assertFalse(granted.copy(exactAlarm = false).canFinish(SetupVerificationStatus.PASSED))
    }

    @Test fun hintAppearsOnLeavingAndConfirmationRequiresFiveSecondsOutsideTheApp() {
        val timer = SetupVerificationTimer(startedAt = 1000)
        assertEquals(SetupVerificationStep.WAIT, timer.tick(2000, inForeground = true, interactive = true))
        assertEquals(SetupVerificationStep.SHOW_HINT, timer.tick(3000, inForeground = false, interactive = true))
        assertEquals(SetupVerificationStep.WAIT, timer.tick(7_999, inForeground = false, interactive = true))
        assertEquals(SetupVerificationStep.SHOW_WINDOW, timer.tick(8_000, inForeground = false, interactive = true))
    }

    @Test fun returningEarlyOrResumingLateDoesNotCountAsBackgroundSuccess() {
        val returned = SetupVerificationTimer(startedAt = 0)
        returned.tick(1000, inForeground = false, interactive = true)
        assertEquals(SetupVerificationStep.FAIL, returned.tick(6000, inForeground = true, interactive = true))

        val delayed = SetupVerificationTimer(startedAt = 0)
        delayed.tick(1000, inForeground = false, interactive = true)
        assertEquals(SetupVerificationStep.FAIL, delayed.tick(30_000, inForeground = false, interactive = true))
    }
}
