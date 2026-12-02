package com.itetsu.ma

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.itetsu.ma.core.model.MaSettings
import com.itetsu.ma.core.model.SessionState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MaFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before fun prepare() {
        val app = compose.activity.ma
        runBlocking {
            app.ready.first { it }
            app.settingsStore.update {
                MaSettings(
                    locale = "en", onboardingComplete = true, startSessionOnOpen = false,
                    dismissedNotificationBanner = true, idlePauseEnabled = false, reduceMotion = true,
                )
            }
        }
        compose.runOnIdle { app.engine.reset() }
        compose.waitUntil(timeoutMillis = 10_000) { exists("Today") }
    }

    @Test fun countdownPausesAndResumes() {
        val engine = compose.activity.ma.engine
        compose.onNodeWithText("10:00").assertExists()
        compose.onNodeWithTag("session-control").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            engine.state.value.session == SessionState.RUNNING && engine.state.value.microRemainingSec < 600
        }
        compose.onNodeWithTag("session-control").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { engine.state.value.session == SessionState.PAUSED_USER }
        val remaining = engine.state.value.microRemainingSec
        compose.onNodeWithTag("session-control").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { engine.state.value.microRemainingSec < remaining }
    }

    @Test fun invalidIntervalDisablesSaving() {
        compose.onNodeWithText(text(R.string.schedule_title)).performClick()
        compose.onNodeWithTag("duration-LONG").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("1800")
        compose.onNodeWithTag("picker-save").performClick()
        compose.onNodeWithTag("schedule-save").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.schedule_error_too_short)).assertExists()
    }

    @Test fun enablingStrictShowsConfirmationAndHomeLock() {
        compose.onNodeWithText(text(R.string.schedule_title)).performClick()
        compose.onNodeWithTag("strict-MICRO").performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.schedule_strict_warning_title)).assertExists()
        compose.onNodeWithText(text(R.string.schedule_strict_on)).performClick()
        compose.onNodeWithText(text(R.string.home_title)).performClick()
        compose.onNodeWithText(text(R.string.home_status_strict)).assertExists()
        compose.onNodeWithTag("home-strict-lock", useUnmergedTree = true).assertExists()
    }

    private fun text(res: Int) = compose.activity.getString(res)
    private fun exists(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
}
