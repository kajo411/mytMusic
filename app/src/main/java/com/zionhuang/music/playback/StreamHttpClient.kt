package com.zionhuang.music.playback

import com.zionhuang.innertube.YouTube
import okhttp3.OkHttpClient

/**
 * Shared connection pool for the audio stream and download paths.
 * Reusing one client avoids rebuilding pools and TLS connections per source.
 */
internal object StreamHttpClient {
    val client: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OkHttpClient.Builder()
            .proxy(YouTube.proxy)
            .retryOnConnectionFailure(true)
            .build()
    }
}
