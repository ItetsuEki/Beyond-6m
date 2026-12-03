package com.itetsu.ma.engine

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.view.Display
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.*
import androidx.savedstate.*
import com.itetsu.ma.core.model.DisplayMode
import com.itetsu.ma.ma
import com.itetsu.ma.ui.`break`.BreakScreen
import com.itetsu.ma.ui.theme.MaTheme

class OverlayBreakController(
    private val context: Context,
    private val detached: () -> Unit,
    private val passiveHint: Boolean = false,
    private val verificationCard: (@Composable () -> Unit)? = null,
) {
    private data class Overlay(val manager: WindowManager, val view: ComposeView, val host: OverlayHost, val params: WindowManager.LayoutParams)
    private var current: Overlay? = null
    var showing = false
        private set

    fun prepare(): Boolean {
        if (current != null) return true
        if (!Settings.canDrawOverlays(context)) return false
        val app = context.ma
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val windowContext = if (Build.VERSION.SDK_INT >= 30) {
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
                ?: return false
            context.createDisplayContext(display).createWindowContext(type, null)
        } else context
        val manager = windowContext.getSystemService(WindowManager::class.java)
        val host = OverlayHost().apply { attach() }
        val view = ComposeView(windowContext).apply {
            visibility = View.INVISIBLE
            setViewTreeLifecycleOwner(host)
            setViewTreeSavedStateRegistryOwner(host)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by app.engine.state.collectAsState()
                val config by app.settings.collectAsState()
                MaTheme(config.theme) {
                    Box(if (passiveHint) Modifier else Modifier.navigationBarsPadding()) {
                        if (verificationCard != null) verificationCard()
                        else state.currentBreak?.let {
                            val start = if (state.queuedBreak != null) ::startBreak else null
                            BreakScreen(it, config, app.exercises, config.displayMode == DisplayMode.FULLSCREEN, start = start) { app.engine.skipActiveBreak() }
                        }
                    }
                }
            }
        }
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val params = WindowManager.LayoutParams(
            1, 1, type, flags, PixelFormat.TRANSLUCENT,
        ).apply { alpha = 0f }
        current = Overlay(manager, view, host, params)
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                if (current?.view !== v) return
                current = null
                val wasShowing = showing
                showing = false
                host.detach()
                if (wasShowing) detached()
            }
        })
        return try {
            manager.addView(view, params)
            true
        } catch (_: WindowManager.BadTokenException) {
            close()
            false
        } catch (_: WindowManager.InvalidDisplayException) {
            close()
            false
        } catch (_: SecurityException) {
            close()
            false
        }
    }

    fun show(): Boolean {
        if (!Settings.canDrawOverlays(context) || !prepare()) return false
        val window = current ?: return false
        val app = context.ma
        val fullscreen = verificationCard == null && app.settings.value.displayMode == DisplayMode.FULLSCREEN
        val params = window.params
        params.width = WindowManager.LayoutParams.MATCH_PARENT
        params.height = if (fullscreen) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT
        params.gravity = when {
            passiveHint -> Gravity.TOP
            fullscreen -> Gravity.CENTER
            else -> Gravity.BOTTOM
        }
        params.alpha = 1f
        params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (passiveHint) {
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            // Keep taps on the launcher eligible for delivery through this overlay on Android 12+.
            params.alpha = 0.8f
        }
        if (fullscreen) params.flags = params.flags or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (app.settings.value.keepScreenOn && app.engine.state.value.activeBreak != null) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }
        return try {
            window.manager.updateViewLayout(window.view, params)
            window.view.visibility = View.VISIBLE
            showing = true
            true
        } catch (_: IllegalArgumentException) {
            close()
            false
        } catch (_: SecurityException) {
            close()
            false
        }
    }

    fun hide() {
        val window = current ?: return
        if (!showing) return
        showing = false
        window.view.visibility = View.INVISIBLE
        window.params.width = 1
        window.params.height = 1
        window.params.alpha = 0f
        window.params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        if (runCatching { window.manager.updateViewLayout(window.view, window.params) }.isFailure) close()
    }

    private fun startBreak() {
        val overlay = current ?: return
        val app = context.ma
        app.engine.onBreakPresented()
        if (app.settings.value.keepScreenOn) {
            overlay.params.flags = overlay.params.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            runCatching { overlay.manager.updateViewLayout(overlay.view, overlay.params) }
        }
    }

    fun close() {
        val previous = current ?: return
        current = null
        showing = false
        runCatching { previous.manager.removeViewImmediate(previous.view) }
        previous.host.detach()
    }

    private class OverlayHost : SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry get() = controller.savedStateRegistry

        fun attach() {
            controller.performAttach()
            controller.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun detach() { registry.currentState = Lifecycle.State.DESTROYED }
    }
}
