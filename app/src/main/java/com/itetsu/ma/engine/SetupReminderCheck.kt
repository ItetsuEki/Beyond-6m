package com.itetsu.ma.engine

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Handler
import android.os.SystemClock
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itetsu.ma.MainActivity
import com.itetsu.ma.R
import com.itetsu.ma.ma
import com.itetsu.ma.ui.components.MaCard

internal class SetupReminderCheck(
    private val service: SessionService,
    private val handler: Handler,
    private val interactive: () -> Boolean,
) {
    private val app = service.ma
    private val timer = SetupVerificationTimer(SystemClock.elapsedRealtime())
    private val hint = OverlayBreakController(service, detached = { finish(false) }, passiveHint = true) {
        MaCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.onboarding_background_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.onboarding_background_hint))
        }
    }
    private val overlay = OverlayBreakController(service, detached = { finish(false) }) {
        MaCard {
            Text(stringResource(R.string.onboarding_background_window))
            Button(onClick = ::confirm) {
                Text(stringResource(R.string.onboarding_background_confirm))
            }
        }
    }
    private var closed = false
    private val expire = Runnable { finish(false) }
    private val poll = object : Runnable {
        override fun run() {
            if (closed) return
            when (timer.tick(SystemClock.elapsedRealtime(), app.mainActivityVisible, interactive())) {
                SetupVerificationStep.WAIT -> handler.postDelayed(this, 500)
                SetupVerificationStep.SHOW_HINT -> {
                    if (hint.show()) handler.postDelayed(this, 500)
                    else finish(false)
                }
                SetupVerificationStep.FAIL -> finish(false)
                SetupVerificationStep.SHOW_WINDOW -> {
                    hint.close()
                    if (overlay.show()) handler.postDelayed(expire, 40_000)
                    else finish(false)
                }
            }
        }
    }

    fun start() {
        if (!setupRequirements(service).granted || !app.mainActivityVisible || !overlay.prepare() || !hint.prepare()) {
            finish(false)
            return
        }
        app.setupVerification.value = SetupVerificationStatus.READY_TO_LEAVE
        handler.post(poll)
    }

    private fun confirm() {
        val passed = !app.mainActivityVisible && interactive() && setupRequirements(service).granted
        if (passed) {
            // Request the return while the user-facing overlay is still shown.
            val intent = Intent(service, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            try {
                service.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                // Keep the result so the user can return via the launcher.
            } catch (_: SecurityException) {
                // Keep the result if system policy blocks the return.
            }
        }
        finish(passed)
    }

    private fun finish(passed: Boolean) {
        if (closed) return
        app.setupVerification.value = if (passed) SetupVerificationStatus.PASSED else SetupVerificationStatus.FAILED
        close()
        service.stopSelf()
    }

    fun close() {
        closed = true
        handler.removeCallbacks(poll)
        handler.removeCallbacks(expire)
        hint.close()
        overlay.close()
    }
}
