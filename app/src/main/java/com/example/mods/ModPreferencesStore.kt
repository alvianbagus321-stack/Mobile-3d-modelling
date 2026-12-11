package com.example.mods

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.modPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meshforge_mod_prefs"
)

/**
 * Persists enabled/disabled state per mod ID in Android DataStore Preferences.
 */
class ModPreferencesStore(
    private val context: Context
) {
    suspend fun getEnabledMap(): Map<String, Boolean> {
        val prefs = context.modPreferencesDataStore.data.first()
        val result = mutableMapOf<String, Boolean>()
        for ((key, value) in prefs.asMap()) {
            if (key.name.startsWith(KEY_PREFIX) && value is Boolean) {
                result[key.name.removePrefix(KEY_PREFIX)] = value
            }
        }
        return result
    }

    suspend fun setModEnabled(modId: String, enabled: Boolean) {
        val key = booleanPreferencesKey("$KEY_PREFIX$modId")
        context.modPreferencesDataStore.edit { prefs ->
            prefs[key] = enabled
        }
    }

    suspend fun removeModState(modId: String) {
        val key = booleanPreferencesKey("$KEY_PREFIX$modId")
        context.modPreferencesDataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    companion object {
        private const val KEY_PREFIX = "mod_enabled_"
    }
}
