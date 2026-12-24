package com.zionhuang.music.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.zionhuang.music.constants.AlbumArtworkQuality
import com.zionhuang.music.constants.AlbumArtworkQualityKey
import com.zionhuang.music.utils.rememberEnumPreference

/**
 * Requests a larger source image from YouTube's image CDN, following Vivi's
 * googleusercontent/ggpht URL handling. This changes the source rendition;
 * it does not upscale a small bitmap locally.
 */
fun String.resize(
    width: Int? = null,
    height: Int? = null,
): String {
    if (width == null && height == null) return this

    val googleusercontent = Regex(
        """https://lh3\\.googleusercontent\\.com/.*=w(\\d+)-h(\\d+).*"""
    ).matchEntire(this)

    if (googleusercontent != null) {
        val originalWidth = googleusercontent.groupValues[1].toIntOrNull() ?: return this
        val originalHeight = googleusercontent.groupValues[2].toIntOrNull() ?: return this
        var targetWidth = width
        var targetHeight = height
        if (targetWidth != null && targetHeight == null) {
            targetHeight = (targetWidth.toFloat() / originalWidth * originalHeight).toInt()
        }
        if (targetWidth == null && targetHeight != null) {
            targetWidth = (targetHeight.toFloat() / originalHeight * originalWidth).toInt()
        }
        if (targetWidth == null || targetHeight == null) return this

        return substringBefore("=w") + "=w$targetWidth-h$targetHeight-p-l90-rj"
    }

    if (startsWith("https://yt3.ggpht.com/")) {
        val requestedSize = width ?: height ?: return this
        val existingSize = Regex("""=s\\d+""")
        return if (existingSize.containsMatchIn(this)) {
            existingSize.replace(this, "=s$requestedSize")
        } else {
            "$this-s$requestedSize"
        }
    }

    return this
}

@Composable
fun rememberArtworkUrl(url: String?): String? {
    val quality by rememberEnumPreference(
        AlbumArtworkQualityKey,
        defaultValue = AlbumArtworkQuality.HIGH
    )
    return remember(url, quality) {
        url?.resize(quality.pixels, quality.pixels)
    }
}
