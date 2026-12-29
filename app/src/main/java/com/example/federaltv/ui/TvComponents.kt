package com.example.federaltv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import coil3.compose.AsyncImage
import com.example.federaltv.data.EpgProgram
import com.example.federaltv.data.TvChannel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ChannelLogo(
    logoUrl: String?,
    title: String,
    modifier: Modifier = Modifier.size(48.dp)
) {
    var hasImageError by remember(logoUrl) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF263238)),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isNullOrBlank() || hasImageError) {
            Text(
                text = title.take(1).uppercase(),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
        } else {
            AsyncImage(
                model = logoUrl,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                onError = { hasImageError = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            )
        }
    }
}

@Composable
fun TouchAndRemoteItem(
    text: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    accentColor: Color = Color.White,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor = when {
        !enabled -> Color(0x14FFFFFF)
        isFocused -> Color(0xFF1976D2)
        selected -> Color(0xFF263238)
        else -> Color(0x1AFFFFFF)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable(enabled)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = text,
            color = if (enabled) accentColor else Color.Gray,
            style = MaterialTheme.typography.bodyMedium
        )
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
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(420.dp)
            .background(Color(0xEE141414))
            .pointerInput(Unit) { detectTapGestures { } }
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionLeft) {
                    onClose(); true
                } else false
            }
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChannelLogo(channel.logoUrl, channel.title, Modifier.size(36.dp))
                Text(
                    text = channel.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238))
                ) {
                    Text("✕", color = Color.White)
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize().focusRequester(focusRequester),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(channel.epg) { program ->
                    val isLive = nowSec in program.start until program.end
                    val isPast = program.end <= nowSec && channel.hasArchive
                    val tag = when {
                        isLive -> " [ЭФИР]"
                        isPast -> " [Архив]"
                        else -> ""
                    }
                    TouchAndRemoteItem(
                        text = "${formatUnixTime(program.start)} — ${program.title}$tag",
                        selected = isLive,
                        enabled = isLive || isPast,
                        accentColor = if (isLive) Color(0xFF66BB6A) else Color.White,
                        onClick = { if (isPast) onPlayArchive(program) else if (isLive) onPlayLive() }
                    )
                }
            }
        }
    }
}

fun formatUnixTime(unixSec: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(unixSec * 1000))
