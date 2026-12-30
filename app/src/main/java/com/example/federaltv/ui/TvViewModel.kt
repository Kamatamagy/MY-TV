package com.example.federaltv.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.federaltv.data.EpgProgram
import com.example.federaltv.data.PlaylistRepository
import com.example.federaltv.data.TvChannel
import com.example.federaltv.data.TvPreferences
import com.example.federaltv.player.TvPlayerManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TvUiState(
    val isLoading: Boolean = true,
    val loadingStep: String = "Подключение к серверу плейлиста...",
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val channels: List<TvChannel> = emptyList(),
    val currentIndex: Int = 0,
    val archiveProgramTitle: String? = null,
    val customM3uUrl: String = "",
    val customEpgUrl: String = "",
    val selectedRegionId: String = "tat",
    val resizeMode: Int = 0,
    val isChannelsOpen: Boolean = false,
    val isEpgOpen: Boolean = false,
    val isSettingsOpen: Boolean = false
)

class TvViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = TvPreferences(application)
    private val repository = PlaylistRepository()

    private var consecutiveFailures = 0
    private var lastDirection = 1
    private var currentStreamAttempt = 0
    private var isStoppedInBackground = false

    val playerManager = TvPlayerManager(application) {
        handleStreamFailure()
    }

    private val _uiState = MutableStateFlow(TvUiState())
    val uiState: StateFlow<TvUiState> = _uiState.asStateFlow()

    init {
        loadChannels()
    }

    fun setChannelsOpen(open: Boolean) {
        _uiState.update { it.copy(isChannelsOpen = open, isEpgOpen = false, isSettingsOpen = false) }
    }

    fun setEpgOpen(open: Boolean) {
        _uiState.update { it.copy(isEpgOpen = open, isChannelsOpen = false, isSettingsOpen = false) }
    }

    fun setSettingsOpen(open: Boolean) {
        _uiState.update { it.copy(isSettingsOpen = open, isChannelsOpen = false, isEpgOpen = false) }
    }

    fun closeAllPanels() {
        _uiState.update { it.copy(isChannelsOpen = false, isEpgOpen = false, isSettingsOpen = false) }
    }

    fun stopPlayback() {
        isStoppedInBackground = true
        playerManager.player.playWhenReady = false
        playerManager.player.stop()
    }

    fun resumePlayback() {
        if (!isStoppedInBackground) return
        isStoppedInBackground = false
        val state = _uiState.value
        if (!state.isLoading && state.errorMessage == null && state.channels.isNotEmpty()) {
            playLiveChannel(state.currentIndex, resetFailures = true)
        }
    }

    fun loadChannels() {
        viewModelScope.launch {
            val savedM3u = prefs.customM3uUrl.firstOrNull().orEmpty()
            val savedEpg = prefs.customEpgUrl.firstOrNull().orEmpty()
            val savedRegion = prefs.selectedRegionId.firstOrNull() ?: "tat"
            val savedResize = prefs.resizeMode.firstOrNull() ?: 0

            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingStep = "Скачивание списка каналов...",
                    errorMessage = null,
                    customM3uUrl = savedM3u,
                    customEpgUrl = savedEpg,
                    selectedRegionId = savedRegion,
                    resizeMode = savedResize
                )
            }

            runCatching { repository.loadChannelsOnly(savedM3u) }
                .onSuccess { rawList ->
                    _uiState.update { it.copy(loadingStep = "Фильтрация и сортировка каналов...") }
                    val filteredList = repository.filterByRegion(rawList, savedRegion)
                    val sortedList = repository.sortByFederalOrder(filteredList, savedRegion)
                    if (sortedList.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Для выбранного региона каналов не найдено"
                            )
                        }
                        return@onSuccess
                    }
                    val savedId = prefs.lastChannelId.firstOrNull()
                    val startIndex = sortedList.indexOfFirst { it.id == savedId }.coerceAtLeast(0)
                    consecutiveFailures = 0
                    isStoppedInBackground = false
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            channels = sortedList,
                            currentIndex = startIndex,
                            archiveProgramTitle = null
                        )
                    }
                    playLiveChannel(startIndex, resetFailures = true)

                    launch {
                        val withEpg = repository.attachEpgInBackground(sortedList, savedEpg)
                        _uiState.update { state ->
                            if (state.channels.size == withEpg.size) state.copy(channels = withEpg) else state
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Ошибка сети: ${err.localizedMessage ?: "нет связи"}"
                        )
                    }
                }
        }
    }

    fun setResizeMode(mode: Int) {
        _uiState.update { it.copy(resizeMode = mode) }
        viewModelScope.launch { prefs.saveResizeMode(mode) }
    }

    fun updatePlaylistSettings(newM3u: String, newEpg: String) {
        viewModelScope.launch {
            prefs.savePlaylistUrls(newM3u, newEpg)
            loadChannels()
        }
    }

    fun selectRegion(regionId: String) {
        viewModelScope.launch {
            prefs.saveSelectedRegion(regionId)
            loadChannels()
        }
    }

    fun playLiveChannel(index: Int, resetFailures: Boolean = true) {
        val list = _uiState.value.channels
        if (index !in list.indices) return
        if (resetFailures) consecutiveFailures = 0

        currentStreamAttempt = 0
        val channel = list[index]
        _uiState.update { it.copy(currentIndex = index, archiveProgramTitle = null) }
        playerManager.playUrl(channel.streamUrl)
        viewModelScope.launch { prefs.saveLastChannelId(channel.id) }
    }

    private fun handleStreamFailure() {
        if (isStoppedInBackground) return
        val list = _uiState.value.channels
        if (list.isEmpty()) return

        val channel = list[_uiState.value.currentIndex]
        val urls = channel.allStreamUrls()
        currentStreamAttempt++

        if (currentStreamAttempt < urls.size && _uiState.value.archiveProgramTitle == null) {
            showBanner("«${channel.title}»: запуск резервного потока (${currentStreamAttempt + 1}/${urls.size})...")
            playerManager.playUrl(urls[currentStreamAttempt])
            return
        }

        consecutiveFailures++
        if (consecutiveFailures >= list.size) {
            showBanner("Нет доступных рабочих потоков в плейлисте")
            return
        }

        val nextIdx = (_uiState.value.currentIndex + lastDirection + list.size) % list.size
        showBanner("Канал «${channel.title}» недоступен — переключение...")
        playLiveChannel(nextIdx, resetFailures = false)
    }

    private fun showBanner(text: String) {
        _uiState.update { it.copy(statusBanner = text) }
        viewModelScope.launch {
            delay(4_000L)
            _uiState.update { if (it.statusBanner == text) it.copy(statusBanner = null) else it }
        }
    }

    fun playArchiveProgram(channel: TvChannel, program: EpgProgram) {
        consecutiveFailures = 0
        currentStreamAttempt = 0
        _uiState.update { it.copy(archiveProgramTitle = program.title) }
        playerManager.playUrl(channel.buildArchiveUrl(program))
    }

    fun nextChannel() {
        val size = _uiState.value.channels.size
        if (size > 0) {
            lastDirection = 1
            playLiveChannel((_uiState.value.currentIndex + 1) % size)
        }
    }

    fun prevChannel() {
        val size = _uiState.value.channels.size
        if (size > 0) {
            lastDirection = -1
            playLiveChannel((_uiState.value.currentIndex - 1 + size) % size)
        }
    }

    override fun onCleared() {
        playerManager.release()
        super.onCleared()
    }
}
