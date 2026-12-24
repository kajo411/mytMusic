package com.zionhuang.music.lyrics

import android.content.Context
import android.util.LruCache
import com.zionhuang.music.constants.LyricsPrioritizeSyncAccuracyKey
import com.zionhuang.music.constants.LyricsProviderOrderKey
import com.zionhuang.music.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import com.zionhuang.music.models.MediaMetadata
import com.zionhuang.music.utils.dataStore
import com.zionhuang.music.utils.get
import com.zionhuang.music.utils.reportException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class LyricsHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lyricsProviders = listOf(
        YouTubeSubtitleLyricsProvider,
        LrcLibLyricsProvider,
        KuGouLyricsProvider,
        YouTubeLyricsProvider,
    )
    private val cache = LruCache<String, List<LyricsResult>>(MAX_CACHE_SIZE)

    private fun orderedLyricsProviders(): List<LyricsProvider> {
        val savedOrder = context.dataStore[LyricsProviderOrderKey]
            .orEmpty()
            .split(",")
            .filter(String::isNotBlank)
        if (savedOrder.isEmpty()) return lyricsProviders
        return lyricsProviders.sortedBy { provider ->
            savedOrder.indexOf(provider.name).let { index ->
                if (index < 0) Int.MAX_VALUE else index
            }
        }
    }

    suspend fun getLyrics(mediaMetadata: MediaMetadata): String {
        val cached = cache.get(mediaMetadata.id)?.firstOrNull()
        if (cached != null) return cached.lyrics

        val prioritizeSync = context.dataStore[LyricsPrioritizeSyncAccuracyKey] ?: true
        var firstAvailable: LyricsResult? = null
        val artist = mediaMetadata.artists.joinToString { it.name }

        orderedLyricsProviders().forEach { provider ->
            if (provider.isEnabled(context)) {
                provider.getLyrics(
                    mediaMetadata.id,
                    mediaMetadata.title,
                    artist,
                    mediaMetadata.duration,
                ).onSuccess { lyrics ->
                    val result = LyricsResult(provider.name, lyrics)
                    if (firstAvailable == null) firstAvailable = result

                    // Prefer timestamped line-synced lyrics when enabled, but retain
                    // the first available result as a safe fallback.
                    val hasSync = LyricsUtils.parseLyrics(lyrics).isNotEmpty()
                    if (!prioritizeSync || hasSync) {
                        cache.put(mediaMetadata.id, listOf(result))
                        return lyrics
                    }
                }.onFailure {
                    reportException(it)
                }
            }
        }

        firstAvailable?.let {
            cache.put(mediaMetadata.id, listOf(it))
            return it.lyrics
        }
        return LYRICS_NOT_FOUND
    }

    suspend fun getAllLyrics(
        mediaId: String,
        songTitle: String,
        songArtists: String,
        duration: Int,
        callback: (LyricsResult) -> Unit,
    ) {
        val cacheKey = "$songArtists-$songTitle".replace(" ", "")
        cache.get(cacheKey)?.let { results ->
            results.forEach {
                callback(it)
            }
            return
        }
        val allResult = mutableListOf<LyricsResult>()
        orderedLyricsProviders().forEach { provider ->
            if (provider.isEnabled(context)) {
                provider.getAllLyrics(mediaId, songTitle, songArtists, duration) { lyrics ->
                    val result = LyricsResult(provider.name, lyrics)
                    allResult += result
                    callback(result)
                }
            }
        }
        cache.put(cacheKey, allResult)
    }

    companion object {
        private const val MAX_CACHE_SIZE = 3
    }
}

data class LyricsResult(
    val providerName: String,
    val lyrics: String,
)
