package com.example.federaltv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.tv.material3.MaterialTheme
import com.example.federaltv.data.availableRegions
import com.example.federaltv.player.TvPlayerManager

@Composable
fun StreamSettingsPanel(
    playerManager: TvPlayerManager,
    currentM3uUrl: String,
    currentEpgUrl: String,
    selectedRegionId: String,
    currentResizeMode: Int,
    focusRequester: FocusRequester,
    onSaveUrls: (String, String) -> Unit,
    onSelectRegion: (String) -> Unit,
    onSelectResizeMode: (Int) -> Unit,
    onClose: () -> Unit
) {
    val qualities = remember { playerManager.getAvailableQualities() }
    val audios = remember { playerManager.getAvailableAudioTracks() }
    var m3uInput by remember(currentM3uUrl) { mutableStateOf(currentM3uUrl) }
    var epgInput by remember(currentEpgUrl) { mutableStateOf(currentEpgUrl) }

    val resizeOptions = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT to "Оригинал (Fit)",
        AspectRatioFrameLayout.RESIZE_MODE_FILL to "Растянуть на весь экран (Fill)",
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Увеличить без полос (Zoom)"
    )

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(400.dp)
            .background(Color(0xEE181818))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(18.dp).focusRequester(focusRequester),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Формат экрана",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238))
                    ) {
                        Text("✕", color = Color.White)
                    }
                }
            }
            items(resizeOptions) { (mode, label) ->
                val isSelected = mode == currentResizeMode
                val mark = if (isSelected) "✓ " else ""
                TouchAndRemoteItem(
                    text = "$mark$label",
                    selected = isSelected,
                    onClick = { onSelectResizeMode(mode); onClose() }
                )
            }
            item {
                Spacer(Modifier.height(6.dp))
                Text("Регион вещания", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            items(availableRegions) { region ->
                val isSelected = region.id == selectedRegionId
                val mark = if (isSelected) "✓ " else ""
                TouchAndRemoteItem(
                    text = "$mark${region.name}",
                    selected = isSelected,
                    onClick = { onSelectRegion(region.id); onClose() }
                )
            }
            item {
                Spacer(Modifier.height(6.dp))
                Text("Источники плейлиста и EPG", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            item {
                OutlinedTextField(
                    value = m3uInput,
                    onValueChange = { m3uInput = it },
                    label = { Text("Ссылка на .m3u (пусто = авто)", color = Color.LightGray) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = epgInput,
                    onValueChange = { epgInput = it },
                    label = { Text("Ссылка на XMLTV EPG", color = Color.LightGray) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onSaveUrls(m3uInput, epgInput); onClose() }) { Text("Сохранить") }
                    Button(onClick = { m3uInput = ""; epgInput = ""; onSaveUrls("", ""); onClose() }) { Text("Сбросить") }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                Text("Качество видео", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            items(qualities) { q ->
                val isSelected = q.height == playerManager.selectedMaxHeight
                val mark = if (isSelected) "✓ " else ""
                TouchAndRemoteItem(
                    text = "$mark${q.label}",
                    selected = isSelected,
                    onClick = { playerManager.setMaxVideoQuality(q.height); onClose() }
                )
            }
            if (audios.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Аудиодорожка", color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
                items(audios) { audio ->
                    TouchAndRemoteItem(
                        text = audio.label,
                        onClick = { playerManager.setAudioLanguage(audio.language); onClose() }
                    )
                }
            }
        }
    }
}
