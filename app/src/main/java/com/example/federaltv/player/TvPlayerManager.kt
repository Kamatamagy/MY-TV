package com.example.federaltv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import kotlinx.coroutines.*
import java.util.Locale

data class VideoQualityOption(val label: String, val height: Int)
data class AudioTrackOption(val label: String, val language: String)

@OptIn(UnstableApi::class)
class TvPlayerManager(
    context: Context,
    private val onStreamFailed: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var retryJob: Job? = null
    private var retryAttempt = 0
    private var currentUrl: String? = null
    private var currentToken: String = ""

    val player: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) retryAttempt = 0
            }

            override fun onPlayerError(error: PlaybackException) {
                handleError()
            }
        })
    }

    fun playUrl(url: String, authToken: String = "") {
        currentUrl = url
        currentToken = authToken
        retryAttempt = 0
        retryJob?.cancel()
        startStream(url, authToken)
    }

    private fun startStream(url: String, authToken: String) {
        val headers = buildMap {
            if (authToken.isNotBlank()) put("Authorization", "Bearer $authToken")
            put("User-Agent", "FederalTvAndroid/1.0")
        }

        val httpFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(headers)
            .setConnectTimeoutMs(6_000)
            .setReadTimeoutMs(6_000)
            .setAllowCrossProtocolRedirects(true)

        val mediaSource = HlsMediaSource.Factory(httpFactory)
            .setAllowChunklessPreparation(true)
            .createMediaSource(MediaItem.fromUri(url))

        player.setMediaSource(mediaSource)
        player.prepare()
        player.playWhenReady = true
    }

    private fun handleError() {
        val url = currentUrl ?: return
        retryJob?.cancel()
        if (retryAttempt >= 1) {
            onStreamFailed()
            return
        }
        retryAttempt++
        retryJob = scope.launch {
            delay(1_500L)
            startStream(url, currentToken)
        }
    }

    fun getAvailableQualities(): List<VideoQualityOption> {
        val heights = mutableSetOf<Int>()
        for (group in player.currentTracks.groups) {
            if (group.type == C.TRACK_TYPE_VIDEO && group.isSupported) {
                for (i in 0 until group.length) {
                    val h = group.getTrackFormat(i).height
                    if (h > 0) heights.add(h)
                }
            }
        }
        return listOf(VideoQualityOption("Авто", Int.MAX_VALUE)) +
            heights.sortedDescending().map { VideoQualityOption("${it}p", it) }
    }

    fun setMaxVideoQuality(maxHeight: Int) {
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, maxHeight)
            .build()
    }

    fun getAvailableAudioTracks(): List<AudioTrackOption> {
        val tracks = mutableListOf<AudioTrackOption>()
        for (group in player.currentTracks.groups) {
            if (group.type == C.TRACK_TYPE_AUDIO && group.isSupported) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val lang = format.language ?: "und"
                    val label = format.label
                        ?: Locale(lang).displayLanguage.replaceFirstChar { it.uppercase() }
                            .ifBlank { "Дорожка ${tracks.size + 1}" }
                    tracks.add(AudioTrackOption(label, lang))
                }
            }
        }
        return tracks.distinctBy { it.language + it.label }
    }

    fun setAudioLanguage(language: String) {
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setPreferredAudioLanguage(language)
            .build()
    }

    fun release() {
        retryJob?.cancel()
        scope.cancel()
        player.release()
    }
}
