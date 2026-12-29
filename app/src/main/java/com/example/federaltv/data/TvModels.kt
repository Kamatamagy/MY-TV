package com.example.federaltv.data

data class TvChannel(
    val id: String,
    val title: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val tvgId: String? = null,
    val hasArchive: Boolean = false,
    val epg: List<EpgProgram> = emptyList()
) {
    fun currentProgram(nowSec: Long = System.currentTimeMillis() / 1000): EpgProgram? =
        epg.firstOrNull { nowSec in it.start until it.end }

    fun buildArchiveUrl(program: EpgProgram): String {
        val duration = program.end - program.start
        return streamUrl.replace("index.m3u8", "index-${program.start}-$duration.m3u8")
    }
}

data class EpgProgram(
    val title: String,
    val start: Long,
    val end: Long
) {
    fun progress(nowSec: Long = System.currentTimeMillis() / 1000): Float {
        if (end <= start) return 0f
        return ((nowSec - start).toFloat() / (end - start)).coerceIn(0f, 1f)
    }
}
