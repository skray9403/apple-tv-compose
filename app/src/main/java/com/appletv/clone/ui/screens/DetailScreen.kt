package com.appletv.clone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.appletv.clone.data.CriticQuote
import com.appletv.clone.data.RatingsRepository
import com.appletv.clone.data.TitleRatingsBundle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.LaunchedEffect
import com.appletv.clone.ui.theme.AmbientColorExtractor
import com.appletv.clone.ui.components.HeroPreviewOverlay
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.R
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.CastMember
import com.appletv.clone.data.EpisodeItem
import com.appletv.clone.data.ExtraClip
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.OfflineDownloadStatus
import com.appletv.clone.data.StremioAddonRepository
import com.appletv.clone.data.StremioStreamItem
import com.appletv.clone.data.CinemetaRepository
import com.appletv.clone.data.TmdbRepository
import com.appletv.clone.ui.components.AppleTvCircleBadge
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import android.widget.Toast
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import com.appletv.clone.player.TrailerStreamResolver
import kotlinx.coroutines.launch
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.components.ShelfHeader
import com.appletv.clone.ui.components.SubPageTopBar
import com.appletv.clone.ui.components.TechBadgeRow
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily
import com.appletv.clone.ui.theme.SFProFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    title: MediaTitle,
    appState: AppleTVAppState,
    onBack: () -> Unit,
    onSelectRelated: (MediaTitle) -> Unit,
    onPlayEpisode: (MediaTitle, EpisodeItem?) -> Unit,
    onOpenEpisodeDetail: (MediaTitle, EpisodeItem) -> Unit = { _, _ -> },
    onOpenTrailers: (String, MediaTitle, List<ExtraClip>) -> Unit = { _, _, _ -> },
    onOpenCastCrew: (MediaTitle) -> Unit = {},
    onOpenPerson: (CastMember) -> Unit = {},
    onOpenRelatedAll: (List<MediaTitle>) -> Unit = {},
    hideInlineTopBar: Boolean = false,
    onTopBarScrollFractionChanged: (Float) -> Unit = {}
) {
    val colors = LocalAppleTVColors.current
    val listState = rememberLazyListState()
    // Continuous 0f..1f scroll-driven top bar reveal matching live Ted Lasso 3-frame scroll sequence
    val topBarScrollFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 420f).coerceIn(0f, 1f)
        }
    }
    androidx.compose.runtime.LaunchedEffect(topBarScrollFraction) {
        onTopBarScrollFractionChanged(topBarScrollFraction)
    }

    androidx.compose.runtime.LaunchedEffect(title.id, appState.effectiveTmdbKey) {
        val key = appState.effectiveTmdbKey
        if (!appState.enrichedDetails.containsKey(title.id)) {
            var enriched: MediaTitle? = null
            if (title.tmdbId != null && key.isNotBlank()) {
                enriched = TmdbRepository.fetchTitleDetails(key, title).getOrNull()
            }
            if (enriched == null || (enriched.castAndCrew.isEmpty() && enriched.posterUrl.isNullOrBlank())) {
                enriched = CinemetaRepository.fetchTitleDetails(enriched ?: title).getOrNull() ?: enriched
            }
            if (enriched != null) {
                if (key.isNotBlank() && enriched.castAndCrew.any { it.profileUrl.isNullOrBlank() }) {
                    val patchedCast = TmdbRepository.resolveMissingCastHeadshots(key, enriched.castAndCrew)
                    enriched = enriched.copy(castAndCrew = patchedCast)
                }
                appState.enrichedDetails[title.id] = enriched
            }
        }
    }
    val resolvedTitle = appState.enrichedDetails[title.id] ?: title
    var activeCriticQuote by remember { mutableStateOf<CriticQuote?>(null) }
    val trailerScope = rememberCoroutineScope()
    val detailContext = androidx.compose.ui.platform.LocalContext.current
    var resolvingClipId by remember { mutableStateOf<String?>(null) }
    fun launchNativeTrailer(clip: ExtraClip) {
        val ytKey = clip.youtubeKey?.takeIf { it.isNotBlank() }
        if (ytKey == null) {
            onPlayEpisode(title, null)
            return
        }
        if (resolvingClipId != null) return
        resolvingClipId = clip.id
        trailerScope.launch {
            TrailerStreamResolver.resolve(ytKey)
                .onSuccess { stream ->
                    val trailerTitle = TrailerStreamResolver.buildTrailerMediaTitle(resolvedTitle, clip, stream)
                    onPlayEpisode(trailerTitle, null)
                }
                .onFailure { err ->
                    Toast.makeText(
                        detailContext,
                        "Unable to play trailer: ${err.message ?: "stream unavailable"}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            resolvingClipId = null
        }
    }
    val ratingsBundle = appState.titleRatingsCache[resolvedTitle.id]

    androidx.compose.runtime.LaunchedEffect(
        resolvedTitle.id,
        resolvedTitle.imdbId,
        resolvedTitle.rating,
        appState.omdbApiKey,
        appState.mdblistApiKey,
        appState.effectiveTmdbKey
    ) {
        if (!appState.titleRatingsCache.containsKey(resolvedTitle.id)) {
            val fetched = RatingsRepository.fetchRatings(
                title = resolvedTitle,
                omdbApiKey = appState.omdbApiKey,
                mdblistApiKey = appState.mdblistApiKey,
                tmdbApiKey = appState.effectiveTmdbKey
            )
            appState.titleRatingsCache[resolvedTitle.id] = fetched
        }
    }

    var selectedSeason by remember(resolvedTitle.id) { mutableIntStateOf(1) }
    var showSeasonMenu by remember { mutableStateOf(false) }
    var showMoreSynopsisSheet by remember { mutableStateOf(false) }
    var activeEpisodeForSheet by remember { mutableStateOf<EpisodeItem?>(null) }
    var pluginStreams by remember(resolvedTitle.id, selectedSeason) { mutableStateOf<List<StremioStreamItem>>(emptyList()) }
    var loadingPluginStreams by remember(resolvedTitle.id, selectedSeason) { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(resolvedTitle.id, resolvedTitle.imdbId, selectedSeason, appState.stremioAddons) {
        if (appState.stremioAddons.isEmpty()) {
            pluginStreams = emptyList()
            return@LaunchedEffect
        }
        loadingPluginStreams = true
        pluginStreams = StremioAddonRepository.fetchStreamsForTitle(
            addons = appState.stremioAddons,
            title = resolvedTitle,
            season = selectedSeason,
            episode = 1
        )
        loadingPluginStreams = false
    }

    val seasonEpisodes = remember(resolvedTitle.id, resolvedTitle.episodes.size, selectedSeason) {
        resolvedTitle.episodes.filter { it.seasonNumber == selectedSeason }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inWatchlist = appState.isInWatchlist(title.id)
    val isWatched = appState.isTitleWatched(title.id)
    val liveProgress = appState.getSavedProgress(title.id, seasonEpisodes.firstOrNull()?.id)
    val displayResumeProgress = if (liveProgress != null && !liveProgress.completed && liveProgress.positionMs > 10_000L && liveProgress.progressFraction < 0.92f) {
        liveProgress.progressFraction
    } else title.resumeProgress
    val displayResumeRemaining = if (liveProgress != null && !liveProgress.completed && liveProgress.positionMs > 10_000L && liveProgress.progressFraction < 0.92f) {
        liveProgress.remainingLabel
    } else title.resumeRemaining

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "detail_hero") {
                val detailReducedMotion = remember(detailContext) { AppleTVMotion.isReducedMotionEnabled(detailContext) }
                var ambientHeroTint by remember(resolvedTitle.id) { mutableStateOf(title.heroTint) }
                LaunchedEffect(resolvedTitle.id, resolvedTitle.backdropUrl, resolvedTitle.posterUrl) {
                    ambientHeroTint = AmbientColorExtractor.extractAmbientColor(
                        context = detailContext,
                        imageUrl = resolvedTitle.backdropUrl ?: resolvedTitle.posterUrl,
                        fallback = title.heroTint
                    )
                }
                val animatedHeroTint by animateColorAsState(
                    targetValue = ambientHeroTint,
                    animationSpec = tween(durationMillis = if (detailReducedMotion) 0 else 450),
                    label = "detail_hero_ambient"
                )
                val leadTrailerKey = remember(resolvedTitle.trailers.size, resolvedTitle.id) {
                    resolvedTitle.trailers.firstOrNull { !it.youtubeKey.isNullOrBlank() }?.youtubeKey
                }
                val detailHeroVisible by remember {
                    derivedStateOf {
                        listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 160
                    }
                }
                var detailPreviewPlaying by remember { mutableStateOf(false) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(645.dp)
                ) {
                    CinematicArtworkCanvas(
                        primary = resolvedTitle.artPrimary,
                        secondary = resolvedTitle.artSecondary,
                        highlight = resolvedTitle.artHighlight,
                        modifier = Modifier.fillMaxSize(),
                        imageUrl = resolvedTitle.posterUrl ?: resolvedTitle.backdropUrl
                    )
                    if (!leadTrailerKey.isNullOrBlank()) {
                        HeroPreviewOverlay(
                            youtubeKey = leadTrailerKey,
                            isActive = detailHeroVisible && appState.activeOverlay == null,
                            isMuted = appState.heroMuted,
                            onPreviewPlayingChanged = { detailPreviewPlaying = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AppleTVMotion.heroScrimBrush(animatedHeroTint))
                    )
                    if (detailPreviewPlaying) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(top = 60.dp, end = 12.dp)
                                .minimumInteractiveComponentSize()
                                .clickable(
                                    role = Role.Button,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { appState.heroMuted = !appState.heroMuted },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.56f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (appState.heroMuted) R.drawable.ic_sf_speaker_muted else R.drawable.ic_sf_speaker_high
                                    ),
                                    contentDescription = if (appState.heroMuted) "Unmute Preview" else "Mute Preview",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)
                            .padding(bottom = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!title.eyebrow.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color.Black.copy(alpha = 0.52f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.28f), AppleTVRadii.Pill)
                                    .padding(horizontal = 13.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = title.eyebrow,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        if (!resolvedTitle.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = resolvedTitle.logoUrl,
                                contentDescription = resolvedTitle.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .widthIn(max = 260.dp)
                                    .heightIn(max = 84.dp)
                            )
                        } else {
                            Text(
                                text = resolvedTitle.title,
                                color = Color.White,
                                fontFamily = SFProFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 36.sp,
                                lineHeight = 38.sp,
                                textAlign = TextAlign.Center,
                                letterSpacing = (-1.0).sp
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = "${title.category} · ${resolvedTitle.genre}",
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        val heroPlayEpisode = seasonEpisodes.firstOrNull()
                        val hasPlayableHeroSource = remember(resolvedTitle.id, resolvedTitle.localUri, heroPlayEpisode?.id, heroPlayEpisode?.localUri, appState.offlineDownloads.size) {
                            appState.resolveOfflineLocalUri(resolvedTitle.id, heroPlayEpisode?.id) != null ||
                                !heroPlayEpisode?.localUri.isNullOrBlank() ||
                                !resolvedTitle.localUri.isNullOrBlank()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val playBg = if (hasPlayableHeroSource) Color.White else Color.White.copy(alpha = 0.22f)
                            val playFg = if (hasPlayableHeroSource) Color.Black else Color.White.copy(alpha = 0.45f)
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .then(if (hasPlayableHeroSource) Modifier.applePressScale(AppleTVMotion.PILL_PRESS_SCALE) else Modifier)
                                    .clip(AppleTVRadii.Pill)
                                    .background(playBg)
                                    .clickable(enabled = hasPlayableHeroSource, role = Role.Button) {
                                        onPlayEpisode(title, heroPlayEpisode)
                                    }
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_sf_play_fill),
                                    contentDescription = if (hasPlayableHeroSource) "Play" else "Not Available to Play",
                                    tint = playFg,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (hasPlayableHeroSource && displayResumeProgress > 0f && displayResumeRemaining != null) {
                                    Box(
                                        modifier = Modifier
                                            .width(54.dp)
                                            .height(6.dp)
                                            .clip(AppleTVRadii.Pill)
                                            .background(Color(0xFFE0E0E5))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(displayResumeProgress)
                                                .height(6.dp)
                                                .clip(AppleTVRadii.Pill)
                                                .background(Color.Black)
                                        )
                                    }
                                    Text(
                                        text = displayResumeRemaining,
                                        color = playFg,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                } else {
                                    Text(
                                        text = title.resumeLabel,
                                        color = playFg,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                    .clip(CircleShape)
                                    .background(colors.scrimControlBg)
                                    .clickable { appState.toggleWatchlist(title.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(if (inWatchlist) R.drawable.ic_sf_checkmark else R.drawable.ic_sf_plus),
                                    contentDescription = "Watchlist",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                    .clip(CircleShape)
                                    .background(if (isWatched) Color(0xFF30D158) else colors.scrimControlBg)
                                    .clickable {
                                        scope.launch {
                                            appState.toggleTitleWatched(context, resolvedTitle, seasonEpisodes.firstOrNull())
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.badge_common_sense_check_mark),
                                    contentDescription = if (isWatched) "Watched" else "Mark Watched",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            val heroDownloadTargetEp = seasonEpisodes.firstOrNull()
                            val heroStreamUrl = heroDownloadTargetEp?.localUri ?: resolvedTitle.localUri
                            val heroDownloadEntry = appState.getOfflineDownload(resolvedTitle.id, heroDownloadTargetEp?.id)
                            val canDownloadHero = (!heroStreamUrl.isNullOrBlank() &&
                                (heroStreamUrl.startsWith("http://", true) || heroStreamUrl.startsWith("https://", true))) ||
                                heroDownloadEntry != null
                            if (canDownloadHero) {
                                val dlStatus = heroDownloadEntry?.status
                                val dlProgress = heroDownloadEntry?.progressFraction ?: 0f
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                        .clip(CircleShape)
                                        .background(
                                            when (dlStatus) {
                                                OfflineDownloadStatus.COMPLETED -> Color(0xFF0A84FF)
                                                else -> colors.scrimControlBg
                                            }
                                        )
                                        .clickable {
                                            when (dlStatus) {
                                                OfflineDownloadStatus.DOWNLOADING, OfflineDownloadStatus.QUEUED -> {
                                                    appState.cancelOfflineDownload(context, scope, resolvedTitle.id, heroDownloadTargetEp?.id)
                                                }
                                                OfflineDownloadStatus.COMPLETED -> {
                                                    appState.deleteOfflineDownload(context, scope, resolvedTitle.id, heroDownloadTargetEp?.id)
                                                }
                                                else -> {
                                                    appState.startOfflineDownload(context, scope, resolvedTitle, heroDownloadTargetEp)
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (dlStatus == OfflineDownloadStatus.DOWNLOADING || dlStatus == OfflineDownloadStatus.QUEUED) {
                                        Canvas(modifier = Modifier.size(44.dp)) {
                                            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                            drawArc(
                                                color = Color.White.copy(alpha = 0.22f),
                                                startAngle = 0f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                style = stroke
                                            )
                                            drawArc(
                                                color = Color(0xFF0A84FF),
                                                startAngle = -90f,
                                                sweepAngle = (dlProgress.coerceAtLeast(0.06f)) * 360f,
                                                useCenter = false,
                                                style = stroke
                                            )
                                        }
                                        Text(
                                            text = "${(dlProgress * 100).toInt()}%",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(
                                                if (dlStatus == OfflineDownloadStatus.COMPLETED) R.drawable.ic_sf_downloads_filled
                                                else R.drawable.ic_sf_downloads
                                            ),
                                            contentDescription = if (dlStatus == OfflineDownloadStatus.COMPLETED) "Downloaded Offline" else "Download Offline",
                                            tint = Color.White,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable(role = Role.Button) { showMoreSynopsisSheet = true },
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = resolvedTitle.synopsis,
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "MORE",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        TechBadgeRow(
                            year = resolvedTitle.year,
                            runtime = resolvedTitle.runtimeLabel,
                            rating = resolvedTitle.rating.takeUnless { it.equals("NR", ignoreCase = true) }.orEmpty(),
                            badges = resolvedTitle.badges,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (ratingsBundle != null && (ratingsBundle.hasAnyScore || !ratingsBundle.awards.isNullOrBlank())) {
                item(key = "ratings_strip") {
                    MultiSourceRatingsStrip(ratings = ratingsBundle)
                }
            }

            if (!title.category.equals("Movie", ignoreCase = true) && seasonEpisodes.isNotEmpty()) {
            item(key = "episodes_shelf") {
                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)) {
                    if (resolvedTitle.seasonsCount > 1) {
                        Row(
                            modifier = Modifier
                                .clip(AppleTVRadii.Pill)
                                .background(colors.groupedCardBg)
                                .clickable { showSeasonMenu = true }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Season $selectedSeason",
                                color = colors.accentBlue,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Icon(
                                painter = painterResource(R.drawable.ic_sf_chevron_down),
                                contentDescription = "Select season",
                                tint = colors.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (showSeasonMenu) {
                            ModalBottomSheet(
                                onDismissRequest = { showSeasonMenu = false },
                                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                                containerColor = colors.popoverBg,
                                contentColor = colors.primaryText,
                                shape = AppleTVRadii.SheetTop
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 20.dp)
                                        .padding(bottom = 28.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Seasons",
                                        color = colors.primaryText,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    for (s in 1..resolvedTitle.seasonsCount) {
                                        val sEps = resolvedTitle.episodes.filter { it.seasonNumber == s }
                                        val watchedCount = sEps.count { appState.isEpisodeWatched(it.id) }
                                        val isCurrent = s == selectedSeason
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isCurrent) colors.accentBlue.copy(alpha = 0.16f) else colors.groupedCardBg)
                                                .clickable(role = Role.Button) {
                                                    selectedSeason = s
                                                    showSeasonMenu = false
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Season $s",
                                                    color = if (isCurrent) colors.accentBlue else colors.primaryText,
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                                                    )
                                                )
                                                if (sEps.isNotEmpty()) {
                                                    val sub = if (watchedCount > 0) "${sEps.size} Episodes · $watchedCount Watched" else "${sEps.size} Episodes"
                                                    Text(
                                                        text = sub,
                                                        color = colors.secondaryText,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                            if (isCurrent) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_sf_checkmark),
                                                    contentDescription = "Selected",
                                                    tint = colors.accentBlue,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Season 1",
                            color = colors.primaryText,
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(seasonEpisodes, key = { it.id }) { ep ->
                        EpisodeCardItem(
                            episode = ep,
                            onClick = { onPlayEpisode(title, ep) },
                            onMore = { activeEpisodeForSheet = ep }
                        )
                    }
                }
            }

            }

            if (appState.stremioAddons.isNotEmpty() && (loadingPluginStreams || pluginStreams.isNotEmpty())) {
                item(key = "plugin_streams_shelf") {
                    Spacer(Modifier.height(22.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (loadingPluginStreams) "Plugin Streams · Searching..." else "Plugin Streams (${pluginStreams.size})",
                            color = colors.primaryText,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        pluginStreams.take(8).forEach { stream ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                    .clip(AppleTVRadii.GroupedCard)
                                    .background(colors.groupedCardBg)
                                    .clickable {
                                        onPlayEpisode(
                                            resolvedTitle.copy(
                                                localUri = stream.url,
                                                streamHeaders = stream.headers
                                            ),
                                            null
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentBlue.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_sf_play_fill),
                                        contentDescription = "Play stream",
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stream.title,
                                        color = colors.primaryText,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stream.description,
                                        color = colors.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (ratingsBundle != null && ratingsBundle.criticQuotes.isNotEmpty()) {
                item(key = "critic_reviews_shelf") {
                    CriticReviewsShelf(
                        quotes = ratingsBundle.criticQuotes,
                        onSelectQuote = { activeCriticQuote = it }
                    )
                }
            }

            val playableTrailers = resolvedTitle.trailers.filter { !it.youtubeKey.isNullOrBlank() }
            if (playableTrailers.isNotEmpty()) {
                item(key = "trailers_shelf") {
                    Spacer(Modifier.height(26.dp))
                    ShelfHeader(title = "Trailers", onClick = { onOpenTrailers("Trailers", title, playableTrailers) })
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(playableTrailers, key = { it.id }) { clip ->
                            ExtraClipCard(
                                clip = clip,
                                isLoading = resolvingClipId == clip.id,
                                onClick = { launchNativeTrailer(clip) }
                            )
                        }
                    }
                }
            }

            if (title.bonusContent.isNotEmpty()) {
                item(key = "bonus_shelf") {
                    Spacer(Modifier.height(26.dp))
                    ShelfHeader(title = "Bonus Content", onClick = { onOpenTrailers("Bonus Content", title, title.bonusContent) })
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(title.bonusContent, key = { it.id }) { clip ->
                            ExtraClipCard(clip = clip, isLoading = resolvingClipId == clip.id, onClick = { launchNativeTrailer(clip) })
                        }
                    }
                }
            }

            val relatedPool = (appState.localLibraryTitles + appState.driveLibraryTitles + appState.stremioCatalogShelves.flatMap { it.second })
                .distinctBy { it.id }
                .filter { it.id != title.id }
                .take(8)
            if (relatedPool.isNotEmpty()) {
                item(key = "related_shelf") {
                    Spacer(Modifier.height(26.dp))
                    ShelfHeader(title = "More in Your Library", onClick = { onOpenRelatedAll(relatedPool) })
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                    ) {
                        items(relatedPool, key = { "rel_${it.id}" }) { item ->
                            PosterCarouselCard(item = item, onClick = { onSelectRelated(item) })
                        }
                    }
                }
            }

            if (resolvedTitle.castAndCrew.isNotEmpty()) {
            item(key = "cast_crew_shelf") {
                Spacer(Modifier.height(26.dp))
                ShelfHeader(title = "Cast & Crew", onClick = { onOpenCastCrew(resolvedTitle) })
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(resolvedTitle.castAndCrew.take(8), key = { "cast_${it.id}" }) { member ->
                        Column(
                            modifier = Modifier
                                .width(106.dp)
                                .applePressScale()
                                .clickable { onOpenPerson(member) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .background(member.accentColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = member.name.split(" ").take(2).mapNotNull { it.firstOrNull() }.joinToString(""),
                                    color = Color.White,
                                    fontFamily = SFProRoundedFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp
                                )
                                if (!member.profileUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = member.profileUrl,
                                        contentDescription = member.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = member.name,
                                color = colors.primaryText,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = member.role,
                                color = colors.secondaryText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            }

            item(key = "detail_footer") {
                val infoPairs = buildList {
                    val sourceLabel = when (resolvedTitle.sourceType.uppercase()) {
                        "LOCAL" -> if (!resolvedTitle.localUri.isNullOrBlank()) "On This Device" else null
                        "GDRIVE" -> "Google Drive"
                        "STREMIO" -> "Stremio Plugin"
                        else -> resolvedTitle.sourceType.takeIf { it.isNotBlank() }
                    }
                    if (!sourceLabel.isNullOrBlank()) add("Source" to sourceLabel)
                    if (!resolvedTitle.fileName.isNullOrBlank()) add("File" to resolvedTitle.fileName)
                    if (resolvedTitle.year > 1900) add("Released" to resolvedTitle.year.toString())
                    if (resolvedTitle.genre.isNotBlank()) add("Genre" to resolvedTitle.genre)
                    if (resolvedTitle.runtimeLabel.isNotBlank()) add("Runtime" to resolvedTitle.runtimeLabel)
                    if (resolvedTitle.rating.isNotBlank() && !resolvedTitle.rating.equals("NR", ignoreCase = true)) {
                        add("Rating" to resolvedTitle.rating)
                    }
                    if (resolvedTitle.regionOfOrigin.isNotBlank()) add("Region of Origin" to resolvedTitle.regionOfOrigin)
                    if (!resolvedTitle.imdbId.isNullOrBlank()) add("IMDb ID" to resolvedTitle.imdbId)
                }
                if (infoPairs.isNotEmpty()) {
                    Spacer(Modifier.height(30.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Information", color = colors.primaryText, style = MaterialTheme.typography.headlineSmall)
                        infoPairs.forEach { (k, v) ->
                            FooterMetaPair(k, v)
                        }
                    }
                }
            }
        }

        if (!hideInlineTopBar) {
            SubPageTopBar(
                title = title.title,
                scrollFraction = topBarScrollFraction,
                showCast = true,
                showDownload = false,
                showShare = true,
                onBack = onBack,
                onCast = { appState.showCastSheet = true },
                onDownload = {
                    val ep = seasonEpisodes.firstOrNull()
                    if (ep != null) appState.addDownload(resolvedTitle, ep)
                    appState.startOfflineDownload(context, scope, resolvedTitle, ep)
                },
                onShare = {
                    val shareText = buildString {
                        append(resolvedTitle.title)
                        if (resolvedTitle.year > 0) append(" (${resolvedTitle.year})")
                        if (!resolvedTitle.imdbId.isNullOrBlank()) append("\nhttps://www.imdb.com/title/${resolvedTitle.imdbId}/")
                    }
                    runCatching {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, resolvedTitle.title)
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share ${resolvedTitle.title}"))
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    if (showMoreSynopsisSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSynopsisSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceElevated,
            shape = AppleTVRadii.SheetTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title.title,
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = resolvedTitle.synopsis,
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    activeEpisodeForSheet?.let { ep ->
        val isWatched = appState.isEpisodeWatched(ep.id)
        ModalBottomSheet(
            onDismissRequest = { activeEpisodeForSheet = null },
            containerColor = colors.surfaceElevated,
            shape = AppleTVRadii.SheetTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Text(
                    text = "EPISODE ${ep.episodeNumber}",
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = ep.title,
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(6.dp))
                val epDl = appState.getOfflineDownload(resolvedTitle.id, ep.id)
                val epDlLabel = when (epDl?.status) {
                    OfflineDownloadStatus.DOWNLOADING -> "Downloading ${(epDl.progressFraction * 100).toInt()}% (Tap to Cancel)"
                    OfflineDownloadStatus.QUEUED -> "Queued for Download (Tap to Cancel)"
                    OfflineDownloadStatus.COMPLETED -> "Remove Offline Download (${epDl.sizeLabel.ifBlank { "Saved" }})"
                    OfflineDownloadStatus.FAILED -> "Retry Offline Download"
                    null -> "Download for Offline"
                }
                val epDlTint = if (epDl?.status == OfflineDownloadStatus.COMPLETED) Color(0xFFFF453A) else colors.accentBlue
                val epDlIcon = if (epDl?.status == OfflineDownloadStatus.COMPLETED) R.drawable.ic_sf_trash else R.drawable.ic_sf_downloads
                EpisodeActionSheetRow(epDlIcon, epDlLabel, epDlTint) {
                    when (epDl?.status) {
                        OfflineDownloadStatus.DOWNLOADING, OfflineDownloadStatus.QUEUED ->
                            appState.cancelOfflineDownload(context, scope, resolvedTitle.id, ep.id)
                        OfflineDownloadStatus.COMPLETED ->
                            appState.deleteOfflineDownload(context, scope, resolvedTitle.id, ep.id)
                        else -> {
                            appState.addDownload(resolvedTitle, ep)
                            appState.startOfflineDownload(context, scope, resolvedTitle, ep)
                        }
                    }
                    activeEpisodeForSheet = null
                }
                EpisodeActionSheetRow(R.drawable.ic_sf_info_circle, "Go to Episode", colors.primaryText) {
                    activeEpisodeForSheet = null
                    onOpenEpisodeDetail(title, ep)
                }
                EpisodeActionSheetRow(R.drawable.ic_sf_checkmark, if (isWatched) "Mark as Unwatched" else "Mark as Watched", colors.primaryText) {
                    appState.toggleEpisodeWatched(ep.id)
                    activeEpisodeForSheet = null
                }
                EpisodeActionSheetRow(R.drawable.ic_sf_share, "Share Episode", colors.primaryText) {
                    val text = "${resolvedTitle.title} — S${ep.seasonNumber} E${ep.episodeNumber}: ${ep.title}"
                    runCatching {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Episode"))
                    }
                    activeEpisodeForSheet = null
                }
                EpisodeActionSheetRow(R.drawable.ic_sf_share, "Share Show", colors.primaryText) {
                    val text = buildString {
                        append(resolvedTitle.title)
                        if (resolvedTitle.year > 0) append(" (${resolvedTitle.year})")
                        if (!resolvedTitle.imdbId.isNullOrBlank()) append("\nhttps://www.imdb.com/title/${resolvedTitle.imdbId}/")
                    }
                    runCatching {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Show"))
                    }
                    activeEpisodeForSheet = null
                }
            }
        }
    }

    activeCriticQuote?.let { quote ->
        ModalBottomSheet(
            onDismissRequest = { activeCriticQuote = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceElevated,
            shape = AppleTVRadii.SheetTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = quote.publication,
                            color = colors.primaryText,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        if (!quote.criticName.isNullOrBlank()) {
                            Text(
                                text = quote.criticName,
                                color = colors.secondaryText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    quote.score?.let { sc ->
                        val (bg, fg) = metascoreColors(sc)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = sc.toString(),
                                color = fg,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black)
                            )
                        }
                    }
                }
                Text(
                    text = "\u201C${quote.quote}\u201D",
                    color = colors.primaryText.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun EpisodeActionSheetRow(
    iconRes: Int,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppleTVRadii.Small)
            .clickable { onClick() }
            .padding(vertical = 13.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun EpisodeCardItem(
    episode: EpisodeItem,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(AppleTVDimensions.Shelf16x9Width)
            .height(AppleTVDimensions.EpisodeCardHeight)
            .applePressScale()
            .clip(AppleTVRadii.PrimaryCard)
            .clickable { onClick() }
    ) {
        CinematicArtworkCanvas(
            primary = episode.accentTop,
            secondary = episode.accentBottom,
            highlight = Color.White.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxSize(),
            imageUrl = episode.stillUrl
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.38f to Color.Black.copy(alpha = 0.55f),
                        0.62f to Color(0xFF141416).copy(alpha = 0.94f),
                        1.0f to Color(0xFF141416)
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
                text = "EPISODE ${episode.episodeNumber}",
                color = Color.White.copy(alpha = 0.65f),
                style = MaterialTheme.typography.labelSmall
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = episode.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = episode.synopsis,
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sf_play_fill),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                if (episode.progress > 0f) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(3.dp)
                            .clip(AppleTVRadii.Pill)
                            .background(Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(episode.progress.coerceIn(0.15f, 0.95f))
                                .height(3.dp)
                                .clip(AppleTVRadii.Pill)
                                .background(Color.White)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = "${episode.durationMin}m",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onMore() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sf_more_vert),
                        contentDescription = "Episode options",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtraClipCard(
    clip: ExtraClip,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(
        modifier = Modifier
            .width(AppleTVDimensions.Shelf16x9Width)
            .applePressScale()
            .clickable(role = Role.Button) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppleTVDimensions.TrailerCardHeight)
                .clip(AppleTVRadii.PrimaryCard)
                .border(0.5.dp, Color.White.copy(alpha = 0.08f), AppleTVRadii.PrimaryCard)
        ) {
            CinematicArtworkCanvas(
                primary = clip.accentTop,
                secondary = clip.accentBottom,
                highlight = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxSize(),
                imageUrl = clip.youtubeKey?.takeIf { it.isNotBlank() }?.let { "https://img.youtube.com/vi/$it/mqdefault.jpg" }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        painterResource(R.drawable.ic_sf_play_fill),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = clip.title,
            color = colors.primaryText,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = clip.durationLabel,
            color = colors.secondaryText,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

@Composable
private fun FooterMetaPair(label: String, value: String) {
    val colors = LocalAppleTVColors.current
    Column {
        Text(text = label, color = colors.primaryText, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(2.dp))
        Text(text = value, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AccessibilityBadgeBlock(badge: String, description: String) {
    val colors = LocalAppleTVColors.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (badge == "AD") {
            Icon(
                painter = painterResource(R.drawable.badge_ad),
                contentDescription = "Audio Descriptions",
                tint = colors.primaryText,
                modifier = Modifier.size(width = 24.dp, height = 14.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .border(1.dp, colors.secondaryText, AppleTVRadii.Badge)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    color = colors.primaryText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
        Text(text = description, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

private fun metascoreColors(score: Int): Pair<Color, Color> = when {
    score >= 61 -> Color(0xFF66CC33) to Color.Black
    score >= 40 -> Color(0xFFFFCC33) to Color.Black
    else -> Color(0xFFFF3B30) to Color.White
}

@Composable
private fun MultiSourceRatingsStrip(ratings: TitleRatingsBundle) {
    val colors = LocalAppleTVColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)
            .padding(top = 14.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!ratings.imdbScore.isNullOrBlank()) {
                item(key = "pill_imdb") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.groupedCardBg)
                            .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFF5C518))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "IMDb",
                                color = Color.Black,
                                fontFamily = SFProFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = ratings.imdbScore,
                            color = colors.primaryText,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (!ratings.imdbVotes.isNullOrBlank()) "/10 · ${ratings.imdbVotes}" else "/10",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            ratings.metascore?.let { meta ->
                item(key = "pill_metascore") {
                    val (bg, fg) = metascoreColors(meta)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.groupedCardBg)
                            .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(bg)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = meta.toString(),
                                color = fg,
                                fontFamily = SFProFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            text = "Metascore",
                            color = colors.primaryText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            ratings.rottenTomatoes?.let { rt ->
                item(key = "pill_rt") {
                    val isFresh = rt >= 60
                    val badgeBg = if (isFresh) Color(0xFFFA320A) else Color(0xFF5D9E32)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.groupedCardBg)
                            .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(badgeBg)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (isFresh) "RT" else "RT",
                                color = Color.White,
                                fontFamily = SFProFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = "$rt%",
                            color = colors.primaryText,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (isFresh) "Fresh" else "Rotten",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            ratings.letterboxdScore?.let { lb ->
                item(key = "pill_letterboxd") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.groupedCardBg)
                            .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF8000)))
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF00E054)))
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF40BCF4)))
                        }
                        Text(
                            text = lb,
                            color = colors.primaryText,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (!ratings.letterboxdVotes.isNullOrBlank()) "/5 · ${ratings.letterboxdVotes}" else "/5",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        if (!ratings.awards.isNullOrBlank()) {
            Text(
                text = ratings.awards,
                color = colors.secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CriticReviewsShelf(
    quotes: List<CriticQuote>,
    onSelectQuote: (CriticQuote) -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Critic Reviews",
            color = colors.primaryText,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
        ) {
            items(quotes, key = { "${it.publication}_${it.quote.hashCode()}" }) { q ->
                Column(
                    modifier = Modifier
                        .width(268.dp)
                        .applePressScale()
                        .clip(AppleTVRadii.GroupedCard)
                        .background(colors.groupedCardBg)
                        .border(0.75.dp, Color.White.copy(alpha = 0.08f), AppleTVRadii.GroupedCard)
                        .clickable { onSelectQuote(q) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = q.publication,
                            color = colors.primaryText,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        q.score?.let { sc ->
                            val (bg, fg) = metascoreColors(sc)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bg)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = sc.toString(),
                                    color = fg,
                                    fontFamily = SFProFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    Text(
                        text = "\u201C${q.quote}\u201D",
                        color = colors.primaryText.copy(alpha = 0.86f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!q.criticName.isNullOrBlank()) {
                        Text(
                            text = "— ${q.criticName}",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
