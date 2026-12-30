package com.appletv.clone.data

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.appletv.clone.ui.theme.AppearanceMode

@Immutable
data class EpisodeItem(
    val id: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val synopsis: String,
    val durationMin: Int,
    val progress: Float = 0f,
    val accentTop: Color,
    val accentBottom: Color
)

@Immutable
data class ExtraClip(
    val id: String,
    val title: String,
    val durationLabel: String,
    val isBonus: Boolean,
    val accentTop: Color,
    val accentBottom: Color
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
    val badges: List<String> = listOf("4K", "Dolby Vision", "Dolby Atmos", "CC", "SDH", "AD"),
    val contentAdvisory: String = "Language, Mature Themes",
    val regionOfOrigin: String = "United States",
    val originalAudio: String = "English",
    val audioLanguages: String = "English (Dolby Atmos, Dolby 5.1, AAC, AD), French (Canada), German, Japanese, Spanish (Latin America), Hindi",
    val subtitleLanguages: String = "English (CC, SDH), Arabic (SDH), Chinese (Simplified), French, German, Hindi, Japanese, Korean, Spanish",
    val episodes: List<EpisodeItem> = emptyList(),
    val trailers: List<ExtraClip> = emptyList(),
    val bonusContent: List<ExtraClip> = emptyList(),
    val top10Rank: Int? = null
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
    val stage: String,
    val recap: String,
    val scoreText: String
)

enum class NavTab(val label: String) {
    APPLE_TV("Apple TV"),
    MLS("MLS"),
    DOWNLOADS("Downloads"),
    SEARCH("Search")
}

sealed interface AppOverlay {
    data object None : AppOverlay
    data object Settings : AppOverlay
    data class Player(val title: MediaTitle, val episode: EpisodeItem?) : AppOverlay
}

class AppleTVAppState {
    var activeTab by mutableStateOf(NavTab.APPLE_TV)
    var selectedDetail by mutableStateOf<MediaTitle?>(null)
    var activeOverlay by mutableStateOf<AppOverlay>(AppOverlay.None)
    var appearanceMode by mutableStateOf(AppearanceMode.SYSTEM)
    var showSportScores by mutableStateOf(false)
    var usePlayHistory by mutableStateOf(true)
    var playNextEpisode by mutableStateOf(true)
    var playRecommendation by mutableStateOf(false)
    var heroMuted by mutableStateOf(true)

    val watchlistIds = mutableStateListOf("the_studio", "severance", "ted_lasso")
    val downloadedItems = mutableStateListOf<Pair<MediaTitle, EpisodeItem>>()

    fun toggleWatchlist(id: String) {
        if (watchlistIds.contains(id)) watchlistIds.remove(id) else watchlistIds.add(id)
    }

    fun isInWatchlist(id: String): Boolean = watchlistIds.contains(id)

    fun addDownload(title: MediaTitle, ep: EpisodeItem) {
        if (downloadedItems.none { it.second.id == ep.id }) {
            downloadedItems.add(title to ep)
        }
    }

    fun removeDownload(epId: String) {
        downloadedItems.removeAll { it.second.id == epId }
    }
}

object AppleTVCatalog {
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
                        title = if (s == 1 && e == 1) firstTitle else "Chapter ${e}: Turning Point",
                        synopsis = if (s == 1 && e == 1) firstSynopsis else "Tensions escalate behind the scenes as alliances shift and a high-stakes decision changes everything for the team.",
                        durationMin = 38 + (e * 3),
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
                ExtraClip("st_t2", "Smile: Season 1", "2m", false, Color(0xFF3E2D23), Color(0xFF120E0C))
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
            resumeLabel = "Resume S1, E4",
            resumeProgress = 0.45f,
            resumeRemaining = "19m",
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
        allTitles[0],
        allTitles[3],
        allTitles[4]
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
        homeName = "Vancouver Whitecaps",
        awayName = "New England Revolution",
        homeColor = Color(0xFF0A3A7A),
        awayColor = Color(0xFFB5172E),
        datePill = "19 Dec 2026",
        stage = "Final · 19 Dec",
        recap = "Vancouver complete the dream as they win MLS Cup after falling just short in last year's Final.",
        scoreText = "2 - 1"
    )

    val mlsSchedule: List<MlsMatch> = listOf(
        MlsMatch("mls_1", "MIA", "LAFC", "Inter Miami", "LAFC", Color(0xFFF7B5CD), Color(0xFFC39E6D), "20 Feb · 8:30 pm", "Opening Night", "East meets West under the lights in Miami.", "3 - 2"),
        MlsMatch("mls_2", "SEA", "POR", "Seattle Sounders", "Portland Timbers", Color(0xFF5D9741), Color(0xFF00482B), "20 Feb · 11:30 pm", "Cascadia Cup", "Rivals collide in the Pacific Northwest.", "1 - 1"),
        MlsMatch("mls_3", "NYC", "CLB", "NYCFC", "Columbus Crew", Color(0xFF6CACE4), Color(0xFFFEDB00), "21 Feb · 7:00 pm", "Matchday 1", "High-tempo possession battle in New York.", "2 - 0")
    )
}
