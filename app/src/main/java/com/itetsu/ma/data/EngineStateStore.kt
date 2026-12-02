package com.itetsu.ma.data

import kotlinx.serialization.encodeToString
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.itetsu.ma.core.model.PersistedEngineState
import com.itetsu.ma.core.model.SessionState
import kotlinx.coroutines.flow.first

private val Context.engineData by preferencesDataStore("ma_engine")

class EngineStateStore(context: Context) {
    private val data = context.applicationContext.engineData
    private val key = stringPreferencesKey("state")

    suspend fun read(): PersistedEngineState? = decode(data.data.first()[key])

    suspend fun write(value: PersistedEngineState) {
        data.edit { it[key] = MaJson.encodeToString(value) }
    }

    suspend fun pauseAtBoot() {
        data.edit { prefs ->
            val saved = decode(prefs[key]) ?: return@edit
            if (saved.state.session != SessionState.STOPPED) {
                prefs[key] = MaJson.encodeToString(saved.copy(
                    state = saved.state.copy(session = SessionState.PAUSED_USER),
                    pausedByBoot = true,
                ))
            }
        }
    }

    suspend fun clear() { data.edit { it.clear() } }

    private fun decode(value: String?): PersistedEngineState? =
        value?.let { runCatching { MaJson.decodeFromString<PersistedEngineState>(it) }.getOrNull() }
}
