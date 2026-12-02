package com.itetsu.ma.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itetsu.ma.R
import com.itetsu.ma.core.model.*
import com.itetsu.ma.core.util.currentLocale
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.ui.components.MaCard
import com.itetsu.ma.ui.components.MaPage
import com.itetsu.ma.ui.schedule.MaSwitch
import java.text.NumberFormat

@Composable
fun SoundScreen(app: AppContainer, settings: MaSettings, back: () -> Unit) {
    val percent = NumberFormat.getPercentInstance(currentLocale()).format(settings.volume)
    MaPage(stringResource(R.string.settings_sound)) {
        SettingsBack(back)
        MaSwitch(stringResource(R.string.settings_sound_enabled), settings.soundEnabled) { v ->
            app.edit { it.copy(soundEnabled = v) }
        }
        MaSwitch(stringResource(R.string.settings_haptics), settings.haptics) { v -> app.edit { it.copy(haptics = v) } }
        Text(stringResource(R.string.settings_volume) + " · " + percent)
        Slider(settings.volume, { v -> app.edit { it.copy(volume = v) } })
        val names = listOf(R.string.sound_bowl, R.string.sound_wood, R.string.sound_drop, R.string.sound_chime,
            R.string.sound_breath, R.string.sound_koto, R.string.sound_none)
        for (isStart in listOf(true, false)) MaCard {
            Text(stringResource(if (isStart) R.string.settings_start_sound else R.string.settings_end_sound),
                style = MaterialTheme.typography.titleMedium)
            for ((sound, label) in SettingsValidator.sounds.zip(names)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    FilterChip((if (isStart) settings.startSound else settings.endSound) == sound,
                        onClick = { app.edit { if (isStart) it.copy(startSound = sound) else it.copy(endSound = sound) } },
                        label = { Text(stringResource(label)) })
                    TextButton(enabled = sound != "none" && settings.soundEnabled && settings.volume > 0,
                        onClick = { app.sound.play(sound, settings) }) {
                        Text(stringResource(R.string.common_preview))
                    }
                }
            }
        }
    }
}
