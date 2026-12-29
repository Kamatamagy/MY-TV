package com.example.federaltv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

@Composable
fun TvMainScreen(
    viewModel: TvViewModel,
    isInPipMode: Boolean = false,
    onEnterPip: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    var isChannelsOpen by remember { mutableStateOf(false) }
    var isEpgOpen by remember { mutableStateOf(false) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var isInfoBarVisible by remember { mutableStateOf(true) }
    var infoBarTrigger by remember { mutableIntStateOf(0) }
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

    LaunchedEffect(state.currentIndex, state.archiveProgramTitle, infoBarTrigger) {
        isInfoBarVisible = true
        delay(5_000L)
        isInfoBarVisible = false
    }

    LaunchedEffect(isChannelsOpen, isEpgOpen, isSettingsOpen, state.isLoading) {
        when {
            isChannelsOpen -> runCatching { channelsFocus.requestFocus() }
            isEpgOpen -> runCatching { epgFocus.requestFocus() }
            isSettingsOpen -> runCatching { settingsFocus.requestFocus() }
            else -> runCatching { rootFocus.requestFocus() }
        }
    }

    if (state.isLoading) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("Загрузка плейлиста и EPG...", color = Color.White, style = MaterialTheme.typography.headlineSmall)
        }
        return
    }

    if (state.errorMessage != null) {
        BackHandler(enabled = isSettingsOpen) { isSettingsOpen = false }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ErrorOverlay(state.errorMessage!!, { viewModel.loadChannels() }, { isSettingsOpen = true })
            AnimatedVisibility(isSettingsOpen, Modifier.align(Alignment.CenterEnd), slideInHorizontally { it }, slideOutHorizontally { it }) {
                StreamSettingsPanel(viewModel.playerManager, state.customM3uUrl, state.customEpgUrl, state.selectedRegionId, settingsFocus, { m, e -> viewModel.updatePlaylistSettings(m, e) }, { viewModel.selectRegion(it) }, { isSettingsOpen = false })
            }
        }
        return
    }

    val currentChannel = state.channels[state.currentIndex]
    val anyPanelOpen = isChannelsOpen || isEpgOpen || isSettingsOpen

    BackHandler(enabled = anyPanelOpen) {
        isChannelsOpen = false; isEpgOpen = false; isSettingsOpen = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .tvRemoteAndTouch(
                anyPanelOpen = anyPanelOpen,
                isSettingsOpen = isSettingsOpen,
                isInfoBarVisible = isInfoBarVisible,
                onOpenChannels = { isChannelsOpen = true },
                onOpenEpg = { isChannelsOpen = false; isEpgOpen = true },
                onToggleSettings = { isChannelsOpen = false; isEpgOpen = false; isSettingsOpen = !isSettingsOpen },
                onClosePanels = { isChannelsOpen = false; isEpgOpen = false; isSettingsOpen = false },
                onShowInfoBar = { infoBarTrigger++ },
                onPrevChannel = { viewModel.prevChannel() },
                onNextChannel = { viewModel.nextChannel() }
            )
    ) {
        AndroidView(
            factory = { ctx -> PlayerView(ctx).apply { player = viewModel.playerManager.player; useController = false } },
            modifier = Modifier.fillMaxSize()
        )

        if (!isInPipMode) {
            state.statusBanner?.let { StatusBannerOverlay(it, Modifier.align(Alignment.TopCenter)) }

            AnimatedVisibility(!anyPanelOpen && isInfoBarVisible, Modifier.align(Alignment.BottomCenter), fadeIn(), fadeOut()) {
                BottomInfoBar(
                    channel = currentChannel,
                    channelNumber = state.currentIndex + 1,
                    currentProgram = currentChannel.currentProgram(nowSec),
                    archiveTitle = state.archiveProgramTitle,
                    nowSec = nowSec,
                    onOpenChannels = { isChannelsOpen = true },
                    onOpenEpg = { isEpgOpen = true },
                    onOpenSettings = { isSettingsOpen = true },
                    onEnterPip = onEnterPip
                )
            }

            AnimatedVisibility(isChannelsOpen, enter = slideInHorizontally { -it }, exit = slideOutHorizontally { -it }) {
                ChannelsMenuPanel(state.channels, state.currentIndex, nowSec, channelsFocus) { idx ->
                    viewModel.playLiveChannel(idx); isChannelsOpen = false
                }
            }

            AnimatedVisibility(isEpgOpen, Modifier.align(Alignment.CenterEnd), slideInHorizontally { it }, slideOutHorizontally { it }) {
                EpgPanel(currentChannel, nowSec, epgFocus, { viewModel.playLiveChannel(state.currentIndex); isEpgOpen = false }, { viewModel.playArchiveProgram(currentChannel, it); isEpgOpen = false }, { isEpgOpen = false })
            }

            AnimatedVisibility(isSettingsOpen, Modifier.align(Alignment.CenterEnd), slideInHorizontally { it }, slideOutHorizontally { it }) {
                StreamSettingsPanel(viewModel.playerManager, state.customM3uUrl, state.customEpgUrl, state.selectedRegionId, settingsFocus, { m, e -> viewModel.updatePlaylistSettings(m, e) }, { viewModel.selectRegion(it) }, { isSettingsOpen = false })
            }
        }
    }
}
