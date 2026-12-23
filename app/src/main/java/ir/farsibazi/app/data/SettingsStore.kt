package ir.farsibazi.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

data class Settings(val fontScale: Float = 1f, val font: String = "vazirmatn")

private val Context.dataStore by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private val scaleKey = floatPreferencesKey("font_scale")
    private val fontKey = stringPreferencesKey("font")

    val settings: Flow<Settings> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { Settings(it[scaleKey] ?: 1f, it[fontKey] ?: "vazirmatn") }

    suspend fun setFontScale(value: Float) { context.dataStore.edit { it[scaleKey] = value } }
    suspend fun setFont(value: String) { context.dataStore.edit { it[fontKey] = value } }
}
