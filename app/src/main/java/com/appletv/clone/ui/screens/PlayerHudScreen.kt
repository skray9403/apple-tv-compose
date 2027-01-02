package com.appletv.clone.ui.screens

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.appletv.clone.R
import com.appletv.clone.cast.DlnaCastController
import com.appletv.clone.data.AppRoute
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.EpisodeItem
import com.appletv.clone.data.GoogleDriveRepository
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.QualityOption
import com.appletv.clone.data.TraktRepository
import com.appletv.clone.player.DownloadedSubtitle
import com.appletv.clone.player.HdrHeadroomController
import com.appletv.clone.player.OnlineSubtitleRepository
import com.appletv.clone.player.OnlineSubtitleResult
import com.appletv.clone.player.SubtitleAppearancePrefs
import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.id3.ChapterFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import com.appletv.clone.data.BackendPreferences
import com.appletv.clone.data.TitleTrackMemory
import com.appletv.clone.player.RefreshRateMatcher
import com.appletv.clone.player.SkipSegment
import com.appletv.clone.player.SkipSegmentRepository
import com.appletv.clone.widget.ContinueWatchingWidgetStore
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.components.TechBadgeRow
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVRadii
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

@Immutable
private data class TrackChoice(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val detail: String,
    val isSelected: Boolean
)

@Immutable
private data class MediaChapter(
    val title: String,
    val startMs: Long,
    val endMs: Long
)

private enum class TrackSheetMode { NONE, AUDIO, SUBTITLES, QUALITY, SPEED_TIMER }
private enum class GestureZone { NONE, BRIGHTNESS, VOLUME, MINI_PIP }
private enum class PortraitPanelTab { NONE, INFO, CONTINUE_WATCHING }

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
    val lifecycleOwner = LocalLifecycleOwner.current
    val config = LocalConfiguration.current
    val density = LocalDensity.current

    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isInPip = appState.isInPipMode
    val isMinimized = appState.isPlayerMinimized && !isInPip

    val offlineCachedUri = remember(title.id, episode?.id, appState.offlineDownloads.size) {
        appState.resolveOfflineLocalUri(title.id, episode?.id)
    }
    val mediaUriString = offlineCachedUri ?: episode?.localUri ?: title.localUri
    val hasPlayableMedia = !mediaUriString.isNullOrBlank()
    val isDriveStream = remember(mediaUriString) {
        mediaUriString?.startsWith("https://www.googleapis.com/drive/v3/files/") == true
    }
    // Real HDR detection & technical badges from decoded ExoPlayer Track Format/ColorInfo — never from filename/fake badges
    var isRealHdrVideo by remember(mediaUriString) { mutableStateOf(false) }
    var hdrUserToggled by remember(mediaUriString) { mutableStateOf(false) }
    var decodedTechBadges by remember(mediaUriString) { mutableStateOf<List<String>>(emptyList()) }
    var mediaChapters by remember(mediaUriString) { mutableStateOf<List<MediaChapter>>(emptyList()) }
    val haptics = LocalHapticFeedback.current
    val initialTrackMemory = remember(title.id) { BackendPreferences.loadTitleTrackMemory(context, title.id) }
    var isHoldSpeedBoost by remember(mediaUriString) { mutableStateOf(false) }

    // Ported Pixel 8a HDR Headroom Controller & Dialogue Boost state
    val hdrController = remember { HdrHeadroomController() }
    var hdrLockEnabled by remember(mediaUriString) { mutableStateOf(false) }

    // Active quality option for multi-quality streams (e.g. YouTube trailers)
    val availableQualities = remember(title.id, episode?.id) {
        if (episode == null) title.qualityOptions else emptyList()
    }
    var selectedQuality by remember(title.id, episode?.id) {
        mutableStateOf(
            availableQualities.firstOrNull { it.videoUrl == mediaUriString }
                ?: availableQualities.firstOrNull()
        )
    }

    // M4: Pro Player Gestures, Pinch Fit/Zoom, Playback Speed & Sleep Timer state
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var isZoomedFill by remember { mutableStateOf(false) }
    var playbackSpeed by remember(title.id) { mutableFloatStateOf(initialTrackMemory?.speed ?: 1.0f) }
    var sleepTimerMode by remember { mutableStateOf("Off") }
    var sleepTimerRemainingSec by remember { mutableIntStateOf(-1) }
    var manualBrightnessOverride by remember { mutableStateOf<Float?>(null) }
    var gestureOverlayKind by remember { mutableStateOf<String?>(null) }
    var gestureOverlayFraction by remember { mutableFloatStateOf(0f) }
    var gestureOverlayTick by remember { mutableIntStateOf(0) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var seekFeedbackIsRight by remember { mutableStateOf(false) }
    var seekFeedbackTick by remember { mutableIntStateOf(0) }
    var zoomFeedbackText by remember { mutableStateOf<String?>(null) }
    var zoomFeedbackTick by remember { mutableIntStateOf(0) }

    // M5: Online Subtitle Search, Live Appearance (Size/HDR Dimming/Box) & Timing Offset state
    val playerScope = rememberCoroutineScope()
    var subPrefs by remember { mutableStateOf(OnlineSubtitleRepository.loadAppearancePrefs(context)) }
    var onlineSubResults by remember(title.id, episode?.id) { mutableStateOf<List<OnlineSubtitleResult>>(emptyList()) }
    var onlineSubSearching by remember(title.id, episode?.id) { mutableStateOf(false) }
    var onlineSubSearched by remember(title.id, episode?.id) { mutableStateOf(false) }
    var onlineSubDownloadingId by remember(title.id, episode?.id) { mutableStateOf<String?>(null) }
    var activeDownloadedSub by remember(title.id, episode?.id) { mutableStateOf<DownloadedSubtitle?>(null) }
    var subOffsetMs by remember(title.id, episode?.id) { mutableLongStateOf(initialTrackMemory?.subOffsetMs ?: 0L) }
    var dialogueBoostEnabled by remember { mutableStateOf(true) }
    var cadenceLockEnabled by remember { mutableStateOf(true) }
    var detectedVideoFps by remember { mutableFloatStateOf(0f) }

    // Real Media3 Audio & Subtitle track state
    var audioTracks by remember { mutableStateOf<List<TrackChoice>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackChoice>>(emptyList()) }
    var subtitlesDisabled by remember { mutableStateOf(false) }
    var activeTrackSheet by remember { mutableStateOf(TrackSheetMode.NONE) }
    var portraitTab by remember { mutableStateOf(PortraitPanelTab.NONE) }
    var sidecarStatus by remember { mutableStateOf<String?>(null) }

    // Pull-down drag offset for smooth viewport morph -> in-app mini-PiP
    var dragDownOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDraggingDown by remember { mutableStateOf(false) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragDownOffsetPx,
        animationSpec = if (isDraggingDown) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.86f, stiffness = 380f),
        label = "player_drag_y"
    )

    // Draggable position offset & controls toggle for floating in-app mini-PiP card
    var miniOffsetX by remember { mutableFloatStateOf(0f) }
    var miniOffsetY by remember { mutableFloatStateOf(0f) }
    var miniHudVisible by remember { mutableStateOf(true) }
    var manualLandscape by remember { mutableStateOf<Boolean?>(null) }

    // Explicit Fullscreen/Portrait toggle + natural sensor rotation; restore UNSPECIFIED on minimize or exit
    DisposableEffect(isMinimized, manualLandscape) {
        val window = activity?.window
        if (!isMinimized) {
            activity?.requestedOrientation = when (manualLandscape) {
                true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                false -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                null -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            }
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            manualLandscape = null
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            try {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window?.attributes?.let { lp ->
                    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    lp.preferredDisplayModeId = 0
                    window.attributes = lp
                }
            } catch (_: Throwable) { }
        }
    }

    // Strict Immersive System Bars in Landscape Full-Screen
    val isLandscapeFullscreen = isLandscape && !isMinimized && !isInPip
    DisposableEffect(isLandscapeFullscreen) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isLandscapeFullscreen) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = window.attributes
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    window.attributes = lp
                }
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            activity?.window?.let { w ->
                WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Apply Pixel 8a HDR Headroom sweet-spot brightness STRICTLY for real HDR videos (unless user swiped manual brightness)
    LaunchedEffect(hdrLockEnabled, isRealHdrVideo, isMinimized, manualBrightnessOverride) {
        val window = activity?.window ?: return@LaunchedEffect
        val lp = window.attributes
        lp.screenBrightness = when {
            isMinimized -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            manualBrightnessOverride != null -> manualBrightnessOverride!!
            hdrLockEnabled && isRealHdrVideo -> hdrController.sliderPercentToScreenBrightness(HdrHeadroomController.HDR_SWEET_SPOT_PERCENTAGE)
            else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = lp
    }

    // M4: Auto-hide gesture feedback pills
    LaunchedEffect(gestureOverlayTick) {
        if (gestureOverlayKind != null) {
            delay(900L)
            gestureOverlayKind = null
        }
    }
    LaunchedEffect(seekFeedbackTick) {
        if (seekFeedbackText != null) {
            delay(750L)
            seekFeedbackText = null
        }
    }
    LaunchedEffect(zoomFeedbackTick) {
        if (zoomFeedbackText != null) {
            delay(900L)
            zoomFeedbackText = null
        }
    }

    // Apply 120 Hz Cadence Lock using ported RefreshRateMatcher
    LaunchedEffect(cadenceLockEnabled, detectedVideoFps, isMinimized) {
        if (!cadenceLockEnabled || detectedVideoFps <= 0f || isMinimized) return@LaunchedEffect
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

    // Local high-frequency playback UI state
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var skipSegments by remember(title.id, episode?.id) { mutableStateOf<List<SkipSegment>>(emptyList()) }
    var upNextDismissed by remember(title.id, episode?.id) { mutableStateOf(false) }

    val nextEpisode = remember(title.episodes, episode?.id) {
        val cur = episode ?: return@remember null
        val ordered = title.episodes.sortedWith(compareBy<EpisodeItem> { it.seasonNumber }.thenBy { it.episodeNumber })
        val idx = ordered.indexOfFirst { it.id == cur.id }
        if (idx >= 0 && idx + 1 < ordered.size) ordered[idx + 1] else null
    }

    // M3: Auto-hide HUD after 3.5s while playing (cancels when paused, minimized, or sheets/panels open)
    LaunchedEffect(hudVisible, isPlaying, isMinimized, isInPip, activeTrackSheet, portraitTab, hudInteractionTick) {
        if (hudVisible && isPlaying && !isMinimized && !isInPip &&
            activeTrackSheet == TrackSheetMode.NONE && portraitTab == PortraitPanelTab.NONE
        ) {
            delay(3500L)
            hudVisible = false
        }
    }

    // M3: Fetch IntroDB skip segments for TV episodes
    LaunchedEffect(title.imdbId, episode?.seasonNumber, episode?.episodeNumber) {
        val remote = SkipSegmentRepository.fetchSkipSegments(
            imdbId = title.imdbId,
            season = episode?.seasonNumber,
            episode = episode?.episodeNumber
        )
        if (remote.isNotEmpty()) {
            skipSegments = (skipSegments + remote).distinctBy { "${it.label}_${it.startMs / 1000}" }
        }
    }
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

    // Single persistent Media3 ExoPlayer with Jellyfin FFmpeg software audio decoding (EAC3/Atmos/AC3/DTS/TrueHD)
    val secondaryAudioUri = if (episode == null) title.secondaryAudioUri else null
    val exoPlayer = remember(mediaUriString, secondaryAudioUri, isDriveStream, resolvedDriveToken) {
        if (!hasPlayableMedia) null
        else if (isDriveStream && resolvedDriveToken.isNullOrBlank()) null
        else {
            val renderersFactory = DefaultRenderersFactory(context)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                .setEnableDecoderFallback(true)
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            val builder = ExoPlayer.Builder(context, renderersFactory)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
            var customMediaSourceFactory: DefaultMediaSourceFactory? = null
            if (isDriveStream) {
                val httpFactory = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .setDefaultRequestProperties(mapOf("Authorization" to "Bearer ${resolvedDriveToken.orEmpty()}"))
                customMediaSourceFactory = DefaultMediaSourceFactory(httpFactory)
                builder.setMediaSourceFactory(customMediaSourceFactory)
            } else if (
                (mediaUriString.startsWith("https://", ignoreCase = true) || mediaUriString.startsWith("http://", ignoreCase = true)) &&
                title.streamHeaders.isNotEmpty()
            ) {
                val httpFactory = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .setDefaultRequestProperties(title.streamHeaders)
                customMediaSourceFactory = DefaultMediaSourceFactory(httpFactory)
                builder.setMediaSourceFactory(customMediaSourceFactory)
            }
            builder.build().apply {
                val sessionMeta = MediaMetadata.Builder()
                    .setTitle(title.title)
                    .setSubtitle(episode?.let { "S${it.seasonNumber} E${it.episodeNumber} · ${it.title}" } ?: title.fileName)
                    .setArtist(title.genre.ifBlank { "Apple TV" })
                    .apply {
                        val art = episode?.stillUrl ?: title.backdropUrl ?: title.posterUrl
                        if (!art.isNullOrBlank()) setArtworkUri(Uri.parse(art))
                    }
                    .build()
                val baseMediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(mediaUriString))
                    .setMediaMetadata(sessionMeta)
                    .build()
                if (!secondaryAudioUri.isNullOrBlank()) {
                    val factory = customMediaSourceFactory ?: DefaultMediaSourceFactory(context)
                    val videoSource = factory.createMediaSource(baseMediaItem)
                    val audioSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(secondaryAudioUri)))
                    setMediaSource(MergingMediaSource(true, videoSource, audioSource))
                } else {
                    setMediaItem(baseMediaItem)
                }
                // v32: Apply per-title track memory or global preferred languages ONCE at session init
                val prefAudioIso = BackendPreferences.languageNameToIso(initialTrackMemory?.audioLang)
                    ?: BackendPreferences.languageNameToIso(BackendPreferences.loadPreferredAudioLang(context))
                val prefSubDisabled = initialTrackMemory?.subDisabled
                    ?: BackendPreferences.loadPreferredSubLang(context).equals("Off", ignoreCase = true)
                val prefSubIso = if (prefSubDisabled) null else (
                    BackendPreferences.languageNameToIso(initialTrackMemory?.subLang)
                        ?: BackendPreferences.languageNameToIso(BackendPreferences.loadPreferredSubLang(context))
                )
                trackSelectionParameters = trackSelectionParameters.buildUpon().apply {
                    if (!prefAudioIso.isNullOrBlank()) setPreferredAudioLanguage(prefAudioIso)
                    if (prefSubDisabled) {
                        setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    } else if (!prefSubIso.isNullOrBlank()) {
                        setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        setPreferredTextLanguage(prefSubIso)
                    }
                }.build()
                prepare()
                playWhenReady = true
            }
        }
    }

    // M6: Media3 MediaSession for lockscreen, Quick Settings & Bluetooth media controls
    DisposableEffect(exoPlayer, title.id, episode?.id) {
        val player = exoPlayer ?: return@DisposableEffect onDispose { }
        val launchIntent = Intent(context, com.appletv.clone.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionPi = PendingIntent.getActivity(
            context,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val session = runCatching {
            MediaSession.Builder(context, player)
                .setId("appletv_${title.id}_${episode?.id ?: "main"}_${System.nanoTime()}")
                .setSessionActivity(sessionPi)
                .build()
        }.getOrNull()
        onDispose {
            runCatching { session?.release() }
        }
    }

    // M4 + v32: Keep ExoPlayer playback speed synced (Hold-for-2x temporarily overrides without mutating user speed)
    LaunchedEffect(exoPlayer, playbackSpeed, isHoldSpeedBoost) {
        exoPlayer?.setPlaybackSpeed(if (isHoldSpeedBoost) 2.0f else playbackSpeed)
    }
    DisposableEffect(Unit) {
        onDispose { isHoldSpeedBoost = false }
    }

    // M4: Sleep timer countdown (pauses playback cleanly at 0)
    LaunchedEffect(sleepTimerRemainingSec, isPlaying, exoPlayer) {
        if (sleepTimerRemainingSec > 0 && isPlaying) {
            delay(1000L)
            val next = sleepTimerRemainingSec - 1
            if (next <= 0) {
                exoPlayer?.pause()
                sleepTimerRemainingSec = -1
                sleepTimerMode = "Off"
            } else {
                sleepTimerRemainingSec = next
            }
        }
    }

    // SAF Sidecar Subtitle Picker (.srt / .vtt / .ass / .ssa)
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
        runCatching {
            if (mimeType == MimeTypes.APPLICATION_SUBRIP || mimeType == MimeTypes.TEXT_VTT) {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (raw.isNotBlank()) {
                    activeDownloadedSub = DownloadedSubtitle(
                        uri = uri,
                        rawText = raw,
                        mimeType = mimeType,
                        extension = if (mimeType == MimeTypes.TEXT_VTT) "vtt" else "srt",
                        label = displayName,
                        languageCode = "en"
                    )
                    subOffsetMs = 0L
                }
            }
        }
        sidecarStatus = "Loaded: $displayName"
        activeTrackSheet = TrackSheetMode.NONE
    }

    fun attachSubtitleConfig(uri: Uri, mimeType: String, label: String, lang: String) {
        val player = exoPlayer ?: return
        val currentItem = player.currentMediaItem ?: return
        val newSub = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mimeType)
            .setLanguage(lang)
            .setLabel(label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val resumePos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        val updatedItem = currentItem.buildUpon()
            .setSubtitleConfigurations(listOf(newSub))
            .build()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        subtitlesDisabled = false
        player.setMediaItem(updatedItem, resumePos)
        player.prepare()
        player.playWhenReady = wasPlaying
    }

    fun triggerOnlineSubtitleSearch() {
        if (onlineSubSearching) return
        onlineSubSearching = true
        playerScope.launch {
            onlineSubResults = OnlineSubtitleRepository.searchSubtitles(
                imdbId = title.imdbId,
                season = episode?.seasonNumber,
                episode = episode?.episodeNumber
            )
            onlineSubSearching = false
            onlineSubSearched = true
        }
    }

    fun selectOnlineSubtitle(item: OnlineSubtitleResult) {
        if (onlineSubDownloadingId != null) return
        onlineSubDownloadingId = item.id
        playerScope.launch {
            OnlineSubtitleRepository.downloadSubtitleToCache(context, item)
                .onSuccess { dl ->
                    activeDownloadedSub = dl
                    subOffsetMs = 0L
                    attachSubtitleConfig(dl.uri, dl.mimeType, dl.label, dl.languageCode)
                    sidecarStatus = "Subtitles: ${dl.label}"
                    activeTrackSheet = TrackSheetMode.NONE
                }
                .onFailure {
                    sidecarStatus = "Subtitle download failed"
                }
            onlineSubDownloadingId = null
        }
    }

    fun adjustSubtitleOffset(deltaMs: Long) {
        val dl = activeDownloadedSub ?: return
        val nextOffset = if (deltaMs == 0L) 0L else (subOffsetMs + deltaMs).coerceIn(-10_000L, 10_000L)
        subOffsetMs = nextOffset
        val prevMem = BackendPreferences.loadTitleTrackMemory(context, title.id) ?: TitleTrackMemory()
        BackendPreferences.saveTitleTrackMemory(context, title.id, prevMem.copy(subOffsetMs = nextOffset))
        val shiftedUri = OnlineSubtitleRepository.writeShiftedSubtitle(context, dl, nextOffset)
        val suffix = if (nextOffset == 0L) "" else " (${if (nextOffset > 0) "+" else ""}${nextOffset / 1000.0}s)"
        attachSubtitleConfig(shiftedUri, dl.mimeType, dl.label + suffix, dl.languageCode)
        sidecarStatus = "Subtitle Sync: ${if (nextOffset >= 0) "+" else ""}${nextOffset / 1000.0}s"
    }

    fun updateSubPrefs(updated: SubtitleAppearancePrefs) {
        subPrefs = updated
        OnlineSubtitleRepository.saveAppearancePrefs(context, updated)
    }

    fun emitTraktScrobble(action: String, pos: Long, dur: Long) {
        if (title.sourceType == "TRAILER") return
        if (!appState.hasTraktCredentials) return
        if (dur <= 0L || dur == C.TIME_UNSET) return
        if (action == lastScrobbleAction && action != "stop") return
        lastScrobbleAction = action
        val pct = ((pos.toFloat() / dur.toFloat()) * 100f).coerceIn(0f, 100f)
        TraktRepository.scrobbleAsync(context, action, title, episode, pct)
    }

    fun enterSystemPip() {
        val act = activity ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            appState.isPlayerMinimized = true
            return
        }
        if (!act.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            appState.isPlayerMinimized = true
            return
        }
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            act.enterPictureInPictureMode(params)
        }.onFailure {
            appState.isPlayerMinimized = true
        }
    }

    // M8: Pause local ExoPlayer whenever a LAN DLNA cast session is active
    val castScope = rememberCoroutineScope()
    val activeCastSession = appState.activeCastSession
    LaunchedEffect(activeCastSession != null, exoPlayer) {
        if (activeCastSession != null) {
            exoPlayer?.pause()
            isPlaying = false
        }
    }

        DisposableEffect(exoPlayer) {
        val player = exoPlayer ?: return@DisposableEffect onDispose { }

        fun refreshTrackLists(tracks: Tracks) {
            val aList = mutableListOf<TrackChoice>()
            val sList = mutableListOf<TrackChoice>()
            val liveBadges = mutableListOf<String>()
            var detectedHdr = false
            tracks.groups.forEachIndexed { gIdx, group ->
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        for (tIdx in 0 until group.length) {
                            if (group.isTrackSelected(tIdx)) {
                                val fmt = group.getTrackFormat(tIdx)
                                if (fmt.height >= 2100 || fmt.width >= 3800) {
                                    liveBadges.add("4K")
                                } else if (fmt.height >= 700) {
                                    liveBadges.add("HD")
                                }
                                val transfer = fmt.colorInfo?.colorTransfer
                                val codecs = fmt.codecs?.lowercase().orEmpty()
                                val isDv = fmt.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION ||
                                    codecs.startsWith("dvhe") || codecs.startsWith("dvh1") || codecs.startsWith("dav1")
                                when {
                                    isDv -> {
                                        detectedHdr = true
                                        liveBadges.add("Dolby Vision")
                                    }
                                    transfer == C.COLOR_TRANSFER_ST2084 -> {
                                        detectedHdr = true
                                        liveBadges.add("HDR10")
                                    }
                                    transfer == C.COLOR_TRANSFER_HLG -> {
                                        detectedHdr = true
                                        liveBadges.add("HLG")
                                    }
                                }
                            }
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        for (tIdx in 0 until group.length) {
                            val fmt = group.getTrackFormat(tIdx)
                            if (group.isTrackSelected(tIdx)) {
                                when {
                                    fmt.sampleMimeType == MimeTypes.AUDIO_E_AC3_JOC -> liveBadges.add("Dolby Atmos")
                                    fmt.sampleMimeType == MimeTypes.AUDIO_TRUEHD -> liveBadges.add("TrueHD")
                                    fmt.sampleMimeType == MimeTypes.AUDIO_DTS ||
                                        fmt.sampleMimeType == MimeTypes.AUDIO_DTS_HD ||
                                        fmt.sampleMimeType == MimeTypes.AUDIO_DTS_X -> liveBadges.add("DTS")
                                    fmt.channelCount >= 6 -> liveBadges.add("5.1")
                                }
                            }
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
            decodedTechBadges = liveBadges.distinct()
            isRealHdrVideo = detectedHdr
            if (!detectedHdr) {
                hdrLockEnabled = false
            } else if (!hdrUserToggled) {
                hdrLockEnabled = true
            }
        }

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    refreshTrackLists(player.currentTracks)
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
                        if (title.sourceType != "TRAILER") appState.recordPlaybackProgress(context, title.id, episode?.id, d, d)
                        if (didFinalExitFlush.compareAndSet(false, true)) {
                            emitTraktScrobble("stop", d, d)
                        }
                    }
                    if (sleepTimerMode == "End of Episode") {
                        player.pause()
                        sleepTimerMode = "Off"
                        sleepTimerRemainingSec = -1
                    } else if (appState.playNextEpisode && nextEpisode != null && !upNextDismissed) {
                        appState.activeOverlay = com.appletv.clone.data.AppOverlay.Player(title, nextEpisode)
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
                        if (title.sourceType != "TRAILER") appState.recordPlaybackProgress(context, title.id, episode?.id, pos, dur)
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

            override fun onMetadata(metadata: Metadata) {
                for (i in 0 until metadata.length()) {
                    val entry = metadata.get(i)
                    if (entry is ChapterFrame) {
                        val subTitle = (0 until entry.subFrameCount)
                            .mapNotNull { idx -> entry.getSubFrame(idx) as? TextInformationFrame }
                            .firstOrNull { it.id.equals("TIT2", ignoreCase = true) }
                            ?.values?.firstOrNull()?.trim()
                        val chapTitle = subTitle?.takeIf { it.isNotBlank() }
                            ?: entry.chapterId.trim().ifBlank { "Chapter" }
                        val chapStart = entry.startTimeMs.toLong().coerceAtLeast(0L)
                        val chapEnd = entry.endTimeMs.toLong().coerceAtLeast(chapStart)
                        mediaChapters = (mediaChapters + MediaChapter(chapTitle, chapStart, chapEnd))
                            .distinctBy { it.startMs / 1000L }
                            .sortedBy { it.startMs }
                        val seg = SkipSegmentRepository.parseChapterSkipSegment(
                            chapterTitle = chapTitle,
                            startMs = chapStart,
                            endMs = chapEnd
                        )
                        if (seg != null) {
                            skipSegments = (skipSegments + seg).distinctBy { "${it.label}_${it.startMs / 1000}" }
                        }
                    }
                }
            }
        }
        player.addListener(listener)
        onDispose {
            val finalPos = runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(positionMs)
            val finalDur = runCatching {
                player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
            }.getOrNull() ?: durationMs
            player.removeListener(listener)
            player.release()
            if (finalDur > 0L && didFinalExitFlush.compareAndSet(false, true)) {
                if (title.sourceType != "TRAILER") {
                    appState.recordPlaybackProgress(context, title.id, episode?.id, finalPos, finalDur)
                    val remMin = ((finalDur - finalPos).coerceAtLeast(0L) / 60_000L).toInt()
                    val subText = episode?.let { "S${it.seasonNumber} E${it.episodeNumber} · ${remMin}m left" }
                        ?: if (remMin > 0) "${remMin}m remaining" else title.runtimeLabel
                    val frac = if (finalDur > 0L) (finalPos.toFloat() / finalDur.toFloat()).coerceIn(0f, 1f) else 0f
                    ContinueWatchingWidgetStore.saveLatest(context, title.id, title.title, subText, frac)
                }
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
                    if (ticks >= 20 && isPlaying) {
                        ticks = 0
                        if (title.sourceType != "TRAILER") appState.recordPlaybackProgress(context, title.id, episode?.id, pos, d)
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
        val lang = group.getTrackFormat(choice.trackIndex).language?.takeIf { it.isNotBlank() } ?: choice.label
        val prevMem = BackendPreferences.loadTitleTrackMemory(context, title.id) ?: TitleTrackMemory()
        BackendPreferences.saveTitleTrackMemory(context, title.id, prevMem.copy(audioLang = lang))
        activeTrackSheet = TrackSheetMode.NONE
    }

    fun applyQualityOption(option: QualityOption) {
        val player = exoPlayer ?: return
        val resumePos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .apply {
                if (title.streamHeaders.isNotEmpty()) {
                    setDefaultRequestProperties(title.streamHeaders)
                }
            }
        val factory = DefaultMediaSourceFactory(httpFactory)
        if (!option.audioUrl.isNullOrBlank()) {
            val videoSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(option.videoUrl)))
            val audioSource = factory.createMediaSource(MediaItem.fromUri(Uri.parse(option.audioUrl)))
            player.setMediaSource(MergingMediaSource(true, videoSource, audioSource), resumePos)
        } else {
            player.setMediaSource(factory.createMediaSource(MediaItem.fromUri(Uri.parse(option.videoUrl))), resumePos)
        }
        player.prepare()
        player.playWhenReady = wasPlaying
        selectedQuality = option
        hdrUserToggled = false
        activeTrackSheet = TrackSheetMode.NONE
    }

    fun applySubtitleTrack(choice: TrackChoice?) {
        val player = exoPlayer ?: return
        val prevMem = BackendPreferences.loadTitleTrackMemory(context, title.id) ?: TitleTrackMemory()
        if (choice == null) {
            subtitlesDisabled = true
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            BackendPreferences.saveTitleTrackMemory(context, title.id, prevMem.copy(subDisabled = true))
        } else {
            val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
            subtitlesDisabled = false
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .addOverride(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
                .build()
            val lang = group.getTrackFormat(choice.trackIndex).language?.takeIf { it.isNotBlank() } ?: choice.label
            BackendPreferences.saveTitleTrackMemory(context, title.id, prevMem.copy(subLang = lang, subDisabled = false))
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

    // SINGLE ROOT CONTAINER — One permanently mounted AndroidView(PlayerView) that NEVER changes parent!
    // Eliminates Compose 1.7 AndroidViewHolder "already has a parent" crash across rotation, OS PiP, and Mini-PiP.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight
        val statusTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }

        val miniW = (screenW * 0.72f).coerceIn(264.dp, 304.dp)
        val miniH = miniW * 9f / 16f
        val miniBaseX = (screenW - miniW - 12.dp).coerceAtLeast(12.dp)
        val miniBaseY = (screenH - miniH - navBottomDp - 86.dp).coerceAtLeast(statusTopDp + 12.dp)

        val portraitVideoH = (screenW * 9f / 16f).coerceAtMost(screenH * 0.48f)
        val portraitCenterY = ((screenH - portraitVideoH) / 2f).coerceAtLeast(statusTopDp + 56.dp)
        val portraitTopY = statusTopDp + 58.dp

        val dragFraction = if (!isMinimized && !isInPip) {
            (animatedDragY / with(density) { 280.dp.toPx() }).coerceIn(0f, 1f)
        } else 0f

        val baseW: Dp
        val baseH: Dp
        val baseX: Dp
        val baseY: Dp
        val baseCorner: Dp

        when {
            isInPip -> {
                baseW = screenW
                baseH = screenH
                baseX = 0.dp
                baseY = 0.dp
                baseCorner = 0.dp
            }
            isMinimized -> {
                baseW = miniW
                baseH = miniH
                baseX = miniBaseX
                baseY = miniBaseY
                baseCorner = 16.dp
            }
            isLandscape -> {
                baseW = lerp(screenW, miniW, dragFraction)
                baseH = lerp(screenH, miniH, dragFraction)
                baseX = lerp(0.dp, miniBaseX, dragFraction)
                baseY = lerp(0.dp, miniBaseY, dragFraction)
                baseCorner = lerp(0.dp, 16.dp, dragFraction)
            }
            else -> {
                val restingY = if (portraitTab == PortraitPanelTab.NONE) portraitCenterY else portraitTopY
                baseW = lerp(screenW, miniW, dragFraction)
                baseH = lerp(portraitVideoH, miniH, dragFraction)
                baseX = lerp(0.dp, miniBaseX, dragFraction)
                baseY = lerp(restingY, miniBaseY, dragFraction)
                baseCorner = lerp(0.dp, 16.dp, dragFraction)
            }
        }

        val layoutSpring = spring<Dp>(dampingRatio = 0.86f, stiffness = 420f)
        val videoW by animateDpAsState(targetValue = baseW, animationSpec = layoutSpring, label = "vid_w")
        val videoH by animateDpAsState(targetValue = baseH, animationSpec = layoutSpring, label = "vid_h")
        val videoX by animateDpAsState(targetValue = baseX, animationSpec = layoutSpring, label = "vid_x")
        val videoY by animateDpAsState(targetValue = baseY, animationSpec = layoutSpring, label = "vid_y")
        val videoCorner by animateDpAsState(targetValue = baseCorner, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f), label = "vid_corner")

        val minimizeThresholdPx = with(density) { 100.dp.toPx() }
        val maxMiniDragXNeg = with(density) { -(miniBaseX - 12.dp).coerceAtLeast(0.dp).toPx() }
        val maxMiniDragYNeg = with(density) { -(miniBaseY - statusTopDp - 12.dp).coerceAtLeast(0.dp).toPx() }
        val maxMiniDragYPos = with(density) { 56.dp.toPx() }

        // 1. PURE BLACK BACKDROP (only when full player is active; fades smoothly as you pull down to Mini-PiP)
        if (!isMinimized) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (1f - dragFraction * 0.92f).coerceIn(0f, 1f)))
                    .pointerInput(isInPip, isLandscape) {
                        if (isInPip) return@pointerInput
                        detectVerticalDragGestures(
                            onDragStart = { isDraggingDown = true },
                            onDragEnd = {
                                isDraggingDown = false
                                if (dragDownOffsetPx >= minimizeThresholdPx) {
                                    dragDownOffsetPx = 0f
                                    miniOffsetX = 0f
                                    miniOffsetY = 0f
                                    miniHudVisible = true
                                    portraitTab = PortraitPanelTab.NONE
                                    appState.isPlayerMinimized = true
                                } else {
                                    dragDownOffsetPx = 0f
                                }
                            },
                            onDragCancel = {
                                isDraggingDown = false
                                dragDownOffsetPx = 0f
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f || dragDownOffsetPx > 0f) {
                                    dragDownOffsetPx = (dragDownOffsetPx + dragAmount).coerceAtLeast(0f)
                                }
                            }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (activeTrackSheet != TrackSheetMode.NONE) {
                            activeTrackSheet = TrackSheetMode.NONE
                        } else if (!isInPip) {
                            hudVisible = !hudVisible
                        }
                    }
            )
        }

        // 2. SINGLE PERMANENT VIDEO VIEWPORT (NEVER unmounted or moved across branches!)
        val extraMiniX = if (isMinimized) miniOffsetX.roundToInt() else 0
        val extraMiniY = if (isMinimized) miniOffsetY.roundToInt() else 0
        val videoShape = RoundedCornerShape(videoCorner.coerceAtLeast(0.dp))

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = with(density) { videoX.roundToPx() } + extraMiniX,
                        y = with(density) { videoY.roundToPx() } + extraMiniY
                    )
                }
                .width(videoW.coerceAtLeast(1.dp))
                .height(videoH.coerceAtLeast(1.dp))
                .then(
                    if (isMinimized) {
                        Modifier
                            .shadow(18.dp, videoShape)
                            .clip(videoShape)
                            .background(Color.Black)
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), videoShape)
                            .pointerInput(maxMiniDragXNeg, maxMiniDragYNeg) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    miniOffsetX = (miniOffsetX + dragAmount.x).coerceIn(maxMiniDragXNeg, 0f)
                                    miniOffsetY = (miniOffsetY + dragAmount.y).coerceIn(maxMiniDragYNeg, maxMiniDragYPos)
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                miniHudVisible = !miniHudVisible
                            }
                    } else {
                        Modifier
                            .clip(videoShape)
                            .background(Color.Black)
                            .pointerInput(isInPip, isLandscape) {
                                if (isInPip) return@pointerInput
                                var activeZone = GestureZone.NONE
                                var activeBrightness = 0.5f
                                var activeVolume = 0.5f
                                detectVerticalDragGestures(
                                    onDragStart = { startOffset ->
                                        val xFrac = if (size.width > 0) startOffset.x / size.width.toFloat() else 0.5f
                                        activeZone = when {
                                            isLandscape && xFrac < 0.34f -> {
                                                val cur = manualBrightnessOverride
                                                    ?: activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.01f..1f }
                                                    ?: 0.5f
                                                activeBrightness = cur
                                                GestureZone.BRIGHTNESS
                                            }
                                            isLandscape && xFrac > 0.66f -> {
                                                val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                                                val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVol / 2)
                                                activeVolume = (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
                                                GestureZone.VOLUME
                                            }
                                            else -> {
                                                isDraggingDown = true
                                                GestureZone.MINI_PIP
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        if (activeZone == GestureZone.MINI_PIP) {
                                            isDraggingDown = false
                                            if (dragDownOffsetPx >= minimizeThresholdPx) {
                                                dragDownOffsetPx = 0f
                                                miniOffsetX = 0f
                                                miniOffsetY = 0f
                                                miniHudVisible = true
                                                portraitTab = PortraitPanelTab.NONE
                                                appState.isPlayerMinimized = true
                                            } else {
                                                dragDownOffsetPx = 0f
                                            }
                                        }
                                        activeZone = GestureZone.NONE
                                    },
                                    onDragCancel = {
                                        isDraggingDown = false
                                        dragDownOffsetPx = 0f
                                        activeZone = GestureZone.NONE
                                    },
                                    onVerticalDrag = { _, dragAmount ->
                                        when (activeZone) {
                                            GestureZone.BRIGHTNESS -> {
                                                activeBrightness = (activeBrightness - dragAmount / 520f).coerceIn(0.02f, 1f)
                                                manualBrightnessOverride = activeBrightness
                                                gestureOverlayKind = "BRIGHTNESS"
                                                gestureOverlayFraction = activeBrightness
                                                gestureOverlayTick++
                                            }
                                            GestureZone.VOLUME -> {
                                                activeVolume = (activeVolume - dragAmount / 520f).coerceIn(0f, 1f)
                                                val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                                                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, (activeVolume * maxVol).roundToInt(), 0)
                                                isMuted = activeVolume <= 0.01f
                                                exoPlayer?.volume = if (isMuted) 0f else 1f
                                                gestureOverlayKind = "VOLUME"
                                                gestureOverlayFraction = activeVolume
                                                gestureOverlayTick++
                                            }
                                            GestureZone.MINI_PIP -> {
                                                if (dragAmount > 0f || dragDownOffsetPx > 0f) {
                                                    dragDownOffsetPx = (dragDownOffsetPx + dragAmount).coerceAtLeast(0f)
                                                }
                                            }
                                            GestureZone.NONE -> Unit
                                        }
                                    }
                                )
                            }
                            .pointerInput(isInPip) {
                                if (isInPip) return@pointerInput
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var cumulativeZoom = 1f
                                    var toggled = false
                                    do {
                                        val event = awaitPointerEvent()
                                        if (event.changes.count { it.pressed } >= 2) {
                                            val zoomChange = event.calculateZoom()
                                            cumulativeZoom *= zoomChange
                                            if (!toggled && cumulativeZoom > 1.12f) {
                                                isZoomedFill = true
                                                zoomFeedbackText = "Zoom"
                                                zoomFeedbackTick++
                                                toggled = true
                                            } else if (!toggled && cumulativeZoom < 0.88f) {
                                                isZoomedFill = false
                                                zoomFeedbackText = "Fit"
                                                zoomFeedbackTick++
                                                toggled = true
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                            .pointerInput(isInPip, exoPlayer, durationMs) {
                                if (isInPip) return@pointerInput
                                detectTapGestures(
                                    onPress = {
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            if (isHoldSpeedBoost) {
                                                isHoldSpeedBoost = false
                                            }
                                        }
                                    },
                                    onLongPress = {
                                        if (exoPlayer != null && !isInPip && activeTrackSheet == TrackSheetMode.NONE) {
                                            isHoldSpeedBoost = true
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    },
                                    onTap = {
                                        if (activeTrackSheet != TrackSheetMode.NONE) {
                                            activeTrackSheet = TrackSheetMode.NONE
                                        } else {
                                            hudVisible = !hudVisible
                                            hudInteractionTick++
                                        }
                                    },
                                    onDoubleTap = { tapOffset ->
                                        val player = exoPlayer ?: return@detectTapGestures
                                        val isRight = tapOffset.x >= (size.width / 2f)
                                        val delta = if (isRight) 10_000L else -10_000L
                                        val maxDur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: durationMs
                                        val target = (player.currentPosition + delta).coerceIn(0L, maxDur.coerceAtLeast(0L))
                                        player.seekTo(target)
                                        positionMs = target
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        seekFeedbackIsRight = isRight
                                        seekFeedbackText = if (isRight) "+10s" else "−10s"
                                        seekFeedbackTick++
                                    }
                                )
                            }
                    }
                )
        ) {
            if (exoPlayer != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = exoPlayer
                            val subFg = if (isRealHdrVideo) {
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
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                        val desiredResize = if (isZoomedFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                        if (view.resizeMode != desiredResize) {
                            view.resizeMode = desiredResize
                        }
                        val shouldDim = when (subPrefs.hdrDimMode) {
                            "DIM" -> true
                            "BRIGHT" -> false
                            else -> isRealHdrVideo
                        }
                        val fgColor = if (shouldDim) {
                            HdrHeadroomController.dimHdrSubtitleColor(AndroidColor.WHITE)
                        } else {
                            AndroidColor.WHITE
                        }
                        val bgColor = if (subPrefs.translucentBox) 0x99000000.toInt() else AndroidColor.TRANSPARENT
                        view.subtitleView?.apply {
                            setApplyEmbeddedStyles(false)
                            setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subPrefs.textScale)
                            setStyle(
                                CaptionStyleCompat(
                                    fgColor,
                                    bgColor,
                                    AndroidColor.TRANSPARENT,
                                    CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                    AndroidColor.BLACK,
                                    null
                                )
                            )
                        }
                    },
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
            }

            // M8: Frosted Player Cast Mode overlay & remote controls (keeps single AndroidView mounted)
            if (activeCastSession != null && !isMinimized && !isInPip) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.80f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sf_cast),
                            contentDescription = "Casting to TV",
                            tint = Color(0xFF0A84FF),
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Casting to ${activeCastSession.device.friendlyName}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${DlnaCastController.formatDlnaTime(activeCastSession.positionSec)}" +
                                if (activeCastSession.durationSec > 0L) " / ${DlnaCastController.formatDlnaTime(activeCastSession.durationSec)}" else "",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable(role = Role.Button) { appState.seekCastTo(castScope, (activeCastSession.positionSec - 15L).coerceAtLeast(0L)) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_player_rewind),
                                    contentDescription = "Rewind 15s",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0A84FF))
                                    .clickable(role = Role.Button) { appState.toggleCastPlayPause(castScope) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (activeCastSession.isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play
                                    ),
                                    contentDescription = if (activeCastSession.isPlaying) "Pause TV" else "Play TV",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable(role = Role.Button) { appState.seekCastTo(castScope, activeCastSession.positionSec + 15L) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_player_forward),
                                    contentDescription = "Forward 15s",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF453A).copy(alpha = 0.25f))
                                    .clickable(role = Role.Button) { appState.disconnectCast(castScope) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_sf_xmark),
                                    contentDescription = "Disconnect Cast",
                                    tint = Color(0xFFFF453A),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // M4: Frosted Brightness / Volume / ±10s / Fit-Zoom gesture feedback overlays
            if (!isInPip && !isMinimized) {
                AnimatedVisibility(
                    visible = gestureOverlayKind != null,
                    enter = fadeIn(AppleTVMotion.quickTween()),
                    exit = fadeOut(AppleTVMotion.quickTween()),
                    modifier = Modifier
                        .align(if (gestureOverlayKind == "BRIGHTNESS") Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 28.dp)
                ) {
                    val isBright = gestureOverlayKind == "BRIGHTNESS"
                    val pct = (gestureOverlayFraction * 100f).roundToInt().coerceIn(0, 100)
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xD91C1C1E))
                            .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isBright) "SUN" else "VOL",
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(88.dp)
                                .clip(AppleTVRadii.Pill)
                                .background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((88f * gestureOverlayFraction.coerceIn(0f, 1f)).dp)
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color.White)
                            )
                        }
                        Text(
                            text = "$pct%",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
                AnimatedVisibility(
                    visible = seekFeedbackText != null,
                    enter = fadeIn(AppleTVMotion.quickTween()),
                    exit = fadeOut(AppleTVMotion.quickTween()),
                    modifier = Modifier
                        .align(if (seekFeedbackIsRight) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 44.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(AppleTVRadii.Pill)
                            .background(Color(0xD91C1C1E))
                            .border(0.8.dp, Color.White.copy(alpha = 0.22f), AppleTVRadii.Pill)
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = seekFeedbackText.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
                AnimatedVisibility(
                    visible = zoomFeedbackText != null,
                    enter = fadeIn(AppleTVMotion.quickTween()),
                    exit = fadeOut(AppleTVMotion.quickTween()),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(AppleTVRadii.Pill)
                            .background(Color(0xD91C1C1E))
                            .border(0.8.dp, Color.White.copy(alpha = 0.22f), AppleTVRadii.Pill)
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = zoomFeedbackText.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            // Center Transport Controls directly on the video viewport (Portrait & Landscape, hidden during drag/OS PiP)
            if (!isInPip && !isMinimized) {
                AnimatedVisibility(
                    visible = hudVisible && dragFraction < 0.08f,
                    enter = fadeIn(AppleTVMotion.quickTween()),
                    exit = fadeOut(AppleTVMotion.quickTween()),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 38.dp else 30.dp)
                        ) {
                            PlayerCircleButton(
                                iconRes = R.drawable.ic_player_rewind,
                                contentDescription = "Rewind 10s",
                                size = if (isLandscape) 60.dp else 58.dp,
                                containerAlpha = 0.78f,
                                onClick = {
                                    val target = (positionMs - 10_000L).coerceAtLeast(0L)
                                    exoPlayer?.seekTo(target)
                                    positionMs = target
                                }
                            )
                            PlayerCircleButton(
                                iconRes = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                size = if (isLandscape) 86.dp else 82.dp,
                                containerAlpha = 0.82f,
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
                                size = if (isLandscape) 60.dp else 58.dp,
                                containerAlpha = 0.78f,
                                onClick = {
                                    val target = (positionMs + 10_000L).coerceAtMost(durationMs)
                                    exoPlayer?.seekTo(target)
                                    positionMs = target
                                }
                            )
                        }
                    }
                }
            }

            // Mini-PiP Overlay Controls (only when minimized)
            if (isMinimized) {
                AnimatedVisibility(
                    visible = miniHudVisible,
                    enter = fadeIn(AppleTVMotion.quickTween()),
                    exit = fadeOut(AppleTVMotion.quickTween()),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.34f))
                            .padding(8.dp)
                    ) {
                        PlayerCircleButton(
                            iconRes = R.drawable.ic_sf_pip_enter,
                            contentDescription = "Expand Player",
                            size = 30.dp,
                            modifier = Modifier.align(Alignment.TopStart),
                            onClick = {
                                dragDownOffsetPx = 0f
                                appState.isPlayerMinimized = false
                            }
                        )
                        PlayerCircleButton(
                            iconRes = R.drawable.ic_player_exit,
                            contentDescription = "Close",
                            size = 30.dp,
                            modifier = Modifier.align(Alignment.TopEnd),
                            onClick = onExit
                        )
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            PlayerCircleButton(
                                iconRes = R.drawable.ic_player_rewind,
                                contentDescription = "Rewind 10s",
                                size = 32.dp,
                                onClick = {
                                    val target = (positionMs - 10_000L).coerceAtLeast(0L)
                                    exoPlayer?.seekTo(target)
                                    positionMs = target
                                }
                            )
                            PlayerCircleButton(
                                iconRes = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                size = 40.dp,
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
                                size = 32.dp,
                                onClick = {
                                    val target = (positionMs + 10_000L).coerceAtMost(durationMs)
                                    exoPlayer?.seekTo(target)
                                    positionMs = target
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. PORTRAIT HUD CHROME (Matches official Apple TV 1000150053 & 1000150054)
        if (!isInPip && !isMinimized && !isLandscape) {
            val hudAlpha = (1f - dragFraction * 2.5f).coerceIn(0f, 1f)

            // Top Bar pinned to top
            AnimatedVisibility(
                visible = hudVisible && hudAlpha > 0.05f,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .graphicsLayer { alpha = hudAlpha }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlayerCircleButton(
                            iconRes = R.drawable.ic_player_exit,
                            contentDescription = "Close",
                            size = 38.dp,
                            onClick = onExit
                        )
                        PlayerCircleButton(
                            iconRes = R.drawable.ic_sf_pip_enter,
                            contentDescription = "Picture in Picture",
                            size = 38.dp,
                            onClick = { enterSystemPip() }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlayerCircleButton(
                            iconRes = R.drawable.ic_sf_fullscreen,
                            contentDescription = "Full Screen",
                            size = 38.dp,
                            onClick = { manualLandscape = true }
                        )
                        PlayerCircleButton(
                            iconRes = R.drawable.ic_sf_cast,
                            contentDescription = "Cast",
                            size = 38.dp,
                            iconTint = if (activeCastSession != null) Color(0xFF0A84FF) else Color.White,
                            onClick = { appState.showCastSheet = true }
                        )
                        PlayerCircleButton(
                            iconRes = if (isMuted) R.drawable.ic_sf_speaker_muted else R.drawable.ic_sf_speaker_high,
                            contentDescription = "Mute",
                            size = 38.dp,
                            onClick = {
                                isMuted = !isMuted
                                exoPlayer?.volume = if (isMuted) 0f else 1f
                            }
                        )
                    }
                }
            }

            // DEFAULT PORTRAIT BOTTOM CLUSTER (anchored to bottom of screen when Info/CW is closed, matching 1000150053)
            AnimatedVisibility(
                visible = portraitTab == PortraitPanelTab.NONE && hudVisible && hudAlpha > 0.05f,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .graphicsLayer { alpha = hudAlpha }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = sidecarStatus ?: episode?.let { "S${it.seasonNumber} E${it.episodeNumber} · ${it.title}" }
                                    ?: title.category,
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = title.title,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (hasPlayableMedia) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val speedLabel = buildString {
                                    append(if (playbackSpeed == 1f) "1x" else "${playbackSpeed}x")
                                    if (sleepTimerRemainingSec > 0) append(" · ${(sleepTimerRemainingSec + 59) / 60}m")
                                    else if (sleepTimerMode == "End of Episode") append(" · EoE")
                                }
                                HudTogglePill(
                                    label = speedLabel,
                                    active = activeTrackSheet == TrackSheetMode.SPEED_TIMER || playbackSpeed != 1f || sleepTimerMode != "Off",
                                    onClick = {
                                        activeTrackSheet = if (activeTrackSheet == TrackSheetMode.SPEED_TIMER) TrackSheetMode.NONE else TrackSheetMode.SPEED_TIMER
                                    }
                                )
                                if (availableQualities.size > 1) {
                                    HudTogglePill(
                                        label = selectedQuality?.label ?: "Quality",
                                        active = activeTrackSheet == TrackSheetMode.QUALITY,
                                        onClick = {
                                            activeTrackSheet = if (activeTrackSheet == TrackSheetMode.QUALITY) TrackSheetMode.NONE else TrackSheetMode.QUALITY
                                        }
                                    )
                                }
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
                        }
                    }

                    // Inline Timestamps + Sleek Thin Apple TV Capsule Scrubber (matches 1000150053)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = formatMs(positionMs),
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.labelSmall
                        )
                        val chapterFracs = remember(mediaChapters, durationMs) {
                            if (durationMs <= 0L) emptyList()
                            else mediaChapters.mapNotNull { ch ->
                                if (ch.startMs < 2000L) null
                                else (ch.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            }
                        }
                        val activeChapter = remember(mediaChapters, positionMs) {
                            mediaChapters.lastOrNull { positionMs >= it.startMs && (it.endMs <= it.startMs || positionMs < it.endMs) }?.title
                        }
                        AppleTvScrubber(
                            fraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                            onSeekFraction = { frac ->
                                val target = (durationMs * frac).toLong()
                                exoPlayer?.seekTo(target)
                                positionMs = target
                            },
                            chapterFractions = chapterFracs,
                            activeChapterTitle = activeChapter,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "-${formatMs((durationMs - positionMs).coerceAtLeast(0L))}",
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    // Info | Continue Watching pills
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HudTogglePill(
                            label = "Info",
                            active = false,
                            onClick = { portraitTab = PortraitPanelTab.INFO }
                        )
                        HudTogglePill(
                            label = "Continue Watching",
                            active = false,
                            onClick = { portraitTab = PortraitPanelTab.CONTINUE_WATCHING }
                        )
                    }
                }
            }

            // PORTRAIT INFO / CONTINUE WATCHING DRAWER (directly below shifted-up video, matching 1000150054)
            AnimatedVisibility(
                visible = portraitTab != PortraitPanelTab.NONE && hudAlpha > 0.05f,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = (portraitTopY + portraitVideoH + 14.dp).coerceAtMost(screenH * 0.55f))
                    .navigationBarsPadding()
                    .graphicsLayer { alpha = hudAlpha }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HudTogglePill(
                            label = "Info",
                            active = portraitTab == PortraitPanelTab.INFO,
                            onClick = {
                                portraitTab = if (portraitTab == PortraitPanelTab.INFO) PortraitPanelTab.NONE else PortraitPanelTab.INFO
                            }
                        )
                        HudTogglePill(
                            label = "Continue Watching",
                            active = portraitTab == PortraitPanelTab.CONTINUE_WATCHING,
                            onClick = {
                                portraitTab = if (portraitTab == PortraitPanelTab.CONTINUE_WATCHING) PortraitPanelTab.NONE else PortraitPanelTab.CONTINUE_WATCHING
                            }
                        )
                    }

                    if (portraitTab == PortraitPanelTab.INFO) {
                        val effectiveSynopsis = episode?.synopsis
                            ?.takeIf { it.isNotBlank() && it != title.fileName }
                            ?: title.synopsis.takeIf { it.isNotBlank() }
                            ?: "${title.title} (${title.year})"
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = title.title,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = effectiveSynopsis,
                                color = Color.White.copy(alpha = 0.86f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val effectiveBadges = remember(title.badges, title.sourceType, selectedQuality, isRealHdrVideo, decodedTechBadges) {
                                if (decodedTechBadges.isNotEmpty()) {
                                    decodedTechBadges
                                } else if (title.sourceType == "TRAILER") {
                                    buildList {
                                        if ((selectedQuality?.height ?: 0) >= 2160) add("4K")
                                        if (isRealHdrVideo || selectedQuality?.isHdr == true) add("HDR")
                                    }
                                } else title.badges
                            }
                            TechBadgeRow(
                                year = title.year,
                                runtime = episode?.let { "${it.durationMin} min" } ?: (selectedQuality?.label ?: title.runtimeLabel),
                                rating = title.rating,
                                badges = effectiveBadges,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(AppleTVRadii.Pill)
                                        .background(Color(0xFF242426))
                                        .clickable {
                                            exoPlayer?.seekTo(0L)
                                            positionMs = 0L
                                            portraitTab = PortraitPanelTab.NONE
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_sf_play_fill),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("From Beginning", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(AppleTVRadii.Pill)
                                        .background(Color(0xFF242426))
                                        .clickable {
                                            portraitTab = PortraitPanelTab.NONE
                                            appState.isPlayerMinimized = true
                                            appState.pushRoute(AppRoute.ShowDetail(title))
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_sf_info_circle),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("More Info", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (isRealHdrVideo) {
                                    HudTogglePill(
                                        label = if (hdrLockEnabled) "HDR Lock On" else "HDR Lock",
                                        active = hdrLockEnabled,
                                        onClick = {
                                            hdrUserToggled = true
                                            hdrLockEnabled = !hdrLockEnabled
                                        }
                                    )
                                }
                                if (availableQualities.size > 1) {
                                    HudTogglePill(
                                        label = selectedQuality?.label ?: "Quality",
                                        active = activeTrackSheet == TrackSheetMode.QUALITY,
                                        onClick = {
                                            activeTrackSheet = if (activeTrackSheet == TrackSheetMode.QUALITY) TrackSheetMode.NONE else TrackSheetMode.QUALITY
                                        }
                                    )
                                }
                                HudTogglePill(
                                    label = if (dialogueBoostEnabled) "Dialogue +" else "Dialogue",
                                    active = dialogueBoostEnabled,
                                    onClick = { dialogueBoostEnabled = !dialogueBoostEnabled }
                                )
                                if (hasPlayableMedia) {
                                    HudTogglePill(
                                        label = "Next Player",
                                        active = false,
                                        onClick = { launchExternalNextPlayer() }
                                    )
                                }
                            }
                        }
                    } else if (portraitTab == PortraitPanelTab.CONTINUE_WATCHING) {
                        val upNext = remember(appState.localLibraryTitles, appState.driveLibraryTitles, title.episodes) {
                            (appState.dynamicContinueWatchingTitles() + appState.localLibraryTitles + appState.driveLibraryTitles)
                                .distinctBy { it.id }
                                .filter { it.id != title.id }
                                .take(10)
                        }
                        if (upNext.isEmpty() && title.episodes.size <= 1) {
                            Text(
                                text = "No other episodes or videos in Continue Watching yet.",
                                color = Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                title.episodes.filter { it.id != episode?.id }.forEach { ep ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                portraitTab = PortraitPanelTab.NONE
                                                appState.activeOverlay = com.appletv.clone.data.AppOverlay.Player(title, ep)
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CinematicArtworkCanvas(
                                            primary = title.artPrimary,
                                            secondary = title.artSecondary,
                                            highlight = title.artHighlight,
                                            modifier = Modifier
                                                .width(108.dp)
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(8.dp)),
                                            imageUrl = ep.stillUrl ?: title.backdropUrl ?: title.posterUrl
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ep.title,
                                                color = Color.White,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Next · S${ep.seasonNumber}, E${ep.episodeNumber} · ${ep.durationMin}m",
                                                color = Color.White.copy(alpha = 0.65f),
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                upNext.forEach { nextItem ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                portraitTab = PortraitPanelTab.NONE
                                                onSwitchTitle(nextItem)
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CinematicArtworkCanvas(
                                            primary = nextItem.artPrimary,
                                            secondary = nextItem.artSecondary,
                                            highlight = nextItem.artHighlight,
                                            modifier = Modifier
                                                .width(108.dp)
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(8.dp)),
                                            imageUrl = nextItem.backdropUrl ?: nextItem.posterUrl
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = nextItem.title,
                                                color = Color.White,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = nextItem.resumeRemaining?.let { "Continue · $it" } ?: nextItem.runtimeLabel,
                                                color = Color.White.copy(alpha = 0.65f),
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Full-width bottom sheet for Audio & Subtitles in Portrait
            if (activeTrackSheet != TrackSheetMode.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.52f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { activeTrackSheet = TrackSheetMode.NONE },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    TrackPickerPopover(
                        mode = activeTrackSheet,
                        audioTracks = audioTracks,
                        subtitleTracks = subtitleTracks,
                        subtitlesDisabled = subtitlesDisabled,
                        qualityOptions = availableQualities,
                        selectedQuality = selectedQuality,
                        onSelectQuality = ::applyQualityOption,
                        playbackSpeed = playbackSpeed,
                        onSelectSpeed = { spd ->
                            playbackSpeed = spd
                            val prevMem = BackendPreferences.loadTitleTrackMemory(context, title.id) ?: TitleTrackMemory()
                            BackendPreferences.saveTitleTrackMemory(context, title.id, prevMem.copy(speed = spd))
                        },
                        isZoomedFill = isZoomedFill,
                        onToggleAspect = {
                            isZoomedFill = !isZoomedFill
                            zoomFeedbackText = if (isZoomedFill) "Zoom" else "Fit"
                            zoomFeedbackTick++
                        },
                        sleepTimerMode = sleepTimerMode,
                        sleepTimerRemainingSec = sleepTimerRemainingSec,
                        onSelectSleepTimer = { mode, sec ->
                            sleepTimerMode = mode
                            sleepTimerRemainingSec = sec
                        },
                        onSelectAudio = ::applyAudioTrack,
                        onSelectSubtitle = ::applySubtitleTrack,
                        canSearchOnlineSubs = !title.imdbId.isNullOrBlank() && title.sourceType != "TRAILER",
                        onlineSubResults = onlineSubResults,
                        onlineSubSearching = onlineSubSearching,
                        onlineSubSearched = onlineSubSearched,
                        onlineSubDownloadingId = onlineSubDownloadingId,
                        onSearchOnlineSubs = ::triggerOnlineSubtitleSearch,
                        onSelectOnlineSub = ::selectOnlineSubtitle,
                        subPrefs = subPrefs,
                        onUpdateSubPrefs = ::updateSubPrefs,
                        canShiftSubOffset = activeDownloadedSub != null,
                        subOffsetMs = subOffsetMs,
                        onShiftSubOffset = ::adjustSubtitleOffset,
                        onPickSidecar = {
                            subtitlePickerLauncher.launch(
                                arrayOf("application/x-subrip", "text/vtt", "text/plain", "application/octet-stream", "*/*")
                            )
                        },
                        fullWidthSheet = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    )
                }
            }
        }

        // 4. LANDSCAPE IMMERSIVE HUD CHROME
        if (!isInPip && !isMinimized && isLandscape) {
            val hudAlpha = (1f - dragFraction * 2.5f).coerceIn(0f, 1f)
            AnimatedVisibility(
                visible = hudVisible && hudAlpha > 0.05f,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = hudAlpha }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 18.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PlayerCircleButton(
                                iconRes = R.drawable.ic_player_exit,
                                contentDescription = "Close",
                                size = 38.dp,
                                onClick = onExit
                            )
                            PlayerCircleButton(
                                iconRes = R.drawable.ic_sf_pip_enter,
                                contentDescription = "Picture in Picture",
                                size = 38.dp,
                                onClick = { enterSystemPip() }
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
                                            title.sourceType == "TRAILER" -> {
                                                val uploader = title.fileName?.substringBefore(" · ")?.takeIf { it.isNotBlank() }
                                                val q = selectedQuality?.label
                                                listOfNotNull(uploader, q).distinct().joinToString(" · ").ifBlank { "Trailer" }
                                            }
                                            isDriveStream -> "Google Drive · ${title.fileName ?: "Stream"}"
                                            hasPlayableMedia -> title.fileName ?: "Stream"
                                            else -> "Preview Mode"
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
                            if (isRealHdrVideo) {
                                HudTogglePill(
                                    label = if (hdrLockEnabled) "HDR Lock On" else "HDR Lock",
                                    active = hdrLockEnabled,
                                    onClick = {
                                        hdrUserToggled = true
                                        hdrLockEnabled = !hdrLockEnabled
                                    }
                                )
                            }
                            HudTogglePill(
                                label = if (dialogueBoostEnabled) "Dialogue +" else "Dialogue",
                                active = dialogueBoostEnabled,
                                onClick = { dialogueBoostEnabled = !dialogueBoostEnabled }
                            )
                            if (hasPlayableMedia) {
                                HudTogglePill(
                                    label = "Next Player",
                                    active = false,
                                    onClick = { launchExternalNextPlayer() }
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = formatMs(positionMs),
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelMedium
                            )
                            val landChapterFracs = remember(mediaChapters, durationMs) {
                                if (durationMs <= 0L) emptyList()
                                else mediaChapters.mapNotNull { ch ->
                                    if (ch.startMs < 2000L) null
                                    else (ch.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                }
                            }
                            val landActiveChapter = remember(mediaChapters, positionMs) {
                                mediaChapters.lastOrNull { positionMs >= it.startMs && (it.endMs <= it.startMs || positionMs < it.endMs) }?.title
                            }
                            AppleTvScrubber(
                                fraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                                onSeekFraction = { frac ->
                                    val target = (durationMs * frac).toLong()
                                    exoPlayer?.seekTo(target)
                                    positionMs = target
                                },
                                chapterFractions = landChapterFracs,
                                activeChapterTitle = landActiveChapter,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "-${formatMs((durationMs - positionMs).coerceAtLeast(0L))}",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasPlayableMedia) {
                                    val lSpeedLabel = buildString {
                                        append(if (playbackSpeed == 1f) "1x" else "${playbackSpeed}x")
                                        if (sleepTimerRemainingSec > 0) append(" · ${(sleepTimerRemainingSec + 59) / 60}m")
                                        else if (sleepTimerMode == "End of Episode") append(" · EoE")
                                    }
                                    HudTogglePill(
                                        label = lSpeedLabel,
                                        active = activeTrackSheet == TrackSheetMode.SPEED_TIMER || playbackSpeed != 1f || sleepTimerMode != "Off",
                                        onClick = {
                                            activeTrackSheet = if (activeTrackSheet == TrackSheetMode.SPEED_TIMER) TrackSheetMode.NONE else TrackSheetMode.SPEED_TIMER
                                        }
                                    )
                                    if (availableQualities.size > 1) {
                                        HudTogglePill(
                                            label = selectedQuality?.label ?: "Quality",
                                            active = activeTrackSheet == TrackSheetMode.QUALITY,
                                            onClick = {
                                                activeTrackSheet = if (activeTrackSheet == TrackSheetMode.QUALITY) TrackSheetMode.NONE else TrackSheetMode.QUALITY
                                            }
                                        )
                                    }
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
                                    iconRes = R.drawable.ic_sf_fullscreen,
                                    contentDescription = "Exit Full Screen",
                                    size = 38.dp,
                                    onClick = { manualLandscape = false }
                                )
                                PlayerCircleButton(
                                    iconRes = if (isMuted) R.drawable.ic_sf_speaker_muted else R.drawable.ic_sf_speaker_high,
                                    contentDescription = "Mute",
                                    size = 38.dp,
                                    onClick = {
                                        isMuted = !isMuted
                                        exoPlayer?.volume = if (isMuted) 0f else 1f
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (activeTrackSheet != TrackSheetMode.NONE) {
                TrackPickerPopover(
                    mode = activeTrackSheet,
                    audioTracks = audioTracks,
                    subtitleTracks = subtitleTracks,
                    subtitlesDisabled = subtitlesDisabled,
                    qualityOptions = availableQualities,
                    selectedQuality = selectedQuality,
                    onSelectQuality = ::applyQualityOption,
                    playbackSpeed = playbackSpeed,
                    onSelectSpeed = { spd ->
                            playbackSpeed = spd
                            val prevMem = BackendPreferences.loadTitleTrackMemory(context, title.id) ?: TitleTrackMemory()
                            BackendPreferences.saveTitleTrackMemory(context, title.id, prevMem.copy(speed = spd))
                        },
                    isZoomedFill = isZoomedFill,
                    onToggleAspect = {
                        isZoomedFill = !isZoomedFill
                        zoomFeedbackText = if (isZoomedFill) "Zoom" else "Fit"
                        zoomFeedbackTick++
                    },
                    sleepTimerMode = sleepTimerMode,
                    sleepTimerRemainingSec = sleepTimerRemainingSec,
                    onSelectSleepTimer = { mode, sec ->
                        sleepTimerMode = mode
                        sleepTimerRemainingSec = sec
                    },
                    onSelectAudio = ::applyAudioTrack,
                    onSelectSubtitle = ::applySubtitleTrack,
                    canSearchOnlineSubs = !title.imdbId.isNullOrBlank() && title.sourceType != "TRAILER",
                    onlineSubResults = onlineSubResults,
                    onlineSubSearching = onlineSubSearching,
                    onlineSubSearched = onlineSubSearched,
                    onlineSubDownloadingId = onlineSubDownloadingId,
                    onSearchOnlineSubs = ::triggerOnlineSubtitleSearch,
                    onSelectOnlineSub = ::selectOnlineSubtitle,
                    subPrefs = subPrefs,
                    onUpdateSubPrefs = ::updateSubPrefs,
                    canShiftSubOffset = activeDownloadedSub != null,
                    subOffsetMs = subOffsetMs,
                    onShiftSubOffset = ::adjustSubtitleOffset,
                    onPickSidecar = {
                        subtitlePickerLauncher.launch(
                            arrayOf("application/x-subrip", "text/vtt", "text/plain", "application/octet-stream", "*/*")
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 28.dp, bottom = 84.dp)
                )
            }
        }

        // 5. M3: APPLE TV "SKIP INTRO" PILL & "UP NEXT" 20s COUNTDOWN CARD
        if (!isInPip && !isMinimized && dragFraction < 0.08f) {
            val activeSkip = skipSegments.firstOrNull { positionMs in it.startMs until it.endMs }
            val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
            val showUpNext = appState.playNextEpisode &&
                nextEpisode != null &&
                !upNextDismissed &&
                durationMs > 60_000L &&
                remainingMs in 1_000L..20_000L

            val bottomPad = when {
                isLandscape && hudVisible -> 104.dp
                isLandscape -> 28.dp
                hudVisible -> 178.dp
                else -> 36.dp
            }

            AnimatedVisibility(
                visible = activeSkip != null && !showUpNext,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = if (isLandscape) 28.dp else 18.dp, bottom = bottomPad)
            ) {
                activeSkip?.let { seg ->
                    Row(
                        modifier = Modifier
                            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                            .clip(AppleTVRadii.Pill)
                            .background(Color(0xFF1C1C1E).copy(alpha = 0.86f))
                            .border(0.9.dp, Color.White.copy(alpha = 0.32f), AppleTVRadii.Pill)
                            .clickable(role = Role.Button) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                exoPlayer?.seekTo(seg.endMs)
                                positionMs = seg.endMs
                                hudInteractionTick++
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_player_forward),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = seg.label,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            // v32: Floating translucent top-center "2× Speed" capsule while holding video surface
            AnimatedVisibility(
                visible = isHoldSpeedBoost && !isInPip,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(AppleTVRadii.Pill)
                        .background(Color(0xFF1C1C1E).copy(alpha = 0.86f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), AppleTVRadii.Pill)
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "2× Speed",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            AnimatedVisibility(
                visible = showUpNext,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = if (isLandscape) 28.dp else 16.dp, bottom = bottomPad)
            ) {
                nextEpisode?.let { nxt ->
                    val secsLeft = ((remainingMs + 999L) / 1000L).coerceIn(1L, 20L)
                    Column(
                        modifier = Modifier
                            .widthIn(max = 286.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1C1C1E).copy(alpha = 0.92f))
                            .border(0.9.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CinematicArtworkCanvas(
                                primary = title.artPrimary,
                                secondary = title.artSecondary,
                                highlight = title.artHighlight,
                                modifier = Modifier
                                    .width(84.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(8.dp)),
                                imageUrl = nxt.stillUrl ?: title.backdropUrl ?: title.posterUrl
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "UP NEXT · S${nxt.seasonNumber} E${nxt.episodeNumber}",
                                    color = Color.White.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = nxt.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isPlaying) "Playing in ${secsLeft}s" else "Paused · ${secsLeft}s left",
                                    color = Color(0xFF64D2FF),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        val countdownFraction = (1f - (remainingMs.toFloat() / 20_000f)).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(AppleTVRadii.Pill)
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(countdownFraction)
                                    .height(3.dp)
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color(0xFF0A84FF))
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .minimumInteractiveComponentSize()
                                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color.White)
                                    .clickable(role = Role.Button) {
                                        appState.activeOverlay = com.appletv.clone.data.AppOverlay.Player(title, nxt)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_sf_play_fill),
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Play Now",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable(role = Role.Button) { upNextDismissed = true }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Dismiss",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleTvScrubber(
    fraction: Float,
    onSeekFraction: (Float) -> Unit,
    chapterFractions: List<Float> = emptyList(),
    activeChapterTitle: String? = null,
    modifier: Modifier = Modifier
) {
    var trackWidthPx by remember { mutableIntStateOf(1) }
    var isScrubbing by remember { mutableStateOf(false) }
    val clamped = fraction.coerceIn(0f, 1f)
    val barHeight by animateDpAsState(
        targetValue = if (isScrubbing) 8.dp else 5.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f),
        label = "scrub_h"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = isScrubbing && !activeChapterTitle.isNullOrBlank(),
            enter = fadeIn(AppleTVMotion.quickTween()),
            exit = fadeOut(AppleTVMotion.quickTween())
        ) {
            Text(
                text = activeChapterTitle.orEmpty(),
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .clip(AppleTVRadii.Pill)
                    .background(Color(0xFF1C1C1E).copy(alpha = 0.82f))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / trackWidthPx.toFloat()).coerceIn(0f, 1f)
                        onSeekFraction(frac)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { isScrubbing = true },
                        onDragEnd = { isScrubbing = false },
                        onDragCancel = { isScrubbing = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / trackWidthPx.toFloat()).coerceIn(0f, 1f)
                            onSeekFraction(frac)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(AppleTVRadii.Pill)
                    .background(Color.White.copy(alpha = 0.24f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped.coerceAtLeast(0.015f))
                        .height(barHeight)
                        .clip(AppleTVRadii.Pill)
                        .background(Color.White)
                )
                if (chapterFractions.isNotEmpty()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val notchW = 2.dp.toPx()
                        chapterFractions.forEach { rawFrac ->
                            val x = (rawFrac.coerceIn(0.01f, 0.99f) * size.width)
                            drawLine(
                                color = Color.Black.copy(alpha = 0.65f),
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = notchW
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackPickerPopover(
    mode: TrackSheetMode,
    audioTracks: List<TrackChoice>,
    subtitleTracks: List<TrackChoice>,
    subtitlesDisabled: Boolean,
    qualityOptions: List<QualityOption> = emptyList(),
    selectedQuality: QualityOption? = null,
    onSelectQuality: (QualityOption) -> Unit = {},
    playbackSpeed: Float = 1f,
    onSelectSpeed: (Float) -> Unit = {},
    isZoomedFill: Boolean = false,
    onToggleAspect: () -> Unit = {},
    sleepTimerMode: String = "Off",
    sleepTimerRemainingSec: Int = -1,
    onSelectSleepTimer: (String, Int) -> Unit = { _, _ -> },
    onSelectAudio: (TrackChoice) -> Unit,
    onSelectSubtitle: (TrackChoice?) -> Unit,
    canSearchOnlineSubs: Boolean = false,
    onlineSubResults: List<OnlineSubtitleResult> = emptyList(),
    onlineSubSearching: Boolean = false,
    onlineSubSearched: Boolean = false,
    onlineSubDownloadingId: String? = null,
    onSearchOnlineSubs: () -> Unit = {},
    onSelectOnlineSub: (OnlineSubtitleResult) -> Unit = {},
    subPrefs: SubtitleAppearancePrefs = SubtitleAppearancePrefs(),
    onUpdateSubPrefs: (SubtitleAppearancePrefs) -> Unit = {},
    canShiftSubOffset: Boolean = false,
    subOffsetMs: Long = 0L,
    onShiftSubOffset: (Long) -> Unit = {},
    onPickSidecar: () -> Unit,
    modifier: Modifier = Modifier,
    fullWidthSheet: Boolean = false
) {
    val sheetShape = if (fullWidthSheet) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp) else RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .then(if (fullWidthSheet) Modifier.fillMaxWidth() else Modifier.widthIn(min = 260.dp, max = 340.dp))
            .clip(sheetShape)
            .background(Color(0xF51C1C1E))
            .then(if (fullWidthSheet) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (fullWidthSheet) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(AppleTVRadii.Pill)
                        .background(Color.White.copy(alpha = 0.28f))
                )
            }
            Text(
                text = when (mode) {
                    TrackSheetMode.AUDIO -> "Audio"
                    TrackSheetMode.SUBTITLES -> "Subtitles"
                    TrackSheetMode.QUALITY -> "Video Quality"
                    TrackSheetMode.SPEED_TIMER -> "Speed & Sleep Timer"
                    TrackSheetMode.NONE -> ""
                },
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = if (fullWidthSheet) Modifier.align(Alignment.CenterHorizontally) else Modifier
            )
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.height(if (fullWidthSheet) 260.dp else 190.dp)
            ) {
                if (mode == TrackSheetMode.SPEED_TIMER) {
                    item(key = "speed_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Playback Speed",
                                color = Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                                    val active = playbackSpeed == spd
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(AppleTVRadii.Pill)
                                            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
                                            .clickable { onSelectSpeed(spd) }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (spd == 1f) "1x" else "${spd}x",
                                            color = if (active) Color.Black else Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item(key = "aspect_row") {
                        Spacer(Modifier.height(4.dp))
                        TrackPickerRow(
                            title = "Aspect Ratio",
                            subtitle = if (isZoomedFill) "Zoom (Fill Screen) — pinch to toggle" else "Fit (Original Aspect) — pinch to toggle",
                            selected = isZoomedFill,
                            onClick = onToggleAspect
                        )
                    }
                    item(key = "sleep_header") {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (sleepTimerRemainingSec > 0) "Sleep Timer (${(sleepTimerRemainingSec + 59) / 60} min left)" else "Sleep Timer",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    val timerOptions = listOf(
                        Triple("Off", "Keep playing", -1),
                        Triple("15 min", "Pause after 15 minutes", 15 * 60),
                        Triple("30 min", "Pause after 30 minutes", 30 * 60),
                        Triple("45 min", "Pause after 45 minutes", 45 * 60),
                        Triple("End of Episode", "Pause when current video finishes", 0)
                    )
                    items(timerOptions, key = { "timer_${it.first}" }) { (label, desc, sec) ->
                        TrackPickerRow(
                            title = label,
                            subtitle = desc,
                            selected = sleepTimerMode == label,
                            onClick = { onSelectSleepTimer(label, sec) }
                        )
                    }
                } else if (mode == TrackSheetMode.QUALITY) {
                    items(qualityOptions, key = { "q_${it.label}_${it.videoUrl.hashCode()}" }) { option ->
                        TrackPickerRow(
                            title = option.label,
                            subtitle = option.detail,
                            selected = selectedQuality?.videoUrl == option.videoUrl,
                            onClick = { onSelectQuality(option) }
                        )
                    }
                } else if (mode == TrackSheetMode.AUDIO) {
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
                                onClick = { onSelectAudio(track) }
                            )
                        }
                    }
                } else {
                    item(key = "sub_off") {
                        TrackPickerRow(
                            title = "Off",
                            subtitle = "Disable subtitles",
                            selected = subtitlesDisabled || subtitleTracks.none { it.isSelected },
                            onClick = { onSelectSubtitle(null) }
                        )
                    }
                    items(subtitleTracks, key = { "sub_${it.groupIndex}_${it.trackIndex}" }) { track ->
                        TrackPickerRow(
                            title = track.label,
                            subtitle = track.detail,
                            selected = track.isSelected && !subtitlesDisabled,
                            onClick = { onSelectSubtitle(track) }
                        )
                    }
                    item(key = "sub_style_controls") {
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Subtitle Size",
                                color = Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Small" to 0.85f, "Normal" to 1.0f, "Large" to 1.25f, "XL" to 1.5f).forEach { (lbl, scale) ->
                                    val active = kotlin.math.abs(subPrefs.textScale - scale) < 0.05f
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(AppleTVRadii.Pill)
                                            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
                                            .clickable { onUpdateSubPrefs(subPrefs.copy(textScale = scale)) }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = lbl,
                                            color = if (active) Color.Black else Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "HDR Dimming & Style",
                                color = Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Auto" to "AUTO", "Dim" to "DIM", "Bright" to "BRIGHT").forEach { (lbl, modeVal) ->
                                    val active = subPrefs.hdrDimMode == modeVal
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(AppleTVRadii.Pill)
                                            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
                                            .clickable { onUpdateSubPrefs(subPrefs.copy(hdrDimMode = modeVal)) }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = lbl,
                                            color = if (active) Color.Black else Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(AppleTVRadii.Pill)
                                        .background(if (subPrefs.translucentBox) Color.White else Color.White.copy(alpha = 0.14f))
                                        .clickable { onUpdateSubPrefs(subPrefs.copy(translucentBox = !subPrefs.translucentBox)) }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (subPrefs.translucentBox) "Box On" else "Box Off",
                                        color = if (subPrefs.translucentBox) Color.Black else Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                    if (canShiftSubOffset) {
                        item(key = "sub_offset_controls") {
                            Spacer(Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Subtitle Sync (${if (subOffsetMs >= 0) "+" else ""}${subOffsetMs / 1000.0}s)",
                                    color = Color.White.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("−0.5s" to -500L, "−0.25s" to -250L, "Reset" to 0L, "+0.25s" to 250L, "+0.5s" to 500L).forEach { (lbl, delta) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(AppleTVRadii.Pill)
                                                .background(Color.White.copy(alpha = 0.14f))
                                                .clickable { onShiftSubOffset(delta) }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = lbl,
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (canSearchOnlineSubs) {
                        item(key = "sub_online_search_btn") {
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .clickable(enabled = !onlineSubSearching) { onSearchOnlineSubs() }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when {
                                        onlineSubSearching -> "Searching OpenSubtitles / Wyzie..."
                                        onlineSubSearched -> "Refresh Online Subtitles (${onlineSubResults.size})"
                                        else -> "Search Online Subtitles"
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        if (onlineSubSearched && onlineSubResults.isEmpty() && !onlineSubSearching) {
                            item(key = "sub_online_empty") {
                                Text(
                                    text = "No online subtitles found for this IMDb ID.",
                                    color = Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                        items(onlineSubResults, key = { "online_sub_${it.id}_${it.url.hashCode()}" }) { subItem ->
                            val isDl = onlineSubDownloadingId == subItem.id
                            val meta = listOfNotNull(
                                subItem.source,
                                subItem.format.uppercase(),
                                if (subItem.isHearingImpaired) "CC" else null,
                                if (isDl) "Downloading..." else null
                            ).joinToString(" · ")
                            TrackPickerRow(
                                title = subItem.languageName,
                                subtitle = meta,
                                selected = isDl,
                                onClick = { onSelectOnlineSub(subItem) }
                            )
                        }
                    }
                    item(key = "sub_load_sidecar") {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A84FF))
                                .clickable { onPickSidecar() }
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
            .heightIn(min = 38.dp)
            .minimumInteractiveComponentSize()
            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
            .clip(AppleTVRadii.Pill)
            .background(if (active) Color.White else Color(0xFF28282B).copy(alpha = 0.88f))
            .clickable(role = Role.Button) { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) Color.Black else Color.White,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
private fun PlayerCircleButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    size: Dp = 42.dp,
    containerAlpha: Float = 0.82f,
    iconTint: Color = Color.White,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                .clip(CircleShape)
                .background(Color(0xFF28282B).copy(alpha = containerAlpha))
                .border(0.5.dp, Color.White.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(size * 0.48f)
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}
