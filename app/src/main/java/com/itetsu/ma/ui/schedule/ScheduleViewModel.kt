package com.itetsu.ma.ui.schedule

import androidx.lifecycle.ViewModel
import com.itetsu.ma.core.model.BreakKind
import com.itetsu.ma.core.model.Schedule
import com.itetsu.ma.core.model.SettingsValidator
import com.itetsu.ma.data.AppContainer

class ScheduleViewModel(private val app: AppContainer) : ViewModel() {
    fun changePlan(kind: BreakKind, transform: (Schedule) -> Schedule) {
        app.edit {
            if (kind == BreakKind.MICRO) it.copy(micro = transform(it.micro))
            else it.copy(long = transform(it.long))
        }
    }

    fun save(micro: Schedule, long: Schedule) {
        if (!SettingsValidator.isValid(micro) || !SettingsValidator.isValid(long)) return
        app.edit {
            it.copy(micro = it.micro.copy(intervalSec = micro.intervalSec, durationSec = micro.durationSec),
                long = it.long.copy(intervalSec = long.intervalSec, durationSec = long.durationSec))
        }
    }

    fun setStrict(kind: BreakKind, enable: Boolean) {
        if (app.engine.state.value.currentBreak != null) return
        app.sound.vibrate(app.settings.value, heavy = enable)
        changePlan(kind) { it.copy(strict = enable) }
    }
}
