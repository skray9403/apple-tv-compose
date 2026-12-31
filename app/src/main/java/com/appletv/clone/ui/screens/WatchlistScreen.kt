package com.appletv.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily

@Composable
fun WatchlistScreen(
    appState: AppleTVAppState,
    onSelectTitle: (MediaTitle) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current

    val allKnown = remember(
        appState.localLibraryTitles,
        appState.driveLibraryTitles,
        appState.tmdbHeroTitles,
        appState.tmdbTrendingTitles,
        appState.tmdbNewReleases,
        appState.letterboxdDiaryTitles
    ) {
        (appState.localLibraryTitles +
            appState.driveLibraryTitles +
            appState.tmdbHeroTitles +
            appState.tmdbTrendingTitles +
            appState.tmdbNewReleases +
            appState.letterboxdDiaryTitles +
            AppleTVCatalog.allTitles).distinctBy { it.id }
    }

    val savedItems = remember(appState.watchlistIds.toList(), allKnown) {
        allKnown.filter { appState.isInWatchlist(it.id) }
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
                    .size(32.dp)
                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                    .clip(CircleShape)
                    .background(Color(0xFF8E8E93))
                    .clickable { onOpenSettings() },
                contentAlignment = Alignment.Center
            ) {
                Text("SK", color = Color.White, fontFamily = SFProRoundedFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        if (savedItems.isEmpty()) {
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
                        text = "Your Watchlist is Empty",
                        color = colors.primaryText,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Tap + on any movie or TV show from Home, Library, or Search to keep track of what you want to watch next.",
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
                items(savedItems, key = { "wl_${it.id}" }) { item ->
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
