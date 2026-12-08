package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ecoDataStore: DataStore<Preferences> by preferencesDataStore(name = "ecopulse_prefs")

class PreferencesStore(context: Context) {
    private val dataStore = context.applicationContext.ecoDataStore

    companion object {
        private val DARK_MODE_MODE = stringPreferencesKey("dark_mode_mode") // "SYSTEM", "DARK", "LIGHT"
        private val SIMULATION_MODE = booleanPreferencesKey("simulation_mode")
        private val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
    }

    val darkModeFlow: Flow<Boolean?> = dataStore.data.map { prefs ->
        when (prefs[DARK_MODE_MODE]) {
            "DARK" -> true
            "LIGHT" -> false
            else -> null
        }
    }

    val simulationModeFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[SIMULATION_MODE] ?: false
    }

    val remindersEnabledFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[REMINDERS_ENABLED] ?: true
    }

    suspend fun setDarkMode(darkOverride: Boolean?) {
        dataStore.edit { prefs ->
            prefs[DARK_MODE_MODE] = when (darkOverride) {
                true -> "DARK"
                false -> "LIGHT"
                null -> "SYSTEM"
            }
        }
    }

    suspend fun setSimulationMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[SIMULATION_MODE] = enabled
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[REMINDERS_ENABLED] = enabled
        }
    }
}
