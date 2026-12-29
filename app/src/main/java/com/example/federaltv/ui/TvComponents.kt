package com.example.federaltv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
    focusRequester: FocusRequester,
    onClose: () -> Unit
) {
    val qualities = remember { playerManager.getAvailableQualities() }
    val audios = remember { playerManager.getAvailableAudioTracks() }

    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(360.dp),
        colors = SurfaceDefaults.colors(containerColor = Color(0xEE181818))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .focusRequester(focusRequester),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    text = "Качество видео",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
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
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Аудиодорожка",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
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
