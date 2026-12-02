package com.itetsu.ma.ui.`break`

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itetsu.ma.R
import com.itetsu.ma.core.model.ActiveBreak
import com.itetsu.ma.core.model.DisplayMode
import com.itetsu.ma.ma
import com.itetsu.ma.ui.theme.MaTheme
import kotlinx.coroutines.delay

class BreakActivity : AppCompatActivity() {
    private val model: BreakViewModel by viewModels { viewModelFactory { initializer { BreakViewModel(ma) } } }
    private var presented: ActiveBreak? = null
    private var closedNormally = false
    private var confirmSkip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val settings = ma.settings.value
        val fullscreen = settings.displayMode == DisplayMode.FULLSCREEN
        setTheme(if (fullscreen) R.style.Theme_Ma_BreakFullscreen else R.style.Theme_Ma_BreakWindow)
        super.onCreate(savedInstanceState)
        setFinishOnTouchOutside(false)
        if (fullscreen) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
            if (Build.VERSION.SDK_INT >= 27) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            }
        } else {
            val metrics = resources.displayMetrics
            window.setLayout(minOf((metrics.widthPixels * 0.92).toInt(), (480 * metrics.density).toInt()),
                WindowManager.LayoutParams.WRAP_CONTENT)
            window.setGravity(Gravity.CENTER)
        }
        if (settings.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val active = model.state.value.currentBreak
                when {
                    active == null -> close()
                    active.strict -> Toast.makeText(this@BreakActivity, R.string.schedule_strict_note, Toast.LENGTH_SHORT).show()
                    else -> confirmSkip = true
                }
            }
        })
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val value = state.activeBreak
            MaTheme(settings.theme) {
                if (value != null) {
                    BreakScreen(value, settings, ma.exercises, fullscreen, skip = ::skip)
                } else if (presented != null && state.queuedBreak == null) {
                    BreakComplete(settings.reduceMotion, ::close)
                    LaunchedEffect(Unit) { delay(2500); close() }
                }
                if (confirmSkip) {
                    AlertDialog(
                        onDismissRequest = { confirmSkip = false },
                        title = { Text(stringResource(R.string.break_skip_confirm)) },
                        confirmButton = { TextButton(onClick = ::skip) { Text(stringResource(R.string.break_skip)) } },
                        dismissButton = { TextButton(onClick = { confirmSkip = false }) { Text(stringResource(R.string.common_cancel)) } },
                    )
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && model.state.value.currentBreak != null) {
            ma.breakActivityFocused?.invoke()
        }
    }

    override fun onResume() {
        super.onResume()
        if (model.state.value.currentBreak == null) {
            if (presented == null) close()
            return
        }
        model.present()
        presented = model.state.value.activeBreak
    }

    private fun skip() {
        if (model.skip()) close()
    }

    private fun close() {
        closedNormally = true
        finish()
    }

    override fun onStop() {
        super.onStop()
        val power = getSystemService(android.os.PowerManager::class.java)
        val keyguard = getSystemService(android.app.KeyguardManager::class.java)
        if (!isChangingConfigurations && !closedNormally && presented != null && power.isInteractive && !keyguard.isKeyguardLocked &&
            model.state.value.activeBreak != null
        ) {
            model.hide()
            close()
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations && !closedNormally && presented != null && model.state.value.activeBreak != null) {
            model.hide()
        }
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context, active: ActiveBreak) = Intent(context, BreakActivity::class.java)
            .putExtra("kind", active.kind.name)
            .putExtra("durationSec", active.durationSec)
            .putExtra("strict", active.strict)
    }
}
