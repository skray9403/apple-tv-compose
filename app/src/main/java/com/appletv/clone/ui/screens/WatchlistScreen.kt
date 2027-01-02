package com.appletv.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.R
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily

private enum class WatchlistFilter(val label: String) {
    ALL("All"),
    SAVED("Saved"),
    LETTERBOXD("Letterboxd"),
    TRAKT("Trakt")
}

private fun MediaTitle.canonicalDedupeKey(): String {
    tmdbId?.let { return "tmdb:${tmdbMediaType ?: "m"}:$it" }
    imdbId?.takeIf { it.isNotBlank() }?.let { return "imdb:$it" }
    return "title:${title.lowercase().trim()}|$year"
}

@Composable
fun WatchlistScreen(
    appState: AppleTVAppState,
    onSelectTitle: (MediaTitle) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    var activeFilter by remember { mutableStateOf(WatchlistFilter.ALL) }

    val savedItems by remember {
        derivedStateOf {
            val allKnown = (
                appState.localLibraryTitles +
                    appState.driveLibraryTitles +
                    appState.tmdbHeroTitles +
                    appState.tmdbTrendingTitles +
                    appState.tmdbNewReleases +
                    appState.letterboxdDiaryTitles +
                    appState.stremioCatalogShelves.flatMap { it.second } +
                    emptyList()
                ).distinctBy { it.id }
            allKnown.filter { appState.isInWatchlist(it.id) }
        }
    }

    val displayedItems by remember {
        derivedStateOf {
            val raw = when (activeFilter) {
                WatchlistFilter.ALL -> savedItems + appState.letterboxdImportedTitles + appState.traktWatchlistTitles
                WatchlistFilter.SAVED -> savedItems
                WatchlistFilter.LETTERBOXD -> appState.letterboxdImportedTitles
                WatchlistFilter.TRAKT -> appState.traktWatchlistTitles
            }
            raw.distinctBy { it.canonicalDedupeKey() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Watchlist",
                color = colors.primaryText,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp)
            )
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
                    Text("SK", color = Color.White, fontFamily = SFProRoundedFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Source Filter Pills: All · Saved · Letterboxd · Trakt
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(WatchlistFilter.entries) { filter ->
                val count = when (filter) {
                    WatchlistFilter.ALL -> (savedItems + appState.letterboxdImportedTitles + appState.traktWatchlistTitles)
                        .distinctBy { it.canonicalDedupeKey() }.size
                    WatchlistFilter.SAVED -> savedItems.size
                    WatchlistFilter.LETTERBOXD -> appState.letterboxdImportedTitles.size
                    WatchlistFilter.TRAKT -> appState.traktWatchlistTitles.size
                }
                val selected = activeFilter == filter
                Box(
                    modifier = Modifier
                        .clip(AppleTVRadii.Pill)
                        .background(if (selected) colors.primaryText else colors.groupedCardBg)
                        .clickable { activeFilter = filter }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (count > 0) "${filter.label} ($count)" else filter.label,
                        color = if (selected) colors.background else colors.primaryText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        if (displayedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sf_plus),
                        contentDescription = null,
                        tint = colors.tertiaryText,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = when (activeFilter) {
                            WatchlistFilter.LETTERBOXD -> "No Letterboxd Export Imported"
                            WatchlistFilter.TRAKT -> "Trakt.tv Not Synced"
                            else -> "Your Watchlist is Empty"
                        },
                        color = colors.primaryText,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = when (activeFilter) {
                            WatchlistFilter.LETTERBOXD -> "Open Settings → Plugin Hub to import your Letterboxd watchlist.csv or full .zip export."
                            WatchlistFilter.TRAKT -> "Open Settings → Plugin Hub to pair Trakt.tv via Device Code and sync your Watchlist."
                            else -> "Tap + on any movie or TV show, or import from Letterboxd / Trakt in Settings → Plugin Hub."
                        },
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = AppleTVDimensions.ScreenHorizontalPadding,
                    end = AppleTVDimensions.ScreenHorizontalPadding,
                    top = 8.dp,
                    bottom = 28.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap),
                verticalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
            ) {
                items(displayedItems, key = { "wl_${activeFilter.name}_${it.canonicalDedupeKey()}" }) { item ->
                    PosterCarouselCard(
                        item = item,
                        onClick = { onSelectTitle(item) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                    )
                }
            }
        }
    }
}
