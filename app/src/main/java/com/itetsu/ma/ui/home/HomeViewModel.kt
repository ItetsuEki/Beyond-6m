package com.itetsu.ma.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import com.itetsu.ma.core.model.BreakKind
import com.itetsu.ma.core.model.SessionState
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.engine.SessionService

class HomeViewModel(private val app: AppContainer) : ViewModel() {
    fun sessionControl(context: Context) {
        when (app.engine.state.value.session) {
            SessionState.STOPPED -> SessionService.ensure(context, true)
            SessionState.RUNNING -> app.engine.pauseSession()
            else -> {
                app.engine.resumeSession()
                SessionService.ensure(context)
            }
        }
    }

    fun takeBreak(context: Context, kind: BreakKind) {
        SessionService.ensure(context)
        app.engine.requestBreak(kind)
    }

    fun stopSession() = app.engine.stopSession()
}
