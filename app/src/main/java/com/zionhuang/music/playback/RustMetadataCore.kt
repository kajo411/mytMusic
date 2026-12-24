package com.zionhuang.music.playback

/** Native Rust core for strict recording identity checks. */
internal object RustMetadataCore {
    private const val ARTIST_SEPARATOR = "\u001F"

    private val nativeAvailable: Boolean = runCatching {
        System.loadLibrary("mytmusic_core")
        true
    }.getOrDefault(false)

    fun isExactMatch(
        sourceTitle: String,
        sourceArtists: List<String>,
        candidateTitle: String,
        candidateArtists: List<String>,
        sourceDurationMs: Long,
        candidateDurationMs: Long,
    ): Boolean {
        val sourceArtistValue = sourceArtists.joinToString(ARTIST_SEPARATOR)
        val candidateArtistValue = candidateArtists.joinToString(ARTIST_SEPARATOR)
        if (nativeAvailable) {
            return nativeIsExactMatch(
                sourceTitle, sourceArtistValue, candidateTitle, candidateArtistValue,
                sourceDurationMs, candidateDurationMs,
            )
        }
        return normalize(sourceTitle).isNotEmpty() &&
            normalize(sourceTitle) == normalize(candidateTitle) &&
            sourceArtists.map(::normalize).filter(String::isNotEmpty) ==
            candidateArtists.map(::normalize).filter(String::isNotEmpty) &&
            (sourceDurationMs <= 0 || candidateDurationMs <= 0 ||
                kotlin.math.abs(sourceDurationMs - candidateDurationMs) <= 10_000L)
    }

    private fun normalize(value: String): String =
        value.lowercase().filter(Char::isLetterOrDigit)

    private external fun nativeIsExactMatch(
        sourceTitle: String,
        sourceArtists: String,
        candidateTitle: String,
        candidateArtists: String,
        sourceDurationMs: Long,
        candidateDurationMs: Long,
    ): Boolean
}
