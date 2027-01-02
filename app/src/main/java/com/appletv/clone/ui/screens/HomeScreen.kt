package com.appletv.clone.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import com.appletv.clone.ui.theme.AmbientColorExtractor
import com.appletv.clone.ui.components.HeroPreviewOverlay
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.appletv.clone.R
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.CollectionGrouper
import com.appletv.clone.data.MediaCollection
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.NavTab
import com.appletv.clone.data.SettingsRoute
import com.appletv.clone.ui.components.AppleTVHomeTopBar
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.components.ContinueWatchingCard
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.components.ShelfHeader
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
    onOpenSeeAll: (String, List<MediaTitle>, Boolean) -> Unit = { _, _, _ -> },
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val listState = rememberLazyListState()
    val isTopBarCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 420
        }
    }

    // 100% real user-driven Hero: Local Phone -> Google Drive -> TMDB -> Trakt -> Stremio (zero hardcoded Apple TV+ boilerplate)
    val heroItems = remember(
        appState.localLibraryTitles,
        appState.driveLibraryTitles,
        appState.traktWatchlistTitles,
        appState.stremioCatalogShelves
    ) {
        (
            appState.localLibraryTitles.take(4) +
                appState.driveLibraryTitles.take(4) +
                appState.mediaServerShelves.flatMap { it.second }.take(4) +
                appState.traktWatchlistTitles.take(3) +
                appState.stremioCatalogShelves.flatMap { it.second }.take(3)
            ).distinctBy { it.id }.take(6)
    }
    val homeContext = LocalContext.current
    val homeReducedMotion = remember(homeContext) { AppleTVMotion.isReducedMotionEnabled(homeContext) }
    var activeHeroPreviewPlaying by remember { mutableStateOf(false) }
    val heroVisibleOnScreen by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 140
        }
    }
    val continueItems = appState.dynamicContinueWatchingTitles()
    val collections = remember(appState.localLibraryTitles, appState.driveLibraryTitles) {
        CollectionGrouper.groupCollections(
            (appState.localLibraryTitles + appState.driveLibraryTitles).distinctBy { it.id }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            item(key = "hero_section") {
                if (heroItems.isNotEmpty()) {
                    val pagerState = rememberPagerState(pageCount = { heroItems.size })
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
                            val enrichedHero = appState.enrichedDetails[hero.id] ?: hero
                            val heroTrailerKey = remember(enrichedHero.id, enrichedHero.trailers.size) {
                                enrichedHero.trailers.firstOrNull { !it.youtubeKey.isNullOrBlank() }?.youtubeKey
                            }
                            var heroAmbient by remember(hero.id) { mutableStateOf(Color.Black) }
                            LaunchedEffect(hero.id, hero.backdropUrl, hero.posterUrl) {
                                heroAmbient = AmbientColorExtractor.extractAmbientColor(
                                    context = homeContext,
                                    imageUrl = hero.backdropUrl ?: hero.posterUrl,
                                    fallback = Color.Black
                                )
                            }
                            val animatedHeroAmbient by animateColorAsState(
                                targetValue = heroAmbient,
                                animationSpec = tween(durationMillis = if (homeReducedMotion) 0 else 420),
                                label = "home_hero_ambient"
                            )
                            val isThisHeroFocused = pagerState.currentPage == page &&
                                !pagerState.isScrollInProgress &&
                                heroVisibleOnScreen &&
                                appState.activeOverlay == null
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { onSelectTitle(hero) }
                            ) {
                                CinematicArtworkCanvas(
                                    primary = hero.artPrimary,
                                    secondary = hero.artSecondary,
                                    highlight = hero.artHighlight,
                                    modifier = Modifier.fillMaxSize(),
                                    imageUrl = hero.posterUrl ?: hero.backdropUrl
                                )
                                if (!heroTrailerKey.isNullOrBlank()) {
                                    HeroPreviewOverlay(
                                        youtubeKey = heroTrailerKey,
                                        isActive = isThisHeroFocused,
                                        isMuted = appState.heroMuted,
                                        onPreviewPlayingChanged = { playing ->
                                            if (pagerState.currentPage == page) {
                                                activeHeroPreviewPlaying = playing
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AppleTVMotion.heroScrimBrush(animatedHeroAmbient))
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp)
                                        .padding(bottom = 42.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val badgeText = hero.eyebrow ?: when (hero.sourceType) {
                                        "LOCAL" -> "ON THIS PHONE"
                                        "DRIVE" -> "GOOGLE DRIVE"
                                        "TRAKT" -> "TRAKT WATCHLIST"
                                        "STREMIO" -> "PLUGIN"
                                        else -> null
                                    }
                                    if (!badgeText.isNullOrBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(AppleTVRadii.Pill)
                                                .background(Color.Black.copy(alpha = 0.52f))
                                                .border(0.8.dp, Color.White.copy(alpha = 0.28f), AppleTVRadii.Pill)
                                                .padding(horizontal = 13.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = badgeText,
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                    }
                                    if (!hero.logoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = hero.logoUrl,
                                            contentDescription = hero.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .widthIn(max = 260.dp)
                                                .heightIn(max = 84.dp)
                                        )
                                    } else {
                                        Text(
                                            text = hero.title,
                                            color = Color.White,
                                            fontFamily = SFProFamily,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 36.sp,
                                            lineHeight = 38.sp,
                                            textAlign = TextAlign.Center,
                                            letterSpacing = (-1.0).sp
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "${hero.category} · ${hero.genre} · ${hero.rating}",
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = MaterialTheme.typography.labelMedium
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
                                                .clickable { onPlayTitle(hero) }
                                                .padding(horizontal = 28.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_sf_play_fill),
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
                                                painter = painterResource(if (inWatchlist) R.drawable.ic_sf_checkmark else R.drawable.ic_sf_plus),
                                                contentDescription = "Watchlist",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (heroItems.size > 1) {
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
                                        targetValue = if (selected) 24.dp else 6.dp,
                                        animationSpec = AppleTVMotion.snappyTapSpring(),
                                        label = "hero_dot"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(dotWidth)
                                            .height(5.dp)
                                            .clip(AppleTVRadii.Pill)
                                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.36f))
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Clean Personal Media Hub Empty-State Hero (zero fake Apple TV+ boilerplate)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(440.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF141824), Color(0xFF0A0C12), colors.background)
                                )
                            )
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Your Media Hub",
                                color = Color.White,
                                fontFamily = SFProFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Scan videos on your phone or connect Google Drive, TMDB, Letterboxd, Trakt, and Stremio plugins in Plugin Hub.",
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .height(46.dp)
                                        .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                        .clip(AppleTVRadii.Pill)
                                        .background(Color.White)
                                        .clickable { appState.activeTab = NavTab.LIBRARY }
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Open Library",
                                        color = Color.Black,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .height(46.dp)
                                        .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                        .clip(AppleTVRadii.Pill)
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .clickable {
                                            appState.openSettings()
                                            appState.settingsRoute = SettingsRoute.DATA_SOURCES
                                        }
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Plugin Hub",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (continueItems.isNotEmpty()) {
                item(key = "continue_watching") {
                    Spacer(Modifier.height(22.dp))
                    ShelfHeader(title = "Continue Watching", onClick = { onOpenSeeAll("Continue Watching", continueItems, true) })
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(continueItems, key = { "cw_${it.id}" }) { item ->
                            ContinueWatchingCard(item = item, onClick = { onSelectTitle(item) })
                        }
                    }
                }
            }

            if (appState.localLibraryTitles.isNotEmpty()) {
                item(key = "local_shelf") {
                    Spacer(Modifier.height(24.dp))
                    ShelfHeader(title = "On This Phone", onClick = { onOpenSeeAll("On This Phone", appState.localLibraryTitles, false) })
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(appState.localLibraryTitles, key = { "loc_${it.id}" }) { item ->
                            PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                        }
                    }
                }
            }

            if (appState.driveLibraryTitles.isNotEmpty()) {
                item(key = "drive_shelf") {
                    Spacer(Modifier.height(24.dp))
                    ShelfHeader(title = "Google Drive", onClick = { onOpenSeeAll("Google Drive", appState.driveLibraryTitles, false) })
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(appState.driveLibraryTitles, key = { "drv_${it.id}" }) { item ->
                            PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                        }
                    }
                }
            }

            appState.mediaServerShelves.forEachIndexed { mIdx, (srvName, srvItems) ->
                if (srvItems.isNotEmpty()) {
                    item(key = "media_server_shelf_${mIdx}_$srvName") {
                        Spacer(Modifier.height(24.dp))
                        ShelfHeader(title = srvName, onClick = { onOpenSeeAll(srvName, srvItems, false) })
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                        ) {
                            items(srvItems, key = { "srv_${mIdx}_${it.id}" }) { item ->
                                PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                            }
                        }
                    }
                }
            }

            if (collections.isNotEmpty()) {
                item(key = "collections_shelf") {
                    Spacer(Modifier.height(24.dp))
                    ShelfHeader(title = "Collections")
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(collections, key = { it.id }) { col ->
                            CollectionShelfCard(
                                collection = col,
                                onClick = { onOpenSeeAll(col.name, col.items, false) }
                            )
                        }
                    }
                }
            }

            if (appState.traktWatchlistTitles.isNotEmpty()) {
                item(key = "trakt_shelf") {
                    Spacer(Modifier.height(24.dp))
                    ShelfHeader(title = "Trakt.tv Watchlist", onClick = { onOpenSeeAll("Trakt.tv Watchlist", appState.traktWatchlistTitles, false) })
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(appState.traktWatchlistTitles, key = { "trakt_${it.id}" }) { item ->
                            PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                        }
                    }
                }
            }

            if (appState.letterboxdDiaryTitles.isNotEmpty()) {
                item(key = "letterboxd_shelf") {
                    val lbHeading = "Letterboxd Diary · @${appState.letterboxdUsername}"
                    Spacer(Modifier.height(24.dp))
                    ShelfHeader(title = lbHeading, onClick = { onOpenSeeAll(lbHeading, appState.letterboxdDiaryTitles, false) })
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(appState.letterboxdDiaryTitles, key = { "lb_${it.id}" }) { item ->
                            PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                        }
                    }
                }
            }

            appState.stremioCatalogShelves.forEachIndexed { sIdx, (shelfName, shelfItems) ->
                if (shelfItems.isNotEmpty()) {
                    item(key = "stremio_shelf_$sIdx") {
                        Spacer(Modifier.height(24.dp))
                        ShelfHeader(title = shelfName, onClick = { onOpenSeeAll(shelfName, shelfItems, false) })
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                        ) {
                            items(shelfItems, key = { "stremio_${sIdx}_${it.id}" }) { item ->
                                PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                            }
                        }
                    }
                }
            }

        }

        AppleTVHomeTopBar(
            title = "Home",
            isCollapsed = isTopBarCollapsed,
            showMute = activeHeroPreviewPlaying && heroVisibleOnScreen,
            isMuted = appState.heroMuted,
            onToggleMute = { appState.heroMuted = !appState.heroMuted },
            onCast = { appState.showCastSheet = true },
            onOpenSettings = onOpenSettings
        )
    }
}

@Composable
fun CollectionShelfCard(
    collection: MediaCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lead = collection.items.first()
    Box(
        modifier = modifier
            .width(AppleTVDimensions.Shelf16x9Width)
            .height(132.dp)
            .applePressScale()
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = lead.artPrimary,
            secondary = lead.artSecondary,
            highlight = lead.artHighlight,
            modifier = Modifier.fillMaxSize(),
            imageUrl = collection.backdropUrl ?: collection.posterUrl
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.38f),
                        1.0f to Color.Black.copy(alpha = 0.90f)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(AppleTVRadii.Pill)
                .background(Color.Black.copy(alpha = 0.62f))
                .border(0.75.dp, Color.White.copy(alpha = 0.22f), AppleTVRadii.Pill)
                .padding(horizontal = 9.dp, vertical = 3.dp)
        ) {
            Text(
                text = "${collection.items.size} Titles",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = collection.name,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Text(
                text = collection.items.joinToString(" · ") { it.year.takeIf { y -> y > 1900 }?.toString() ?: "" }
                    .trim(' ', '·'),
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}
