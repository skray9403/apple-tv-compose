package com.appletv.clone.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.appletv.clone.R
import com.appletv.clone.data.ExtraClip
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVRadii
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Chromeless Apple TV-style inline trailer player (v25.1).
 * Uses YouTube IFrame Player API with `controls: 0` + `pointer-events: none` so ZERO
 * YouTube web UI (red bar, logo, channel avatar, related cards) is ever shown,
 * wrapped in our own native Apple TV frosted HUD (Play/Pause, ±10s, white scrubber, Mute, Fullscreen).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InlineTrailerPlayerDialog(
    clip: ExtraClip,
    onDismiss: () -> Unit
) {
    val ytKey = clip.youtubeKey?.takeIf { it.isNotBlank() } ?: run {
        onDismiss()
        return
    }
    val context = LocalContext.current
    val activity = context as? Activity
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

    var isPlaying by remember(ytKey) { mutableStateOf(true) }
    var isMuted by remember(ytKey) { mutableStateOf(false) }
    var isReady by remember(ytKey) { mutableStateOf(false) }
    var positionMs by remember(ytKey) { mutableLongStateOf(0L) }
    var durationMs by remember(ytKey) { mutableLongStateOf(0L) }
    var hudVisible by remember(ytKey) { mutableStateOf(true) }
    var interactionTick by remember(ytKey) { mutableIntStateOf(0) }
    var manualLandscape by remember(ytKey) { mutableStateOf<Boolean?>(null) }

    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // Allow manual landscape toggle & restore orientation on dismiss
    DisposableEffect(manualLandscape) {
        if (manualLandscape != null) {
            activity?.requestedOrientation = if (manualLandscape == true) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
        onDispose {
            runCatching {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Auto-hide Apple TV HUD after 3.5s while playing
    LaunchedEffect(hudVisible, isPlaying, interactionTick) {
        if (hudVisible && isPlaying) {
            delay(3500L)
            hudVisible = false
        }
    }

    val webView = remember(ytKey) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(AndroidColor.BLACK)
            isClickable = false
            isFocusable = false
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
            }

            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun onReady(durSec: Double) {
                        mainHandler.post {
                            isReady = true
                            if (durSec > 0.0) durationMs = (durSec * 1000.0).toLong()
                        }
                    }

                    @JavascriptInterface
                    fun onState(stateCode: Int) {
                        mainHandler.post {
                            // YT.PlayerState: 1 = PLAYING, 2 = PAUSED, 0 = ENDED
                            when (stateCode) {
                                1 -> isPlaying = true
                                2 -> {
                                    isPlaying = false
                                    hudVisible = true
                                }
                                0 -> {
                                    isPlaying = false
                                    hudVisible = true
                                }
                            }
                        }
                    }

                    @JavascriptInterface
                    fun onTime(curSec: Double, durSec: Double) {
                        mainHandler.post {
                            if (curSec >= 0.0) positionMs = (curSec * 1000.0).toLong()
                            if (durSec > 0.0) durationMs = (durSec * 1000.0).toLong()
                        }
                    }
                },
                "AppleTvBridge"
            )

            val html = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                  <style>
                    html, body {
                      margin: 0; padding: 0; width: 100%; height: 100%;
                      background: #000; overflow: hidden;
                      -webkit-user-select: none; user-select: none;
                    }
                    #frame-wrap {
                      position: fixed; inset: 0; width: 100%; height: 100%;
                      overflow: hidden; background: #000;
                    }
                    #player {
                      position: absolute; top: -1%; left: -1%;
                      width: 102%; height: 102%;
                      border: 0; pointer-events: none;
                    }
                  </style>
                </head>
                <body>
                  <div id="frame-wrap"><div id="player"></div></div>
                  <script src="https://www.youtube.com/iframe_api"></script>
                  <script>
                    var ytPlayer = null;
                    function onYouTubeIframeAPIReady() {
                      ytPlayer = new YT.Player('player', {
                        videoId: '$ytKey',
                        host: 'https://www.youtube-nocookie.com',
                        playerVars: {
                          autoplay: 1,
                          controls: 0,
                          disablekb: 1,
                          fs: 0,
                          iv_load_policy: 3,
                          modestbranding: 1,
                          playsinline: 1,
                          rel: 0,
                          showinfo: 0,
                          origin: 'https://www.youtube-nocookie.com'
                        },
                        events: {
                          onReady: function(e) {
                            try { e.target.playVideo(); } catch(_) {}
                            try { AppleTvBridge.onReady(e.target.getDuration() || 0); } catch(_) {}
                          },
                          onStateChange: function(e) {
                            try { AppleTvBridge.onState(e.data); } catch(_) {}
                          }
                        }
                      });
                    }
                    setInterval(function() {
                      if (ytPlayer && typeof ytPlayer.getCurrentTime === 'function') {
                        try {
                          AppleTvBridge.onTime(ytPlayer.getCurrentTime() || 0, ytPlayer.getDuration() || 0);
                        } catch(_) {}
                      }
                    }, 300);
                    window.atvPlay = function() { if (ytPlayer) ytPlayer.playVideo(); };
                    window.atvPause = function() { if (ytPlayer) ytPlayer.pauseVideo(); };
                    window.atvSeek = function(sec) { if (ytPlayer) ytPlayer.seekTo(sec, true); };
                    window.atvMute = function(m) { if (ytPlayer) { if (m) ytPlayer.mute(); else ytPlayer.unMute(); } };
                  </script>
                </body>
                </html>
            """.trimIndent()

            loadDataWithBaseURL(
                "https://www.youtube-nocookie.com",
                html,
                "text/html",
                "utf-8",
                null
            )
        }
    }

    fun jsExec(script: String) {
        runCatching { webView.evaluateJavascript(script, null) }
    }

    fun togglePlayPause() {
        interactionTick++
        if (isPlaying) {
            isPlaying = false
            jsExec("window.atvPause && window.atvPause();")
        } else {
            isPlaying = true
            jsExec("window.atvPlay && window.atvPlay();")
        }
    }

    fun seekToMs(targetMs: Long) {
        interactionTick++
        val clamped = targetMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
        positionMs = clamped
        val sec = clamped / 1000.0
        jsExec("window.atvSeek && window.atvSeek($sec);")
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                webView.onPause()
                webView.loadUrl("about:blank")
                webView.stopLoading()
                webView.destroy()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    hudVisible = !hudVisible
                    interactionTick++
                }
        ) {
            // Centered 16:9 (portrait) or full-bleed (landscape) chromeless video viewport
            Box(
                modifier = if (isLandscape) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                }
                    .clip(RoundedCornerShape(if (isLandscape) 0.dp else 4.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier.fillMaxSize()
                )

                // Intercept all touches on the video surface so YouTube web overlay NEVER triggers
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            hudVisible = !hudVisible
                            interactionTick++
                        }
                )

                // Native Apple TV Frosted Transport Discs
                AnimatedVisibility(
                    visible = hudVisible,
                    enter = fadeIn(AppleTVMotion.quickTween()),
                    exit = fadeOut(AppleTVMotion.quickTween()),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 38.dp else 28.dp)
                        ) {
                            TrailerCircleButton(
                                iconRes = R.drawable.ic_player_rewind,
                                contentDescription = "Rewind 10s",
                                size = if (isLandscape) 60.dp else 56.dp,
                                onClick = { seekToMs(positionMs - 10_000L) }
                            )
                            TrailerCircleButton(
                                iconRes = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                size = if (isLandscape) 84.dp else 78.dp,
                                onClick = { togglePlayPause() }
                            )
                            TrailerCircleButton(
                                iconRes = R.drawable.ic_player_forward,
                                contentDescription = "Forward 10s",
                                size = if (isLandscape) 60.dp else 56.dp,
                                onClick = { seekToMs(positionMs + 10_000L) }
                            )
                        }
                    }
                }
            }

            // Native Apple TV Top Bar
            AnimatedVisibility(
                visible = hudVisible,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrailerCircleButton(
                        iconRes = R.drawable.ic_player_exit,
                        contentDescription = "Close",
                        size = 38.dp,
                        onClick = onDismiss
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrailerCircleButton(
                            iconRes = R.drawable.ic_sf_fullscreen,
                            contentDescription = "Toggle Fullscreen",
                            size = 38.dp,
                            onClick = {
                                interactionTick++
                                manualLandscape = !isLandscape
                            }
                        )
                        TrailerCircleButton(
                            iconRes = if (isMuted) R.drawable.ic_sf_speaker_muted else R.drawable.ic_sf_speaker_high,
                            contentDescription = "Mute",
                            size = 38.dp,
                            onClick = {
                                interactionTick++
                                isMuted = !isMuted
                                jsExec("window.atvMute && window.atvMute($isMuted);")
                            }
                        )
                    }
                }
            }

            // Native Apple TV Bottom Title + Scrubber Bar
            AnimatedVisibility(
                visible = hudVisible,
                enter = fadeIn(AppleTVMotion.quickTween()),
                exit = fadeOut(AppleTVMotion.quickTween()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isLandscape) 28.dp else 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = clip.durationLabel.uppercase(),
                            color = Color.White.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = clip.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = formatTrailerMs(positionMs),
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium
                        )
                        TrailerScrubber(
                            fraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                            onSeekFraction = { frac ->
                                if (durationMs > 0L) seekToMs((durationMs * frac).toLong())
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (durationMs > 0L) "-${formatTrailerMs((durationMs - positionMs).coerceAtLeast(0L))}" else "--:--",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrailerCircleButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
            .clip(CircleShape)
            .background(Color(0xFF1C1C1E).copy(alpha = 0.78f))
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(size * 0.46f)
        )
    }
}

@Composable
private fun TrailerScrubber(
    fraction: Float,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableIntStateOf(1) }
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(28.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeekFraction((offset.x / widthPx.toFloat()).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeekFraction((change.position.x / widthPx.toFloat()).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(AppleTVRadii.Pill)
                .background(Color.White.copy(alpha = 0.28f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(5.dp)
                    .clip(AppleTVRadii.Pill)
                    .background(Color.White)
            )
        }
    }
}

private fun formatTrailerMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
