package com.example.federaltv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Button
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
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Загрузка каналов...",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall
            )
        }
        return
    }

    if (state.errorMessage != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(state.errorMessage!!, color = Color.White)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { viewModel.loadChannels() }) {
                Text("Повторить")
            }
        }
        return
    }

    val currentChannel = state.channels[state.currentIndex]
    val currentProgram = currentChannel.currentProgram(nowSec)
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
                        if (!anyPanelOpen) {
                            isChannelsMenuOpen = true
                            true
                        } else false
                    }
                    Key.DirectionRight -> {
                        if (!isSettingsOpen) {
                            isChannelsMenuOpen = false
                            isEpgOpen = true
                            true
                        } else false
                    }
                    Key.Menu, Key.ProgramYellow, Key.Info -> {
                        isChannelsMenuOpen = false
                        isEpgOpen = false
                        isSettingsOpen = !isSettingsOpen
                        true
                    }
                    Key.DirectionUp, Key.ChannelUp -> {
                        if (!anyPanelOpen) {
                            viewModel.prevChannel()
                            true
                        } else false
                    }
                    Key.DirectionDown, Key.ChannelDown -> {
                        if (!anyPanelOpen) {
                            viewModel.nextChannel()
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = viewModel.playerManager.player
                    useController = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!anyPanelOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xB3000000))
                    .padding(horizontal = 32.dp, vertical = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ChannelLogo(
                        logoUrl = currentChannel.logoUrl,
                        title = currentChannel.title,
                        modifier = Modifier.size(56.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val modeTag = if (state.archiveProgramTitle != null) " [АРХИВ]" else ""
                        Text(
                            text = "${state.currentIndex + 1}. ${currentChannel.title}$modeTag",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = state.archiveProgramTitle ?: currentProgram?.title ?: "Нет данных EPG",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (state.archiveProgramTitle == null && currentProgram != null) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { currentProgram.progress(nowSec) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isChannelsMenuOpen,
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it }
        ) {
            ChannelsMenuPanel(
                channels = state.channels,
                currentIndex = state.currentIndex,
                nowSec = nowSec,
                focusRequester = channelsFocus,
                onSelectChannel = { index ->
                    viewModel.playLiveChannel(index)
                    isChannelsMenuOpen = false
                }
            )
        }

        AnimatedVisibility(
            visible = isEpgOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it },
            exit = slideOutHorizontally { it }
        ) {
            EpgPanel(
                channel = currentChannel,
                nowSec = nowSec,
                focusRequester = epgFocus,
                onPlayLive = {
                    viewModel.playLiveChannel(state.currentIndex)
                    isEpgOpen = false
                },
                onPlayArchive = { program ->
                    viewModel.playArchiveProgram(currentChannel, program)
                    isEpgOpen = false
                },
                onClose = { isEpgOpen = false }
            )
        }

        AnimatedVisibility(
            visible = isSettingsOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it },
            exit = slideOutHorizontally { it }
        ) {
            StreamSettingsPanel(
                playerManager = viewModel.playerManager,
                focusRequester = settingsFocus,
                onClose = { isSettingsOpen = false }
            )
        }
    }
}
