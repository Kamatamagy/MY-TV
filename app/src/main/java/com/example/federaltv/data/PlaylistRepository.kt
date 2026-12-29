package com.example.federaltv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.InputStream
import java.util.Locale
import java.util.zip.GZIPInputStream

class PlaylistRepository {
    private val client: OkHttpClient = XmltvParser.createLegacyOkHttpClient()

    val defaultM3uUrl = listOf("https:/", "ngrch.github.io", "iptv", "ru.m3u").joinToString("/")
    val defaultXmltvUrl = listOf("https:/", "iptvx.one", "epg", "epg_lite.xml.gz").joinToString("/")

    suspend fun loadChannelsOnly(customM3u: String = ""): List<TvChannel> = withContext(Dispatchers.IO) {
        val targetM3u = customM3u.ifBlank { defaultM3uUrl }
        val m3uText = downloadText(targetM3u)
        parseM3u(m3uText)
    }

    suspend fun attachEpgInBackground(
        channels: List<TvChannel>,
        customEpg: String = ""
    ): List<TvChannel> = withContext(Dispatchers.IO) {
        val targetEpg = customEpg.ifBlank { defaultXmltvUrl }
        val epgIndex = runCatching { downloadAndParseXmltv(targetEpg) }
            .getOrDefault(EpgIndex(emptyMap(), emptyMap()))

        if (epgIndex.byId.isEmpty() && epgIndex.byNormalizedName.isEmpty()) return@withContext channels

        channels.map { channel ->
            val byId = channel.tvgId?.let { epgIndex.byId[it] }
            val byName = epgIndex.byNormalizedName[XmltvParser.normalizeTitle(channel.title)]
            val programs = (byId ?: byName).orEmpty().sortedBy { it.start }
            channel.copy(epg = programs)
        }
    }

    fun filterByRegion(channels: List<TvChannel>, regionId: String): List<TvChannel> {
        val region = availableRegions.firstOrNull { it.id == regionId } ?: return channels
        if (region.id == "all") return channels

        val otherRegions = availableRegions.filter { it.id != "all" && it.id != region.id }
        val otherKeywords = otherRegions.flatMap { it.keywords }
        val allOffsetsRegex = Regex("""([+-]\d{1,2})""")

        return channels.filter { channel ->
            val haystack = "${channel.title} ${channel.group.orEmpty()} ${channel.tvgId.orEmpty()}"
                .lowercase(Locale.ROOT)

            if (region.keywords.any { haystack.contains(it) }) return@filter true
            if (otherKeywords.any { haystack.contains(it) }) return@filter false

            val foundOffsets = allOffsetsRegex.findAll(haystack).map { it.value }.toList()
            if (foundOffsets.isNotEmpty()) {
                return@filter foundOffsets.any { it in region.allowedOffsets }
            }
            true
        }
    }

    fun sortByFederalOrder(channels: List<TvChannel>, regionId: String): List<TvChannel> {
        val region = availableRegions.firstOrNull { it.id == regionId }
        return channels.sortedBy { channel -> federalRank(channel, region) }
    }

    private fun federalRank(channel: TvChannel, region: TvRegion?): Int {
        val clean = channel.title.lowercase(Locale.ROOT)
            .replace(Regex("""\b(hd|fhd|uhd|4k|sd|\+0|\+3)\b"""), "")
            .replace(Regex("""[^a-zа-я0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        return when {
            clean == "первый" || clean == "первый канал" -> 1
            clean == "россия 1" || clean == "россия1" -> 2
            clean == "матч" || clean == "матч тв" -> 3
            clean == "нтв" -> 4
            clean == "пятый канал" || clean == "5 канал" || clean == "пятый" -> 5
            clean == "россия к" || clean == "россия культура" || clean == "культура" -> 6
            clean == "россия 24" || clean == "россия24" -> 7
            clean == "карусель" -> 8
            clean == "отр" || clean == "общественное телевидение россии" -> 9
            clean == "твц" || clean == "тв центр" -> 10
            clean == "рен тв" || clean == "рен" -> 11
            clean == "спас" -> 12
            clean == "стс" -> 13
            clean == "домашний" -> 14
            clean == "тв 3" || clean == "тв3" -> 15
            clean == "пятница" -> 16
            clean == "звезда" -> 17
            clean == "мир" -> 18
            clean == "тнт" -> 19
            clean == "муз тв" || clean == "муз" -> 20
            region != null && region.id != "all" && region.keywords.any { clean.contains(it) } -> 21
            else -> 100
        }
    }

    private fun downloadText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "FederalTvAndroid/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            return response.body?.string().orEmpty()
        }
    }

    private fun parseM3u(content: String): List<TvChannel> {
        val result = mutableListOf<TvChannel>()
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var currentTitle = ""
        var currentLogo: String? = null
        var currentTvgId: String? = null
        var currentGroup: String? = null
        var currentArchive = false

        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                currentTvgId = extractAttr(line, "tvg-id")
                currentLogo = extractAttr(line, "tvg-logo")
                currentGroup = extractAttr(line, "group-title")
                val catchupDays = extractAttr(line, "catchup-days")?.toIntOrNull() ?: 0
                val catchupType = extractAttr(line, "catchup")
                currentArchive = catchupDays > 0 || !catchupType.isNullOrBlank()
                currentTitle = line.substringAfterLast(',').trim()
            } else if (!line.startsWith("#") && currentTitle.isNotEmpty()) {
                val lowerTitle = currentTitle.lowercase(Locale.ROOT)
                val lowerUrl = line.lowercase(Locale.ROOT)
                val isPromo = lowerTitle.contains("поддержи") ||
                    lowerTitle.contains("плейлист") ||
                    lowerTitle.contains("dalink") ||
                    lowerTitle.contains("donat") ||
                    lowerTitle.contains("t.me") ||
                    lowerUrl.contains("dalink") ||
                    lowerUrl.contains("donat")

                if (!isPromo) {
                    val id = currentTvgId?.takeIf { it.isNotBlank() } ?: "ch_${result.size + 1}"
                    result.add(
                        TvChannel(
                            id = id,
                            title = currentTitle,
                            streamUrl = line,
                            logoUrl = currentLogo,
                            tvgId = currentTvgId,
                            group = currentGroup,
                            hasArchive = currentArchive
                        )
                    )
                }
                currentTitle = ""
                currentLogo = null
                currentTvgId = null
                currentGroup = null
                currentArchive = false
            }
        }
        return result
    }

    private fun extractAttr(extinfLine: String, attrName: String): String? {
        val regex = Regex("""$attrName="([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(extinfLine)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    private fun downloadAndParseXmltv(url: String): EpgIndex {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "FederalTvAndroid/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return EpgIndex(emptyMap(), emptyMap())
            val rawStream = response.body?.byteStream() ?: return EpgIndex(emptyMap(), emptyMap())
            val stream: InputStream = if (url.endsWith(".gz", ignoreCase = true)) {
                GZIPInputStream(rawStream)
            } else {
                rawStream
            }
            stream.use { return XmltvParser.parseStream(it) }
        }
    }
}
