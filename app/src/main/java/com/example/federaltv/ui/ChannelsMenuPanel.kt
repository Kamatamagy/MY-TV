package com.example.federaltv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import com.example.federaltv.data.TvChannel
import kotlinx.coroutines.delay

@Composable
fun ChannelsMenuPanel(
    channels: List<TvChannel>,
    currentIndex: Int,
    nowSec: Long,
    focusRequester: FocusRequester,
    onSelectChannel: (Int) -> Unit
) {
    val safeStartIndex = currentIndex.coerceIn(0, (channels.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeStartIndex)
    var isTouchReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(250L)
        isTouchReady = true
    }

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(380.dp)
            .background(Color(0xEE121212))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .focusRequester(focusRequester),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(channels, key = { index, ch -> "${index}_${ch.id}" }) { index, channel ->
                val program = channel.currentProgram(nowSec)
                var isFocused by remember { mutableStateOf(false) }
                val isSelected = index == currentIndex

                val bgColor = when {
                    isFocused -> Color(0xFF1976D2)
                    isSelected -> Color(0xFF263238)
                    else -> Color(0x1AFFFFFF)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgColor)
                        .onFocusChanged { isFocused = it.isFocused }
                        .focusable()
                        .clickable(enabled = isTouchReady) {
                            if (index != currentIndex) {
                                onSelectChannel(index)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ChannelLogo(
                        logoUrl = channel.logoUrl,
                        title = channel.title,
                        modifier = Modifier.size(42.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${index + 1}. ${channel.title}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = program?.title ?: "Программа недоступна",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall,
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
            }
        }
    }
}
