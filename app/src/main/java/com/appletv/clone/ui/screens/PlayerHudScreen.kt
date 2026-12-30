package com.appletv.clone.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.appletv.clone.R
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.EpisodeItem
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.components.ContinueWatchingCard
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import kotlinx.coroutines.delay

private enum class PlayerDrawerTab { NONE, INFO, CONTINUE_WATCHING }
private enum class PlayerSheetType { NONE, AUDIO, SUBTITLES }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerHudScreen(
    title: MediaTitle,
    episode: EpisodeItem?,
    appState: AppleTVAppState,
    onExit: () -> Unit,
    onSwitchTitle: (MediaTitle) -> Unit
) {
    val colors = LocalAppleTVColors.current
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = prevOrientation
        }
    }
    val totalSeconds = remember(episode) { (episode?.durationMin ?: 52) * 60 }
    var positionSeconds by remember(title.id, episode?.id) {
        mutableIntStateOf((totalSeconds * (episode?.progress ?: 0f)).toInt())
    }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }
    var activeDrawer by remember { mutableStateOf(PlayerDrawerTab.NONE) }
    var activeSheet by remember { mutableStateOf(PlayerSheetType.NONE) }

    LaunchedEffect(isPlaying, totalSeconds) {
        while (isPlaying && positionSeconds < totalSeconds) {
            delay(1000)
            positionSeconds = (positionSeconds + 1).coerceAtMost(totalSeconds)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (activeDrawer != PlayerDrawerTab.NONE) {
                    activeDrawer = PlayerDrawerTab.NONE
                } else {
                    hudVisible = !hudVisible
                }
            }
    ) {
        CinematicArtworkCanvas(
            primary = title.artPrimary.copy(alpha = 0.45f),
            secondary = Color.Black,
            highlight = title.artHighlight.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxSize()
        )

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
            ) {
                // Top Circular Controls Row (Exit, PiP | Cast, Share, Mute)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerCircleButton(R.drawable.ic_player_exit, "Exit", 48.dp, 20.dp, onClick = onExit)
                        PlayerCircleButton(R.drawable.ic_sf_pip_enter, "Picture-in-picture", 48.dp, 20.dp, onClick = {})
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerCircleButton(R.drawable.ic_sf_cast, "Cast", 48.dp, 20.dp, onClick = { appState.showCastSheet = true })
                        PlayerCircleButton(R.drawable.ic_sf_share, "Share", 48.dp, 20.dp, onClick = {})
                        PlayerCircleButton(
                            iconRes = if (isMuted) R.drawable.ic_sf_speaker_muted else R.drawable.ic_sf_speaker_high,
                            desc = if (isMuted) "Muted" else "Audio",
                            size = 48.dp,
                            iconSize = 20.dp,
                            onClick = { isMuted = !isMuted }
                        )
                    }
                }

                // Center Transport Cluster (Rewind 10s · Pause/Play · Forward 10s)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    PlayerCircleButton(
                        iconRes = R.drawable.ic_player_rewind,
                        desc = "Go back 10 seconds",
                        size = 58.dp,
                        iconSize = 30.dp,
                        onClick = { positionSeconds = (positionSeconds - 10).coerceAtLeast(0) }
                    )
                    PlayerCircleButton(
                        iconRes = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play,
                        desc = if (isPlaying) "Pause" else "Play",
                        size = 72.dp,
                        iconSize = 40.dp,
                        onClick = { isPlaying = !isPlaying }
                    )
                    PlayerCircleButton(
                        iconRes = R.drawable.ic_player_forward,
                        desc = "Go forward 10 seconds",
                        size = 58.dp,
                        iconSize = 30.dp,
                        onClick = { positionSeconds = (positionSeconds + 10).coerceAtMost(totalSeconds) }
                    )
                }

                // Bottom Title + Audio/Subtitles icons + Scrubber + Info/Continue Watching
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = episode?.title ?: title.genre,
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = title.title,
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PlayerCircleButton(
                                iconRes = R.drawable.ic_player_language,
                                desc = "Audio: ${appState.playerAudioTrack} selected",
                                size = 48.dp,
                                iconSize = 20.dp,
                                onClick = { activeSheet = PlayerSheetType.AUDIO }
                            )
                            PlayerCircleButton(
                                iconRes = R.drawable.ic_player_subtitles,
                                desc = "Subtitles: ${appState.playerSubtitleLanguage} selected",
                                size = 48.dp,
                                iconSize = 20.dp,
                                onClick = { activeSheet = PlayerSheetType.SUBTITLES }
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = formatClock(positionSeconds),
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall
                        )
                        Slider(
                            value = positionSeconds.toFloat(),
                            onValueChange = { positionSeconds = it.toInt() },
                            valueRange = 0f..totalSeconds.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color(0xFF272729)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "-${formatClock(totalSeconds - positionSeconds)}",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DrawerPillButton(
                            label = "Info",
                            selected = activeDrawer == PlayerDrawerTab.INFO,
                            onClick = {
                                activeDrawer = if (activeDrawer == PlayerDrawerTab.INFO) PlayerDrawerTab.NONE else PlayerDrawerTab.INFO
                            }
                        )
                        DrawerPillButton(
                            label = "Continue Watching",
                            selected = activeDrawer == PlayerDrawerTab.CONTINUE_WATCHING,
                            onClick = {
                                activeDrawer = if (activeDrawer == PlayerDrawerTab.CONTINUE_WATCHING) PlayerDrawerTab.NONE else PlayerDrawerTab.CONTINUE_WATCHING
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = activeDrawer != PlayerDrawerTab.NONE,
                        enter = slideInVertically(AppleTVMotion.softSheetSpring()) { it / 2 } + fadeIn(AppleTVMotion.quickTween()),
                        exit = slideOutVertically(AppleTVMotion.quickTween()) { it / 2 } + fadeOut(AppleTVMotion.quickTween())
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .clip(AppleTVRadii.GroupedCard)
                                .background(Color(0xE61C1C1E))
                                .padding(16.dp)
                        ) {
                            when (activeDrawer) {
                                PlayerDrawerTab.INFO -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "${title.title} · ${title.year} · ${title.rating}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = episode?.synopsis ?: title.synopsis,
                                            color = Color.White.copy(alpha = 0.8f),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                PlayerDrawerTab.CONTINUE_WATCHING -> {
                                    LazyRow(
                                        contentPadding = PaddingValues(end = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(AppleTVCatalog.continueWatching, key = { "pl_${it.id}" }) { item ->
                                            ContinueWatchingCard(
                                                item = item,
                                                onClick = {
                                                    activeDrawer = PlayerDrawerTab.NONE
                                                    onSwitchTitle(item)
                                                }
                                            )
                                        }
                                    }
                                }
                                PlayerDrawerTab.NONE -> Unit
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeSheet == PlayerSheetType.AUDIO) {
        val tracks = listOf("Original: English", "Original: English AD")
        val audioSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = PlayerSheetType.NONE },
            sheetState = audioSheetState,
            sheetMaxWidth = Dp.Unspecified,
            containerColor = colors.surfaceElevated,
            shape = AppleTVRadii.SheetTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Audio",
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                tracks.forEach { track ->
                    PlayerSheetOptionRow(
                        title = track,
                        selected = appState.playerAudioTrack == track,
                        onClick = {
                            appState.playerAudioTrack = track
                            activeSheet = PlayerSheetType.NONE
                        }
                    )
                }
            }
        }
    }

    if (activeSheet == PlayerSheetType.SUBTITLES) {
        val subSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = PlayerSheetType.NONE },
            sheetState = subSheetState,
            sheetMaxWidth = Dp.Unspecified,
            containerColor = colors.surfaceElevated,
            shape = AppleTVRadii.SheetTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "Subtitles",
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                listOf("On (Mute)", "Off").forEach { mode ->
                    PlayerSheetOptionRow(
                        title = mode,
                        selected = appState.playerSubtitleMode == mode,
                        onClick = {
                            appState.playerSubtitleMode = mode
                            activeSheet = PlayerSheetType.NONE
                        }
                    )
                }
                PlayerSheetOptionRow(
                    title = "Language",
                    subtitle = appState.playerSubtitleLanguage,
                    selected = false,
                    onClick = {
                        appState.playerSubtitleLanguage = if (appState.playerSubtitleLanguage == "English SDH") "English (CC)" else "English SDH"
                        activeSheet = PlayerSheetType.NONE
                    }
                )
            }
        }
    }
}

@Composable
private fun PlayerSheetOptionRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppleTVRadii.Small)
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
            if (selected) {
                Icon(painterResource(R.drawable.ic_sf_checkmark), contentDescription = "Selected", tint = colors.accentBlue, modifier = Modifier.size(18.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PlayerCircleButton(
    @DrawableRes iconRes: Int,
    desc: String,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .applePressScale(0.92f)
            .clip(CircleShape)
            .background(Color(0x99272729))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(painter = painterResource(iconRes), contentDescription = desc, tint = Color.White, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun DrawerPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
            .clip(AppleTVRadii.Pill)
            .background(if (selected) Color.White else Color(0x99272729))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

private fun formatClock(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val rem = s % 60
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${rem.toString().padStart(2, '0')}"
    else "${m.toString().padStart(2, '0')}:${rem.toString().padStart(2, '0')}"
}
