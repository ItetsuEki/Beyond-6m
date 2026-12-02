package com.itetsu.ma.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.itetsu.ma.R
import com.itetsu.ma.core.model.MaSettings
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.ui.components.MaPage
import com.itetsu.ma.ui.onboarding.LanguageChoices

@Composable
fun LanguageScreen(app: AppContainer, settings: MaSettings, back: () -> Unit) {
    MaPage(stringResource(R.string.settings_language)) {
        SettingsBack(back)
        LanguageChoices(settings.locale) { locale -> app.edit { it.copy(locale = locale) } }
    }
}
