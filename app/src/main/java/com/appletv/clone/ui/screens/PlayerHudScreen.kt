package com.appletv.clone.ui.screens

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.appletv.clone.R
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.EpisodeItem
import com.appletv.clone.data.GoogleDriveRepository
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.player.HdrHeadroomController
import com.appletv.clone.player.RefreshRateMatcher
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVRadii
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerHudScreen(
    title: MediaTitle,
    episode: EpisodeItem?,
    appState: AppleTVAppState,
    onExit: () -> Unit,
    onSwitchTitle: (MediaTitle) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val mediaUriString = episode?.localUri ?: title.localUri
    val hasPlayableMedia = !mediaUriString.isNullOrBlank()
    val isDriveStream = remember(mediaUriString) {
        mediaUriString?.startsWith("https://www.googleapis.com/drive/v3/files/") == true
    }
    val isHdrContent = remember(title.badges) {
        title.badges.any { it.contains("HDR", ignoreCase = true) || it.contains("Vision", ignoreCase = true) }
    }

    // Ported Pixel 8a HDR Headroom Controller & Dialogue Boost state
    val hdrController = remember { HdrHeadroomController() }
    var hdrLockEnabled by remember { mutableStateOf(isHdrContent) }
    var dialogueBoostEnabled by remember { mutableStateOf(true) }
    var cadenceLockEnabled by remember { mutableStateOf(true) }
    var detectedVideoFps by remember { mutableFloatStateOf(0f) }

    // Snapshot & restore Window orientation, brightness, and display mode cleanly
    DisposableEffect(Unit) {
        val window = activity?.window
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val prevBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val prevModeId = window?.attributes?.preferredDisplayModeId ?: 0
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.requestedOrientation = prevOrientation
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.attributes?.let { lp ->
                lp.screenBrightness = prevBrightness
                lp.preferredDisplayModeId = prevModeId
                window.attributes = lp
            }
        }
    }

    // Apply Pixel 8a HDR Headroom sweet-spot brightness when HDR lock is active
    LaunchedEffect(hdrLockEnabled, isHdrContent) {
        val window = activity?.window ?: return@LaunchedEffect
        val lp = window.attributes
        lp.screenBrightness = if (hdrLockEnabled) {
            hdrController.sliderPercentToScreenBrightness(HdrHeadroomController.HDR_SWEET_SPOT_PERCENTAGE)
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = lp
    }

    // Apply 120 Hz Cadence Lock using ported RefreshRateMatcher
    LaunchedEffect(cadenceLockEnabled, detectedVideoFps) {
        if (!cadenceLockEnabled || detectedVideoFps <= 0f) return@LaunchedEffect
        val window = activity?.window ?: return@LaunchedEffect
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display else @Suppress("DEPRECATION") activity.windowManager.defaultDisplay
        if (display != null) {
            val active = display.mode
            val activeOpt = RefreshRateMatcher.ModeOption(active.modeId, active.physicalWidth, active.physicalHeight, active.refreshRate)
            val allOpts = display.supportedModes.map {
                RefreshRateMatcher.ModeOption(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate)
            }
            val best = RefreshRateMatcher.selectBestMode(detectedVideoFps, activeOpt, allOpts)
            if (best != null && best.modeId != window.attributes.preferredDisplayModeId) {
                val lp = window.attributes
                lp.preferredDisplayModeId = best.modeId
                window.attributes = lp
            }
        }
    }

    // Resolve valid Google Drive Bearer token asynchronously when streaming from Drive
    var resolvedDriveToken by remember(mediaUriString) { mutableStateOf<String?>(null) }
    LaunchedEffect(mediaUriString, isDriveStream) {
        if (isDriveStream) {
            resolvedDriveToken = GoogleDriveRepository.resolveValidAccessToken(context).getOrNull()
        }
    }

    // Media3 ExoPlayer (local content:// OR Google Drive Bearer/Range HTTP stream)
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }
    var positionMs by remember(title.id, episode?.id) { mutableLongStateOf(0L) }
    var durationMs by remember(title.id, episode?.id) { mutableLongStateOf(((episode?.durationMin ?: 52) * 60_000L)) }
    var audioSessionId by remember { mutableIntStateOf(C.AUDIO_SESSION_ID_UNSET) }

    val exoPlayer = remember(mediaUriString, isDriveStream, resolvedDriveToken) {
        if (!hasPlayableMedia) null
        else if (isDriveStream && resolvedDriveToken.isNullOrBlank()) null
        else if (isDriveStream) {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setDefaultRequestProperties(mapOf("Authorization" to "Bearer ${resolvedDriveToken.orEmpty()}"))
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.parse(mediaUriString)))
                    prepare()
                    playWhenReady = true
                }
        } else if (
            (mediaUriString.startsWith("https://", ignoreCase = true) || mediaUriString.startsWith("http://", ignoreCase = true)) &&
            title.streamHeaders.isNotEmpty()
        ) {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setDefaultRequestProperties(title.streamHeaders)
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.parse(mediaUriString)))
                    prepare()
                    playWhenReady = true
                }
        } else {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(mediaUriString)))
                prepare()
                playWhenReady = true
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val player = exoPlayer ?: return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onAudioSessionIdChanged(sessionId: Int) {
                audioSessionId = sessionId
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val fps = player.videoFormat?.frameRate ?: 0f
                if (fps > 0f) detectedVideoFps = fps
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Safe LoudnessEnhancer bound strictly inside onAudioSessionIdChanged
    DisposableEffect(audioSessionId, dialogueBoostEnabled) {
        val enhancer = if (dialogueBoostEnabled && audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
            runCatching {
                LoudnessEnhancer(audioSessionId).apply {
                    setTargetGain(HdrHeadroomController.computeEffectiveEnhancerGainMb(0, true))
                    enabled = true
                }
            }.getOrNull()
        } else null
        onDispose {
            runCatching { enhancer?.release() }
        }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            if (exoPlayer != null) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0L) durationMs = d
            } else if (isPlaying && positionMs < durationMs) {
                positionMs = (positionMs + 1000L).coerceAtMost(durationMs)
            }
            delay(500)
        }
    }

    fun launchExternalNextPlayer() {
        val uriStr = mediaUriString ?: return
        exoPlayer?.pause()
        activity?.window?.attributes?.let { lp ->
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            lp.preferredDisplayModeId = 0
            activity.window.attributes = lp
        }
        val uri = Uri.parse(uriStr)
        val authHeaders = when {
            isDriveStream && !resolvedDriveToken.isNullOrBlank() ->
                arrayOf("Authorization", "Bearer ${resolvedDriveToken.orEmpty()}")
            !isDriveStream && title.streamHeaders.isNotEmpty() ->
                title.streamHeaders.flatMap { (k, v) -> listOf(k, v) }.toTypedArray()
            else -> null
        }
        val packages = listOf("dev.anilbeesetti.nextplayer.debug", "dev.anilbeesetti.nextplayer")
        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/*")
                setPackage(pkg)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (authHeaders != null) putExtra("headers", authHeaders)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        val fallback = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (authHeaders != null) putExtra("headers", authHeaders)
        }
        runCatching { context.startActivity(Intent.createChooser(fallback, "Play Video With")) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { hudVisible = !hudVisible }
    ) {
        if (exoPlayer != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                        val subFg = if (isHdrContent) {
                            HdrHeadroomController.dimHdrSubtitleColor(AndroidColor.WHITE)
                        } else {
                            AndroidColor.WHITE
                        }
                        subtitleView?.setStyle(
                            CaptionStyleCompat(
                                subFg,
                                AndroidColor.TRANSPARENT,
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.BLACK,
                                null
                            )
                        )
                    }
                },
                update = { view -> view.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CinematicArtworkCanvas(
                primary = title.artPrimary,
                secondary = title.artSecondary,
                highlight = title.artHighlight,
                modifier = Modifier.fillMaxSize(),
                imageUrl = title.backdropUrl ?: title.posterUrl
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }

        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(AppleTVMotion.quickTween()),
            exit = fadeOut(AppleTVMotion.quickTween()),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PlayerCircleButton(
                            iconRes = R.drawable.ic_player_exit,
                            contentDescription = "Close",
                            onClick = onExit
                        )
                        Column {
                            Text(
                                text = title.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = episode?.let { "S${it.seasonNumber} E${it.episodeNumber} · ${it.title}" }
                                    ?: when {
                                        isDriveStream -> "Google Drive · ${title.fileName ?: "Stream"}"
                                        hasPlayableMedia -> title.fileName ?: "Local Video"
                                        else -> "Preview Mode (Scan local or Drive file to play)"
                                    },
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HudTogglePill(
                            label = if (hdrLockEnabled) "HDR Lock On" else "HDR Lock",
                            active = hdrLockEnabled,
                            onClick = { hdrLockEnabled = !hdrLockEnabled }
                        )
                        HudTogglePill(
                            label = if (dialogueBoostEnabled) "Dialogue +" else "Dialogue",
                            active = dialogueBoostEnabled,
                            onClick = { dialogueBoostEnabled = !dialogueBoostEnabled }
                        )
                        if (hasPlayableMedia) {
                            HudTogglePill(
                                label = "Next Player",
                                active = true,
                                onClick = { launchExternalNextPlayer() }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(36.dp)
                ) {
                    PlayerCircleButton(
                        iconRes = R.drawable.ic_player_rewind,
                        contentDescription = "Rewind 10s",
                        size = 52.dp,
                        onClick = {
                            val target = (positionMs - 10_000L).coerceAtLeast(0L)
                            exoPlayer?.seekTo(target)
                            positionMs = target
                        }
                    )
                    PlayerCircleButton(
                        iconRes = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        size = 64.dp,
                        onClick = {
                            if (exoPlayer != null) {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            } else {
                                isPlaying = !isPlaying
                            }
                        }
                    )
                    PlayerCircleButton(
                        iconRes = R.drawable.ic_player_forward,
                        contentDescription = "Forward 10s",
                        size = 52.dp,
                        onClick = {
                            val target = (positionMs + 10_000L).coerceAtMost(durationMs)
                            exoPlayer?.seekTo(target)
                            positionMs = target
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Slider(
                        value = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                        onValueChange = { frac ->
                            val target = (durationMs * frac).toLong()
                            exoPlayer?.seekTo(target)
                            positionMs = target
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatMs(positionMs),
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            PlayerCircleButton(
                                iconRes = if (isMuted) R.drawable.ic_sf_speaker_muted else R.drawable.ic_sf_speaker_high,
                                contentDescription = "Mute",
                                size = 38.dp,
                                onClick = {
                                    isMuted = !isMuted
                                    exoPlayer?.volume = if (isMuted) 0f else 1f
                                }
                            )
                            Text(
                                text = "-${formatMs((durationMs - positionMs).coerceAtLeast(0L))}",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
            .clip(AppleTVRadii.Pill)
            .background(if (active) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.18f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) Color.Black else Color.White,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
private fun PlayerCircleButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    size: Dp = 42.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}
