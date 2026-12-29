package com.example.federaltv.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "tv_settings")

class TvPreferences(private val context: Context) {
    private val lastChannelKey = stringPreferencesKey("last_channel_id")

    val lastChannelId: Flow<String?> = context.dataStore.data.map { it[lastChannelKey] }

    suspend fun saveLastChannelId(id: String) {
        context.dataStore.edit { it[lastChannelKey] = id }
    }
}
