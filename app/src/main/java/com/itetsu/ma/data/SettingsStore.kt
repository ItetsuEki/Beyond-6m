package com.itetsu.ma.data

import kotlinx.serialization.encodeToString
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.itetsu.ma.core.model.MaSettings
import com.itetsu.ma.core.model.SettingsValidator
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.settingsData by preferencesDataStore("ma_settings")
internal val MaJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

class SettingsStore(context: Context) {
    private val data = context.applicationContext.settingsData
    private val key = stringPreferencesKey("settings")
    val settings = data.data.map { decode(it[key]) }.catch {
        if (it is IOException) emit(MaSettings()) else throw it
    }

    suspend fun update(transform: (MaSettings) -> MaSettings) {
        data.edit { prefs ->
            val previous = prefs[key]
            val settings = previous?.let { runCatching { MaJson.decodeFromString<MaSettings>(it) } }
            if (settings?.isFailure == true) prefs[stringPreferencesKey("settings_corrupt")] = requireNotNull(previous)
            prefs[key] = MaJson.encodeToString(SettingsValidator.validate(transform(decode(previous))))
        }
    }

    suspend fun clear() { data.edit { it.clear() } }

    private fun decode(value: String?) = SettingsValidator.validate(
        value?.let { runCatching { MaJson.decodeFromString<MaSettings>(it) }.getOrNull() } ?: MaSettings(),
    )
}
