package com.appletv.clone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.NavTab
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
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
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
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
    }
}

@Composable
fun TvPlusMiniBadge(
    modifier: Modifier = Modifier,
    darkText: Boolean = false
) {
    val fg = if (darkText) Color.Black else Color.White
    Text(
        text = "tv+",
        modifier = modifier,
        color = fg.copy(alpha = 0.92f),
        fontFamily = SFProRoundedFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = (-0.4).sp
    )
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
                val icon: ImageVector = when (tab) {
                    NavTab.APPLE_TV -> if (selected) Icons.Rounded.Tv else Icons.Outlined.Tv
                    NavTab.MLS -> if (selected) Icons.Rounded.SportsSoccer else Icons.Outlined.SportsSoccer
                    NavTab.DOWNLOADS -> if (selected) Icons.Rounded.DownloadForOffline else Icons.Outlined.DownloadForOffline
                    NavTab.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
                }
                val pillWidth by animateDpAsState(
                    targetValue = if (selected) 60.dp else 0.dp,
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
                        .clip(AppleTVRadii.Small)
                        .clickable { onSelectTab(tab) }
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
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = contentColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
    val fgColor = if (collapseProgress > 0.55f) colors.primaryText else Color.White

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (collapseProgress < 0.05f) AppleTVMotion.topBarScrimBrush() else Brush.verticalGradient(listOf(bgColor, bgColor)))
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)
    ) {
        // Large left-aligned title when over hero
        Text(
            text = title,
            color = fgColor,
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .alpha(1f - collapseProgress)
        )
        // Centered compact title when scrolled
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
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    tint = Color.White,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable { onToggleMute() }
                        .padding(6.dp)
                )
            }
            Icon(
                imageVector = Icons.Rounded.Cast,
                contentDescription = "Start Casting",
                tint = fgColor,
                modifier = Modifier.size(22.dp)
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                    .clip(CircleShape)
                    .background(Color(0xFF8E8E93))
                    .clickable { onOpenSettings() },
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

@Composable
fun SubPageTopBar(
    title: String,
    isSolid: Boolean,
    showShare: Boolean = true,
    onBack: () -> Unit,
    onShare: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleTVColors.current
    val alpha by animateFloatAsState(
        targetValue = if (isSolid) 1f else 0f,
        animationSpec = AppleTVMotion.quickTween(),
        label = "subpage_bar_alpha"
    )
    val fgColor = if (alpha > 0.55f) colors.primaryText else Color.White

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = alpha))
            .statusBarsPadding()
            .height(52.dp)
            .padding(horizontal = 12.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = fgColor,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(40.dp)
                .clip(CircleShape)
                .clickable { onBack() }
                .padding(8.dp)
        )
        Text(
            text = title,
            color = fgColor,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(alpha)
        )
        if (showShare) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "Share",
                tint = fgColor,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onShare() }
                    .padding(9.dp)
            )
        }
    }
}

@Composable
fun ShelfHeader(
    title: String,
    subtitle: String? = null,
    showChevron: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleTVColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = colors.primaryText,
                style = MaterialTheme.typography.headlineSmall
            )
            if (showChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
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
            .applePressScale()
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = item.artPrimary,
            secondary = item.artSecondary,
            highlight = item.artHighlight,
            modifier = Modifier.fillMaxSize()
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
        TvPlusMiniBadge(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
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
                    imageVector = Icons.Rounded.PlayArrow,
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
            .applePressScale()
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = item.artPrimary,
            secondary = item.artSecondary,
            highlight = item.artHighlight,
            modifier = Modifier.fillMaxSize()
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
        TvPlusMiniBadge(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(7.dp)
        )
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
            .applePressScale(0.97f)
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = item.artPrimary,
            secondary = item.artSecondary,
            highlight = item.artHighlight,
            modifier = Modifier.fillMaxSize()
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
                TvPlusMiniBadge()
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
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$year · $runtime · $rating",
            color = Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
        )
        badges.take(5).forEach { badge ->
            val short = when (badge) {
                "Dolby Vision" -> "DV"
                "Dolby Atmos" -> "ATMOS"
                else -> badge
            }
            Box(
                modifier = Modifier
                    .border(0.8.dp, Color.White.copy(alpha = 0.48f), AppleTVRadii.Badge)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = short,
                    color = Color.White.copy(alpha = 0.85f),
                    fontFamily = SFProFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp
                )
            }
        }
    }
}
