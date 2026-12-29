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
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    // Укажите ваши прямые ссылки на M3U-плейлист и XMLTV-программу (.xml или .xml.gz)
    private val m3uUrl = "https://example.com"
    private val xmltvUrl = "https://example.com"

    suspend fun loadChannelsWithEpg(): List<TvChannel> = withContext(Dispatchers.IO) {
        val m3uText = downloadText(m3uUrl)
        val rawChannels = parseM3u(m3uText)

        val epgMap = runCatching { downloadAndParseXmltv(xmltvUrl) }
            .getOrDefault(emptyMap())

        rawChannels.map { channel ->
            val key = channel.tvgId?.takeIf { it.isNotBlank() } ?: channel.title
            val programs = epgMap[key].orEmpty().sortedBy { it.start }
            channel.copy(epg = programs)
        }
    }

    private fun downloadText(url: String): String {
        val request = Request.Builder().url(url).build()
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

    private fun downloadAndParseXmltv(url: String): Map<String, List<EpgProgram>> {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyMap()
            val rawStream = response.body?.byteStream() ?: return emptyMap()
            val stream: InputStream = if (url.endsWith(".gz", ignoreCase = true)) {
                GZIPInputStream(rawStream)
            } else {
                rawStream
            }
            stream.use { return parseXmltvStream(it) }
        }
    }

    private fun parseXmltvStream(inputStream: InputStream): Map<String, List<EpgProgram>> {
        val map = mutableMapOf<String, MutableList<EpgProgram>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, "UTF-8")

        val nowSec = System.currentTimeMillis() / 1000
        val minKeepSec = nowSec - 86_400 * 3 // Храним архив за 3 дня
        val maxKeepSec = nowSec + 86_400 * 2 // И расписание на 2 дня вперёд

        var channelId = ""
        var startSec = 0L
        var endSec = 0L
        var title = ""
        var inProgramme = false

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "programme" -> {
                        inProgramme = true
                        channelId = parser.getAttributeValue(null, "channel").orEmpty()
                        startSec = parseXmltvDate(parser.getAttributeValue(null, "start"))
                        endSec = parseXmltvDate(parser.getAttributeValue(null, "stop"))
                        title = ""
                    }
                    "title" -> if (inProgramme) {
                        title = parser.nextText().trim()
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "programme" && inProgramme) {
                    if (channelId.isNotEmpty() && title.isNotEmpty() && endSec > minKeepSec && startSec < maxKeepSec) {
                        map.getOrPut(channelId) { mutableListOf() }
                            .add(EpgProgram(title = title, start = startSec, end = endSec))
                    }
                    inProgramme = false
                }
            }
            eventType = parser.next()
        }
        return map
    }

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
