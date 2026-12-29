package com.example.federaltv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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

    LaunchedEffect(state.isChannelsOpen, state.isEpgOpen, state.isSettingsOpen, isInfoBarVisible, state.isLoading) {
        when {
            state.isChannelsOpen -> runCatching { channelsFocus.requestFocus() }
            state.isEpgOpen -> runCatching { epgFocus.requestFocus() }
            state.isSettingsOpen -> runCatching { settingsFocus.requestFocus() }
            else -> runCatching { rootFocus.requestFocus() }
        }
    }

    if (state.isLoading) {
        Column(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(color = Color.White)
            Spacer(Modifier.height(16.dp))
            Text(state.loadingStep, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    if (state.errorMessage != null) {
        BackHandler(enabled = state.isSettingsOpen) { viewModel.setSettingsOpen(false) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ErrorOverlay(state.errorMessage!!, { viewModel.loadChannels() }, { viewModel.setSettingsOpen(true) })
            AnimatedVisibility(state.isSettingsOpen, Modifier.align(Alignment.CenterEnd), slideInHorizontally { it }, slideOutHorizontally { it }) {
                StreamSettingsPanel(viewModel.playerManager, state.customM3uUrl, state.customEpgUrl, state.selectedRegionId, state.resizeMode, settingsFocus, { m, e -> viewModel.updatePlaylistSettings(m, e) }, { viewModel.selectRegion(it) }, { viewModel.setResizeMode(it) }, { viewModel.setSettingsOpen(false) })
            }
        }
        return
    }

    val currentChannel = state.channels[state.currentIndex]
    val anyPanelOpen = state.isChannelsOpen || state.isEpgOpen || state.isSettingsOpen

    BackHandler(enabled = anyPanelOpen) { viewModel.closeAllPanels() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .tvRemoteAndTouch(
                anyPanelOpen = anyPanelOpen,
                isSettingsOpen = state.isSettingsOpen,
                isInfoBarVisible = isInfoBarVisible,
                onOpenChannels = { viewModel.setChannelsOpen(true) },
                onOpenEpg = { viewModel.setEpgOpen(true) },
                onToggleSettings = { viewModel.setSettingsOpen(!state.isSettingsOpen) },
                onClosePanels = { viewModel.closeAllPanels() },
                onShowInfoBar = { infoBarTrigger++ },
                onPrevChannel = { viewModel.prevChannel() },
                onNextChannel = { viewModel.nextChannel() }
            )
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = viewModel.playerManager.player
                    useController = false
                    resizeMode = state.resizeMode
                }
            },
            update = { view -> view.resizeMode = state.resizeMode },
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
                    onOpenChannels = { viewModel.setChannelsOpen(true) },
                    onOpenEpg = { viewModel.setEpgOpen(true) },
                    onOpenSettings = { viewModel.setSettingsOpen(true) },
                    onEnterPip = onEnterPip
                )
            }

            AnimatedVisibility(state.isChannelsOpen, enter = slideInHorizontally { -it }, exit = slideOutHorizontally { -it }) {
                ChannelsMenuPanel(state.channels, state.currentIndex, nowSec, channelsFocus) { idx ->
                    viewModel.playLiveChannel(idx); viewModel.closeAllPanels()
                }
            }

            AnimatedVisibility(state.isEpgOpen, Modifier.align(Alignment.CenterEnd), slideInHorizontally { it }, slideOutHorizontally { it }) {
                EpgPanel(currentChannel, nowSec, epgFocus, { viewModel.playLiveChannel(state.currentIndex); viewModel.closeAllPanels() }, { viewModel.playArchiveProgram(currentChannel, it); viewModel.closeAllPanels() }, { viewModel.closeAllPanels() })
            }

            AnimatedVisibility(state.isSettingsOpen, Modifier.align(Alignment.CenterEnd), slideInHorizontally { it }, slideOutHorizontally { it }) {
                StreamSettingsPanel(viewModel.playerManager, state.customM3uUrl, state.customEpgUrl, state.selectedRegionId, state.resizeMode, settingsFocus, { m, e -> viewModel.updatePlaylistSettings(m, e) }, { viewModel.selectRegion(it) }, { viewModel.setResizeMode(it) }, { viewModel.closeAllPanels() })
            }
        }
    }
}
