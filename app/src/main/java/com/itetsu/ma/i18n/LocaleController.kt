package com.itetsu.ma.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object LocaleController {
    fun context(base: Context): Context {
        val app = AppCompatDelegate.getApplicationLocales()
        if (app.isEmpty) return base
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList.forLanguageTags(app.toLanguageTags()))
        return base.createConfigurationContext(config)
    }

    fun apply(locale: String) {
        val wanted = if (locale == "system") LocaleListCompat.getEmptyLocaleList()
        else LocaleListCompat.forLanguageTags(locale)
        if (AppCompatDelegate.getApplicationLocales() != wanted) AppCompatDelegate.setApplicationLocales(wanted)
    }
}
