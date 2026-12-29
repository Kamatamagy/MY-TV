package com.example.federaltv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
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
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xB3000000))
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ChannelLogo(
                logoUrl = channel.logoUrl,
                title = channel.title,
                modifier = Modifier.size(52.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                val modeTag = if (archiveTitle != null) " [АРХИВ]" else ""
                Text(
                    text = "$channelNumber. ${channel.title}$modeTag",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = archiveTitle ?: currentProgram?.title ?: "Нет данных EPG",
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1
                )
                if (archiveTitle == null && currentProgram != null) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { currentProgram.progress(nowSec) },
                        modifier = Modifier.fillMaxWidth().height(4.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenChannels) { Text("Каналы") }
                Button(onClick = onOpenEpg) { Text("EPG") }
                Button(onClick = onOpenSettings) { Text("Настройки") }
            }
        }
    }
}
