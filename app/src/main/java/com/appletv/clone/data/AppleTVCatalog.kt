package com.appletv.clone.data

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.appletv.clone.BuildConfig
import com.appletv.clone.cast.CastMediaSource
import com.appletv.clone.cast.CastSessionState
import com.appletv.clone.cast.DlnaCastController
import com.appletv.clone.cast.DlnaDevice
import com.appletv.clone.cast.LocalMediaHttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.appletv.clone.ui.theme.AppearanceMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Immutable
data class CastMember(
    val id: String,
    val name: String,
    val role: String,
    val accentColor: Color,
    val profileUrl: String? = null
)

@Immutable
data class EpisodeItem(
    val id: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val synopsis: String,
    val durationMin: Int,
    val progress: Float = 0f,
    val releaseDate: String = "26 Mar 2025",
    val accentTop: Color,
    val accentBottom: Color,
    val stillUrl: String? = null,
    val localUri: String? = null
)

@Immutable
data class ExtraClip(
    val id: String,
    val title: String,
    val durationLabel: String,
    val isBonus: Boolean,
    val accentTop: Color,
    val accentBottom: Color,
    val youtubeKey: String? = null
)

@Immutable
data class QualityOption(
    val label: String,
    val detail: String,
    val height: Int,
    val fps: Int,
    val videoUrl: String,
    val audioUrl: String? = null,
    val isHdr: Boolean = false
)

@Immutable
data class MediaTitle(
    val id: String,
    val title: String,
    val eyebrow: String? = null,
    val category: String,
    val genre: String,
    val rating: String,
    val year: Int,
    val runtimeLabel: String,
    val synopsis: String,
    val heroTint: Color,
    val artPrimary: Color,
    val artSecondary: Color,
    val artHighlight: Color,
    val seasonsCount: Int = 1,
    val resumeLabel: String = "Play First Episode",
    val resumeProgress: Float = 0f,
    val resumeRemaining: String? = null,
    val badges: List<String> = emptyList(),
    val contentAdvisory: String = "",
    val regionOfOrigin: String = "",
    val originalAudio: String = "",
    val audioLanguages: String = "",
    val subtitleLanguages: String = "",
    val episodes: List<EpisodeItem> = emptyList(),
    val trailers: List<ExtraClip> = emptyList(),
    val bonusContent: List<ExtraClip> = emptyList(),
    val castAndCrew: List<CastMember> = emptyList(),
    val top10Rank: Int? = null,
    val tmdbId: Int? = null,
    val tmdbMediaType: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val letterboxdRating: String? = null,
    val letterboxdWatchedDate: String? = null,
    val logoUrl: String? = null,
    val localUri: String? = null,
    val fileName: String? = null,
    val sourceType: String = "LOCAL",
    val imdbId: String? = null,
    val streamHeaders: Map<String, String> = emptyMap(),
    val secondaryAudioUri: String? = null,
    val qualityOptions: List<QualityOption> = emptyList()
)

@Immutable
data class MlsMatch(
    val id: String,
    val homeCode: String,
    val awayCode: String,
    val homeName: String,
    val awayName: String,
    val homeColor: Color,
    val awayColor: Color,
    val datePill: String,
    val shortDate: String,
    val stage: String,
    val venue: String,
    val recap: String,
    val scoreText: String
)

enum class NavTab(val label: String) {
    HOME("Home"),
    LIBRARY("Library"),
    WATCHLIST("Watchlist"),
    SEARCH("Search")
}

sealed interface AppRoute {
    data class ShowDetail(val title: MediaTitle) : AppRoute
    data class EpisodeDetail(val title: MediaTitle, val episode: EpisodeItem) : AppRoute
    data class SeeAllShelf(
        val heading: String,
        val titles: List<MediaTitle>,
        val isContinueWatching: Boolean = false
    ) : AppRoute
    data class TrailersList(
        val heading: String,
        val title: MediaTitle,
        val clips: List<ExtraClip>
    ) : AppRoute
    data class CastCrewList(val title: MediaTitle) : AppRoute
    data class PersonDetail(val person: CastMember) : AppRoute
    data class SearchCategory(
        val categoryTitle: String,
        val hero: MediaTitle,
        val items: List<MediaTitle>
    ) : AppRoute

}

enum class SettingsRoute(val title: String) {
    ROOT("Settings"),
    ACCOUNT("Account Settings"),
    APPEARANCE("Appearance"),
    AUDIO_LANGUAGE("Audio Language"),
    SIGN_LANGUAGE("Sign Language"),
    STREAM_MOBILE("Mobile Data Streaming"),
    STREAM_WIFI("Wi-Fi Streaming"),
    DL_MOBILE("Mobile Data Downloads"),
    DL_WIFI("Wi-Fi Downloads"),
    DL_LANGUAGES("Languages"),
    PRIVACY("Apple TV App & Privacy"),
    DIAGNOSTICS("About Diagnostics & Privacy"),
    DATA_SOURCES("Plugin Hub")
}

sealed interface AppOverlay {
    data object None : AppOverlay
    data object Settings : AppOverlay
    data class Player(val title: MediaTitle, val episode: EpisodeItem?) : AppOverlay
}

class AppleTVAppState {
    var activeTab by mutableStateOf(NavTab.HOME)
    val routeStack = mutableStateListOf<AppRoute>()
    var activeOverlay by mutableStateOf<AppOverlay>(AppOverlay.None)
    var settingsRoute by mutableStateOf(SettingsRoute.ROOT)
    var showCastSheet by mutableStateOf(false)
    var showPasscodeDialog by mutableStateOf(false)
    var isPlayerMinimized by mutableStateOf(false)
    var isInPipMode by mutableStateOf(false)

    // Settings state (all 8 categories + 12 sub-pages)
    var appearanceMode by mutableStateOf(AppearanceMode.SYSTEM)
    var showSportScores by mutableStateOf(false)
    var usePlayHistory by mutableStateOf(true)
    var playNextEpisode by mutableStateOf(true)
    var playRecommendation by mutableStateOf(false)
    var audioLanguage by mutableStateOf("Auto")
    var signLanguage by mutableStateOf("Off")
    var subtitleOnLanguageMismatch by mutableStateOf(true)
    var subtitleWhenMuted by mutableStateOf(true)
    var subtitleOnSkipBack by mutableStateOf(true)
    var contentRestrictionsEnabled by mutableStateOf(false)
    var streamUseMobileData by mutableStateOf(true)
    var streamMobileQuality by mutableStateOf("High Quality")
    var streamWifiQuality by mutableStateOf("High Quality")
    var downloadUseMobileData by mutableStateOf(true)
    var downloadMobileQuality by mutableStateOf("Fast Downloads")
    var downloadWifiQuality by mutableStateOf("Fast Downloads")
    var downloadDefaultSubtitles by mutableStateOf(true)
    var downloadSignLanguage by mutableStateOf("Off")
    var shareViewingHistory by mutableStateOf(true)
    var shareAnalytics by mutableStateOf(true)

    // Player & playback state
    var heroMuted by mutableStateOf(true)
    var playerAudioTrack by mutableStateOf("Original: English")
    var playerSubtitleMode by mutableStateOf("On (Mute)")
    var playerSubtitleLanguage by mutableStateOf("English SDH")

    val watchlistIds = mutableStateListOf<String>()
    val watchedEpisodeIds = mutableStateListOf<String>()
    val downloadedItems = mutableStateListOf<Pair<MediaTitle, EpisodeItem>>()
    val downloadAudioLanguages = mutableStateListOf(
        "Original Audio Language",
        "Device Language: English (India)"
    )

    // Live TMDB + Letterboxd RSS backend state
    var tmdbApiKeyOverride by mutableStateOf("")
    var omdbApiKey by mutableStateOf("")
    var mdblistApiKey by mutableStateOf("")
    val titleRatingsCache = mutableStateMapOf<String, TitleRatingsBundle>()
    var letterboxdUsername by mutableStateOf("")
    var isSyncingBackend by mutableStateOf(false)
    var tmdbStatusMessage by mutableStateOf("Bundled offline catalog")
    var letterboxdStatusMessage by mutableStateOf("Not connected")
    var tmdbHeroTitles by mutableStateOf<List<MediaTitle>>(emptyList())
    var tmdbTrendingTitles by mutableStateOf<List<MediaTitle>>(emptyList())
    var tmdbNewReleases by mutableStateOf<List<MediaTitle>>(emptyList())
    var tmdbTopMovies by mutableStateOf<List<MediaTitle>>(emptyList())
    var letterboxdDiaryTitles by mutableStateOf<List<MediaTitle>>(emptyList())
    val enrichedDetails = mutableStateMapOf<String, MediaTitle>()
    var localLibraryTitles by mutableStateOf<List<MediaTitle>>(emptyList())
    var isScanningLibrary by mutableStateOf(false)
    var libraryScanStatus by mutableStateOf("")
    var driveLibraryTitles by mutableStateOf<List<MediaTitle>>(emptyList())
    var isScanningDrive by mutableStateOf(false)
    var driveScanStatus by mutableStateOf("Not connected")
    var driveFolderId by mutableStateOf("")
    var hasDriveCredentials by mutableStateOf(false)

    // Phase 3: Plugin Hub (Letterboxd Import, Trakt.tv, Stremio Addons)
    var letterboxdImportedTitles by mutableStateOf<List<MediaTitle>>(emptyList())
    var letterboxdImportStatus by mutableStateOf("No export imported")
    var isImportingLetterboxd by mutableStateOf(false)

    var traktWatchlistTitles by mutableStateOf<List<MediaTitle>>(emptyList())
    var traktStatusMessage by mutableStateOf("Not connected")
    var isSyncingTrakt by mutableStateOf(false)
    var hasTraktCredentials by mutableStateOf(false)

    var stremioAddons by mutableStateOf<List<StremioAddon>>(emptyList())
    var stremioCatalogShelves by mutableStateOf<List<Pair<String, List<MediaTitle>>>>(emptyList())
    var stremioStatusMessage by mutableStateOf("No plugins installed")
    var isSyncingStremio by mutableStateOf(false)

    // Milestone 7 (v29): Self-Hosted Media Servers & Real Offline Downloads
    var mediaServers by mutableStateOf<List<MediaServerConfig>>(emptyList())
    var mediaServerShelves by mutableStateOf<List<Pair<String, List<MediaTitle>>>>(emptyList())
    var isSyncingMediaServers by mutableStateOf(false)
    var mediaServerStatusMessage by mutableStateOf("No servers connected")
    val offlineDownloads = mutableStateMapOf<String, OfflineDownloadEntry>()
    private val activeDownloadJobs = mutableMapOf<String, Job>()

    // Milestone 8 (v30): Pure-Kotlin LAN DLNA/UPnP Casting + Local HTTP Range Server
    var discoveredCastDevices by mutableStateOf<List<DlnaDevice>>(emptyList())
    var isScanningCastDevices by mutableStateOf(false)
    var activeCastSession by mutableStateOf<CastSessionState?>(null)
    var castErrorMessage by mutableStateOf<String?>(null)
    private var castPollJob: Job? = null

    // Phase 4: Persistent Resume Progress, Dynamic Continue Watching & Watched State
    val playbackProgressMap = mutableStateMapOf<String, PlaybackProgressEntry>()
    val watchedTitleIds = mutableStateListOf<String>()
    private var playbackStoreLoaded = false

    suspend fun loadPlaybackStore(context: Context) {
        if (playbackStoreLoaded) return
        playbackStoreLoaded = true
        val snap = PlaybackProgressStore.load(context)
        snap.entries.forEach { (k, v) -> playbackProgressMap[k] = v }
        snap.watchedTitleIds.forEach { id -> if (!watchedTitleIds.contains(id)) watchedTitleIds.add(id) }
    }

    fun getSavedProgress(titleId: String, episodeId: String? = null): PlaybackProgressEntry? {
        val exact = playbackProgressMap[PlaybackProgressStore.canonicalKey(titleId, episodeId)]
        if (exact != null) return exact
        return playbackProgressMap.values
            .filter { it.titleId == titleId }
            .maxByOrNull { it.updatedAtMs }
    }

    fun recordPlaybackProgress(
        context: Context,
        titleId: String,
        episodeId: String?,
        positionMs: Long,
        durationMs: Long
    ) {
        if (durationMs <= 0L) return
        val clampedPos = positionMs.coerceIn(0L, durationMs)
        val frac = (clampedPos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        val completed = frac >= 0.92f
        val key = PlaybackProgressStore.canonicalKey(titleId, episodeId)
        val entry = PlaybackProgressEntry(
            titleId = titleId,
            episodeId = episodeId,
            positionMs = clampedPos,
            durationMs = durationMs,
            updatedAtMs = System.currentTimeMillis(),
            completed = completed
        )
        playbackProgressMap[key] = entry
        if (completed && !watchedTitleIds.contains(titleId)) {
            watchedTitleIds.add(titleId)
        }
        PlaybackProgressStore.saveAsync(context, playbackProgressMap.toMap(), watchedTitleIds.toSet())
    }

    fun isTitleWatched(titleId: String): Boolean = watchedTitleIds.contains(titleId)

    suspend fun toggleTitleWatched(context: Context, title: MediaTitle, episode: EpisodeItem? = null) {
        val nowWatched = if (watchedTitleIds.contains(title.id)) {
            watchedTitleIds.remove(title.id)
            false
        } else {
            watchedTitleIds.add(title.id)
            // Mark any active resume entry completed so Continue Watching clears it
            playbackProgressMap.values
                .filter { it.titleId == title.id && !it.completed }
                .forEach { e ->
                    playbackProgressMap[PlaybackProgressStore.canonicalKey(e.titleId, e.episodeId)] =
                        e.copy(completed = true, updatedAtMs = System.currentTimeMillis())
                }
            true
        }
        PlaybackProgressStore.saveAsync(context, playbackProgressMap.toMap(), watchedTitleIds.toSet())
        if (nowWatched && hasTraktCredentials) {
            TraktRepository.markWatched(context, title, episode)
        }
    }

    fun dynamicContinueWatchingTitles(): List<MediaTitle> {
        val activeEntries = playbackProgressMap.values
            .filter { !it.completed && it.positionMs > 10_000L && it.durationMs > 0L && it.progressFraction < 0.92f }
            .sortedByDescending { it.updatedAtMs }
            .distinctBy { it.titleId }
        if (activeEntries.isEmpty()) return emptyList()

        val catalogById = (
            localLibraryTitles +
                driveLibraryTitles +
                tmdbHeroTitles +
                tmdbTrendingTitles +
                tmdbNewReleases +
                tmdbTopMovies +
                letterboxdDiaryTitles +
                letterboxdImportedTitles +
                traktWatchlistTitles +
                stremioCatalogShelves.flatMap { it.second } +
                mediaServerShelves.flatMap { it.second } +
                emptyList()
            ).associateBy { it.id }

        val resolved = activeEntries.mapNotNull { entry ->
            catalogById[entry.titleId]?.copy(
                resumeProgress = entry.progressFraction,
                resumeRemaining = entry.remainingLabel,
                resumeLabel = "Resume"
            )
        }
        return resolved
    }

    suspend fun loadLocalLibraryCache(context: Context) {
        val cached = LibraryCache.load(context)
        if (cached.isNotEmpty()) {
            localLibraryTitles = cached
            libraryScanStatus = "${cached.size} titles loaded from cache"
            // Auto-enrich legacy un-matched cache entries (e.g. scanned before Cinemeta fallback or parser fix)
            if (cached.any { it.posterUrl.isNullOrBlank() || it.title.matches(Regex(".+\\s+(19\\d{2}|20[0-3]\\d)$")) }) {
                scanLocalLibrary(context)
            }
        }
    }

    suspend fun scanLocalLibrary(context: Context) {
        if (isScanningLibrary) return
        isScanningLibrary = true
        try {
            val scanned = LocalMediaScanner.scanAndMatch(
                context = context,
                tmdbApiKey = effectiveTmdbKey,
                onProgress = { msg -> libraryScanStatus = msg }
            )
            localLibraryTitles = scanned
            LibraryCache.save(context, scanned)
            libraryScanStatus = if (scanned.isEmpty()) "No local videos (>2 min) found" else "Scanned ${scanned.size} local titles"
        } catch (e: Throwable) {
            libraryScanStatus = "Scan failed: ${e.message ?: "error"}"
        } finally {
            isScanningLibrary = false
        }
    }

    val hasBuildConfigTmdbKey: Boolean
        get() = BuildConfig.TMDB_API_KEY.isNotBlank()

    val effectiveTmdbKey: String
        get() = tmdbApiKeyOverride.trim().ifBlank { BuildConfig.TMDB_API_KEY.trim() }

    val backendSummaryLabel: String
        get() = when {
            effectiveTmdbKey.isNotBlank() && letterboxdUsername.isNotBlank() -> "TMDB + Letterboxd"
            effectiveTmdbKey.isNotBlank() -> "TMDB Live"
            letterboxdUsername.isNotBlank() -> "Cinemeta + Letterboxd"
            else -> "Cinemeta (Zero-Key)"
        }

    fun loadBackendPrefs(context: Context) {
        tmdbApiKeyOverride = BackendPreferences.loadTmdbKey(context)
        omdbApiKey = BackendPreferences.loadOmdbKey(context)
        mdblistApiKey = BackendPreferences.loadMdblistKey(context)
        letterboxdUsername = BackendPreferences.loadLetterboxdUsername(context)
        driveFolderId = BackendPreferences.loadDriveFolderId(context)
        hasDriveCredentials = BackendPreferences.loadDriveAccessToken(context).isNotBlank() ||
            (BackendPreferences.loadDriveRefreshToken(context).isNotBlank() && BackendPreferences.loadDriveClientId(context).isNotBlank())
        hasTraktCredentials = BackendPreferences.loadTraktClientId(context).isNotBlank() &&
            (BackendPreferences.loadTraktAccessToken(context).isNotBlank() || BackendPreferences.loadTraktRefreshToken(context).isNotBlank())
        stremioAddons = BackendPreferences.loadStremioAddons(context)
        stremioStatusMessage = if (stremioAddons.isEmpty()) "No plugins installed" else "${stremioAddons.size} Stremio plugin${if (stremioAddons.size == 1) "" else "s"} installed"
        mediaServers = BackendPreferences.loadMediaServers(context)
        mediaServerStatusMessage = if (mediaServers.isEmpty()) "No servers connected" else "${mediaServers.size} server${if (mediaServers.size == 1) "" else "s"} configured"
    }

    suspend fun loadPluginCaches(context: Context) {
        val lbCached = LibraryCache.load(context, "letterboxd_watchlist_cache.json")
        if (lbCached.isNotEmpty()) {
            letterboxdImportedTitles = lbCached
            letterboxdImportStatus = "${lbCached.size} Letterboxd films cached"
        }
        val traktCached = LibraryCache.load(context, "trakt_watchlist_cache.json")
        if (traktCached.isNotEmpty()) {
            traktWatchlistTitles = traktCached
            traktStatusMessage = "${traktCached.size} Trakt items cached"
        }
    }

    suspend fun importLetterboxdUri(context: Context, uri: android.net.Uri) {
        if (isImportingLetterboxd) return
        isImportingLetterboxd = true
        try {
            LetterboxdImportRepository.importFromUri(
                context = context,
                uri = uri,
                tmdbApiKey = effectiveTmdbKey,
                existingCache = letterboxdImportedTitles,
                onProgress = { msg -> letterboxdImportStatus = msg }
            ).fold(
                onSuccess = { imported ->
                    letterboxdImportedTitles = imported
                    LibraryCache.save(context, imported, "letterboxd_watchlist_cache.json")
                    letterboxdImportStatus = "Imported ${imported.size} Letterboxd films"
                },
                onFailure = { err ->
                    letterboxdImportStatus = "Import failed: ${err.message ?: "invalid file"}"
                }
            )
        } finally {
            isImportingLetterboxd = false
        }
    }

    suspend fun syncTraktWatchlist(context: Context) {
        if (isSyncingTrakt) return
        isSyncingTrakt = true
        try {
            TraktRepository.syncWatchlist(
                context = context,
                tmdbApiKey = effectiveTmdbKey,
                onProgress = { msg -> traktStatusMessage = msg }
            ).fold(
                onSuccess = { items ->
                    traktWatchlistTitles = items
                    LibraryCache.save(context, items, "trakt_watchlist_cache.json")
                    traktStatusMessage = if (items.isEmpty()) "Connected (Watchlist empty)" else "Synced ${items.size} Trakt items"
                },
                onFailure = { err ->
                    traktStatusMessage = "Trakt error: ${err.message ?: "check auth"}"
                }
            )
        } finally {
            isSyncingTrakt = false
        }
    }

    suspend fun installStremioAddon(context: Context, manifestUrl: String) {
        if (isSyncingStremio) return
        isSyncingStremio = true
        stremioStatusMessage = "Validating manifest.json..."
        try {
            StremioAddonRepository.installAddon(manifestUrl).fold(
                onSuccess = { addon ->
                    val updated = (stremioAddons.filterNot { it.id == addon.id } + addon)
                    stremioAddons = updated
                    BackendPreferences.saveStremioAddons(context, updated)
                    stremioStatusMessage = "Installed ${addon.name} (${updated.size} total)"
                    stremioCatalogShelves = StremioAddonRepository.fetchCatalogShelves(updated)
                },
                onFailure = { err ->
                    stremioStatusMessage = "Addon error: ${err.message ?: "invalid manifest"}"
                }
            )
        } finally {
            isSyncingStremio = false
        }
    }

    fun removeStremioAddon(context: Context, addonId: String) {
        val updated = stremioAddons.filterNot { it.id == addonId }
        stremioAddons = updated
        BackendPreferences.saveStremioAddons(context, updated)
        stremioStatusMessage = if (updated.isEmpty()) "No plugins installed" else "${updated.size} Stremio plugins installed"
    }

    suspend fun refreshStremioCatalogs() {
        if (stremioAddons.isEmpty() || isSyncingStremio) return
        isSyncingStremio = true
        try {
            stremioCatalogShelves = StremioAddonRepository.fetchCatalogShelves(stremioAddons)
        } finally {
            isSyncingStremio = false
        }
    }

    suspend fun loadDriveLibraryCache(context: Context) {
        val cached = LibraryCache.load(context, "drive_library_cache.json")
        if (cached.isNotEmpty()) {
            driveLibraryTitles = cached
            driveScanStatus = "${cached.size} Drive titles loaded from cache"
        }
    }

    suspend fun importDriveDocumentUris(context: Context, uris: List<android.net.Uri>) {
        if (uris.isEmpty() || isScanningDrive) return
        isScanningDrive = true
        try {
            GoogleDriveRepository.importDocumentUris(
                context = context,
                uris = uris,
                tmdbApiKey = effectiveTmdbKey,
                onProgress = { msg -> driveScanStatus = msg }
            ).fold(
                onSuccess = { imported ->
                    val merged = (imported + driveLibraryTitles).distinctBy { it.id }
                    driveLibraryTitles = merged
                    LibraryCache.save(context, merged, "drive_library_cache.json")
                    driveScanStatus = "Added ${imported.size} Google Drive title${if (imported.size == 1) "" else "s"} (${merged.size} total)"
                },
                onFailure = { err ->
                    driveScanStatus = "Drive import error: ${err.message}"
                }
            )
        } finally {
            isScanningDrive = false
        }
    }

    suspend fun scanDriveLibrary(context: Context) {
        if (isScanningDrive) return
        isScanningDrive = true
        try {
            GoogleDriveRepository.scanAndMatch(
                context = context,
                tmdbApiKey = effectiveTmdbKey,
                folderId = driveFolderId,
                onProgress = { msg -> driveScanStatus = msg }
            ).fold(
                onSuccess = { scanned ->
                    driveLibraryTitles = scanned
                    LibraryCache.save(context, scanned, "drive_library_cache.json")
                    driveScanStatus = if (scanned.isEmpty()) "No Drive videos found" else "Synced ${scanned.size} Google Drive titles"
                },
                onFailure = { err ->
                    driveScanStatus = "Drive error: ${err.message ?: "check token"}"
                }
            )
        } finally {
            isScanningDrive = false
        }
    }

    suspend fun syncBackend(context: Context) {
        if (isSyncingBackend) return
        isSyncingBackend = true
        try {
            val key = effectiveTmdbKey
            if (key.isNotBlank()) {
                tmdbStatusMessage = "Syncing TMDB..."
                TmdbRepository.fetchAppleTvCatalog(key).fold(
                    onSuccess = { bundle ->
                        tmdbHeroTitles = bundle.heroTitles
                        tmdbTrendingTitles = bundle.trendingTitles
                        tmdbNewReleases = bundle.newReleases
                        tmdbTopMovies = bundle.topMovies
                        val count = bundle.heroTitles.size + bundle.trendingTitles.size + bundle.newReleases.size
                        tmdbStatusMessage = "Connected ($count live titles)"
                    },
                    onFailure = { err ->
                        tmdbStatusMessage = "TMDB error: ${err.message ?: "check key"}"
                    }
                )
            } else {
                tmdbHeroTitles = emptyList()
                tmdbTrendingTitles = emptyList()
                tmdbNewReleases = emptyList()
                tmdbTopMovies = emptyList()
                tmdbStatusMessage = "No TMDB key set (using bundled catalog)"
            }

            val lbUser = letterboxdUsername.trim()
            if (lbUser.isNotBlank()) {
                letterboxdStatusMessage = "Syncing @$lbUser..."
                LetterboxdRepository.fetchPublicDiary(lbUser).fold(
                    onSuccess = { diary ->
                        letterboxdDiaryTitles = diary
                        letterboxdStatusMessage = "Connected @$lbUser (${diary.size} diary films)"
                    },
                    onFailure = { err ->
                        letterboxdStatusMessage = "Letterboxd error: ${err.message ?: "check username"}"
                    }
                )
            } else {
                letterboxdDiaryTitles = emptyList()
                letterboxdStatusMessage = "Not connected"
            }
        } finally {
            isSyncingBackend = false
        }
    }

    val currentRoute: AppRoute?
        get() = routeStack.lastOrNull()

    fun pushRoute(route: AppRoute) {
        routeStack.add(route)
    }

    fun popRoute(): Boolean {
        if (routeStack.isNotEmpty()) {
            routeStack.removeAt(routeStack.lastIndex)
            return true
        }
        return false
    }

    fun clearRoutes() {
        routeStack.clear()
    }

    fun openSettings() {
        settingsRoute = SettingsRoute.ROOT
        activeOverlay = AppOverlay.Settings
    }

    fun closeSettingsOrPop(): Boolean {
        if (showPasscodeDialog) {
            showPasscodeDialog = false
            return true
        }
        if (settingsRoute != SettingsRoute.ROOT) {
            settingsRoute = SettingsRoute.ROOT
            return true
        }
        if (activeOverlay == AppOverlay.Settings) {
            activeOverlay = AppOverlay.None
            return true
        }
        return false
    }

    fun toggleWatchlist(id: String) {
        if (watchlistIds.contains(id)) watchlistIds.remove(id) else watchlistIds.add(id)
    }

    fun isInWatchlist(id: String): Boolean = watchlistIds.contains(id)

    fun toggleEpisodeWatched(epId: String) {
        if (watchedEpisodeIds.contains(epId)) watchedEpisodeIds.remove(epId) else watchedEpisodeIds.add(epId)
    }

    fun isEpisodeWatched(epId: String): Boolean = watchedEpisodeIds.contains(epId)

    fun addDownload(title: MediaTitle, ep: EpisodeItem) {
        if (downloadedItems.none { it.second.id == ep.id }) {
            downloadedItems.add(title to ep)
        }
    }

    fun removeDownload(epId: String) {
        downloadedItems.removeAll { it.second.id == epId }
    }

    suspend fun loadMediaServersAndDownloads(context: Context) {
        mediaServers = BackendPreferences.loadMediaServers(context)
        val cachedDownloads = OfflineDownloadManager.loadManifest(context)
        offlineDownloads.clear()
        cachedDownloads.forEach { (k, v) -> offlineDownloads[k] = v }
        if (mediaServers.isNotEmpty()) {
            syncAllMediaServers(context)
        }
    }

    suspend fun addAndSyncMediaServer(context: Context, config: MediaServerConfig) {
        val updated = (mediaServers.filterNot { it.id == config.id } + config)
        mediaServers = updated
        BackendPreferences.saveMediaServers(context, updated)
        syncAllMediaServers(context)
    }

    fun removeMediaServer(context: Context, serverId: String) {
        val updated = mediaServers.filterNot { it.id == serverId }
        mediaServers = updated
        BackendPreferences.saveMediaServers(context, updated)
        mediaServerShelves = mediaServerShelves.filterNot { it.first.contains("($serverId)") }
        mediaServerStatusMessage = if (updated.isEmpty()) "No servers connected" else "${updated.size} server(s) configured"
    }

    suspend fun syncAllMediaServers(context: Context) {
        if (isSyncingMediaServers) return
        val servers = mediaServers
        if (servers.isEmpty()) {
            mediaServerShelves = emptyList()
            mediaServerStatusMessage = "No servers connected"
            return
        }
        isSyncingMediaServers = true
        mediaServerStatusMessage = "Syncing ${servers.size} server(s)..."
        try {
            val shelves = mutableListOf<Pair<String, List<MediaTitle>>>()
            var errors = 0
            servers.forEach { srv ->
                MediaServerRepository.syncServer(srv).fold(
                    onSuccess = { items ->
                        if (items.isNotEmpty()) {
                            shelves.add("${srv.name} (${srv.type.label})" to items)
                        }
                    },
                    onFailure = {
                        errors++
                    }
                )
            }
            mediaServerShelves = shelves
            val totalItems = shelves.sumOf { it.second.size }
            mediaServerStatusMessage = when {
                totalItems > 0 && errors == 0 -> "$totalItems titles synced from ${shelves.size} server(s)"
                totalItems > 0 -> "$totalItems titles synced ($errors server error)"
                errors > 0 -> "Server sync failed — check URL/token"
                else -> "Connected (0 videos found)"
            }
        } finally {
            isSyncingMediaServers = false
        }
    }

    fun getOfflineDownload(titleId: String, episodeId: String? = null): OfflineDownloadEntry? {
        return offlineDownloads[OfflineDownloadManager.canonicalKey(titleId, episodeId)]
    }

    fun resolveOfflineLocalUri(titleId: String, episodeId: String? = null): String? {
        val exact = offlineDownloads[OfflineDownloadManager.canonicalKey(titleId, episodeId)]
        OfflineDownloadManager.resolveLocalFileUri(exact)?.let { return it }
        if (episodeId != null) {
            val fallback = offlineDownloads[OfflineDownloadManager.canonicalKey(titleId, null)]
            OfflineDownloadManager.resolveLocalFileUri(fallback)?.let { return it }
        }
        return null
    }

    fun startOfflineDownload(
        context: Context,
        scope: CoroutineScope,
        title: MediaTitle,
        episode: EpisodeItem? = null
    ) {
        val sourceUrl = episode?.localUri ?: title.localUri ?: return
        if (!sourceUrl.startsWith("http://", true) && !sourceUrl.startsWith("https://", true)) return
        val key = OfflineDownloadManager.canonicalKey(title.id, episode?.id)
        activeDownloadJobs[key]?.cancel()
        val targetFile = OfflineDownloadManager.buildTargetFile(context, key, sourceUrl)
        val initial = OfflineDownloadEntry(
            key = key,
            titleId = title.id,
            episodeId = episode?.id,
            titleName = title.title,
            episodeLabel = episode?.let { "S${it.seasonNumber} E${it.episodeNumber} · ${it.title}" },
            posterUrl = episode?.stillUrl ?: title.posterUrl ?: title.backdropUrl,
            sourceUrl = sourceUrl,
            localFilePath = targetFile.absolutePath,
            status = OfflineDownloadStatus.QUEUED
        )
        offlineDownloads[key] = initial
        val job = scope.launch {
            val result = OfflineDownloadManager.downloadStream(
                context = context,
                entry = initial,
                headers = title.streamHeaders,
                onProgress = { updated -> offlineDownloads[key] = updated }
            )
            result.fold(
                onSuccess = { done ->
                    offlineDownloads[key] = done
                    OfflineDownloadManager.saveManifest(context, offlineDownloads.toMap())
                },
                onFailure = { err ->
                    if (err is kotlinx.coroutines.CancellationException) {
                        offlineDownloads.remove(key)
                    } else {
                        offlineDownloads[key] = initial.copy(
                            status = OfflineDownloadStatus.FAILED,
                            errorMessage = err.message ?: "Download failed",
                            updatedAtMs = System.currentTimeMillis()
                        )
                    }
                    OfflineDownloadManager.saveManifest(context, offlineDownloads.toMap())
                }
            )
            activeDownloadJobs.remove(key)
        }
        activeDownloadJobs[key] = job
    }

    fun cancelOfflineDownload(context: Context, scope: CoroutineScope, titleId: String, episodeId: String? = null) {
        val key = OfflineDownloadManager.canonicalKey(titleId, episodeId)
        activeDownloadJobs.remove(key)?.cancel()
        val removed = offlineDownloads.remove(key)
        OfflineDownloadManager.deleteFiles(removed)
        scope.launch { OfflineDownloadManager.saveManifest(context, offlineDownloads.toMap()) }
    }

    fun deleteOfflineDownload(context: Context, scope: CoroutineScope, titleId: String, episodeId: String? = null) {
        cancelOfflineDownload(context, scope, titleId, episodeId)
    }

    fun downloadedCatalogTitles(): List<MediaTitle> {
        val completed = offlineDownloads.values.filter { it.status == OfflineDownloadStatus.COMPLETED }
        if (completed.isEmpty()) return emptyList()
        val catalogById = (
            localLibraryTitles +
                driveLibraryTitles +
                mediaServerShelves.flatMap { it.second } +
                stremioCatalogShelves.flatMap { it.second }
            ).associateBy { it.id }
        return completed.distinctBy { it.titleId }.map { dl ->
            catalogById[dl.titleId]?.copy(
                localUri = OfflineDownloadManager.resolveLocalFileUri(dl) ?: catalogById[dl.titleId]?.localUri
            ) ?: MediaTitle(
                id = dl.titleId,
                title = dl.titleName,
                eyebrow = "OFFLINE",
                category = if (dl.episodeId != null) "TV Show" else "Movie",
                genre = "Downloaded",
                rating = "NR",
                year = 0,
                runtimeLabel = dl.sizeLabel,
                synopsis = dl.episodeLabel ?: "Saved for offline playback.",
                heroTint = Color(0xFF1B2430),
                artPrimary = Color(0xFF202D3E),
                artSecondary = Color(0xFF0E131A),
                artHighlight = Color(0xFF30D158),
                resumeLabel = "Play Offline",
                posterUrl = dl.posterUrl,
                backdropUrl = dl.posterUrl,
                localUri = OfflineDownloadManager.resolveLocalFileUri(dl),
                sourceType = "OFFLINE"
            )
        }
    }

    suspend fun scanCastDevices(context: Context) {
        if (isScanningCastDevices) return
        isScanningCastDevices = true
        castErrorMessage = null
        try {
            val found = DlnaCastController.discoverDevices(context)
            discoveredCastDevices = found
            if (found.isEmpty() && LocalMediaHttpServer.resolveLanIpv4() == null) {
                castErrorMessage = "Connect to Wi-Fi to discover smart TVs and DLNA renderers."
            }
        } catch (t: Throwable) {
            castErrorMessage = t.message ?: "Unable to scan local network"
        } finally {
            isScanningCastDevices = false
        }
    }

    fun startCastToDevice(context: Context, scope: CoroutineScope, device: DlnaDevice) {
        val playerOverlay = activeOverlay as? AppOverlay.Player
        val title = playerOverlay?.title
        val episode = playerOverlay?.episode
        val offlineUri = if (title != null) resolveOfflineLocalUri(title.id, episode?.id) else null
        val uri = offlineUri ?: episode?.localUri ?: title?.localUri

        if (title == null || uri.isNullOrBlank()) {
            castErrorMessage = "Start playing a movie or episode first, then select ${device.friendlyName}."
            return
        }

        val subtitle = episode?.let { "S${it.seasonNumber} E${it.episodeNumber} · ${it.title}" }
        val savedSec = (getSavedProgress(title.id, episode?.id)?.positionMs ?: 0L) / 1000L
        val mime = LocalMediaHttpServer.guessMimeType(uri, title.fileName)
        castErrorMessage = null
        activeCastSession = CastSessionState(
            device = device,
            mediaTitle = title.title,
            mediaSubtitle = subtitle,
            isPlaying = true,
            positionSec = savedSec,
            durationSec = ((episode?.durationMin ?: 0) * 60L),
            volumePercent = 50,
            transportState = "TRANSITIONING",
            statusMessage = "Connecting to ${device.friendlyName}..."
        )

        castPollJob?.cancel()
        castPollJob = scope.launch {
            val result = DlnaCastController.castMedia(
                context = context,
                device = device,
                source = CastMediaSource(
                    uri = uri,
                    title = title.title,
                    mimeType = mime,
                    headers = title.streamHeaders
                ),
                startPositionSec = savedSec
            )
            result.fold(
                onSuccess = {
                    val vol = DlnaCastController.getVolume(device) ?: 50
                    activeCastSession = activeCastSession?.copy(
                        isPlaying = true,
                        volumePercent = vol,
                        transportState = "PLAYING",
                        statusMessage = "Casting to ${device.friendlyName}"
                    )
                    while (isActive && activeCastSession?.device?.id == device.id) {
                        delay(2000L)
                        val pos = DlnaCastController.getPositionInfo(device)
                        val state = DlnaCastController.getTransportState(device)
                        val cur = activeCastSession ?: break
                        if (cur.device.id != device.id) break
                        activeCastSession = cur.copy(
                            positionSec = pos?.positionSec ?: cur.positionSec,
                            durationSec = pos?.durationSec?.takeIf { it > 0L } ?: cur.durationSec,
                            transportState = state ?: cur.transportState,
                            isPlaying = when (state) {
                                "PLAYING", "TRANSITIONING" -> true
                                "PAUSED_PLAYBACK", "STOPPED" -> false
                                else -> cur.isPlaying
                            }
                        )
                    }
                },
                onFailure = { err ->
                    LocalMediaHttpServer.stop()
                    activeCastSession = null
                    castErrorMessage = err.message ?: "Could not cast to ${device.friendlyName}"
                }
            )
        }
    }

    fun toggleCastPlayPause(scope: CoroutineScope) {
        val session = activeCastSession ?: return
        scope.launch {
            if (session.isPlaying) {
                DlnaCastController.pause(session.device)
                activeCastSession = activeCastSession?.copy(isPlaying = false, transportState = "PAUSED_PLAYBACK")
            } else {
                DlnaCastController.play(session.device)
                activeCastSession = activeCastSession?.copy(isPlaying = true, transportState = "PLAYING")
            }
        }
    }

    fun seekCastTo(scope: CoroutineScope, targetSec: Long) {
        val session = activeCastSession ?: return
        val clamped = targetSec.coerceIn(0L, session.durationSec.coerceAtLeast(targetSec).coerceAtLeast(1L))
        activeCastSession = session.copy(positionSec = clamped)
        scope.launch {
            DlnaCastController.seek(session.device, clamped)
        }
    }

    fun adjustCastVolume(scope: CoroutineScope, delta: Int) {
        val session = activeCastSession ?: return
        val nextVol = (session.volumePercent + delta).coerceIn(0, 100)
        activeCastSession = session.copy(volumePercent = nextVol)
        scope.launch {
            DlnaCastController.setVolume(session.device, nextVol)
        }
    }

    fun disconnectCast(scope: CoroutineScope) {
        val session = activeCastSession
        castPollJob?.cancel()
        castPollJob = null
        activeCastSession = null
        castErrorMessage = null
        scope.launch {
            if (session != null) {
                DlnaCastController.stop(session.device)
            }
            LocalMediaHttpServer.stop()
        }
    }

}

object AppleTVCatalog {
    val defaultCast: List<CastMember> = listOf(
        CastMember("seth_rogen", "Seth Rogen", "Matt Remick", Color(0xFF7B4F2A)),
        CastMember("ike_barinholtz", "Ike Barinholtz", "Sal Saperstein", Color(0xFF3E5C76)),
        CastMember("catherine_ohara", "Catherine O'Hara", "Patty Leigh", Color(0xFF6B3F5E)),
        CastMember("chase_sui_wonders", "Chase Sui Wonders", "Quinn Hackett", Color(0xFF2D5E4E)),
        CastMember("kathryn_hahn", "Kathryn Hahn", "Maya Mason", Color(0xFF6E473B)),
        CastMember("evan_goldberg", "Evan Goldberg", "Executive Producer", Color(0xFF3A4454)),
        CastMember("james_weaver", "James Weaver", "Executive Producer", Color(0xFF4B3D52)),
        CastMember("alex_gregory", "Alex Gregory", "Executive Producer", Color(0xFF36494E)),
        CastMember("peter_huyck", "Peter Huyck", "Executive Producer", Color(0xFF524438))
    )

    val audioLanguageOptions: List<String> = listOf(
        "Auto", "Afrikaans", "Albanian", "Amharic", "Arabic", "Armenian",
        "Bengali", "Bulgarian", "Catalan", "Chinese (Cantonese)", "Chinese (Mandarin)",
        "Croatian", "Czech", "Danish", "Dutch", "English", "Estonian", "Finnish",
        "French", "German", "Greek", "Hebrew", "Hindi", "Hungarian", "Icelandic",
        "Indonesian", "Italian", "Japanese", "Korean", "Malay", "Norwegian",
        "Polish", "Portuguese", "Romanian", "Russian", "Spanish", "Swedish",
        "Tamil", "Telugu", "Thai", "Turkish", "Ukrainian", "Vietnamese"
    )

    private fun makeEpisodes(
        prefix: String,
        seasons: Int,
        c1: Color,
        c2: Color,
        firstTitle: String,
        firstSynopsis: String,
        firstProgress: Float = 0f
    ): List<EpisodeItem> = buildList {
        for (s in 1..seasons) {
            for (e in 1..6) {
                add(
                    EpisodeItem(
                        id = "${prefix}_s${s}_e${e}",
                        seasonNumber = s,
                        episodeNumber = e,
                        title = if (s == 1 && e == 1) firstTitle else if (e == 2) "The Oner" else "Chapter ${e}: Turning Point",
                        synopsis = if (s == 1 && e == 1) firstSynopsis else "Tensions escalate behind the scenes as alliances shift and a high-stakes decision changes everything for the team.",
                        durationMin = if (s == 1 && e == 1) 47 else 25 + (e * 4),
                        progress = if (s == 1 && e == 1) firstProgress else 0f,
                        accentTop = c1,
                        accentBottom = c2
                    )
                )
            }
        }
    }

    val allTitles: List<MediaTitle> = listOf(
        MediaTitle(
            id = "the_studio",
            title = "The Studio",
            eyebrow = "New Season 17 Mar",
            category = "TV Show",
            genre = "Comedy",
            rating = "A",
            year = 2025,
            runtimeLabel = "44 min",
            synopsis = "Matt Remick is named the new head of Continental Studios—and put in charge of a project that threatens to derail his lifelong dream of making great cinema.",
            heroTint = Color(0xFF000000),
            artPrimary = Color(0xFF7B4F2A),
            artSecondary = Color(0xFF281910),
            artHighlight = Color(0xFFD9A05B),
            seasonsCount = 2,
            resumeLabel = "Resume S1, E1",
            resumeProgress = 0.24f,
            resumeRemaining = "47m",
            episodes = makeEpisodes(
                "studio", 2, Color(0xFF5D3A1E), Color(0xFF1A120D),
                "The Promotion",
                "Matt Remick is named the new head of Continental Studios—and put in charge of a project that threatens personal chaos.",
                firstProgress = 0.24f
            ),
            trailers = listOf(
                ExtraClip("st_t1", "Returns: Season 2", "1m", false, Color(0xFF594633), Color(0xFF181410)),
                ExtraClip("st_t2", "Smile: Season 1", "2m", false, Color(0xFF3E2D23), Color(0xFF120E0C)),
                ExtraClip("st_t3", "Continental: Season 1", "2m", false, Color(0xFF4A3828), Color(0xFF16110D))
            ),
            bonusContent = listOf(
                ExtraClip("st_b1", "Seth Rogen Interview", "56m", true, Color(0xFF2D4356), Color(0xFF141B24)),
                ExtraClip("st_b2", "Inside the Oner", "9m", true, Color(0xFF47352A), Color(0xFF14110F))
            ),
            top10Rank = 1
        ),
        MediaTitle(
            id = "swagger",
            title = "Swagger",
            eyebrow = "NBA Original",
            category = "TV Show",
            genre = "Drama · Sport",
            rating = "U/A 16+",
            year = 2021,
            runtimeLabel = "59 min",
            synopsis = "From NBA star Kevin Durant, filmmaker Reggie Rock Bythewood, and the team behind Friday Night Lights comes a gripping look inside youth basketball.",
            heroTint = Color(0xFF143C32),
            artPrimary = Color(0xFF1E594A),
            artSecondary = Color(0xFF0D2620),
            artHighlight = Color(0xFF6DD5B4),
            seasonsCount = 2,
            resumeLabel = "Play First Episode",
            resumeProgress = 0.15f,
            resumeRemaining = "1h 1m",
            episodes = makeEpisodes(
                "swagger", 2, Color(0xFF1B4F42), Color(0xFF0D201B),
                "NBA",
                "Jace Carson navigates fierce competition, high expectations, and the complex world of elite youth basketball."
            ),
            trailers = listOf(
                ExtraClip("sw_t1", "Official Season 1 Trailer", "2m", false, Color(0xFF194B3E), Color(0xFF0C1F1A))
            ),
            bonusContent = listOf(
                ExtraClip("sw_b1", "Building the Court", "6m", true, Color(0xFF224D40), Color(0xFF0E1D18))
            )
        ),
        MediaTitle(
            id = "mythic_quest",
            title = "Mythic Quest",
            eyebrow = "4 Seasons Available",
            category = "TV Show",
            genre = "Comedy",
            rating = "A",
            year = 2020,
            runtimeLabel = "28 min",
            synopsis = "Meet the team behind the biggest multiplayer video game of all time. But in a workplace focused on building worlds, molding heroes, and creating legends, the most hard-fought battles don't occur in the game—they happen in the office.",
            heroTint = Color(0xFF241E17),
            artPrimary = Color(0xFF6E5338),
            artSecondary = Color(0xFF1E1711),
            artHighlight = Color(0xFFE6C28B),
            seasonsCount = 4,
            resumeLabel = "Play First Episode",
            episodes = makeEpisodes(
                "mq", 4, Color(0xFF5A432C), Color(0xFF19130D),
                "Pilot",
                "Creative director Ian Grimm and lead engineer Poppy Li clash hours before the Raven's Banquet expansion launch."
            ),
            trailers = listOf(
                ExtraClip("mq_t1", "Season 4 Official Trailer", "2m", false, Color(0xFF5D462F), Color(0xFF1B140E))
            ),
            top10Rank = 5
        ),
        MediaTitle(
            id = "severance",
            title = "Severance",
            eyebrow = "Emmy Winner",
            category = "TV Show",
            genre = "Thriller",
            rating = "A",
            year = 2022,
            runtimeLabel = "55 min",
            synopsis = "Mark leads a team of office workers whose memories have been surgically divided between their work and personal lives.",
            heroTint = Color(0xFF0B1E29),
            artPrimary = Color(0xFF17455E),
            artSecondary = Color(0xFF091620),
            artHighlight = Color(0xFF7FD1F5),
            seasonsCount = 2,
            resumeLabel = "Resume S2, E3",
            resumeProgress = 0.62f,
            resumeRemaining = "21m",
            episodes = makeEpisodes(
                "sev", 2, Color(0xFF12364A), Color(0xFF08141C),
                "Good News About Hell",
                "Mark is promoted to lead a team who've had their memories surgically divided between work and personal lives.",
                firstProgress = 0.62f
            ),
            top10Rank = 2
        ),
        MediaTitle(
            id = "ted_lasso",
            title = "Ted Lasso",
            eyebrow = "Fan Favorite",
            category = "TV Show",
            genre = "Comedy",
            rating = "A",
            year = 2020,
            runtimeLabel = "34 min",
            synopsis = "An American football coach is hired to manage a British soccer team—despite having zero experience—winning hearts with relentless optimism.",
            heroTint = Color(0xFF112340),
            artPrimary = Color(0xFF1E437A),
            artSecondary = Color(0xFF0D1B30),
            artHighlight = Color(0xFFFFD166),
            seasonsCount = 3,
            resumeLabel = "Resume S1, E10",
            resumeProgress = 0.45f,
            resumeRemaining = "20m",
            episodes = makeEpisodes(
                "ted", 3, Color(0xFF1A3A69), Color(0xFF0B182C),
                "Pilot",
                "American college football coach Ted Lasso arrives in London to take charge of AFC Richmond.",
                firstProgress = 0.45f
            ),
            top10Rank = 3
        ),
        MediaTitle(
            id = "silo",
            title = "Silo",
            category = "TV Show",
            genre = "Sci-Fi",
            rating = "U/A 16+",
            year = 2023,
            runtimeLabel = "52 min",
            synopsis = "In a ruined and toxic future, thousands live in a giant silo deep underground. After its sheriff breaks a cardinal rule, engineer Juliette uncovers shocking secrets.",
            heroTint = Color(0xFF231D15),
            artPrimary = Color(0xFF5E4B33),
            artSecondary = Color(0xFF1A1510),
            artHighlight = Color(0xFFD6B786),
            seasonsCount = 2,
            episodes = makeEpisodes("silo", 2, Color(0xFF4F3E2A), Color(0xFF18130E), "Freedom Day", "Sheriff Holston's wife questions the origins of the Silo."),
            top10Rank = 4
        ),
        MediaTitle(
            id = "dark_matter",
            title = "Dark Matter",
            category = "TV Show",
            genre = "Sci-Fi",
            rating = "A",
            year = 2024,
            runtimeLabel = "51 min",
            synopsis = "A physicist is abducted into an alternate version of his life and must fight through a labyrinth of realities to return to his family.",
            heroTint = Color(0xFF101826),
            artPrimary = Color(0xFF223759),
            artSecondary = Color(0xFF0B101A),
            artHighlight = Color(0xFF7CA7E8),
            seasonsCount = 1,
            episodes = makeEpisodes("dm", 1, Color(0xFF1D2F4C), Color(0xFF0A0F18), "Are You Happy in Your Life?", "Jason Dessen's peaceful Chicago evening turns into an impossible nightmare."),
            top10Rank = 6
        ),
        MediaTitle(
            id = "coda",
            title = "CODA",
            eyebrow = "Oscar Winner · Best Picture",
            category = "Movie",
            genre = "Drama · Comedy",
            rating = "U/A 13+",
            year = 2021,
            runtimeLabel = "1 hr 51 min",
            synopsis = "As a CODA (Child of Deaf Adults), Ruby is the only hearing person in her deaf family. When the family's fishing business is threatened, she's torn between music and home.",
            heroTint = Color(0xFF211A14),
            artPrimary = Color(0xFF73553D),
            artSecondary = Color(0xFF1D1610),
            artHighlight = Color(0xFFF2C99B),
            seasonsCount = 1,
            resumeLabel = "Play Movie",
            episodes = makeEpisodes("coda", 1, Color(0xFF5E4531), Color(0xFF1A140F), "CODA (Feature Film)", "Ruby discovers a passion for singing while balancing life on her family's fishing boat.")
        ),
        MediaTitle(
            id = "slow_horses",
            title = "Slow Horses",
            category = "TV Show",
            genre = "Thriller",
            rating = "A",
            year = 2022,
            runtimeLabel = "48 min",
            synopsis = "A dysfunctional team of MI5 agents—and their obnoxious boss, the notorious Jackson Lamb—navigate the espionage world's smoke and mirrors.",
            heroTint = Color(0xFF1E221D),
            artPrimary = Color(0xFF475243),
            artSecondary = Color(0xFF161A15),
            artHighlight = Color(0xFFB5C7AE),
            seasonsCount = 4,
            episodes = makeEpisodes("sh", 4, Color(0xFF3E483B), Color(0xFF141813), "Failure's Contagious", "River Cartwright is banished to Slough House after a botched training mission."),
            top10Rank = 7
        ),
        MediaTitle(
            id = "shrinking",
            title = "Shrinking",
            category = "TV Show",
            genre = "Comedy",
            rating = "A",
            year = 2023,
            runtimeLabel = "36 min",
            synopsis = "A grieving therapist starts to break the rules and tell his clients exactly what he thinks, causing massive changes in everyone's lives.",
            heroTint = Color(0xFF193042),
            artPrimary = Color(0xFF3C7CA8),
            artSecondary = Color(0xFF152838),
            artHighlight = Color(0xFFBEE3F8),
            seasonsCount = 2,
            episodes = makeEpisodes("shr", 2, Color(0xFF336A8F), Color(0xFF132433), "Coin Flip", "Jimmy decides to try radical honesty with his therapy patients."),
            top10Rank = 8
        ),
        MediaTitle(
            id = "the_morning_show",
            title = "The Morning Show",
            eyebrow = "New Season 31 Mar",
            category = "TV Show",
            genre = "Drama",
            rating = "A",
            year = 2019,
            runtimeLabel = "56 min",
            synopsis = "An inside look at the lives of the people who help America wake up in the morning, exploring the unique challenges faced by those on and off air.",
            heroTint = Color(0xFF1F1624),
            artPrimary = Color(0xFF5D336B),
            artSecondary = Color(0xFF19101E),
            artHighlight = Color(0xFFE3A6F7),
            seasonsCount = 3,
            episodes = makeEpisodes("tms", 3, Color(0xFF4F2B5C), Color(0xFF160E1B), "In the Dark Night of the Soul", "Breaking news rocks UBA's flagship morning broadcast."),
            top10Rank = 9
        ),
        MediaTitle(
            id = "f1_the_movie",
            title = "F1 The Movie",
            eyebrow = "Apple Original Film",
            category = "Movie",
            genre = "Action · Sport",
            rating = "U/A 13+",
            year = 2025,
            runtimeLabel = "2 hr 18 min",
            synopsis = "A veteran Formula 1 driver returns from retirement to mentor a prodigy rookie and save a struggling team on the world's fastest circuits.",
            heroTint = Color(0xFF1B1F24),
            artPrimary = Color(0xFF4E5B6B),
            artSecondary = Color(0xFF13171C),
            artHighlight = Color(0xFFFF6B35),
            seasonsCount = 1,
            resumeLabel = "Play Movie",
            episodes = makeEpisodes("f1", 1, Color(0xFF414C59), Color(0xFF12161B), "F1 The Movie", "Lights out and away we go in high-octane IMAX-framed racing."),
            top10Rank = 10
        )
    )

    val heroTitles: List<MediaTitle> = listOf(
        allTitles[0], // The Studio
        allTitles[3], // Severance
        allTitles[1], // Swagger
        allTitles[11], // F1 The Movie
        allTitles[2]  // Mythic Quest
    )

    val continueWatching: List<MediaTitle> = listOf(
        allTitles[1], // Swagger
        allTitles[0], // The Studio
        allTitles[3], // Severance
        allTitles[4]  // Ted Lasso
    )

    val top10: List<MediaTitle> = allTitles.filter { it.top10Rank != null }.sortedBy { it.top10Rank }
    val newReleases: List<MediaTitle> = listOf(allTitles[0], allTitles[11], allTitles[6], allTitles[5], allTitles[9])
    val spotlightMovie: MediaTitle = allTitles[7] // CODA
    val forYou: List<MediaTitle> = listOf(allTitles[4], allTitles[9], allTitles[2], allTitles[8], allTitles[10])
    val moodBoosters: List<MediaTitle> = listOf(allTitles[1], allTitles[4], allTitles[9], allTitles[2], allTitles[7])

    val mlsHeroMatch = MlsMatch(
        id = "mls_cup_final",
        homeCode = "VAN",
        awayCode = "NE",
        homeName = "Vancouver",
        awayName = "New England",
        homeColor = Color(0xFF0A3A7A),
        awayColor = Color(0xFFB5172E),
        datePill = "19 Dec 2026",
        shortDate = "19/12",
        stage = "Final",
        venue = "BC Place, Vancouver",
        recap = "Vancouver complete the dream as they win MLS Cup after falling just short in last year's Final.",
        scoreText = "2 - 1"
    )

    val mlsSchedule: List<MlsMatch> = listOf(
        MlsMatch("mls_1", "MIA", "CIN", "Miami", "Cincinnati", Color(0xFFF7B5CD), Color(0xFF003087), "20 Feb · 6:30 am", "20/02", "Opening Night", "Chase Stadium, Fort Lauderdale", "East contenders collide on opening morning.", "3 - 2"),
        MlsMatch("mls_2", "PHI", "CHI", "Philadelphia", "Chicago", Color(0xFF071B2C), Color(0xFFFF0000), "20 Feb · 11:30 pm", "20/02", "Matchday 1", "Subaru Park, Chester", "High-pressing battle in Philadelphia.", "2 - 1"),
        MlsMatch("mls_3", "NSH", "NYC", "Nashville", "New York City", Color(0xFFECE83A), Color(0xFF6CACE4), "21 Feb · 1:30 am", "21/02", "Matchday 1", "GEODIS Park, Nashville", "Midfield tempo duel in Nashville.", "1 - 1"),
        MlsMatch("mls_4", "POR", "SJ", "Portland", "San Jose", Color(0xFF00482B), Color(0xFF0051BA), "21 Feb · 3:30 am", "21/02", "Matchday 1", "Providence Park, Portland", "West Coast rivalry under the lights.", "2 - 0"),
        MlsMatch("mls_5", "ATL", "TOR", "Atlanta", "Toronto", Color(0xFF80000A), Color(0xFFB81137), "21 Feb · 5:30 am", "21/02", "Matchday 1", "Mercedes-Benz Stadium, Atlanta", "Fast-paced attacking showcase.", "3 - 1"),
        MlsMatch("mls_6", "ORL", "NE", "Orlando", "New England", Color(0xFF633492), Color(0xFFB5172E), "21 Feb · 5:30 am", "21/02", "Matchday 1", "Inter&Co Stadium, Orlando", "Eastern Conference clash.", "1 - 0")
    )

}