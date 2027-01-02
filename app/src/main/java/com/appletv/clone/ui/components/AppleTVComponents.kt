package com.appletv.clone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.R
import kotlinx.coroutines.launch
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.cast.DlnaCastController
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.heightIn
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.NavTab
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.motion.zoomSourceCard
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProFamily
import com.appletv.clone.ui.theme.SFProRoundedFamily

@Composable
fun CinematicArtworkCanvas(
    primary: Color,
    secondary: Color,
    highlight: Color,
    modifier: Modifier = Modifier,
    imageUrl: String? = null
) {
    Box(
        modifier = modifier
            .clipToBounds()
            .background(
                Brush.linearGradient(
                    colors = listOf(primary, secondary),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 1400f)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(highlight.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(size.width * 0.72f, size.height * 0.24f),
                    radius = size.maxDimension * 0.62f
                ),
                radius = size.maxDimension * 0.62f,
                center = Offset(size.width * 0.72f, size.height * 0.24f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.68f),
                    radius = size.maxDimension * 0.58f
                ),
                radius = size.maxDimension * 0.58f,
                center = Offset(size.width * 0.22f, size.height * 0.68f)
            )
        }
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun TvPlusMiniBadge(
    modifier: Modifier = Modifier,
    darkText: Boolean = false
) {
    Icon(
        painter = painterResource(R.drawable.ic_apple_tv_symbol),
        contentDescription = "Apple TV",
        tint = (if (darkText) Color.Black else Color.White).copy(alpha = 0.92f),
        modifier = modifier.size(width = 24.dp, height = 16.dp)
    )
}

@Composable
fun AppleTvCircleBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color(0xFF1C1C1E))
            .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_apple_tv_symbol),
            contentDescription = "Apple TV",
            tint = Color.White,
            modifier = Modifier.size(width = 16.dp, height = 11.dp)
        )
    }
}

@Composable
fun AppleTVBottomBar(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleTVColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bottomBarBg)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.divider)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val pillWidth by animateDpAsState(
                    targetValue = if (selected) 62.dp else 0.dp,
                    animationSpec = AppleTVMotion.snappyTapSpring(),
                    label = "tab_pill_w"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) colors.primaryText else colors.tertiaryText,
                    animationSpec = AppleTVMotion.quickTween(),
                    label = "tab_tint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectTab(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.height(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (pillWidth > 2.dp) {
                            Box(
                                modifier = Modifier
                                    .width(pillWidth)
                                    .height(32.dp)
                                    .clip(AppleTVRadii.Pill)
                                    .background(colors.bottomBarActivePill)
                            )
                        }
                        when (tab) {
                            NavTab.HOME -> Icon(
                                painter = painterResource(R.drawable.ic_apple_tv_symbol),
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(width = 28.dp, height = 19.dp)
                            )
                            NavTab.LIBRARY -> Icon(
                                painter = painterResource(if (selected) R.drawable.ic_sf_downloads_filled else R.drawable.ic_sf_downloads),
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            NavTab.WATCHLIST -> Icon(
                                painter = painterResource(if (selected) R.drawable.ic_sf_checkmark else R.drawable.ic_sf_plus),
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            NavTab.SEARCH -> Icon(
                                painter = painterResource(if (selected) R.drawable.ic_sf_search_filled else R.drawable.ic_sf_search),
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = contentColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AppleTVHomeTopBar(
    title: String,
    isCollapsed: Boolean,
    showMute: Boolean = false,
    isMuted: Boolean = true,
    onToggleMute: () -> Unit = {},
    onCast: () -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleTVColors.current
    val collapseProgress by animateFloatAsState(
        targetValue = if (isCollapsed) 1f else 0f,
        animationSpec = AppleTVMotion.standardTween(),
        label = "topbar_collapse"
    )
    val bgColor = colors.background.copy(alpha = collapseProgress)
    val fgColor = lerp(Color.White, colors.primaryText, collapseProgress)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (collapseProgress < 0.05f) AppleTVMotion.topBarScrimBrush() else Brush.verticalGradient(listOf(bgColor, bgColor)))
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)
    ) {
        Text(
            text = title,
            color = fgColor,
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .alpha(1f - collapseProgress)
        )
        Text(
            text = title,
            color = fgColor,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(collapseProgress)
        )
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showMute && collapseProgress < 0.4f) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onToggleMute() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(if (isMuted) R.drawable.ic_sf_speaker_muted else R.drawable.ic_sf_speaker_high),
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(
                        role = Role.Button,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onCast() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .applePressScale(0.92f)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sf_cast),
                        contentDescription = "Start Casting",
                        tint = fgColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(
                        role = Role.Button,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onOpenSettings() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                        .clip(CircleShape)
                        .background(Color(0xFF8E8E93)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "SK",
                        color = Color.White,
                        fontFamily = SFProRoundedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SubPageTopBar(
    title: String,
    scrollFraction: Float,
    showCast: Boolean = false,
    showDownload: Boolean = false,
    showShare: Boolean = true,
    trailingActionLabel: String? = null,
    onBack: () -> Unit,
    onCast: () -> Unit = {},
    onDownload: () -> Unit = {},
    onShare: () -> Unit = {},
    onTrailingAction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleTVColors.current
    val f = scrollFraction.coerceIn(0f, 1f)
    val fgColor = lerp(Color.White, colors.primaryText, f)
    val scrolledDisc = if (colors.isDark) Color(0xFF1C1C1E) else Color(0xFFEBEBF0)
    val discColor = lerp(
        Color.Black.copy(alpha = 0.26f),
        scrolledDisc,
        f
    )
    val rightActionCount = (if (showCast) 1 else 0) +
        (if (showDownload) 1 else 0) +
        (if (showShare) 1 else 0) +
        (if (!trailingActionLabel.isNullOrBlank()) 1 else 0)
    val titleSafeHorizontalPadding = when {
        rightActionCount >= 3 -> 148.dp
        rightActionCount == 2 -> 104.dp
        else -> 60.dp
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = f))
            .statusBarsPadding()
            .height(54.dp)
            .padding(horizontal = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .minimumInteractiveComponentSize()
                .clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .applePressScale(0.92f)
                    .clip(CircleShape)
                    .background(discColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sf_arrow_back),
                    contentDescription = "Back",
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            text = title,
            color = colors.primaryText,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = titleSafeHorizontalPadding)
                .alpha(f)
        )
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showCast) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onCast() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .applePressScale(0.92f)
                            .clip(CircleShape)
                            .background(discColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sf_cast),
                            contentDescription = "Start Casting",
                            tint = fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (showDownload) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onDownload() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .applePressScale(0.92f)
                            .clip(CircleShape)
                            .background(discColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sf_downloads),
                            contentDescription = "Download",
                            tint = fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (!trailingActionLabel.isNullOrBlank()) {
                Text(
                    text = trailingActionLabel,
                    color = colors.accentBlue,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .clip(AppleTVRadii.Small)
                        .clickable(role = Role.Button) { onTrailingAction() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            if (showShare) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onShare() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .applePressScale(0.92f)
                            .clip(CircleShape)
                            .background(discColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sf_share),
                            contentDescription = "Share",
                            tint = fgColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShelfHeader(
    title: String,
    subtitle: String? = null,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleTVColors.current
    val clickableMod = if (onClick != null) Modifier.clickable { onClick() } else Modifier
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(clickableMod)
            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = colors.primaryText,
                style = MaterialTheme.typography.headlineSmall
            )
            if (showChevron) {
                Icon(
                    painter = painterResource(R.drawable.ic_sf_chevron_forward),
                    contentDescription = null,
                    tint = colors.secondaryText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun ContinueWatchingCard(
    item: MediaTitle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(AppleTVDimensions.Shelf16x9Width)
            .aspectRatio(16f / 9.8f)
            .zoomSourceCard(
                key = "show:${item.id}",
                cornerRadius = 12.dp,
                artPrimary = item.artPrimary,
                artSecondary = item.artSecondary,
                artHighlight = item.artHighlight
            )
            .applePressScale()
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = item.artPrimary,
            secondary = item.artSecondary,
            highlight = item.artHighlight,
            modifier = Modifier.fillMaxSize(),
            imageUrl = item.backdropUrl ?: item.posterUrl
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Black.copy(alpha = 0.25f),
                        1.0f to Color.Black.copy(alpha = 0.86f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = item.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sf_play_fill),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(AppleTVRadii.Pill)
                        .background(Color.White.copy(alpha = 0.32f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.resumeProgress.coerceIn(0.15f, 0.92f))
                            .height(3.dp)
                            .clip(AppleTVRadii.Pill)
                            .background(Color.White)
                    )
                }
                Text(
                    text = item.resumeRemaining ?: item.runtimeLabel,
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
fun PosterCarouselCard(
    item: MediaTitle,
    rankNumber: Int? = null,
    width: Dp = AppleTVDimensions.PosterCarouselWidth,
    height: Dp = AppleTVDimensions.PosterCarouselHeight,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .zoomSourceCard(
                key = "show:${item.id}",
                cornerRadius = 12.dp,
                artPrimary = item.artPrimary,
                artSecondary = item.artSecondary,
                artHighlight = item.artHighlight
            )
            .applePressScale()
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = item.artPrimary,
            secondary = item.artSecondary,
            highlight = item.artHighlight,
            modifier = Modifier.fillMaxSize(),
            imageUrl = item.posterUrl ?: item.backdropUrl
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = if (rankNumber != null) 0.45f else 0.1f),
                        0.5f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.88f)
                    )
                )
        )
        if (!item.letterboxdRating.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(AppleTVRadii.Pill)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = item.letterboxdRating,
                    color = Color(0xFF00E054),
                    fontFamily = SFProRoundedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }
        }
        if (rankNumber != null) {
            Text(
                text = rankNumber.toString(),
                color = Color.White,
                fontFamily = SFProRoundedFamily,
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 8.dp, top = 4.dp)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = item.title.uppercase(),
                color = Color.White,
                fontFamily = SFProFamily,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (rankNumber != null) {
                Text(
                    text = item.genre.substringBefore(" ·"),
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun EditorialSpotlightCard(
    item: MediaTitle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)
            .aspectRatio(0.82f)
            .zoomSourceCard(
                key = "show:${item.id}",
                cornerRadius = 12.dp,
                artPrimary = item.artPrimary,
                artSecondary = item.artSecondary,
                artHighlight = item.artHighlight
            )
            .applePressScale(0.97f)
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = item.artPrimary,
            secondary = item.artSecondary,
            highlight = item.artHighlight,
            modifier = Modifier.fillMaxSize(),
            imageUrl = item.backdropUrl ?: item.posterUrl
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Black.copy(alpha = 0.25f),
                        1.0f to Color.Black.copy(alpha = 0.90f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp)
        ) {
            Text(
                text = item.title,
                color = Color.White,
                fontFamily = SFProFamily,
                fontWeight = FontWeight.Light,
                fontSize = 42.sp,
                letterSpacing = 3.sp
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppleTvCircleBadge()
                Text(
                    text = "${item.category} · ${item.genre}",
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun TechBadgeRow(
    year: Int,
    runtime: String,
    rating: String,
    badges: List<String>,
    modifier: Modifier = Modifier
) {
    val badgeTint = Color.White.copy(alpha = 0.78f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            text = listOfNotNull(year.takeIf { it > 0 }?.toString(), runtime.takeIf { it.isNotBlank() }, rating.takeIf { it.isNotBlank() }).joinToString(" · "),
            color = badgeTint,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium)
        )
        badges.forEach { badge ->
            when (badge) {
                "4K" -> Icon(
                    painter = painterResource(R.drawable.badge_4k),
                    contentDescription = "4K",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 21.dp, height = 12.dp)
                )
                "Dolby Vision" -> Icon(
                    painter = painterResource(R.drawable.badge_dolbyvision),
                    contentDescription = "Dolby Vision",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 29.dp, height = 12.dp)
                )
                "Dolby Atmos" -> Icon(
                    painter = painterResource(R.drawable.badge_dolbyatmos),
                    contentDescription = "Dolby Atmos",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 29.dp, height = 12.dp)
                )
                "CC" -> Icon(
                    painter = painterResource(R.drawable.badge_cc),
                    contentDescription = "Closed Captions",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 21.dp, height = 12.dp)
                )
                "SDH" -> Icon(
                    painter = painterResource(R.drawable.badge_sdh),
                    contentDescription = "Subtitles for Deaf and Hard of Hearing",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 25.dp, height = 12.dp)
                )
                "HDR" -> Icon(
                    painter = painterResource(R.drawable.badge_hdr),
                    contentDescription = "HDR",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 24.dp, height = 12.dp)
                )
                "HDR10+" -> Icon(
                    painter = painterResource(R.drawable.badge_hdr10),
                    contentDescription = "HDR10+",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 32.dp, height = 12.dp)
                )
                "HD" -> Icon(
                    painter = painterResource(R.drawable.badge_hd),
                    contentDescription = "HD",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 20.dp, height = 12.dp)
                )
                "AD" -> Icon(
                    painter = painterResource(R.drawable.badge_ad),
                    contentDescription = "Audio Descriptions",
                    tint = badgeTint,
                    modifier = Modifier.size(width = 21.dp, height = 12.dp)
                )
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastToBottomSheet(
    appState: AppleTVAppState,
    onDismiss: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeCast = appState.activeCastSession

    LaunchedEffect(Unit) {
        appState.scanCastDevices(context)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        shape = AppleTVRadii.SheetTop
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cast To",
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(AppleTVRadii.Pill)
                        .background(colors.groupedCardBg)
                        .clickable(enabled = !appState.isScanningCastDevices, role = Role.Button) {
                            scope.launch { appState.scanCastDevices(context) }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (appState.isScanningCastDevices) "Scanning..." else "Refresh",
                        color = colors.accentBlue,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            if (activeCast != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppleTVRadii.GroupedCard)
                        .background(colors.groupedCardBg)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeCast.device.friendlyName,
                                color = colors.accentBlue,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = activeCast.mediaTitle,
                                color = colors.primaryText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!activeCast.mediaSubtitle.isNullOrBlank()) {
                                Text(
                                    text = activeCast.mediaSubtitle,
                                    color = colors.secondaryText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_sf_cast),
                            contentDescription = "Connected",
                            tint = colors.accentBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    if (activeCast.durationSec > 0L) {
                        Column {
                            Slider(
                                value = activeCast.positionSec.toFloat().coerceIn(0f, activeCast.durationSec.toFloat()),
                                onValueChange = { appState.seekCastTo(scope, it.toLong()) },
                                valueRange = 0f..activeCast.durationSec.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = colors.accentBlue,
                                    inactiveTrackColor = colors.divider
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = DlnaCastController.formatDlnaTime(activeCast.positionSec),
                                    color = colors.secondaryText,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = DlnaCastController.formatDlnaTime(activeCast.durationSec),
                                    color = colors.secondaryText,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.background)
                                .clickable(role = Role.Button) {
                                    appState.seekCastTo(scope, (activeCast.positionSec - 15L).coerceAtLeast(0L))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_player_rewind),
                                contentDescription = "Rewind 15 seconds",
                                tint = colors.primaryText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(colors.accentBlue)
                                .clickable(role = Role.Button) {
                                    appState.toggleCastPlayPause(scope)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (activeCast.isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play
                                ),
                                contentDescription = if (activeCast.isPlaying) "Pause TV" else "Play TV",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.background)
                                .clickable(role = Role.Button) {
                                    appState.seekCastTo(scope, activeCast.positionSec + 15L)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_player_forward),
                                contentDescription = "Forward 15 seconds",
                                tint = colors.primaryText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    if (!activeCast.device.renderingControlUrl.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_sf_speaker_high),
                                    contentDescription = null,
                                    tint = colors.secondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "TV Volume ${activeCast.volumePercent}%",
                                    color = colors.secondaryText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(colors.background)
                                        .clickable(role = Role.Button) { appState.adjustCastVolume(scope, -10) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("−", color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(colors.background)
                                        .clickable(role = Role.Button) { appState.adjustCastVolume(scope, +10) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+", color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clip(AppleTVRadii.Pill)
                            .background(Color(0xFFFF453A).copy(alpha = 0.16f))
                            .clickable(role = Role.Button) { appState.disconnectCast(scope) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Disconnect from ${activeCast.device.friendlyName}",
                            color = Color(0xFFFF453A),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            if (!appState.castErrorMessage.isNullOrBlank()) {
                Text(
                    text = appState.castErrorMessage.orEmpty(),
                    color = Color(0xFFFF9F0A),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (appState.isScanningCastDevices && appState.discoveredCastDevices.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = colors.accentBlue,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Searching Wi-Fi for DLNA TVs & renderers...",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (appState.discoveredCastDevices.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "No DLNA TVs found on Wi-Fi.",
                        color = colors.primaryText,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Make sure your phone and TV (Samsung, LG, Sony, Android TV, or Kodi) are on the same Wi-Fi network.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "AVAILABLE DEVICES",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    appState.discoveredCastDevices.forEach { dev ->
                        val isConnected = activeCast?.device?.id == dev.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(AppleTVRadii.GroupedCard)
                                .background(if (isConnected) colors.accentBlue.copy(alpha = 0.16f) else colors.groupedCardBg)
                                .clickable(role = Role.Button) {
                                    appState.startCastToDevice(context, scope, dev)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_sf_cast),
                                    contentDescription = null,
                                    tint = if (isConnected) colors.accentBlue else colors.primaryText,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = dev.friendlyName,
                                        color = colors.primaryText,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = listOf(dev.manufacturer, dev.modelName).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            color = colors.secondaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (isConnected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_sf_checkmark),
                                    contentDescription = "Connected",
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
