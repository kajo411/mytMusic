package com.zionhuang.innertube

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response as ExtractorResponse
import com.zionhuang.innertube.models.response.PlayerResponse
import java.net.HttpURLConnection
import java.net.URL

/**
 * Resolves YouTube audio with NewPipeExtractor when Innertube clients do not
 * return directly playable audio URLs. NewPipeExtractor includes the YouTube
 * player/SABR compatibility logic that this app's older Innertube parser lacks.
 */
internal object NewPipeAudioExtractor {
    @Volatile
    private var initialized = false

    private val initLock = Any()

    private fun ensureInitialized() {
        if (initialized) return
        synchronized(initLock) {
            if (initialized) return
            NewPipe.init(object : Downloader() {
                override fun execute(request: Request): ExtractorResponse {
                    val connection = URL(request.url()).openConnection() as HttpURLConnection
                    try {
                        connection.requestMethod = request.httpMethod()
                        connection.connectTimeout = CONNECT_TIMEOUT_MS
                        connection.readTimeout = READ_TIMEOUT_MS
                        connection.instanceFollowRedirects = true

                        if (request.headers().keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                            connection.setRequestProperty("User-Agent", USER_AGENT)
                        }
                        request.headers().forEach { (name, values) ->
                            values.forEach { value -> connection.addRequestProperty(name, value) }
                        }

                        val body = request.dataToSend()
                        if (body != null && request.httpMethod() != "GET" && request.httpMethod() != "HEAD") {
                            connection.doOutput = true
                            connection.outputStream.use { it.write(body) }
                        }

                        val code = connection.responseCode
                        val responseStream = if (code >= 400) connection.errorStream else connection.inputStream
                        val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        val responseHeaders = connection.headerFields.entries
                            .filter { it.key != null }
                            .associate { it.key!! to (it.value ?: emptyList()) }

                        return ExtractorResponse(
                            code,
                            connection.responseMessage,
                            responseHeaders,
                            responseBody,
                            connection.url.toString()
                        )
                    } finally {
                        connection.disconnect()
                    }
                }
            })
            initialized = true
        }
    }

    fun extractAudioFormats(videoId: String): List<PlayerResponse.StreamingData.Format> {
        ensureInitialized()
        val extractor = ServiceList.YouTube.getStreamExtractor(
            "https://www.youtube.com/watch?v=$videoId"
        )
        extractor.fetchPage()

        return extractor.audioStreams.mapNotNull { stream ->
            val streamUrl = stream.content?.takeIf {
                it.startsWith("https://") || it.startsWith("http://")
            } ?: return@mapNotNull null

            val codec = stream.codec.orEmpty().lowercase()
            val mimeType = when {
                "opus" in codec -> "audio/webm; codecs=\\"opus\\""
                "vorbis" in codec -> "audio/webm; codecs=\\"vorbis\\""
                "mp4a" in codec || "aac" in codec -> "audio/mp4; codecs=\\"mp4a.40.2\\""
                else -> "audio/mp4; codecs=\\"mp4a.40.2\\""
            }
            val bitrate = stream.averageBitrate.takeIf { it > 0 }
                ?: stream.bitrate.takeIf { it > 0 }
                ?: 128_000

            PlayerResponse.StreamingData.Format(
                itag = stream.itag,
                url = streamUrl,
                mimeType = mimeType,
                bitrate = bitrate,
                width = null,
                height = null,
                contentLength = null,
                quality = "medium",
                fps = null,
                qualityLabel = null,
                averageBitrate = bitrate,
                audioQuality = null,
                approxDurationMs = null,
                audioSampleRate = null,
                audioChannels = null,
                loudnessDb = null,
                lastModified = null
            )
        }
    }

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
}
