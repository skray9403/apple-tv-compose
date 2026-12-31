package com.appletv.clone.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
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
import com.appletv.clone.data.TraktRepository
import com.appletv.clone.player.HdrHeadroomController
import com.appletv.clone.player.RefreshRateMatcher
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVRadii
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@Immutable
private data class TrackChoice(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val detail: String,
    val isSelected: Boolean
)

private enum class TrackSheetMode { NONE, AUDIO, SUBTITLES }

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

    // Real Media3 Audio & Subtitle track state
    var audioTracks by remember { mutableStateOf<List<TrackChoice>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackChoice>>(emptyList()) }
    var subtitlesDisabled by remember { mutableStateOf(false) }
    var activeTrackSheet by remember { mutableStateOf(TrackSheetMode.NONE) }
    var sidecarStatus by remember { mutableStateOf<String?>(null) }

    // Snapshot & restore Window orientation, brightness, and display mode unconditionally
    DisposableEffect(Unit) {
        val window = activity?.window
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val prevBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val prevModeId = window?.attributes?.preferredDisplayModeId ?: 0
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            try {
                activity?.requestedOrientation = prevOrientation
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window?.attributes?.let { lp ->
                    lp.screenBrightness = prevBrightness
                    lp.preferredDisplayModeId = prevModeId
                    window.attributes = lp
                }
            } catch (_: Throwable) { }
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

    // Local high-frequency playback UI state (isolated from global AppState)
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }
    val savedProgress = remember(title.id, episode?.id) {
        appState.getSavedProgress(title.id, episode?.id)
    }
    var positionMs by remember(title.id, episode?.id) {
        val initialPos = if (savedProgress != null && !savedProgress.completed && savedProgress.positionMs > 10_000L && savedProgress.progressFraction < 0.92f) {
            savedProgress.positionMs
        } else 0L
        mutableLongStateOf(initialPos)
    }
    var durationMs by remember(title.id, episode?.id) {
        mutableLongStateOf(savedProgress?.durationMs?.takeIf { it > 0L } ?: ((episode?.durationMin ?: 52) * 60_000L))
    }
    var audioSessionId by remember { mutableIntStateOf(C.AUDIO_SESSION_ID_UNSET) }
    val didInitialResumeSeek = remember(title.id, episode?.id) { AtomicBoolean(false) }
    val didFinalExitFlush = remember(title.id, episode?.id) { AtomicBoolean(false) }
    var lastScrobbleAction by remember(title.id, episode?.id) { mutableStateOf("") }

    // Media3 ExoPlayer (local content://, Google Drive Bearer/Range, or Stremio streamHeaders)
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

    // SAF Sidecar Subtitle Picker (.srt / .vtt / .ass / .ssa) — preserves position, playWhenReady, and Drive/Stremio headers
    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val player = exoPlayer ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val (displayName, mimeType) = detectSubtitleNameAndMime(context, uri)
        val currentItem = player.currentMediaItem ?: return@rememberLauncherForActivityResult
        val existingSubs = currentItem.localConfiguration?.subtitleConfigurations.orEmpty()
        val newSub = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mimeType)
            .setLanguage("en")
            .setLabel(displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val resumePos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        val updatedItem = currentItem.buildUpon()
            .setSubtitleConfigurations(existingSubs + newSub)
            .build()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        subtitlesDisabled = false
        player.setMediaItem(updatedItem, resumePos)
        player.prepare()
        player.playWhenReady = wasPlaying
        sidecarStatus = "Loaded: $displayName"
        activeTrackSheet = TrackSheetMode.NONE
    }

    fun emitTraktScrobble(action: String, pos: Long, dur: Long) {
        if (!appState.hasTraktCredentials) return
        if (dur <= 0L || dur == C.TIME_UNSET) return
        if (action == lastScrobbleAction && action != "stop") return
        lastScrobbleAction = action
        val pct = ((pos.toFloat() / dur.toFloat()) * 100f).coerceIn(0f, 100f)
        TraktRepository.scrobbleAsync(context, action, title, episode, pct)
    }

    // Attach ExoPlayer listener, auto-resume once, track extraction, and snapshot-before-release teardown
    DisposableEffect(exoPlayer) {
        val player = exoPlayer ?: return@DisposableEffect onDispose { }

        fun refreshTrackLists(tracks: Tracks) {
            val aList = mutableListOf<TrackChoice>()
            val sList = mutableListOf<TrackChoice>()
            tracks.groups.forEachIndexed { gIdx, group ->
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        for (tIdx in 0 until group.length) {
                            if (!group.isTrackSupported(tIdx)) continue
                            val fmt = group.getTrackFormat(tIdx)
                            val lang = fmt.language?.let { Locale(it).displayLanguage }?.ifBlank { "Audio ${aList.size + 1}" }
                                ?: fmt.label ?: "Audio ${aList.size + 1}"
                            val ch = when (fmt.channelCount) {
                                6 -> "5.1"
                                8 -> "7.1"
                                2 -> "Stereo"
                                else -> if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
                            }
                            val codec = fmt.sampleMimeType?.substringAfter("/")?.uppercase() ?: ""
                            val detail = listOf(ch, codec).filter { it.isNotBlank() }.joinToString(" · ")
                            aList.add(
                                TrackChoice(
                                    groupIndex = gIdx,
                                    trackIndex = tIdx,
                                    label = fmt.label?.takeIf { it.isNotBlank() } ?: lang,
                                    detail = detail.ifBlank { lang },
                                    isSelected = group.isTrackSelected(tIdx)
                                )
                            )
                        }
                    }
                    C.TRACK_TYPE_TEXT -> {
                        for (tIdx in 0 until group.length) {
                            if (!group.isTrackSupported(tIdx)) continue
                            val fmt = group.getTrackFormat(tIdx)
                            val lang = fmt.language?.let { Locale(it).displayLanguage }?.ifBlank { "Subtitle ${sList.size + 1}" }
                                ?: fmt.label ?: "Subtitle ${sList.size + 1}"
                            val label = fmt.label?.takeIf { it.isNotBlank() } ?: lang
                            val mime = fmt.sampleMimeType?.substringAfter("/")?.uppercase() ?: "TEXT"
                            sList.add(
                                TrackChoice(
                                    groupIndex = gIdx,
                                    trackIndex = tIdx,
                                    label = label,
                                    detail = mime,
                                    isSelected = group.isTrackSelected(tIdx) && !subtitlesDisabled
                                )
                            )
                        }
                    }
                }
            }
            audioTracks = aList
            subtitleTracks = sList
        }

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val d = player.duration
                    if (d > 0L && d != C.TIME_UNSET) durationMs = d
                    if (didInitialResumeSeek.compareAndSet(false, true)) {
                        val saved = savedProgress
                        if (saved != null && !saved.completed && saved.positionMs > 10_000L && saved.progressFraction < 0.92f) {
                            player.seekTo(saved.positionMs)
                            positionMs = saved.positionMs
                        }
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    val d = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: durationMs
                    if (d > 0L) {
                        appState.recordPlaybackProgress(context, title.id, episode?.id, d, d)
                        if (didFinalExitFlush.compareAndSet(false, true)) {
                            emitTraktScrobble("stop", d, d)
                        }
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: durationMs
                if (dur > 0L) {
                    if (playing) {
                        emitTraktScrobble("start", pos, dur)
                    } else {
                        appState.recordPlaybackProgress(context, title.id, episode?.id, pos, dur)
                        emitTraktScrobble("pause", pos, dur)
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTrackLists(tracks)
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
            // Snapshot position & duration synchronously on main thread BEFORE release()
            val finalPos = runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(positionMs)
            val finalDur = runCatching {
                player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
            }.getOrNull() ?: durationMs
            player.removeListener(listener)
            player.release()
            if (finalDur > 0L && didFinalExitFlush.compareAndSet(false, true)) {
                appState.recordPlaybackProgress(context, title.id, episode?.id, finalPos, finalDur)
                emitTraktScrobble("stop", finalPos, finalDur)
            }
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

    // Local 500ms UI ticker + 10-second throttled persistence flush
    LaunchedEffect(exoPlayer, isPlaying) {
        var ticks = 0
        while (true) {
            if (exoPlayer != null) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                positionMs = pos
                if (d > 0L && d != C.TIME_UNSET) {
                    durationMs = d
                    ticks++
                    if (ticks >= 20 && isPlaying) { // ~10s throttle
                        ticks = 0
                        appState.recordPlaybackProgress(context, title.id, episode?.id, pos, d)
                    }
                }
            } else if (isPlaying && positionMs < durationMs) {
                positionMs = (positionMs + 500L).coerceAtMost(durationMs)
            }
            delay(500)
        }
    }

    fun applyAudioTrack(choice: TrackChoice) {
        val player = exoPlayer ?: return
        val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
            .build()
        activeTrackSheet = TrackSheetMode.NONE
    }

    fun applySubtitleTrack(choice: TrackChoice?) {
        val player = exoPlayer ?: return
        if (choice == null) {
            subtitlesDisabled = true
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        } else {
            val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
            subtitlesDisabled = false
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .addOverride(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
                .build()
        }
        activeTrackSheet = TrackSheetMode.NONE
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
            ) {
                if (activeTrackSheet != TrackSheetMode.NONE) {
                    activeTrackSheet = TrackSheetMode.NONE
                } else {
                    hudVisible = !hudVisible
                }
            }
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
                // Top Row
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
                                text = sidecarStatus ?: episode?.let { "S${it.seasonNumber} E${it.episodeNumber} · ${it.title}" }
                                    ?: when {
                                        isDriveStream -> "Google Drive · ${title.fileName ?: "Stream"}"
                                        hasPlayableMedia -> title.fileName ?: "Stream"
                                        else -> "Preview Mode (Scan local, Drive, or Stremio stream)"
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

                // Center Playback Controls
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

                // Bottom Scrubber + Real Audio & Subtitle Track Buttons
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasPlayableMedia) {
                                PlayerCircleButton(
                                    iconRes = R.drawable.ic_player_language,
                                    contentDescription = "Audio Tracks",
                                    size = 38.dp,
                                    onClick = {
                                        activeTrackSheet = if (activeTrackSheet == TrackSheetMode.AUDIO) TrackSheetMode.NONE else TrackSheetMode.AUDIO
                                    }
                                )
                                PlayerCircleButton(
                                    iconRes = R.drawable.ic_player_subtitles,
                                    contentDescription = "Subtitles",
                                    size = 38.dp,
                                    onClick = {
                                        activeTrackSheet = if (activeTrackSheet == TrackSheetMode.SUBTITLES) TrackSheetMode.NONE else TrackSheetMode.SUBTITLES
                                    }
                                )
                            }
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

        // Apple TV Dark Frosted Track Picker Overlay (Audio / Subtitles + Load .srt/.vtt/.ass Sidecar)
        if (activeTrackSheet != TrackSheetMode.NONE) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 84.dp)
                    .widthIn(min = 260.dp, max = 340.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEE1C1C1E))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (activeTrackSheet == TrackSheetMode.AUDIO) "Audio Tracks" else "Subtitles",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.height(190.dp)
                    ) {
                        if (activeTrackSheet == TrackSheetMode.AUDIO) {
                            if (audioTracks.isEmpty()) {
                                item {
                                    Text(
                                        text = "Default Audio Track",
                                        color = Color.White.copy(alpha = 0.7f),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            } else {
                                items(audioTracks, key = { "aud_${it.groupIndex}_${it.trackIndex}" }) { track ->
                                    TrackPickerRow(
                                        title = track.label,
                                        subtitle = track.detail,
                                        selected = track.isSelected,
                                        onClick = { applyAudioTrack(track) }
                                    )
                                }
                            }
                        } else {
                            item(key = "sub_off") {
                                TrackPickerRow(
                                    title = "Off",
                                    subtitle = "Disable subtitles",
                                    selected = subtitlesDisabled || subtitleTracks.none { it.isSelected },
                                    onClick = { applySubtitleTrack(null) }
                                )
                            }
                            items(subtitleTracks, key = { "sub_${it.groupIndex}_${it.trackIndex}" }) { track ->
                                TrackPickerRow(
                                    title = track.label,
                                    subtitle = track.detail,
                                    selected = track.isSelected && !subtitlesDisabled,
                                    onClick = { applySubtitleTrack(track) }
                                )
                            }
                            item(key = "sub_load_sidecar") {
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF0A84FF))
                                        .clickable {
                                            subtitlePickerLauncher.launch(
                                                arrayOf(
                                                    "application/x-subrip",
                                                    "text/vtt",
                                                    "text/plain",
                                                    "application/octet-stream",
                                                    "*/*"
                                                )
                                            )
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Load External .srt / .vtt / .ass",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackPickerRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_sf_checkmark),
                contentDescription = "Selected",
                tint = Color(0xFF0A84FF),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun detectSubtitleNameAndMime(context: Context, uri: Uri): Pair<String, String> {
    var displayName = "External Subtitles"
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getString(0)?.takeIf { it.isNotBlank() }?.let { displayName = it }
            }
        }
    }
    val lower = displayName.lowercase()
    val byExt = when {
        lower.endsWith(".vtt") || lower.endsWith(".webvtt") -> MimeTypes.TEXT_VTT
        lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
        lower.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
        else -> null
    }
    if (byExt != null) return displayName to byExt

    // Sniff first 4 KB for SAF URIs lacking extensions
    val sniffed = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(4096)
            val n = input.read(buf)
            if (n > 0) String(buf, 0, n, Charsets.UTF_8) else ""
        } ?: ""
    }.getOrDefault("")
    val mime = when {
        sniffed.trimStart('\uFEFF', ' ', '\n', '\r').startsWith("WEBVTT", ignoreCase = true) -> MimeTypes.TEXT_VTT
        sniffed.contains("[Script Info]", ignoreCase = true) || sniffed.contains("Dialogue:", ignoreCase = true) -> MimeTypes.TEXT_SSA
        else -> MimeTypes.APPLICATION_SUBRIP
    }
    return displayName to mime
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
