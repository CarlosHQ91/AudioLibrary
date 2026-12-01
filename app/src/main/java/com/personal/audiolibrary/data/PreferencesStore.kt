package com.personal.audiolibrary.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "audiolibrary_prefs")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val ROOT_FOLDER_URI = stringPreferencesKey("root_folder_uri")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val AUTO_REWIND = booleanPreferencesKey("auto_rewind")
    }

    val rootFolderUri: Flow<String?> = context.dataStore.data.map { it[Keys.ROOT_FOLDER_URI] }
    val skipSilence: Flow<Boolean> = context.dataStore.data.map { it[Keys.SKIP_SILENCE] ?: false }
    val autoRewind: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTO_REWIND] ?: true }

    suspend fun setRootFolderUri(uri: String) {
        context.dataStore.edit { it[Keys.ROOT_FOLDER_URI] = uri }
    }

    suspend fun setSkipSilence(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun setAutoRewind(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_REWIND] = enabled }
    }
}
