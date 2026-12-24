package com.zionhuang.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zionhuang.music.LocalPlayerConnection
import com.zionhuang.music.constants.PlayerHorizontalPadding
import com.zionhuang.music.constants.CropAlbumArtKey
import com.zionhuang.music.constants.RotatingThumbnailKey
import com.zionhuang.music.constants.ShowPlayerThumbnailShadowKey
import com.zionhuang.music.constants.PlayerThumbnailShadowElevationKey
import com.zionhuang.music.constants.ThumbnailCornerRadiusKey
import com.zionhuang.music.constants.SwipeThumbnailKey
import com.zionhuang.music.constants.SwipeSensitivityKey
import com.zionhuang.music.constants.ShowLyricsKey
import com.zionhuang.music.constants.ThumbnailCornerRadius
import com.zionhuang.music.ui.component.Lyrics
import com.zionhuang.music.utils.rememberPreference

@Composable
fun Thumbnail(
    sliderPositionProvider: () -> Long?,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val currentView = LocalView.current

    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val error by playerConnection.error.collectAsState()
    val isPlaying by playerConnection.isPlaying.collectAsState()

    val cropAlbumArt by rememberPreference(CropAlbumArtKey, defaultValue = false)
    val rotatingThumbnail by rememberPreference(RotatingThumbnailKey, defaultValue = false)
    val showArtworkShadow by rememberPreference(ShowPlayerThumbnailShadowKey, defaultValue = false)
    val artworkShadowElevation by rememberPreference(PlayerThumbnailShadowElevationKey, defaultValue = 8f)
    val artworkCornerRadius by rememberPreference(ThumbnailCornerRadiusKey, defaultValue = 3f)
    val swipeThumbnail by rememberPreference(SwipeThumbnailKey, defaultValue = true)
    val swipeSensitivity by rememberPreference(SwipeSensitivityKey, defaultValue = 0.73f)
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
    val canSkipNext by playerConnection.canSkipNext.collectAsState()
    val artworkShape = RoundedCornerShape((artworkCornerRadius * 2f).dp)
    val rotationTransition = rememberInfiniteTransition(label = "albumArtworkRotation")
    val artworkRotation by rotationTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isPlaying && rotatingThumbnail) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20_000, easing = LinearEasing)
        ),
        label = "albumArtworkRotation"
    )

    val showLyrics by rememberPreference(ShowLyricsKey, false)

    DisposableEffect(showLyrics) {
        currentView.keepScreenOn = showLyrics
        onDispose {
            currentView.keepScreenOn = false
        }
    }

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = !showLyrics && error == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = PlayerHorizontalPadding)
            ) {
                AsyncImage(
                    model = mediaMetadata?.thumbnailUrl,
                    contentDescription = null,
                    contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(if (showArtworkShadow) artworkShadowElevation.dp else 0.dp, artworkShape)
                        .clip(artworkShape)
                        .graphicsLayer { rotationZ = artworkRotation }
                        .pointerInput(swipeThumbnail, swipeSensitivity, canSkipPrevious, canSkipNext) {
                            if (swipeThumbnail) {
                                var horizontalDrag = 0f
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { change, dragAmount ->
                                        horizontalDrag += dragAmount
                                        change.consume()
                                    },
                                    onDragEnd = {
                                        val threshold = size.width * (0.35f - 0.2f * swipeSensitivity)
                                        when {
                                            horizontalDrag <= -threshold && canSkipNext ->
                                                playerConnection.player.seekToNextMediaItem()
                                            horizontalDrag >= threshold && canSkipPrevious ->
                                                playerConnection.player.seekToPreviousMediaItem()
                                        }
                                        horizontalDrag = 0f
                                    },
                                    onDragCancel = { horizontalDrag = 0f }
                                )
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { offset ->
                                    if (offset.x < size.width / 2) {
                                        playerConnection.player.seekBack()
                                    } else {
                                        playerConnection.player.seekForward()
                                    }
                                }
                            )
                        }
                )
            }
        }

        AnimatedVisibility(
            visible = showLyrics && error == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Lyrics(sliderPositionProvider = sliderPositionProvider)
        }

        AnimatedVisibility(
            visible = error != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .padding(32.dp)
                .align(Alignment.Center)
        ) {
            error?.let { error ->
                PlaybackError(
                    error = error,
                    retry = playerConnection.player::prepare
                )
            }
        }
    }
}
