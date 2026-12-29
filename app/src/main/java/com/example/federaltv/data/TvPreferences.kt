package com.example.federaltv.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "tv_settings")

class TvPreferences(private val context: Context) {
    private val lastChannelKey = stringPreferencesKey("last_channel_id")
    private val customM3uKey = stringPreferencesKey("custom_m3u_url")
    private val customEpgKey = stringPreferencesKey("custom_epg_url")
    private val selectedRegionKey = stringPreferencesKey("selected_region_id")
    private val resizeModeKey = intPreferencesKey("player_resize_mode")

    val lastChannelId: Flow<String?> = context.dataStore.data.map { it[lastChannelKey] }
    val customM3uUrl: Flow<String> = context.dataStore.data.map { it[customM3uKey].orEmpty() }
    val customEpgUrl: Flow<String> = context.dataStore.data.map { it[customEpgKey].orEmpty() }
    val selectedRegionId: Flow<String> = context.dataStore.data.map { it[selectedRegionKey] ?: "tat" }
    val resizeMode: Flow<Int> = context.dataStore.data.map { it[resizeModeKey] ?: 0 }

    suspend fun saveLastChannelId(id: String) {
        context.dataStore.edit { it[lastChannelKey] = id }
    }

    suspend fun savePlaylistUrls(m3uUrl: String, epgUrl: String) {
        context.dataStore.edit {
            it[customM3uKey] = m3uUrl.trim()
            it[customEpgKey] = epgUrl.trim()
        }
    }

    suspend fun saveSelectedRegion(regionId: String) {
        context.dataStore.edit { it[selectedRegionKey] = regionId }
    }

    suspend fun saveResizeMode(mode: Int) {
        context.dataStore.edit { it[resizeModeKey] = mode }
    }
}
