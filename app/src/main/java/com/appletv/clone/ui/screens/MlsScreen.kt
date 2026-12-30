package com.appletv.clone.ui.screens

import com.appletv.clone.R
import androidx.compose.ui.res.painterResource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.MlsMatch
import com.appletv.clone.ui.components.AppleTVHomeTopBar
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.components.ShelfHeader
import com.appletv.clone.ui.components.AppleTvCircleBadge
import com.appletv.clone.ui.components.TvPlusMiniBadge
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily

@Composable
fun MlsScreen(
    appState: AppleTVAppState,
    onWatchMatch: (MediaTitle) -> Unit,
    onOpenSchedule: () -> Unit = {},
    onOpenMatchDetail: (MlsMatch) -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val listState = rememberLazyListState()
    val isTopBarCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 440
        }
    }
    val heroMatch = AppleTVCatalog.mlsHeroMatch

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item(key = "mls_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppleTVDimensions.HeroHeight)
                ) {
                    CinematicArtworkCanvas(
                        primary = Color(0xFF0A2E5C),
                        secondary = Color(0xFF060E1A),
                        highlight = Color(0xFF3E8EDE),
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AppleTVMotion.heroScrimBrush(Color.Black))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "MLS CUP",
                            color = Color.White,
                            fontFamily = SFProRoundedFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 30.sp,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TeamCrestColumn(heroMatch.homeCode, heroMatch.homeColor)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xB328282C), AppleTVRadii.Pill)
                                        .border(0.8.dp, Color.White.copy(alpha = 0.25f), AppleTVRadii.Pill)
                                        .padding(horizontal = 12.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (appState.showSportScores) heroMatch.scoreText else "Final",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                                Text(
                                    text = "19 Dec",
                                    color = Color.White.copy(alpha = 0.80f),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            TeamCrestColumn(heroMatch.awayCode, heroMatch.awayColor)
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AppleTvCircleBadge()
                            Text(
                                text = "MLS · ${heroMatch.datePill}",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = heroMatch.recap,
                            color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color.White)
                                    .clickable { onWatchMatch(AppleTVCatalog.allTitles[1]) }
                                    .padding(horizontal = 32.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_sf_play_fill), contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                Text("Watch", color = Color.Black, style = MaterialTheme.typography.labelLarge)
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                    .clip(CircleShape)
                                    .background(colors.scrimControlBg)
                                    .clickable { onOpenMatchDetail(heroMatch) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(painterResource(R.drawable.ic_sf_info_circle), contentDescription = "Match Info", tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }

            item(key = "mls_schedule") {
                Spacer(Modifier.height(22.dp))
                ShelfHeader(
                    title = "Sprint Season Schedule",
                    subtitle = "Shifting to the global calendar begins with a fast and furious run for the 2027 MLS Cup.",
                    onClick = onOpenSchedule
                )
                Spacer(Modifier.height(14.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(AppleTVCatalog.mlsSchedule, key = { it.id }) { match ->
                        MlsScheduleCard(
                            match = match,
                            showScore = appState.showSportScores,
                            onClick = { onOpenMatchDetail(match) }
                        )
                    }
                }
            }
        }

        AppleTVHomeTopBar(
            title = "MLS",
            isCollapsed = isTopBarCollapsed,
            onCast = { appState.showCastSheet = true },
            onOpenSettings = onOpenSettings,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun TeamCrestColumn(code: String, badgeColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Text(code, color = Color.White, fontFamily = SFProRoundedFamily, fontWeight = FontWeight.Black, fontSize = 13.sp)
        }
        Text(code, color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun MlsScheduleCard(
    match: MlsMatch,
    showScore: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(AppleTVDimensions.Shelf16x9Width)
            .aspectRatio(16f / 9.5f)
            .applePressScale()
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = match.homeColor.copy(alpha = 0.7f),
            secondary = Color(0xFF0E1117),
            highlight = match.awayColor.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.85f))))
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(AppleTVRadii.Pill)
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (showScore) "${match.datePill} · ${match.scoreText}" else match.datePill,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }
        TvPlusMiniBadge(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            Text(
                text = "${match.homeName} vs ${match.awayName}",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Text(
                text = match.stage,
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
