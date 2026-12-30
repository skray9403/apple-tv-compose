package com.appletv.clone.ui.screens

import com.appletv.clone.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.motion.zoomSourceCard
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily

@Composable
fun SearchScreen(
    onSelectTitle: (MediaTitle) -> Unit,
    onOpenCategory: (String, MediaTitle, List<MediaTitle>) -> Unit = { _, _, _ -> },
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(query) {
        if (query.isBlank()) AppleTVCatalog.allTitles
        else AppleTVCatalog.allTitles.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.genre.contains(query, ignoreCase = true) ||
                it.category.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        if (!isSearchActive && query.isEmpty()) {
            // Default Search Header + Rounded Search Bar + 3-Col 2:3 Poster Grid
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Search",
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 8.dp)
                    .height(52.dp)
                    .clip(AppleTVRadii.SearchBar)
                    .background(colors.searchBarBg)
                    .clickable { isSearchActive = true }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(painterResource(R.drawable.ic_sf_search), contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(20.dp))
                Text("Shows, Movies and More", color = colors.secondaryText, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = AppleTVDimensions.ScreenHorizontalPadding,
                    end = AppleTVDimensions.ScreenHorizontalPadding,
                    bottom = 24.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap),
                verticalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
            ) {
                item(key = "cat_apple_tv") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .zoomSourceCard(
                                key = "cat:Apple TV",
                                cornerRadius = 12.dp,
                                artPrimary = Color(0xFF141416),
                                artSecondary = Color(0xFF0A0A0C),
                                artHighlight = Color(0xFF2C2C2E)
                            )
                            .applePressScale()
                            .clip(AppleTVRadii.PrimaryCard)
                            .background(Color(0xFF141416))
                            .clickable { onOpenCategory("Apple TV", AppleTVCatalog.allTitles[10], AppleTVCatalog.continueWatching) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Apple TV", color = Color.White, fontFamily = SFProRoundedFamily, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                }
                item(key = "cat_mls") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .zoomSourceCard(
                                key = "cat:MLS",
                                cornerRadius = 12.dp,
                                artPrimary = Color(0xFF0A2E5C),
                                artSecondary = Color(0xFF041428),
                                artHighlight = Color(0xFF1C5FA8)
                            )
                            .applePressScale()
                            .clip(AppleTVRadii.PrimaryCard)
                            .background(Color(0xFF0A2E5C))
                            .clickable { onOpenCategory("MLS", AppleTVCatalog.allTitles[1], AppleTVCatalog.allTitles.take(4)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("MLS", color = Color.White, fontFamily = SFProRoundedFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    }
                }
                items(AppleTVCatalog.allTitles, key = { "grid_${it.id}" }) { item ->
                    PosterCarouselCard(
                        item = item,
                        onClick = { onSelectTitle(item) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                    )
                }
            }
        } else {
            // Active Search Bar (56dp full-width + hairline divider + Top Results 48x72dp rows)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sf_arrow_back),
                    contentDescription = "Back",
                    tint = colors.primaryText,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable {
                            query = ""
                            isSearchActive = false
                        }
                        .padding(7.dp)
                )
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Shows, Movies and More", color = colors.tertiaryText, style = MaterialTheme.typography.bodyMedium)
                    }
                    val searchFocusRequester = remember { FocusRequester() }
                    LaunchedEffect(isSearchActive) {
                        if (isSearchActive) {
                            runCatching { searchFocusRequester.requestFocus() }
                        }
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText, fontSize = 16.sp),
                        cursorBrush = SolidColor(colors.accentBlue),
                        modifier = Modifier.fillMaxWidth().focusRequester(searchFocusRequester)
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sf_xmark),
                        contentDescription = "Clear",
                        tint = colors.secondaryText,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable { query = "" }
                            .padding(6.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(colors.divider)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                if (query.isNotBlank()) {
                    item(key = "autocomplete_row") {
                        val suggestion = filtered.firstOrNull()?.title?.lowercase() ?: query
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { query = suggestion }
                                .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(painterResource(R.drawable.ic_sf_search), contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                            Text(suggestion, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                item(key = "top_results_header") {
                    Text(
                        text = "Top Results",
                        color = colors.primaryText,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 10.dp)
                    )
                }
                items(filtered, key = { "res_${it.id}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTitle(item) }
                            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(72.dp)
                                .clip(AppleTVRadii.MiniPoster)
                        ) {
                            CinematicArtworkCanvas(
                                primary = item.artPrimary,
                                secondary = item.artSecondary,
                                highlight = item.artHighlight,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text("${item.category} · ${item.genre}", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_sf_more_vert),
                            contentDescription = "More",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
