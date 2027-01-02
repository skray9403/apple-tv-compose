# v31 Visual & Motion Parity Implementation Plan

**Goal:** Elevate `com.appletv.clone` to flagship Apple TV visual and motion parity by adding dynamic backdrop ambient color extraction, muted auto-playing hero trailer previews, real TMDb actor headshot enrichment, an Apple TV-style Season Picker sheet, and a live Up Next auto-advance countdown—with zero new dependencies and zero regressions.

**Architecture:** Four self-contained, independently verifiable upgrades built strictly on existing libraries (Jetpack Compose, Coil, Media3 ExoPlayer, NewPipeExtractor `v0.27.1`). Heavy I/O and bitmap sampling run exclusively on `Dispatchers.IO`/`Dispatchers.Default` with `ConcurrentHashMap` caching; visual transitions use draw/layer-phase `graphicsLayer` alpha crossfades and `animateColorAsState`, respecting `AppleTVMotion.isReducedMotion()`.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Coil 2, Media3 ExoPlayer 1.5.1 (`TextureView`), NewPipeExtractor `v0.27.1`, TMDB API v3/v4.

**Global Constraints:**
- `0` Material Icons (`grep -rn 'material\.icons\|Icons\.' app/src/main/` = `0`).
- `0` new Gradle dependencies; keep `NewPipeExtractor:v0.27.1`, `arm64-v8a`, `app/debug.keystore`, all 9 SF Pro `.otf` fonts, existing XML drawables, and `ZoomTransitionEngine.kt` untouched.
- Preserve the single permanently mounted `AndroidView(PlayerView)` in `PlayerHudScreen.kt` with `Spring.DampingRatioNoBouncy` and `videoCorner.coerceAtLeast(0.dp)`.
- Every circular button (`<44.dp`) must keep the two-layer invisible `48.dp` `Role.Button` touch wrapper around the crisp visual disc.

**Task Charter Boundaries:**
- `ALLOWED_FILES`:
  - Create: `app/src/main/java/com/appletv/clone/ui/theme/AmbientColorExtractor.kt`
  - Create: `app/src/main/java/com/appletv/clone/ui/components/HeroPreviewPlayer.kt`
  - Modify: `app/src/main/java/com/appletv/clone/data/TmdbRepository.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/HomeScreen.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/DetailScreen.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- `DO_NOT_TOUCH`: `ZoomTransitionEngine.kt`, `AppleTVComponents.kt` (`SubPageTopBar`), `RatingsRepository.kt`, `LocalMediaHttpServer.kt`, `DlnaCastController.kt`, `build.gradle.kts`, `AndroidManifest.xml`.

**Review Focus (5 High-Risk Failure Modes):**
1. **Decoder/Audio contention between Hero Preview and Full Player:** Hero preview `ExoPlayer` MUST release immediately whenever `appState.activeOverlay != null`, `Lifecycle.Event.ON_PAUSE`, pager swipes, or vertical scroll passes `140px`, and must NEVER request Android audio focus (`setAudioAttributes(..., false)`).
2. **Contrast washout from bright posters:** `AmbientColorExtractor` MUST clamp HSL lightness (`0.08f..0.20f`) and saturation (`0.22f..0.55f`) so white hero text and synopsis copy always retain >= 7:1 contrast.
3. **Reduced-motion compliance:** When `AppleTVMotion.isReducedMotion()` is `true`, auto-play hero previews MUST stay disabled (static hero artwork only) and ambient color transitions snap immediately.
4. **TMDB headshot lookup rate limiting:** `resolveMissingCastHeadshots` MUST cap at 8 uncached names per title and cache empty/miss results (`""`) so scrolling never re-fires duplicate `/search/person` calls.
5. **Up Next countdown interruption:** The 10s Up Next countdown MUST pause when the user pauses playback or opens any track/info sheet, and cancel cleanly on `Dismiss` or manual seek.

---

### Task 1: Dynamic Backdrop Ambient Color Extraction
- **Files:**
  - Create: `app/src/main/java/com/appletv/clone/ui/theme/AmbientColorExtractor.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/DetailScreen.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/HomeScreen.kt`
- **Interfaces:**
  - Produces: `object AmbientColorExtractor { suspend fun extractAmbientColor(context: Context, imageUrl: String?, fallback: Color): Color }`
- **Steps:**
  - [ ] Implement `AmbientColorExtractor` using Coil `ImageRequest.Builder(context).data(url).size(24, 24).allowHardware(false).build()`, averaging non-extreme pixels on `Dispatchers.Default`, converting via `ColorUtils.colorToHSL` / `HSLToColor` clamped to `S in 0.22f..0.55f`, `L in 0.08f..0.20f`, cached in `ConcurrentHashMap<String, Color>`.
  - [ ] Wire `LaunchedEffect(resolvedTitle.backdropUrl, resolvedTitle.posterUrl)` + `animateColorAsState` into `DetailScreen.kt`'s hero bottom scrim & synopsis background tint.
  - [ ] Wire active hero pager item ambient tint into `HomeScreen.kt`'s hero bottom gradient transition.
  - [ ] Verify zero hardware-bitmap crashes and zero Material Icons.

### Task 2: Auto-Playing Muted Hero Trailer Previews
- **Files:**
  - Create: `app/src/main/java/com/appletv/clone/ui/components/HeroPreviewPlayer.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/HomeScreen.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/DetailScreen.kt`
- **Interfaces:**
  - Consumes: `TrailerResolver.resolveYouTubeStreams(youtubeKey)` (existing NewPipeExtractor `v0.27.1` resolver).
  - Produces: `@Composable fun HeroPreviewOverlay(youtubeKey: String?, isActive: Boolean, isMuted: Boolean, modifier: Modifier = Modifier)`
- **Steps:**
  - [ ] Build `HeroPreviewOverlay`: waits `1600ms` after `isActive == true` (skipping entirely if `AppleTVMotion.isReducedMotion()`), resolves lowest-overhead `360p/480p` MP4/HLS stream via `TrailerResolver` (cached per `youtubeKey`), mounts a `TextureView` `AndroidView` with a looping `ExoPlayer` (`handleAudioFocus = false`, `volume = if (isMuted) 0f else 1f`), and crossfades `graphicsLayer { alpha = previewAlpha }` once `STATE_READY` + first frame renders.
  - [ ] Guarantee `DisposableEffect` + `LifecycleEventObserver` (`ON_PAUSE` -> pause/release) cleanly disposes `ExoPlayer` on scroll, pager change, or overlay open.
  - [ ] Wire into `HomeScreen.kt` active hero card (connected to existing `isMuted` state in `HomeTopBar`) and `DetailScreen.kt` hero backdrop (with a compact muted/unmuted circular pill when preview is active).

### Task 3: Real TMDb Actor Headshot Fallback & Crew Badges
- **Files:**
  - Modify: `app/src/main/java/com/appletv/clone/data/TmdbRepository.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/DetailScreen.kt`
- **Interfaces:**
  - Produces: `suspend fun TmdbRepository.resolveMissingCastHeadshots(apiKey: String, members: List<CastMember>): List<CastMember>`
- **Steps:**
  - [ ] Add `ConcurrentHashMap<String, String>` person-photo cache and `resolveMissingCastHeadshots` in `TmdbRepository.kt` querying `/3/search/person?query=<name>` for up to 8 members with blank `profileUrl`, returning `https://image.tmdb.org/t/p/w185<profile_path>`.
  - [ ] Call `resolveMissingCastHeadshots` inside `DetailScreen.kt` enrichment `LaunchedEffect` whenever `resolvedTitle.castAndCrew.any { it.profileUrl.isNullOrBlank() }` and a TMDB key is available.
  - [ ] Ensure `DetailScreen.kt` displays crew roles (`Director`, `Creator`, `Writer`) cleanly beneath each circular portrait.

### Task 4: Apple TV Season Picker Sheet & Live Up Next Countdown
- **Files:**
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/DetailScreen.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **Steps:**
  - [ ] Replace `DropdownMenu` in `DetailScreen.kt` (`showSeasonMenu`) with a frosted `ModalBottomSheet` listing each season (`Season N`, episode count, watched count, active checkmark, `48.dp` `Role.Button` rows).
  - [ ] Add a `10..0` second live countdown `LaunchedEffect` inside `PlayerHudScreen.kt`'s Up Next overlay (pausing when `!isPlaying` or sheet open, displaying `"Playing in ${countdown}s"` + thin animated progress bar, auto-switching to `nextEpisode` at `0` when `appState.playNextEpisode` is true).
  - [ ] Run full verification audit (`MATERIAL_ICONS=0`, single `AndroidView(PlayerView)` in `PlayerHudScreen.kt`, clean `git diff`, CI build green, on-device install + `ZERO_CRASHES`).
