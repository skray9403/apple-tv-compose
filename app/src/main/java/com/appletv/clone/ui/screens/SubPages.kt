package com.appletv.clone.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.appletv.clone.data.PersonProfile
import com.appletv.clone.data.PersonRepository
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
import androidx.compose.ui.res.painterResource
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
import com.appletv.clone.ui.components.AppleTvCircleBadge
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import android.widget.Toast
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import com.appletv.clone.player.TrailerStreamResolver
import kotlinx.coroutines.launch
import com.appletv.clone.ui.components.ContinueWatchingCard
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.components.ShelfHeader
import com.appletv.clone.ui.components.SubPageTopBar
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProFamily
import com.appletv.clone.ui.theme.SFProRoundedFamily

@Composable
fun SeeAllShelfScreen(
    heading: String,
    titles: List<MediaTitle>,
    isContinueWatching: Boolean,
    onBack: () -> Unit,
    onSelectTitle: (MediaTitle) -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(
            title = heading,
            scrollFraction = 1f,
            showCast = false,
            showShare = false,
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(titles, key = { "seeall_${it.id}" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clickable { onSelectTitle(item) }
                        .padding(start = AppleTVDimensions.ScreenHorizontalPadding, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(85.dp)
                            .height(48.dp)
                            .clip(AppleTVRadii.Small)
                    ) {
                        CinematicArtworkCanvas(
                            primary = item.artPrimary,
                            secondary = item.artSecondary,
                            highlight = item.artHighlight,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = colors.primaryText,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = if (isContinueWatching && item.resumeRemaining != null) {
                            "Continue · ${item.resumeLabel.removePrefix("Resume ")} · ${item.resumeRemaining} left"
                        } else {
                            "${item.category} · ${item.genre}"
                        }
                        Text(
                            text = sub,
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSelectTitle(item) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sf_more_vert),
                            contentDescription = "MORE",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrailersListScreen(
    heading: String,
    title: MediaTitle,
    clips: List<ExtraClip>,
    onBack: () -> Unit,
    onPlayClip: (MediaTitle) -> Unit
) {
    val colors = LocalAppleTVColors.current
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var resolvingClipId by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = heading, scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(clips, key = { "clip_${it.id}" }) { clip ->
                val isLoading = resolvingClipId == clip.id
                val openClip = {
                    val ytKey = clip.youtubeKey?.takeIf { it.isNotBlank() }
                    if (ytKey == null) {
                        onPlayClip(title)
                    } else if (resolvingClipId == null) {
                        resolvingClipId = clip.id
                        scope.launch {
                            TrailerStreamResolver.resolve(ytKey)
                                .onSuccess { stream ->
                                    onPlayClip(TrailerStreamResolver.buildTrailerMediaTitle(title, clip, stream))
                                }
                                .onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        "Unable to play trailer: ${err.message ?: "stream unavailable"}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            resolvingClipId = null
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clickable { openClip() }
                        .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(85.dp)
                            .height(48.dp)
                            .clip(AppleTVRadii.Small)
                    ) {
                        CinematicArtworkCanvas(
                            primary = clip.accentTop,
                            secondary = clip.accentBottom,
                            highlight = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxSize(),
                            imageUrl = clip.youtubeKey?.takeIf { it.isNotBlank() }?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(clip.title, color = colors.primaryText, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text("${title.genre} · ${clip.durationLabel}", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { openClip() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = colors.primaryText,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_sf_play_fill),
                                contentDescription = "PLAY",
                                tint = colors.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EpisodeDetailScreen(
    title: MediaTitle,
    episode: EpisodeItem,
    appState: AppleTVAppState,
    onBack: () -> Unit,
    onPlay: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val listState = rememberLazyListState()
    val scrollFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 420f).coerceIn(0f, 1f)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "ep_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(520.dp)
                ) {
                    CinematicArtworkCanvas(
                        primary = episode.accentTop,
                        secondary = episode.accentBottom,
                        highlight = title.artHighlight,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AppleTVMotion.heroScrimBrush(title.heroTint))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = title.title,
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = episode.title,
                            color = Color.White,
                            fontFamily = SFProFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 30.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = title.genre,
                            color = Color.White.copy(alpha = 0.80f),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                .clip(AppleTVRadii.Pill)
                                .background(Color.White)
                                .clickable { onPlay() }
                                .padding(horizontal = 32.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(painterResource(R.drawable.ic_sf_play_fill), contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Text("${episode.durationMin}m", color = Color.Black, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item(key = "ep_meta") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "S${episode.seasonNumber}, E${episode.episodeNumber}: ${episode.synopsis}",
                        color = colors.primaryText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${episode.releaseDate} · ${episode.durationMin} min · ${title.rating}",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Icon(painterResource(R.drawable.badge_4k), contentDescription = "4K", tint = colors.secondaryText, modifier = Modifier.height(12.dp))
                        Icon(painterResource(R.drawable.badge_dolbyvision), contentDescription = "Dolby Vision", tint = colors.secondaryText, modifier = Modifier.height(12.dp))
                        Icon(painterResource(R.drawable.badge_dolbyatmos), contentDescription = "Dolby Atmos", tint = colors.secondaryText, modifier = Modifier.height(12.dp))
                        Icon(painterResource(R.drawable.badge_cc), contentDescription = "CC", tint = colors.secondaryText, modifier = Modifier.height(12.dp))
                        Icon(painterResource(R.drawable.badge_sdh), contentDescription = "SDH", tint = colors.secondaryText, modifier = Modifier.height(12.dp))
                        Icon(painterResource(R.drawable.badge_ad), contentDescription = "AD", tint = colors.secondaryText, modifier = Modifier.height(12.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Information", color = colors.primaryText, style = MaterialTheme.typography.headlineSmall)
                    InfoPairRow("Released", title.year.toString())
                    InfoPairRow("Run Time", "${episode.durationMin}m")
                    InfoPairRow("Rated", title.rating)
                }
            }
        }

        SubPageTopBar(
            title = episode.title,
            scrollFraction = scrollFraction,
            showCast = true,
            showDownload = true,
            showShare = true,
            onBack = onBack,
            onCast = { appState.showCastSheet = true },
            onDownload = { appState.addDownload(title, episode) },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
fun CastCrewListScreen(
    title: MediaTitle,
    onBack: () -> Unit,
    onSelectPerson: (CastMember) -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = "Cast & Crew", scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(title.castAndCrew, key = { "cc_${it.id}" }) { member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clickable { onSelectPerson(member) }
                        .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(member.accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = member.name.split(" ").take(2).mapNotNull { it.firstOrNull() }.joinToString(""),
                            color = Color.White,
                            fontFamily = SFProRoundedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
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
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(member.name, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                        Text(member.role, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(painterResource(R.drawable.ic_sf_chevron_forward), contentDescription = null, tint = colors.tertiaryText, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun PersonDetailScreen(
    person: CastMember,
    appState: AppleTVAppState,
    onBack: () -> Unit,
    onSelectTitle: (MediaTitle) -> Unit
) {
    val colors = LocalAppleTVColors.current
    var profile by remember(person.id, person.name) {
        mutableStateOf(
            PersonProfile(
                name = person.name,
                role = person.role,
                profileUrl = person.profileUrl,
                knownForDepartment = person.role
            )
        )
    }
    var isLoading by remember(person.id, person.name) { mutableStateOf(true) }
    var expandBio by remember(person.id) { mutableStateOf(false) }

    LaunchedEffect(person.id, person.name, appState.effectiveTmdbKey) {
        isLoading = true
        profile = PersonRepository.fetchPersonProfile(person, appState.effectiveTmdbKey)
        isLoading = false
    }

    val userLibrary = remember(
        appState.localLibraryTitles,
        appState.driveLibraryTitles,
        appState.enrichedDetails.size
    ) {
        val base = (appState.localLibraryTitles + appState.driveLibraryTitles).distinctBy { it.id }
        base.map { appState.enrichedDetails[it.id] ?: it }
    }

    val ownedFromCredits = remember(profile.credits, userLibrary) {
        val matched = profile.credits.mapNotNull { PersonRepository.matchInUserLibrary(it, userLibrary) }
        val directCast = PersonRepository.findLibraryAppearances(person.name, userLibrary)
        (directCast + matched).distinctBy { it.id }
    }

    val movieCredits = remember(profile.credits) {
        profile.credits.filter { it.category.equals("Movie", ignoreCase = true) }
    }
    val tvCredits = remember(profile.credits) {
        profile.credits.filter { !it.category.equals("Movie", ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = profile.name, scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item(key = "person_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape)
                            .background(person.accentColor)
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = profile.name.split(" ").take(2).mapNotNull { it.firstOrNull() }.joinToString(""),
                            color = Color.White,
                            fontFamily = SFProRoundedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp
                        )
                        val photo = profile.profileUrl ?: person.profileUrl
                        if (!photo.isNullOrBlank()) {
                            AsyncImage(
                                model = photo,
                                contentDescription = profile.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Text(
                        text = profile.name,
                        color = colors.primaryText,
                        fontFamily = SFProFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        textAlign = TextAlign.Center
                    )
                    val metaLine = listOfNotNull(
                        profile.knownForDepartment?.takeIf { it.isNotBlank() },
                        profile.birthday?.takeIf { it.isNotBlank() },
                        profile.placeOfBirth?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (!profile.biography.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AppleTVRadii.GroupedCard)
                                .background(colors.groupedCardBg)
                                .clickable { expandBio = !expandBio }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = profile.biography.orEmpty(),
                                color = colors.primaryText.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = if (expandBio) Int.MAX_VALUE else 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (expandBio) "SHOW LESS" else "MORE",
                                color = colors.accentBlue,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            if (ownedFromCredits.isNotEmpty()) {
                item(key = "person_in_library") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "In Your Library",
                                color = colors.primaryText,
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Box(
                                modifier = Modifier
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color(0xFF30D158).copy(alpha = 0.2f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${ownedFromCredits.size} READY",
                                    color = Color(0xFF30D158),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                        ) {
                            items(ownedFromCredits, key = { "owned_${it.id}" }) { item ->
                                PosterCarouselCard(item = item, onClick = { onSelectTitle(item) })
                            }
                        }
                    }
                }
            }

            if (movieCredits.isNotEmpty()) {
                item(key = "person_movies") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShelfHeader(title = "Movies (${movieCredits.size})")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                        ) {
                            items(movieCredits, key = { "pm_${it.id}" }) { item ->
                                val owned = PersonRepository.matchInUserLibrary(item, userLibrary)
                                PosterCarouselCard(item = owned ?: item, onClick = { onSelectTitle(owned ?: item) })
                            }
                        }
                    }
                }
            }

            if (tvCredits.isNotEmpty()) {
                item(key = "person_tv") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShelfHeader(title = "TV Shows (${tvCredits.size})")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                        ) {
                            items(tvCredits, key = { "ptv_${it.id}" }) { item ->
                                val owned = PersonRepository.matchInUserLibrary(item, userLibrary)
                                PosterCarouselCard(item = owned ?: item, onClick = { onSelectTitle(owned ?: item) })
                            }
                        }
                    }
                }
            }

            if (!isLoading && ownedFromCredits.isEmpty() && movieCredits.isEmpty() && tvCredits.isEmpty()) {
                item(key = "person_empty") {
                    Text(
                        text = "Add a TMDB API key in Plugin Hub to load full filmographies and biographies.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SearchCategoryScreen(
    categoryTitle: String,
    hero: MediaTitle,
    items: List<MediaTitle>,
    appState: AppleTVAppState,
    onBack: () -> Unit,
    onSelectTitle: (MediaTitle) -> Unit,
    onPlayTitle: (MediaTitle) -> Unit
) {
    val colors = LocalAppleTVColors.current
    val listState = rememberLazyListState()
    val scrollFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 420f).coerceIn(0f, 1f)
        }
    }
    val inWatchlist = appState.isInWatchlist(hero.id)

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item(key = "cat_hero") {
                Box(modifier = Modifier.fillMaxWidth().height(AppleTVDimensions.HeroHeight)) {
                    CinematicArtworkCanvas(
                        primary = hero.artPrimary,
                        secondary = hero.artSecondary,
                        highlight = hero.artHighlight,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(AppleTVMotion.heroScrimBrush(Color.Black)))
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!hero.eyebrow.isNullOrBlank()) {
                            Text(hero.eyebrow, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = hero.title,
                            color = Color.White,
                            fontFamily = SFProFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 36.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppleTvCircleBadge()
                            Text("${hero.category} · ${hero.genre} · ${hero.rating}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                                    .clip(AppleTVRadii.Pill)
                                    .background(Color.White)
                                    .clickable { onPlayTitle(hero) }
                                    .padding(horizontal = 30.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_sf_play_fill), contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                Text("Play", color = Color.Black, style = MaterialTheme.typography.labelLarge)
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
                                    contentDescription = "Add to Watchlist",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
            item(key = "cat_cw") {
                Spacer(Modifier.height(22.dp))
                ShelfHeader(title = "Continue Watching on $categoryTitle")
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    items(items, key = { "cat_i_${it.id}" }) { item ->
                        ContinueWatchingCard(item = item, onClick = { onSelectTitle(item) })
                    }
                }
            }
        }
        SubPageTopBar(
            title = categoryTitle,
            scrollFraction = scrollFraction,
            showCast = true,
            showShare = false,
            onBack = onBack,
            onCast = { appState.showCastSheet = true },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun InfoPairRow(label: String, value: String) {
    val colors = LocalAppleTVColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = colors.secondaryText, style = MaterialTheme.typography.labelMedium)
        Text(value, color = colors.primaryText, style = MaterialTheme.typography.bodyMedium)
    }
}
