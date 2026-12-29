package com.example.federaltv.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.federaltv.data.EpgProgram
import com.example.federaltv.data.PlaylistRepository
import com.example.federaltv.data.TvChannel
import com.example.federaltv.data.TvPreferences
import com.example.federaltv.player.TvPlayerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TvUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val channels: List<TvChannel> = emptyList(),
    val currentIndex: Int = 0,
    val archiveProgramTitle: String? = null
)

class TvViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = TvPreferences(application)
    private val repository = PlaylistRepository()
    val playerManager = TvPlayerManager(application)

    private val _uiState = MutableStateFlow(TvUiState())
    val uiState: StateFlow<TvUiState> = _uiState.asStateFlow()

    init {
        loadChannels()
    }

    fun loadChannels() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.loadChannelsWithEpg() }
                .onSuccess { list ->
                    if (list.isEmpty()) {
                        _uiState.update { it.copy(isLoading = false, errorMessage = "Плейлист пуст") }
                        return@onSuccess
                    }
                    val savedId = prefs.lastChannelId.firstOrNull()
                    val startIndex = list.indexOfFirst { it.id == savedId }.coerceAtLeast(0)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            channels = list,
                            currentIndex = startIndex,
                            archiveProgramTitle = null
                        )
                    }
                    playLiveChannel(startIndex)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Ошибка загрузки плейлиста: ${err.localizedMessage ?: "нет сети"}"
                        )
                    }
                }
        }
    }

    fun playLiveChannel(index: Int) {
        val list = _uiState.value.channels
        if (index !in list.indices) return
        val channel = list[index]
        _uiState.update { it.copy(currentIndex = index, archiveProgramTitle = null) }
        playerManager.playUrl(channel.streamUrl)
        viewModelScope.launch { prefs.saveLastChannelId(channel.id) }
    }

    fun playArchiveProgram(channel: TvChannel, program: EpgProgram) {
        _uiState.update { it.copy(archiveProgramTitle = program.title) }
        playerManager.playUrl(channel.buildArchiveUrl(program))
    }

    fun nextChannel() {
        val size = _uiState.value.channels.size
        if (size > 0) playLiveChannel((_uiState.value.currentIndex + 1) % size)
    }

    fun prevChannel() {
        val size = _uiState.value.channels.size
        if (size > 0) playLiveChannel((_uiState.value.currentIndex - 1 + size) % size)
    }

    override fun onCleared() {
        playerManager.release()
        super.onCleared()
    }
}
