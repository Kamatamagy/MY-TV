package com.example.federaltv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import com.example.federaltv.data.EpgProgram
import com.example.federaltv.data.TvChannel

@Composable
fun ErrorOverlay(
    message: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = message, color = Color.White)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRetry) { Text("Повторить") }
            Button(onClick = onOpenSettings) { Text("Настройки") }
        }
    }
}

@Composable
fun StatusBannerOverlay(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(top = 24.dp)
            .background(Color(0xD9B71C1C), shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Text(text = text, color = Color.White, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun BottomInfoBar(
    channel: TvChannel,
    channelNumber: Int,
    currentProgram: EpgProgram?,
    archiveTitle: String?,
    nowSec: Long,
    onOpenChannels: () -> Unit,
    onOpenEpg: () -> Unit,
    onOpenSettings: () -> Unit,
    onEnterPip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xCC000000))
            .pointerInput(Unit) { detectTapGestures { } } // Блокируем пробивание тапа на видео
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ChannelLogo(
                logoUrl = channel.logoUrl,
                title = channel.title,
                modifier = Modifier.size(48.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                val modeTag = if (archiveTitle != null) " [АРХИВ]" else ""
                Text(
                    text = "$channelNumber. ${channel.title}$modeTag",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = archiveTitle ?: currentProgram?.title ?: "Нет данных EPG",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1
                )
                if (archiveTitle == null && currentProgram != null) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { currentProgram.progress(nowSec) },
                        modifier = Modifier.fillMaxWidth().height(3.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val btnColors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263238))
                Button(onClick = onOpenChannels, colors = btnColors) { Text("Каналы", color = Color.White) }
                Button(onClick = onOpenEpg, colors = btnColors) { Text("EPG", color = Color.White) }
                Button(onClick = onEnterPip, colors = btnColors) { Text("Окно", color = Color.White) }
                Button(onClick = onOpenSettings, colors = btnColors) { Text("Настр.", color = Color.White) }
            }
        }
    }
}
