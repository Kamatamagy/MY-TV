package com.example.federaltv.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

fun Modifier.tvRemoteAndTouch(
    anyPanelOpen: Boolean,
    isSettingsOpen: Boolean,
    isInfoBarVisible: Boolean,
    onOpenChannels: () -> Unit,
    onOpenEpg: () -> Unit,
    onToggleSettings: () -> Unit,
    onClosePanels: () -> Unit,
    onShowInfoBar: () -> Unit,
    onPrevChannel: () -> Unit,
    onNextChannel: () -> Unit
): Modifier = this
    .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.DirectionCenter, Key.Enter, Key.DirectionLeft -> {
                if (!anyPanelOpen) { onOpenChannels(); true } else false
            }
            Key.DirectionRight -> {
                if (!isSettingsOpen) { onOpenEpg(); true } else false
            }
            Key.Menu, Key.ProgramYellow -> {
                onToggleSettings(); true
            }
            Key.Info -> {
                onShowInfoBar(); true
            }
            Key.DirectionUp, Key.ChannelUp -> {
                if (!anyPanelOpen) { onPrevChannel(); true } else false
            }
            Key.DirectionDown, Key.ChannelDown -> {
                if (!anyPanelOpen) { onNextChannel(); true } else false
            }
            else -> false
        }
    }
    .pointerInput(anyPanelOpen, isInfoBarVisible) {
        detectTapGestures {
            when {
                anyPanelOpen -> onClosePanels()
                !isInfoBarVisible -> onShowInfoBar()
                else -> onOpenChannels()
            }
        }
    }
    .pointerInput(anyPanelOpen) {
        var dragDelta = 0f
        detectVerticalDragGestures(
            onDragStart = { dragDelta = 0f },
            onVerticalDrag = { _, amount -> dragDelta += amount },
            onDragEnd = {
                if (!anyPanelOpen && abs(dragDelta) > 80f) {
                    if (dragDelta < 0) onNextChannel() else onPrevChannel()
                }
            }
        )
    }
