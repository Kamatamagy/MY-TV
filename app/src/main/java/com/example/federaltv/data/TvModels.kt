package com.example.federaltv.data

data class TvChannel(
    val id: String,
    val title: String,
    val streamUrl: String,
    val backupUrls: List<String> = emptyList(),
    val logoUrl: String? = null,
    val tvgId: String? = null,
    val group: String? = null,
    val hasArchive: Boolean = false,
    val epg: List<EpgProgram> = emptyList()
) {
    fun allStreamUrls(): List<String> = (listOf(streamUrl) + backupUrls).distinct()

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

data class TvRegion(
    val id: String,
    val name: String,
    val keywords: List<String>,
    val allowedOffsets: List<String>
)

val availableRegions = listOf(
    TvRegion("all", "Все регионы", emptyList(), emptyList()),
    TvRegion("tat", "Республика Татарстан (Казань)", listOf("татарстан", "казан", "тнв", "эфир", "майдан", "челны"), listOf("+0", "+3")),
    TvRegion("msk", "Москва и МО (МСК)", listOf("москва", "московск", "подмосков", "360"), listOf("+0", "+3")),
    TvRegion("spb", "Санкт-Петербург и ЛО", listOf("петербург", "спб", "ленинград", "78"), listOf("+0", "+3")),
    TvRegion("bash", "Башкортостан (Уфа)", listOf("башкортостан", "уфа", "бст"), listOf("+2", "+5")),
    TvRegion("ekb", "Свердловская обл. (Екатеринбург)", listOf("екатеринбург", "свердлов", "урал", "отв"), listOf("+2", "+5")),
    TvRegion("nsk", "Новосибирская обл. (+4 МСК)", listOf("новосибирск", "сибирь", "отс"), listOf("+4", "+7")),
    TvRegion("krd", "Краснодарский край (Сочи)", listOf("краснодар", "кубань", "сочи"), listOf("+0", "+3")),
    TvRegion("vld", "Приморский край (Владивосток)", listOf("владивосток", "примор", "отв-прим"), listOf("+7", "+10"))
)
