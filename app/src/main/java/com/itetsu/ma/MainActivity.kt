package com.itetsu.ma

import android.os.Bundle
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.itetsu.ma.core.model.SessionState
import com.itetsu.ma.engine.SessionService
import com.itetsu.ma.i18n.LocaleController
import com.itetsu.ma.ui.AppNav
import com.itetsu.ma.ui.theme.MaTheme
import com.itetsu.ma.ui.`break`.BreakActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private var firstResume = true

    override fun onUserInteraction() {
        super.onUserInteraction()
        ma.engine.recordInteraction()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        ma.mainWindowFocused = hasFocus
        if (hasFocus) ma.engine.recordInteraction()
    }

    override fun onStart() {
        super.onStart()
        ma.mainActivityVisible = true
    }

    override fun onStop() {
        ma.mainActivityVisible = false
        super.onStop()
    }

    override fun onPause() {
        ma.mainWindowFocused = false
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        firstResume = savedInstanceState == null
        installSplashScreen().setKeepOnScreenCondition { !ma.ready.value }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by ma.settings.collectAsStateWithLifecycle()
            MaTheme(settings.theme) { AppNav() }
        }
        lifecycleScope.launch {
            ma.ready.first { it }
            ma.settings.collect { LocaleController.apply(it.locale) }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                ma.ready.first { it }
                val startedFromLaunch = firstResume
                firstResume = false
                val state = ma.engine.state.value
                val settings = ma.settings.value
                if (ma.bootPause.value) {
                    Toast.makeText(this@MainActivity, R.string.home_boot_pause, Toast.LENGTH_LONG).show()
                    ma.acknowledgeBoot()
                } else if (settings.onboardingComplete) {
                    when {
                        state.session == SessionState.RUNNING || state.session == SessionState.PAUSED_IDLE -> SessionService.ensure(this@MainActivity)
                        startedFromLaunch && state.session == SessionState.STOPPED && settings.startSessionOnOpen -> SessionService.ensure(this@MainActivity, true)
                    }
                }
                handleBreakIntent()
                launch {
                    ma.previewEvents.collect { kind ->
                        val copy = if (kind == com.itetsu.ma.core.model.BreakKind.MICRO) R.string.notif_pre_micro
                        else R.string.notif_pre_long
                        Toast.makeText(this@MainActivity, copy, Toast.LENGTH_SHORT).show()
                    }
                }
                ma.engine.state.value.queuedBreak?.takeIf { ma.engine.state.value.session != SessionState.PAUSED_USER }?.let {
                    startActivity(BreakActivity.intent(this@MainActivity, it))
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (ma.ready.value && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) handleBreakIntent()
    }

    private fun handleBreakIntent() {
        if (intent.action != SessionService.OPEN_BREAK) return
        intent.action = null
        val engine = ma.engine
        if (engine.state.value.currentBreak == null) {
            val settings = ma.settings.value
            com.itetsu.ma.core.model.BreakKind.entries.filter { settings.schedule(it).enabled }
                .minByOrNull(engine.state.value::remaining)?.let(engine::requestBreak)
        }
        engine.state.value.currentBreak?.let {
            SessionService.ensure(this)
            startActivity(BreakActivity.intent(this, it))
        }
    }
}
