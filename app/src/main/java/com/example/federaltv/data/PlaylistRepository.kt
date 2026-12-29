package com.example.federaltv.data

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

class PlaylistRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val defaultM3uUrl = listOf("https:/", "ngrch.github.io", "iptv", "ru.m3u").joinToString("/")
    val defaultXmltvUrl = listOf("https:/", "iptvx.one", "epg", "epg_lite.xml.gz").joinToString("/")

    suspend fun loadChannelsWithEpg(
        customM3u: String = "",
        customEpg: String = ""
    ): List<TvChannel> = withContext(Dispatchers.IO) {
        val targetM3u = customM3u.ifBlank { defaultM3uUrl }
        val targetEpg = customEpg.ifBlank { defaultXmltvUrl }

        val m3uText = downloadText(targetM3u)
        val rawChannels = parseM3u(m3uText)

        val epgIndex = runCatching { downloadAndParseXmltv(targetEpg) }
            .getOrDefault(EpgIndex(emptyMap(), emptyMap()))

        rawChannels.map { channel ->
            val byId = channel.tvgId?.let { epgIndex.byId[it] }
            val byName = epgIndex.byNormalizedName[normalizeTitle(channel.title)]
            val programs = (byId ?: byName).orEmpty().sortedBy { it.start }
            channel.copy(epg = programs)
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
        var currentArchive = false

        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                currentTvgId = extractAttr(line, "tvg-id")
                currentLogo = extractAttr(line, "tvg-logo")
                val catchupDays = extractAttr(line, "catchup-days")?.toIntOrNull() ?: 0
                val catchupType = extractAttr(line, "catchup")
                currentArchive = catchupDays > 0 || !catchupType.isNullOrBlank()
                currentTitle = line.substringAfterLast(',').trim()
            } else if (!line.startsWith("#") && currentTitle.isNotEmpty()) {
                val id = currentTvgId?.takeIf { it.isNotBlank() } ?: "ch_${result.size + 1}"
                result.add(
                    TvChannel(
                        id = id,
                        title = currentTitle,
                        streamUrl = line,
                        logoUrl = currentLogo,
                        tvgId = currentTvgId,
                        hasArchive = currentArchive
                    )
                )
                currentTitle = ""
                currentLogo = null
                currentTvgId = null
                currentArchive = false
            }
        }
        return result
    }

    private fun extractAttr(extinfLine: String, attrName: String): String? {
        val regex = Regex("""$attrName="([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(extinfLine)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    private data class EpgIndex(
        val byId: Map<String, List<EpgProgram>>,
        val byNormalizedName: Map<String, List<EpgProgram>>
    )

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
            stream.use { return parseXmltvStream(it) }
        }
    }

    private fun parseXmltvStream(inputStream: InputStream): EpgIndex {
        val byId = mutableMapOf<String, MutableList<EpgProgram>>()
        val channelNames = mutableMapOf<String, MutableList<String>>()

        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, "UTF-8")

        val nowSec = System.currentTimeMillis() / 1000
        val minKeepSec = nowSec - 86_400
        val maxKeepSec = nowSec + 86_400 * 2

        var currentChannelTagId = ""
        var progChannelId = ""
        var startSec = 0L
        var endSec = 0L
        var progTitle = ""
        var inChannel = false
        var inProgramme = false

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "channel" -> {
                        inChannel = true
                        currentChannelTagId = parser.getAttributeValue(null, "id").orEmpty()
                    }
                    "display-name" -> if (inChannel && currentChannelTagId.isNotEmpty()) {
                        val name = parser.nextText().trim()
                        if (name.isNotEmpty()) {
                            channelNames.getOrPut(currentChannelTagId) { mutableListOf() }.add(name)
                        }
                    }
                    "programme" -> {
                        inProgramme = true
                        progChannelId = parser.getAttributeValue(null, "channel").orEmpty()
                        startSec = parseXmltvDate(parser.getAttributeValue(null, "start"))
                        endSec = parseXmltvDate(parser.getAttributeValue(null, "stop"))
                        progTitle = ""
                    }
                    "title" -> if (inProgramme) {
                        progTitle = parser.nextText().trim()
                    }
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "channel" -> inChannel = false
                    "programme" -> if (inProgramme) {
                        if (progChannelId.isNotEmpty() && progTitle.isNotEmpty() &&
                            endSec > minKeepSec && startSec < maxKeepSec
                        ) {
                            byId.getOrPut(progChannelId) { mutableListOf() }
                                .add(EpgProgram(title = progTitle, start = startSec, end = endSec))
                        }
                        inProgramme = false
                    }
                }
            }
            eventType = parser.next()
        }

        val byNormalizedName = mutableMapOf<String, List<EpgProgram>>()
        for ((id, names) in channelNames) {
            val programs = byId[id] ?: continue
            for (name in names) {
                val norm = normalizeTitle(name)
                if (norm.isNotEmpty() && norm !in byNormalizedName) {
                    byNormalizedName[norm] = programs
                }
            }
        }

        return EpgIndex(byId = byId, byNormalizedName = byNormalizedName)
    }

    private fun normalizeTitle(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("""\b(hd|fhd|uhd|4k|sd|\+0|\+2|\+4|\+7)\b"""), "")
            .replace(Regex("""[^a-zа-я0-9]"""), "")

    private fun parseXmltvDate(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        return runCatching {
            val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
            (fmt.parse(raw.trim())?.time ?: 0L) / 1000
        }.getOrElse {
            runCatching {
                val fmtNoTz = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
                (fmtNoTz.parse(raw.take(14))?.time ?: 0L) / 1000
            }.getOrDefault(0L)
        }
    }
}
    // В parseM3u при разборе #EXTINF добавьте:
    val currentGroup = extractAttr(line, "group-title")
    // и передайте group = currentGroup в TvChannel(...)

    fun filterByRegion(channels: List<TvChannel>, regionId: String): List<TvChannel> {
        val region = availableRegions.firstOrNull { it.id == regionId } ?: return channels
        if (region.id == "all") return channels

        val otherRegions = availableRegions.filter { it.id != "all" && it.id != region.id }
        val otherKeywords = otherRegions.flatMap { it.keywords }
        val allOffsetsRegex = Regex("""(\+\d{1,2})""")

        return channels.filter { channel ->
            val haystack = "${channel.title} ${channel.group.orEmpty()} ${channel.tvgId.orEmpty()}"
                .lowercase(Locale.ROOT)

            // 1. Всегда оставляем каналы, прямо совпадающие с выбранным регионом
            if (region.keywords.any { haystack.contains(it) }) return@filter true

            // 2. Исключаем каналы других регионов по ключевым словам
            if (otherKeywords.any { haystack.contains(it) }) return@filter false

            // 3. Проверяем часовой пояс в названии (например +2, +4, +7)
            val foundOffsets = allOffsetsRegex.findAll(haystack).map { it.value }.toList()
            if (foundOffsets.isNotEmpty()) {
                return@filter foundOffsets.any { it in region.allowedOffsets }
            }

            // 4. Оставляем общефедеральные каналы без региональной метки
            true
        }
    }
