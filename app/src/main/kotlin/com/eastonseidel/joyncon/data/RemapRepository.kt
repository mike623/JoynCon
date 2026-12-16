package com.eastonseidel.joyncon.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.eastonseidel.joyncon.joycon.DefaultMapping
import com.eastonseidel.joyncon.model.RemapConfig
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "joyncon_prefs")
private val KEY_REMAP_JSON = stringPreferencesKey("remap_config_json")

private val json = Json { ignoreUnknownKeys = true }

class RemapRepository(private val context: Context) {

    val configFlow = context.dataStore.data.map { prefs -> decode(prefs[KEY_REMAP_JSON]) }

    suspend fun update(transform: (RemapConfig) -> RemapConfig) {
        context.dataStore.edit { prefs ->
            val updated = transform(decode(prefs[KEY_REMAP_JSON]))
            prefs[KEY_REMAP_JSON] = json.encodeToString(RemapConfig.serializer(), updated)
        }
    }

    suspend fun resetToDefault() {
        update { RemapConfig(entries = DefaultMapping.entries) }
    }

    private fun decode(raw: String?): RemapConfig =
        raw?.let { runCatching { json.decodeFromString(RemapConfig.serializer(), it) }.getOrNull() }
            ?: RemapConfig(entries = DefaultMapping.entries)
}
