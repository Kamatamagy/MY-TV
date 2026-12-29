package com.example.federaltv.data

import android.annotation.SuppressLint
import android.util.Xml
import okhttp3.OkHttpClient
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class EpgIndex(
    val byId: Map<String, List<EpgProgram>>,
    val byNormalizedName: Map<String, List<EpgProgram>>
)

object XmltvParser {
    fun parseStream(inputStream: InputStream): EpgIndex {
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
                        startSec = parseDate(parser.getAttributeValue(null, "start"))
                        endSec = parseDate(parser.getAttributeValue(null, "stop"))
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

    fun normalizeTitle(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("""\b(hd|fhd|uhd|4k|sd|\+0|\+2|\+4|\+7)\b"""), "")
            .replace(Regex("""[^a-zа-я0-9]"""), "")

    private fun parseDate(raw: String?): Long {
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

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    fun createLegacyOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)

        runCatching {
            val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            })
            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(null, trustAllCerts, SecureRandom())
            builder.sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            builder.hostnameVerifier { _, _ -> true }
        }
        return builder.build()
    }
}
