package com.example.federaltv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

@Composable
fun TvMainScreen(viewModel: TvViewModel) {
    val state by viewModel.uiState.collectAsState()
    var isChannelsMenuOpen by remember { mutableStateOf(false) }
    var isEpgOpen by remember { mutableStateOf(false) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }

    val rootFocus = remember { FocusRequester() }
    val channelsFocus = remember { FocusRequester() }
    val epgFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowSec = System.currentTimeMillis() / 1000
        }
    }

    LaunchedEffect(isChannelsMenuOpen, isEpgOpen, isSettingsOpen, state.isLoading) {
        when {
            isChannelsMenuOpen -> runCatching { channelsFocus.requestFocus() }
            isEpgOpen -> runCatching { epgFocus.requestFocus() }
            isSettingsOpen -> runCatching { settingsFocus.requestFocus() }
            else -> runCatching { rootFocus.requestFocus() }
        }
    }

    if (state.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Text("Загрузка плейлиста и EPG...", color = Color.White, style = MaterialTheme.typography.headlineSmall)
        }
        return
    }

    if (state.errorMessage != null) {
        BackHandler(enabled = isSettingsOpen) { isSettingsOpen = false }
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            ErrorOverlay(
                message = state.errorMessage!!,
                onRetry = { viewModel.loadChannels() },
                onOpenSettings = { isSettingsOpen = true }
            )
            AnimatedVisibility(
                visible = isSettingsOpen,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it }
            ) {
                StreamSettingsPanel(
                    playerManager = viewModel.playerManager,
                    currentM3uUrl = state.customM3uUrl,
                    currentEpgUrl = state.customEpgUrl,
                    selectedRegionId = state.selectedRegionId,
                    focusRequester = settingsFocus,
                    onSaveUrls = { m3u, epg -> viewModel.updatePlaylistSettings(m3u, epg) },
                    onSelectRegion = { viewModel.selectRegion(it) },
                    onClose = { isSettingsOpen = false }
                )
            }
        }
        return
    }

    val currentChannel = state.channels[state.currentIndex]
    val anyPanelOpen = isChannelsMenuOpen || isEpgOpen || isSettingsOpen

    BackHandler(enabled = anyPanelOpen) {
        isChannelsMenuOpen = false
        isEpgOpen = false
        isSettingsOpen = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.DirectionLeft -> {
                        if (!anyPanelOpen) { isChannelsMenuOpen = true; true } else false
                    }
                    Key.DirectionRight -> {
                        if (!isSettingsOpen) { isChannelsMenuOpen = false; isEpgOpen = true; true } else false
                    }
                    Key.Menu, Key.ProgramYellow, Key.Info -> {
                        isChannelsMenuOpen = false; isEpgOpen = false; isSettingsOpen = !isSettingsOpen; true
                    }
                    Key.DirectionUp, Key.ChannelUp -> {
                        if (!anyPanelOpen) { viewModel.prevChannel(); true } else false
                    }
                    Key.DirectionDown, Key.ChannelDown -> {
                        if (!anyPanelOpen) { viewModel.nextChannel(); true } else false
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { ctx -> PlayerView(ctx).apply { player = viewModel.playerManager.player; useController = false } },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(anyPanelOpen) {
                    detectTapGestures {
                        if (anyPanelOpen) {
                            isChannelsMenuOpen = false
                            isEpgOpen = false
                            isSettingsOpen = false
                        } else {
                            isChannelsMenuOpen = true
                        }
                    }
                }
                .pointerInput(anyPanelOpen) {
                    var dragDelta = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragDelta = 0f },
                        onVerticalDrag = { _, amount -> dragDelta += amount },
                        onDragEnd = {
                            if (!anyPanelOpen && kotlin.math.abs(dragDelta) > 80f) {
                                if (dragDelta < 0) viewModel.nextChannel() else viewModel.prevChannel()
                            }
                        }
                    )
                }
        )

        state.statusBanner?.let {
            StatusBannerOverlay(text = it, modifier = Modifier.align(Alignment.TopCenter))
        }

        if (!anyPanelOpen) {
            BottomInfoBar(
                channel = currentChannel,
                channelNumber = state.currentIndex + 1,
                currentProgram = currentChannel.currentProgram(nowSec),
                archiveTitle = state.archiveProgramTitle,
                nowSec = nowSec,
                onOpenChannels = { isChannelsMenuOpen = true },
                onOpenEpg = { isEpgOpen = true },
                onOpenSettings = { isSettingsOpen = true },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        AnimatedVisibility(visible = isChannelsMenuOpen, enter = slideInHorizontally { -it }, exit = slideOutHorizontally { -it }) {
            ChannelsMenuPanel(
                channels = state.channels,
                currentIndex = state.currentIndex,
                nowSec = nowSec,
                focusRequester = channelsFocus,
                onSelectChannel = { index -> viewModel.playLiveChannel(index); isChannelsMenuOpen = false }
            )
        }

        AnimatedVisibility(visible = isEpgOpen, modifier = Modifier.align(Alignment.CenterEnd), enter = slideInHorizontally { it }, exit = slideOutHorizontally { it }) {
            EpgPanel(
                channel = currentChannel,
                nowSec = nowSec,
                focusRequester = epgFocus,
                onPlayLive = { viewModel.playLiveChannel(state.currentIndex); isEpgOpen = false },
                onPlayArchive = { program -> viewModel.playArchiveProgram(currentChannel, program); isEpgOpen = false },
                onClose = { isEpgOpen = false }
            )
        }

        AnimatedVisibility(visible = isSettingsOpen, modifier = Modifier.align(Alignment.CenterEnd), enter = slideInHorizontally { it }, exit = slideOutHorizontally { it }) {
            StreamSettingsPanel(
                playerManager = viewModel.playerManager,
                currentM3uUrl = state.customM3uUrl,
                currentEpgUrl = state.customEpgUrl,
                selectedRegionId = state.selectedRegionId,
                focusRequester = settingsFocus,
                onSaveUrls = { m3u, epg -> viewModel.updatePlaylistSettings(m3u, epg) },
                onSelectRegion = { viewModel.selectRegion(it) },
                onClose = { isSettingsOpen = false }
            )
        }
    }
}
