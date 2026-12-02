package com.itetsu.ma.engine

import com.itetsu.ma.core.model.BreakKind
import com.itetsu.ma.core.model.EngineState
import com.itetsu.ma.core.model.MaSettings
import com.itetsu.ma.core.model.SessionState

data class SessionNotice(
    val session: SessionState,
    val interactive: Boolean,
    val inBreak: Boolean,
    val kind: BreakKind?,
    val remainingSec: Int?,
    val canPause: Boolean,
) {
    companion object {
        fun from(state: EngineState, settings: MaSettings, interactive: Boolean): SessionNotice {
            val current = state.currentBreak
            val running = state.session == SessionState.RUNNING
            val kind = if (running && interactive && current == null) {
                BreakKind.entries.filter { settings.schedule(it).enabled }.minByOrNull(state::remaining)
            } else null
            return SessionNotice(state.session, interactive, current != null, kind, kind?.let(state::remaining),
                running && current?.strict != true)
        }
    }
}
