package com.zionhuang.music.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.zionhuang.music.constants.AlbumArtworkQuality
import com.zionhuang.music.constants.AlbumArtworkQualityKey
import com.zionhuang.music.utils.rememberEnumPreference

fun String.resize(
    width: Int? = null,
    height: Int? = null,
): String {
    if (width == null && height == null) return this
    val requestedSize = width ?: height ?: return this

    // YouTube Music artwork commonly uses either googleusercontent's w/h
    // parameters or ggpht's s parameter. Replace the existing size instead
    // of appending another size suffix to an already-small thumbnail.
    if (startsWith("https://lh3.googleusercontent.com/")) {
        val dimensions = Regex("=w\\d+-h\\d+")
        if (dimensions.containsMatchIn(this)) {
            return dimensions.replace(this, "=w${width ?: requestedSize}-h${height ?: requestedSize}")
        }
    }

    if (startsWith("https://yt3.ggpht.com/")) {
        val sizeParameter = Regex("=s\\d+")
        if (sizeParameter.containsMatchIn(this)) {
            return sizeParameter.replace(this, "=s$requestedSize")
        }
        return "$this=s$requestedSize"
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
