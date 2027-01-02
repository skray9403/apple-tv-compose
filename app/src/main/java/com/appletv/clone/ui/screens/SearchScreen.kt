package com.appletv.clone.ui.screens

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.appletv.clone.R
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.CinemetaRepository
import com.appletv.clone.data.TmdbRepository
import kotlinx.coroutines.delay
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.motion.zoomSourceCard
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    appState: AppleTVAppState,
    onSelectTitle: (MediaTitle) -> Unit,
    onOpenCategory: (String, MediaTitle, List<MediaTitle>) -> Unit = { _, _, _ -> },
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var query by rememberSaveable { mutableStateOf("") }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    val active = isSearchActive || query.isNotEmpty()

    val searchBackProgress = remember { Animatable(0f) }
    var searchBackEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    var remoteResults by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    LaunchedEffect(query, appState.effectiveTmdbKey) {
        val key = appState.effectiveTmdbKey
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            remoteResults = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        val hits = if (key.isNotBlank()) {
            TmdbRepository.searchMulti(key, trimmed).getOrNull()
        } else null
        remoteResults = hits?.takeIf { it.isNotEmpty() }
            ?: CinemetaRepository.searchMulti(trimmed).getOrDefault(emptyList())
    }

    val catalogPool = remember(
        appState.localLibraryTitles,
        appState.driveLibraryTitles,
        appState.stremioCatalogShelves,
        appState.letterboxdImportedTitles,
        appState.traktWatchlistTitles
    ) {
        (appState.localLibraryTitles +
            appState.driveLibraryTitles +
            appState.stremioCatalogShelves.flatMap { it.second } +
            appState.letterboxdImportedTitles +
            appState.traktWatchlistTitles)
            .distinctBy { it.id }
    }

    val filtered = remember(query, remoteResults, catalogPool) {
        if (query.isBlank()) catalogPool
        else {
            val local = catalogPool.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.genre.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true)
            }
            (remoteResults + local).distinctBy { it.title.lowercase() + "_" + it.year }
        }
    }

    // Intercept predictive back while Search Active is open so it smoothly shrinks/slides
    // back to Search Landing instead of triggering system back-to-launcher.
    PredictiveBackHandler(enabled = active) { backEvents ->
        try {
            backEvents.collect { event ->
                searchBackEdge = event.swipeEdge
                searchBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            scope.launch {
                searchBackProgress.animateTo(1f, tween(150))
                query = ""
                isSearchActive = false
                searchBackProgress.snapTo(0f)
            }
        } catch (_: CancellationException) {
            scope.launch {
                searchBackProgress.animateTo(0f, AppleTVMotion.zoomSpring())
            }
        }
    }

    val shiftMaxPx = with(density) { 26.dp.toPx() }
    val dropMaxPx = with(density) { 12.dp.toPx() }
    val cornerMaxPx = with(density) { 24.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Layer 0: Search Landing (always underneath so predictive back reveals it cleanly)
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
                    text = "Search",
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 8.dp)
                    .height(52.dp)
                    .clip(AppleTVRadii.SearchBar)
                    .background(colors.searchBarBg)
                    .clickable {
                        scope.launch { searchBackProgress.snapTo(0f) }
                        isSearchActive = true
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(painterResource(R.drawable.ic_sf_search), contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(20.dp))
                Text("Shows, Movies and More", color = colors.secondaryText, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(8.dp))
            if (catalogPool.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Search your local library, Google Drive, Stremio plugins, or any movie & TV show.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize().imePadding().navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        start = AppleTVDimensions.ScreenHorizontalPadding,
                        end = AppleTVDimensions.ScreenHorizontalPadding,
                        bottom = 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap),
                    verticalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(catalogPool, key = { "grid_${it.id}" }) { item ->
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

        // Layer 1: Active Search Overlay (moves/scales smoothly with Predictive Back gesture)
        if (active) {
            val backDiscColor = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFEBEBF0)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
            ) {
                // Apple TV minimalist Search header morph: full-bleed bg stays solid while only the
                // search bar subtly scales & insets toward Search Landing's rounded search pill.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .graphicsLayer {
                            val p = searchBackProgress.value.coerceIn(0f, 1f)
                            val s = lerp(1f, 0.95f, p)
                            val sign = if (searchBackEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                            scaleX = s
                            scaleY = s
                            translationX = sign * p * (shiftMaxPx * 0.62f)
                            translationY = p * (dropMaxPx * 0.65f)
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(
                                role = Role.Button,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                query = ""
                                isSearchActive = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(backDiscColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_sf_arrow_back),
                                contentDescription = "Back",
                                tint = colors.primaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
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
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(
                                    role = Role.Button,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { query = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_sf_xmark),
                                contentDescription = "Clear",
                                tint = colors.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(colors.divider)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .navigationBarsPadding()
                        .graphicsLayer {
                            val p = searchBackProgress.value.coerceIn(0f, 1f)
                            alpha = lerp(1f, 0.72f, p)
                        },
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
}
