package com.itetsu.ma.ui.`break`

import androidx.lifecycle.ViewModel
import com.itetsu.ma.data.AppContainer

class BreakViewModel(private val app: AppContainer) : ViewModel() {
    val state = app.engine.state

    fun present() = app.engine.onBreakPresented()
    fun skip() = app.engine.skipActiveBreak()

    fun hide() {
        app.breakHidden?.invoke() ?: app.engine.onBreakDismissedBySystem()
    }
}
