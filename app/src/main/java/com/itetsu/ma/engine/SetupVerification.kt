package com.itetsu.ma.engine

import android.content.Context
import android.provider.Settings

enum class SetupVerificationStatus {
    NOT_STARTED, READY_TO_LEAVE, RUNNING, PASSED, FAILED;

    val inProgress get() = this == RUNNING || this == READY_TO_LEAVE
}

data class SetupRequirements(
    val notifications: Boolean,
    val overlay: Boolean,
    val exactAlarm: Boolean,
) {
    val granted get() = notifications && overlay && exactAlarm

    fun canFinish(status: SetupVerificationStatus) =
        granted && status == SetupVerificationStatus.PASSED
}

internal fun setupRequirements(context: Context) = SetupRequirements(
    notifications = NotificationFactory(context).reminderPermissionsGranted(),
    overlay = Settings.canDrawOverlays(context),
    exactAlarm = AlarmScheduler(context).exactAllowed,
)

internal enum class SetupVerificationStep { WAIT, SHOW_HINT, SHOW_WINDOW, FAIL }

internal class SetupVerificationTimer(private val startedAt: Long) {
    private var deadline: Long? = null

    fun tick(now: Long, inForeground: Boolean, interactive: Boolean): SetupVerificationStep {
        val target = deadline
        if (target == null) {
            if (now - startedAt >= 30_000 || !interactive) return SetupVerificationStep.FAIL
            if (!inForeground) {
                deadline = now + 5_000
                return SetupVerificationStep.SHOW_HINT
            }
            return SetupVerificationStep.WAIT
        }
        return when {
            inForeground || !interactive || now > target + 5000 -> SetupVerificationStep.FAIL
            now >= target -> SetupVerificationStep.SHOW_WINDOW
            else -> SetupVerificationStep.WAIT
        }
    }
}
