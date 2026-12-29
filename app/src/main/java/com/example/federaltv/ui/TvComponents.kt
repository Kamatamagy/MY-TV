package com.example.federaltv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.tv.material3.*
import coil3.compose.AsyncImage
import com.example.federaltv.data.EpgProgram
import com.example.federaltv.data.TvChannel
import com.example.federaltv.data.availableRegions
import com.example.federaltv.player.TvPlayerManager
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ChannelLogo(
    logoUrl: String?,
    title: String,
    modifier: Modifier = Modifier.size(48.dp)
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF263238)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title.take(1).uppercase(),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium
        )
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        }
    }
}

@Composable
fun EpgPanel(
    channel: TvChannel,
    nowSec: Long,
    focusRequester: FocusRequester,
    onPlayLive: () -> Unit,
    onPlayArchive: (EpgProgram) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(460.dp)
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionLeft) {
                    onClose()
                    true
                } else false
            },
        colors = SurfaceDefaults.colors(containerColor = Color(0xEE141414))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChannelLogo(
                    logoUrl = channel.logoUrl,
                    title = channel.title,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = channel.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(channel.epg) { program ->
                    val isLive = nowSec in program.start until program.end
                    val isPast = program.end <= nowSec && channel.hasArchive
                    ListItem(
                        selected = isLive,
                        enabled = isLive || isPast,
                        onClick = {
                            if (isPast) onPlayArchive(program)
                            else if (isLive) onPlayLive()
                        },
                        headlineContent = {
                            val tag = when {
                                isLive -> " [ЭФИР]"
                                isPast -> " [Архив]"
                                else -> ""
                            }
                            Text(
                                text = "${formatUnixTime(program.start)} — ${program.title}$tag",
                                color = if (isLive) Color(0xFF4CAF50) else Color.White
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun StreamSettingsPanel(
    playerManager: TvPlayerManager,
    currentM3uUrl: String,
    currentEpgUrl: String,
    selectedRegionId: String,
    focusRequester: FocusRequester,
    onSaveUrls: (String, String) -> Unit,
    onSelectRegion: (String) -> Unit,
    onClose: () -> Unit
) {
    val qualities = remember { playerManager.getAvailableQualities() }
    val audios = remember { playerManager.getAvailableAudioTracks() }
    var m3uInput by remember(currentM3uUrl) { mutableStateOf(currentM3uUrl) }
    var epgInput by remember(currentEpgUrl) { mutableStateOf(currentEpgUrl) }

    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(420.dp),
        colors = SurfaceDefaults.colors(containerColor = Color(0xEE181818))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .focusRequester(focusRequester),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("Регион вещания", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            items(availableRegions) { region ->
                ListItem(
                    selected = region.id == selectedRegionId,
                    onClick = {
                        onSelectRegion(region.id)
                        onClose()
                    },
                    headlineContent = {
                        val mark = if (region.id == selectedRegionId) "✓ " else ""
                        Text("$mark${region.name}", color = Color.White)
                    }
                )
            }
            item {
                Spacer(Modifier.height(8.dp))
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
                    Button(onClick = {
                        onSaveUrls(m3uInput, epgInput)
                        onClose()
                    }) {
                        Text("Сохранить")
                    }
                    Button(onClick = {
                        m3uInput = ""
                        epgInput = ""
                        onSaveUrls("", "")
                        onClose()
                    }) {
                        Text("Сбросить")
                    }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                Text("Качество видео", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            items(qualities) { q ->
                ListItem(
                    selected = false,
                    onClick = {
                        playerManager.setMaxVideoQuality(q.height)
                        onClose()
                    },
                    headlineContent = { Text(q.label, color = Color.White) }
                )
            }
            if (audios.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("Аудиодорожка", color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
                items(audios) { audio ->
                    ListItem(
                        selected = false,
                        onClick = {
                            playerManager.setAudioLanguage(audio.language)
                            onClose()
                        },
                        headlineContent = { Text(audio.label, color = Color.White) }
                    )
                }
            }
        }
    }
}

fun formatUnixTime(unixSec: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(unixSec * 1000))
