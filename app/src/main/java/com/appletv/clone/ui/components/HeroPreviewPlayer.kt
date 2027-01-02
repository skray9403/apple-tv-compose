package com.appletv.clone.ui.components

import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.appletv.clone.player.ResolvedTrailerStream
import com.appletv.clone.player.TrailerStreamResolver
import com.appletv.clone.ui.motion.AppleTVMotion
import kotlinx.coroutines.delay

/**
 * Apple TV-style muted auto-playing hero trailer preview.
 * - Waits 1.6s of idle focus before resolving a lightweight 360p/480p stream via TrailerStreamResolver.
 * - Uses TextureView + graphicsLayer alpha crossfade for seamless compositing under hero scrims.
 * - Never requests Android audio focus; pauses/releases immediately on scroll, ON_PAUSE, or overlay open.
 * - Disabled automatically when Android reduced-motion is enabled.
 */
@OptIn(UnstableApi::class)
@Composable
fun HeroPreviewOverlay(
    youtubeKey: String?,
    isActive: Boolean,
    isMuted: Boolean,
    onPreviewPlayingChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = remember(context) { AppleTVMotion.isReducedMotionEnabled(context) }

    var resolvedStream by remember(youtubeKey) { mutableStateOf<ResolvedTrailerStream?>(null) }
    var firstFrameRendered by remember(youtubeKey) { mutableStateOf(false) }
    var lifecycleResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> lifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> lifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldRun = isActive && lifecycleResumed && !reducedMotion && !youtubeKey.isNullOrBlank()

    LaunchedEffect(youtubeKey, shouldRun) {
        if (!shouldRun) {
            firstFrameRendered = false
            onPreviewPlayingChanged(false)
            return@LaunchedEffect
        }
        delay(1600L)
        val key = youtubeKey ?: return@LaunchedEffect
        if (resolvedStream == null) {
            val res = TrailerStreamResolver.resolve(key).getOrNull()
            resolvedStream = res
        }
    }

    val stream = if (shouldRun) resolvedStream else null
    val previewPlayer = remember(stream) {
        if (stream == null) null
        else {
            val preferred = stream.qualityOptions
                .filter { it.height in 360..720 }
                .minByOrNull { kotlin.math.abs(it.height - 480) }
            val videoUrl = preferred?.videoUrl ?: stream.videoUrl
            val audioUrl = preferred?.audioUrl ?: stream.audioUrl

            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(8000)
                .setReadTimeoutMs(10000)
                .apply {
                    if (stream.headers.isNotEmpty()) setDefaultRequestProperties(stream.headers)
                }

            val audioAttrs = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()

            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .setAudioAttributes(audioAttrs, false) // Never steal audio focus
                .build()
                .apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                    volume = if (isMuted) 0f else 0.85f
                    playWhenReady = true
                    if (!audioUrl.isNullOrBlank()) {
                        val vSrc = ProgressiveMediaSource.Factory(httpFactory)
                            .createMediaSource(MediaItem.fromUri(Uri.parse(videoUrl)))
                        val aSrc = ProgressiveMediaSource.Factory(httpFactory)
                            .createMediaSource(MediaItem.fromUri(Uri.parse(audioUrl)))
                        setMediaSource(MergingMediaSource(vSrc, aSrc))
                    } else {
                        setMediaItem(MediaItem.fromUri(Uri.parse(videoUrl)))
                    }
                    prepare()
                }
        }
    }

    LaunchedEffect(previewPlayer, isMuted) {
        previewPlayer?.volume = if (isMuted) 0f else 0.85f
    }

    DisposableEffect(previewPlayer) {
        if (previewPlayer == null) {
            firstFrameRendered = false
            onPreviewPlayingChanged(false)
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    firstFrameRendered = true
                    onPreviewPlayingChanged(true)
                }
            }
            previewPlayer.addListener(listener)
            onDispose {
                previewPlayer.removeListener(listener)
                previewPlayer.release()
                firstFrameRendered = false
                onPreviewPlayingChanged(false)
            }
        }
    }

    val previewAlpha by animateFloatAsState(
        targetValue = if (previewPlayer != null && firstFrameRendered) 1f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "hero_preview_alpha"
    )

    if (previewPlayer != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer { alpha = previewAlpha }
        ) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { tv ->
                    previewPlayer.setVideoTextureView(tv)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
