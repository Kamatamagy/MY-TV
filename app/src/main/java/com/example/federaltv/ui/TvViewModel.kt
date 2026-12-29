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
