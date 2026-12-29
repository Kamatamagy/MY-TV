package com.example.federaltv.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.*
import com.example.federaltv.data.TvChannel

@Composable
fun ChannelsMenuPanel(
    channels: List<TvChannel>,
    currentIndex: Int,
    nowSec: Long,
    focusRequester: FocusRequester,
    onSelectChannel: (Int) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(420.dp),
        colors = SurfaceDefaults.colors(containerColor = Color(0xE6121212))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .focusRequester(focusRequester),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(channels, key = { _, ch -> ch.id }) { index, channel ->
                val program = channel.currentProgram(nowSec)
                ListItem(
                    selected = index == currentIndex,
                    onClick = { onSelectChannel(index) },
                    leadingContent = {
                        ChannelLogo(
                            logoUrl = channel.logoUrl,
                            title = channel.title,
                            modifier = Modifier.size(44.dp)
                        )
                    },
                    headlineContent = {
                        Text("${index + 1}. ${channel.title}", color = Color.White)
                    },
                    supportingContent = {
                        Column {
                            Text(
                                text = program?.title ?: "Программа недоступна",
                                color = Color.Gray,
                                maxLines = 1
                            )
                            if (program != null) {
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { program.progress(nowSec) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                )
                            }
                        }
                    }
                )
            }
        }
    }
}
