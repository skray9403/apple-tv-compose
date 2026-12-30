package com.appletv.clone.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.ui.components.AppleTVHomeTopBar
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.components.ContinueWatchingCard
import com.appletv.clone.ui.components.EditorialSpotlightCard
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.components.ShelfHeader
import com.appletv.clone.ui.components.TvPlusMiniBadge
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProFamily

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    appState: AppleTVAppState,
    onSelectTitle: (MediaTitle) -> Unit,
    onPlayTitle: (MediaTitle) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val listState = rememberLazyListState()
    val isTopBarCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 460
        }
    }
    val heroItems = AppleTVCatalog.heroTitles
    val pagerState = rememberPagerState(pageCount = { heroItems.size })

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
            // 1. Full-Bleed Hero Pager (640dp)
            item(key = "hero_pager") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppleTVDimensions.HeroHeight)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val hero = heroItems[page]
                        val inWatchlist = appState.isInWatchlist(hero.id)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { onSelectTitle(hero) }
                        ) {
                            CinematicArtworkCanvas(
                                primary = hero.artPrimary,
                                secondary = hero.artSecondary,
                                highlight = hero.artHighlight,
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
                                    .padding(bottom = 42.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (!hero.eyebrow.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(AppleTVRadii.Pill)
                                            .background(Color.White.copy(alpha = 0.16f))
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = hero.eyebrow,
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                                Text(
                                    text = hero.title,
                                    color = Color.White,
                                    fontFamily = SFProFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 38.sp,
                                    lineHeight = 40.sp,
                                    textAlign = TextAlign.Center,
                                    letterSpacing = (-1.0).sp
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TvPlusMiniBadge()
                                    Text(
                                        text = "${hero.category} · ${hero.genre} · ${hero.rating}",
                                        color = Color.White.copy(alpha = 0.85f),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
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
                                            .background(Color(0xFFEAEAEA))
                                            .clickable { onPlayTitle(hero) }
                                            .padding(horizontal = 24.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = hero.resumeLabel,
                                            color = Color.Black,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                            .clip(CircleShape)
                                            .background(colors.scrimControlBg)
                                            .clickable { appState.toggleWatchlist(hero.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (inWatchlist) Icons.Rounded.Check else Icons.Rounded.Add,
                                            contentDescription = "Watchlist",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Animated Capsule Page Indicator
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(heroItems.size) { idx ->
                            val selected = idx == pagerState.currentPage
                            val dotWidth by animateDpAsState(
                                targetValue = if (selected) 18.dp else 6.dp,
                                animationSpec = AppleTVMotion.snappyTapSpring(),
                                label = "hero_dot"
                            )
                            Box(
                                modifier = Modifier
                                    .width(dotWidth)
                                    .height(6.dp)
                                    .clip(AppleTVRadii.Pill)
                                    .background(if (selected) Color.White else Color.White.copy(alpha = 0.36f))
                            )
                        }
                    }
                }
            }

            // 2. Continue Watching Shelf
            item(key = "continue_watching") {
                Spacer(Modifier.height(22.dp))
                ShelfHeader(title = "Continue Watching on Apple TV")
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(AppleTVCatalog.continueWatching, key = { it.id }) { item ->
                        ContinueWatchingCard(item = item, onClick = { onSelectTitle(item) })
                    }
                }
            }

            // 3. Top 10 Numbered Poster Shelf
            item(key = "top_10") {
                Spacer(Modifier.height(26.dp))
                ShelfHeader(title = "Top 10 on Apple TV")
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(AppleTVCatalog.top10, key = { "top_${it.id}" }) { item ->
                        PosterCarouselCard(
                            item = item,
                            rankNumber = item.top10Rank,
                            onClick = { onSelectTitle(item) }
                        )
                    }
                }
            }

            // 4. New Releases 2:3 Shelf
            item(key = "new_releases") {
                Spacer(Modifier.height(26.dp))
                ShelfHeader(title = "New Releases")
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(AppleTVCatalog.newReleases, key = { "new_${it.id}" }) { item ->
                        PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                    }
                }
            }

            // 5. Full-Width Editorial Spotlight Card (CODA)
            item(key = "editorial_spotlight") {
                Spacer(Modifier.height(28.dp))
                ShelfHeader(title = "Family Over Everything", showChevron = false)
                Spacer(Modifier.height(12.dp))
                EditorialSpotlightCard(
                    item = AppleTVCatalog.spotlightMovie,
                    onClick = { onSelectTitle(AppleTVCatalog.spotlightMovie) }
                )
            }

            // 6. For You with Subtitle
            item(key = "for_you") {
                Spacer(Modifier.height(28.dp))
                ShelfHeader(
                    title = "For You",
                    subtitle = "Explore movies and shows we think you will love."
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(AppleTVCatalog.forYou, key = { "fy_${it.id}" }) { item ->
                        PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                    }
                }
            }

            // 7. Mood Boosters
            item(key = "mood_boosters") {
                Spacer(Modifier.height(26.dp))
                ShelfHeader(title = "Mood Boosters")
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(AppleTVCatalog.moodBoosters, key = { "mb_${it.id}" }) { item ->
                        PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                    }
                }
            }
        }

        AppleTVHomeTopBar(
            title = "Apple TV",
            isCollapsed = isTopBarCollapsed,
            showMute = true,
            isMuted = appState.heroMuted,
            onToggleMute = { appState.heroMuted = !appState.heroMuted },
            onOpenSettings = onOpenSettings,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
