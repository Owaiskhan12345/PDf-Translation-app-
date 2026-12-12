package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PreferredLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smart_reader_prefs"
)

data class ReaderPreferences(
    val fontSizeSp: Float = 18f,
    val darkReaderMode: Boolean = false,
    val serifFont: Boolean = true,
    val preferredLanguage: PreferredLanguage = PreferredLanguage.BOTH
)

class ReaderPreferencesDataStore(context: Context) {
    private val dataStore = context.applicationContext.readerPrefsDataStore

    private object Keys {
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val DARK_READER_MODE = booleanPreferencesKey("dark_reader_mode")
        val SERIF_FONT = booleanPreferencesKey("serif_font")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
    }

    val preferencesFlow: Flow<ReaderPreferences> = dataStore.data.map { prefs ->
        ReaderPreferences(
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 18f).coerceIn(14f, 28f),
            darkReaderMode = prefs[Keys.DARK_READER_MODE] ?: false,
            serifFont = prefs[Keys.SERIF_FONT] ?: true,
            preferredLanguage = PreferredLanguage.fromRaw(prefs[Keys.PREFERRED_LANGUAGE])
        )
    }

    suspend fun setFontSize(fontSizeSp: Float) {
        dataStore.edit { it[Keys.FONT_SIZE_SP] = fontSizeSp.coerceIn(14f, 28f) }
    }

    suspend fun setDarkReaderMode(enabled: Boolean) {
        dataStore.edit { it[Keys.DARK_READER_MODE] = enabled }
    }

    suspend fun setSerifFont(enabled: Boolean) {
        dataStore.edit { it[Keys.SERIF_FONT] = enabled }
    }

    suspend fun setPreferredLanguage(language: PreferredLanguage) {
        dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language.name }
    }
}
