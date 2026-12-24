package com.zionhuang.music.playback

import com.zionhuang.music.models.MediaMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Enriches the currently playing track using the public MusicBrainz database.
 * Audio IDs and playback URLs are never modified.
 */
internal object OpenMetadataProvider {
    private const val USER_AGENT = "mytMusic/1.0 (Android music player)"
    private const val MUSICBRAINZ = "https://musicbrainz.org/ws/2/recording/"
    private const val COVER_ART = "https://coverartarchive.org/release/"
    private val requestMutex = Mutex()
    private val artworkCache = ConcurrentHashMap<String, MediaMetadata>()

    suspend fun enrich(source: MediaMetadata): MediaMetadata? = withContext(Dispatchers.IO) {
        artworkCache[source.id]?.let { return@withContext it }
        val artist = source.artists.joinToString(" ") { it.name }.trim()
        if (source.title.isBlank() || artist.isBlank()) return@withContext null

        try {
            requestMutex.withLock {
                delay(1100) // MusicBrainz public API rate limit: one request per second.
                val query = "recording:\"" + escapeQuery(source.title) + "\" AND artist:\"" + escapeQuery(artist) + "\""
                val endpoint = MUSICBRAINZ + "?query=" +
                    URLEncoder.encode(query, Charsets.UTF_8.name()) + "&fmt=json&inc=releases&limit=25"
                val root = getJson(endpoint) ?: return@withLock null
                val recordings = root.optJSONArray("recordings") ?: return@withLock null

                var best: JSONObject? = null
                var bestRelease: JSONObject? = null
                var bestScore = Int.MIN_VALUE

                for (index in 0 until recordings.length()) {
                    val recording = recordings.optJSONObject(index) ?: continue
                    val candidateTitle = recording.optString("title")
                    val credits = recording.optJSONArray("artist-credit") ?: continue
                    val candidateArtists = buildList {
                        for (creditIndex in 0 until credits.length()) {
                            val credit = credits.optJSONObject(creditIndex) ?: continue
                            val creditedName = credit.optString("name").takeIf { it.isNotBlank() }
                                ?: credit.optJSONObject("artist")?.optString("name").orEmpty()
                            if (creditedName.isNotBlank()) add(normalize(creditedName))
                        }
                    }
                    val sourceArtists = source.artists.map { normalize(it.name) }.filter { it.isNotBlank() }
                    if (normalize(candidateTitle) != normalize(source.title)) continue
                    // Compare artist credits as separate names; join phrases such as
                    // " feat. " are formatting, not part of an artist's identity.
                    if (candidateArtists != sourceArtists) continue

                    val candidateLength = recording.optLong("length", -1L)
                    val sourceLength = source.duration.takeIf { it > 0 }?.times(1000L) ?: -1L
                    if (candidateLength > 0 && sourceLength > 0 && kotlin.math.abs(candidateLength - sourceLength) > 10000L) continue

                    val releases = recording.optJSONArray("releases") ?: continue
                    val releaseCandidates = (0 until releases.length())
                        .asSequence()
                        .mapNotNull { releases.optJSONObject(it) }
                        .filter { it.optString("id").isNotBlank() }
                        .toList()
                    if (releaseCandidates.isEmpty()) continue

                    val score = (if (candidateLength > 0 && sourceLength > 0) 10 else 0) +
                        (if (recording.optInt("score", 0) >= 95) 5 else 0)
                    if (score > bestScore) {
                        best = recording
                        bestRelease = releaseCandidates.first()
                        bestScore = score
                    }
                }

                val matched = best ?: return@withLock null
                val release = bestRelease ?: return@withLock null
                // Some MusicBrainz releases have no uploaded cover. Try the
                // remaining exact-recording releases before keeping low-res source art.
                val recordingReleases = matched.optJSONArray("releases")
                val releasesByArtwork = recordingReleases?.let { array ->
                    (0 until array.length())
                        .mapNotNull { array.optJSONObject(it) }
                        .filter { it.optString("id").isNotBlank() }
                }.orEmpty()
                var selectedRelease = release
                var coverUrl: String? = null
                for (candidateRelease in releasesByArtwork) {
                    val candidateId = candidateRelease.optString("id")
                    val candidateCover = resolveCover(candidateId)
                    if (candidateCover != null) {
                        selectedRelease = candidateRelease
                        coverUrl = candidateCover
                        break
                    }
                }
                val releaseId = selectedRelease.optString("id")
                if (releaseId.isBlank()) return@withLock null

                val releaseTitle = selectedRelease.optString("title").takeIf { it.isNotBlank() }
                val enriched = source.copy(
                    album = releaseTitle?.let { title ->
                        MediaMetadata.Album(id = releaseId, title = title)
                    } ?: source.album,
                    thumbnailUrl = coverUrl ?: source.thumbnailUrl
                )
                if (coverUrl != null) artworkCache[source.id] = enriched
                enriched
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveCover(releaseId: String): String? {
        // Prefer the 1200px endpoint; fall back to the archive's original image.
        for (size in listOf("front-1200", "front")) {
            val url = COVER_ART + releaseId + "/" + size
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Range", "bytes=0-0")
                instanceFollowRedirects = true
            }
            try {
                connection.connect()
                if (connection.responseCode in 200..299) return connection.url.toString()
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    private fun getJson(url: String): JSONObject? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7000
            readTimeout = 7000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            connection.connect()
            if (connection.responseCode !in 200..299) return null
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun escapeQuery(value: String) = value.replace("\\", " ").replace("\"", " ").trim()

    private fun normalize(value: String): String = value
        .lowercase(Locale.ROOT)
        .filter { it.isLetterOrDigit() }
}
