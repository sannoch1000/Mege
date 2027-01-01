package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.ExportFps
import com.example.model.ExportQuality
import com.example.model.ExportResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "video_merger_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = stringPreferencesKey("default_fps")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val DEFAULT_TRANSITIONS = booleanPreferencesKey("default_transitions")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val res = prefs[Keys.DEFAULT_RESOLUTION]?.let {
            runCatching { ExportResolution.valueOf(it) }.getOrNull()
        } ?: ExportResolution.FHD_1080P

        val fps = prefs[Keys.DEFAULT_FPS]?.let {
            runCatching { ExportFps.valueOf(it) }.getOrNull()
        } ?: ExportFps.FPS_30

        val quality = prefs[Keys.DEFAULT_QUALITY]?.let {
            runCatching { ExportQuality.valueOf(it) }.getOrNull()
        } ?: ExportQuality.HIGH

        val transitions = prefs[Keys.DEFAULT_TRANSITIONS] ?: false

        AppSettings(
            defaultResolution = res,
            defaultFps = fps,
            defaultQuality = quality,
            defaultTransitions = transitions
        )
    }

    suspend fun updateDefaultResolution(resolution: ExportResolution) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_RESOLUTION] = resolution.name }
    }

    suspend fun updateDefaultFps(fps: ExportFps) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_FPS] = fps.name }
    }

    suspend fun updateDefaultQuality(quality: ExportQuality) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_QUALITY] = quality.name }
    }

    suspend fun updateDefaultTransitions(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_TRANSITIONS] = enabled }
    }
}
