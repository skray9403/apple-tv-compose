# Apple TV Compose — Personal Cinema Hub Blueprint Roadmap (v23 → v30)

**Repo:** `skray9403/apple-tv-compose` (`main`, package `com.appletv.clone`)  
**Baseline:** v22.1 + CI Artifact (`3d0610d`, CI `#53020442047`, `arm64-v8a` 29 MB APK)  
**Workflow:** Agent 1 Adversarial Council + Plan-Kit Blueprint (8 atomic milestones)

---

## Global Invariants (Enforced After Every Milestone)
1. **Zero Material Icons:** `grep -rn "material\.icons\|Icons\." app/src/main/` returns `0` matches. All new icons are SF-style vector XML drawables in `app/src/main/res/drawable/`.
2. **Single Mounted Video Surface:** `PlayerHudScreen.kt` MUST keep one permanently mounted `AndroidView(PlayerView)` inside a single `BoxWithConstraints` (never `movableContentOf` across `if/return` branches) and `RoundedCornerShape(videoCorner.coerceAtLeast(0.dp))` with `DampingRatioNoBouncy`.
3. **Protected Assets (`DO_NOT_TOUCH`):** All 9 SF Pro `.otf` fonts, existing 42 XML drawables, `ZoomTransitionEngine.kt`, `app/debug.keystore`, `ndk { abiFilters += listOf("arm64-v8a") }`, and `.github/workflows/android-ci.yml` artifact upload.
4. **Build & Install Verification:** Push to `main` → green GitHub Actions CI → `gh run download <run_id> -n app-debug-apk` → `pm install -r` → `pidof com.appletv.clone` + `logcat -b crash` clean (`0` fatal exceptions).

---

## Dependency Graph & Parallelism

```text
                 ┌─► M1: Ratings & Critic Quotes (v23) ─┐
                 ├─► M2: Cast Sheets & Collections (v24) ├─► M3: Skip Intro, Up Next & Auto-Hide HUD (v25)
Baseline (v22.1) ┼─► M4: Landscape Gestures, Zoom & Speed (v26) ──► M5: Online Subtitles & Styling (v27)
                 ├─► M6: MediaSession Notification + Continue Watching Widget (v28)
                 └─► M7: Jellyfin / Plex / SMB / WebDAV + Offline Downloads (v29) ──► M8: Real Casting (DLNA / Cast) (v30)
```

- **Parallelizable Tracks:** `(M1, M2)` can run independently of `(M4, M6, M7)`.
- **Serial Edges:** `M3` builds on `PlayerHudScreen.kt` after `M4` (or vice versa — never edit `PlayerHudScreen.kt` concurrently in two PRs); `M5` extends `PlayerHudScreen.kt` subtitle sheet after `M3/M4`; `M8` builds on local HTTP streaming proxy / `Media3` from `M7`.

---

## Milestone 1 (v23): Multi-Source Ratings & Critic Reviews
**Context Brief:** Add real IMDb, Metacritic Metascore (color-coded green `61+` / yellow `40–60` / red `≤39`), Rotten Tomatoes Tomatometer, and top critic review quotes to `DetailScreen.kt`, keyed by the `imdbId` / `title+year` already resolved by `CinemetaRepository` & `TmdbRepository`. Zero-key native Kotlin Metacritic JSON-LD scraper + optional free OMDb/MDBList API key in Plugin Hub.
- **`ALLOWED_FILES`:**
  - `app/src/main/java/com/appletv/clone/data/RatingsRepository.kt` (new)
  - `app/src/main/java/com/appletv/clone/data/BackendPreferences.kt`
  - `app/src/main/java/com/appletv/clone/data/AppleTVCatalog.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/DetailScreen.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/SettingsSubPages.kt`
- **`DO_NOT_TOUCH`:** `PlayerHudScreen.kt`, `HomeScreen.kt`, `ZoomTransitionEngine.kt`.
- **Exit Criteria:** Opening any local/Drive/Search title (e.g. *Harry Potter*) renders live IMDb + Metascore + RT pills and critic quote cards below the synopsis with graceful fallback when offline/rate-limited.

---

## Milestone 2 (v24): Interactive Cast & Crew Sheets + Franchise Collections
**Context Brief:** Make Cast & Crew avatars in `DetailScreen.kt` tappable to open an Apple TV-style person modal (photo, bio, filmography via TMDB/Cinemeta, with an `"In Your Library"` badge for titles on phone/Drive). Add automatic movie franchise/collection grouping (e.g. *Harry Potter*, *Dune*) on `HomeScreen.kt` and `LibraryScreen.kt`.
- **`ALLOWED_FILES`:**
  - `app/src/main/java/com/appletv/clone/data/TmdbRepository.kt`
  - `app/src/main/java/com/appletv/clone/data/CinemetaRepository.kt`
  - `app/src/main/java/com/appletv/clone/data/CollectionGrouper.kt` (new)
  - `app/src/main/java/com/appletv/clone/ui/screens/DetailScreen.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/HomeScreen.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/LibraryScreen.kt`
- **Exit Criteria:** Tapping any actor opens their filmography sheet; tapping an owned title jumps straight to its Detail screen; 2+ films sharing a collection/prefix group cleanly into a Collection shelf.

---

## Milestone 3 (v25): Apple TV "Skip Intro", "Up Next" Countdown & 3s Auto-Hide HUD
**Context Brief:** Upgrade `PlayerHudScreen.kt` with: (1) auto-fade HUD after 3.5s while playing (cancels when scrubbing/sheets open), (2) MKV/MP4 chapter parsing + IntroDB/AniSkip lookup by `imdbId` + S/E to display a frosted bottom-right **Skip Intro** pill, and (3) Apple TV **Up Next** countdown card in the final 20 seconds of an episode (respecting `appState.playNextEpisode` in Settings).
- **`ALLOWED_FILES`:**
  - `app/src/main/java/com/appletv/clone/player/SkipSegmentRepository.kt` (new)
  - `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **`INTERFACE_INVARIANTS`:** Single mounted `AndroidView(PlayerView)` untouched; no negative corner radius.
- **Exit Criteria:** HUD auto-hides during playback, Skip Intro pill appears inside intro window and seeks cleanly, and Up Next auto-advances to S1 E2 when countdown hits 0.

---

## Milestone 4 (v26): Landscape Gestures, Pinch-to-Zoom & Playback Speed
**Context Brief:** Add pro player gestures in landscape mode without breaking vertical pull-down to Mini-PiP: (1) left-edge 25% vertical drag for window brightness (integrating with `HdrHeadroomController`), (2) right-edge 25% vertical drag for `AudioManager` media volume, (3) center 50% vertical drag remains pull-down to Mini-PiP, (4) double-tap left/right for `±10s` with subtle pill feedback, (5) pinch-to-zoom (`RESIZE_MODE_FIT` ↔ `RESIZE_MODE_ZOOM`), and (6) playback speed selector (`0.75x`, `1.0x`, `1.25x`, `1.5x`, `2.0x`) + Sleep Timer in player chrome.
- **`ALLOWED_FILES`:**
  - `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
  - `app/src/main/res/drawable/ic_sf_speed.xml` (new, if needed)
- **Exit Criteria:** All 5 gestures work cleanly in landscape without stealing pull-down Mini-PiP or scrubber drags; speed persists per session.

---

## Milestone 5 (v27): Built-In Online Subtitle Search & Subtitle Styling
**Context Brief:** Inside `PlayerHudScreen.kt`'s Subtitles sheet, add a **Search Online Subtitles** tab (OpenSubtitles REST / Wyzie / SubDL zero-key or optional key, matched by `imdbId` + S/E or filename) that downloads `.srt`/`.vtt` to app cache and hot-loads it into `ExoPlayer` without restarting playback, plus inline **Subtitle Styling** controls (font scale `75%–150%`, bottom offset, HDR luminance dimming slider).
- **`ALLOWED_FILES`:**
  - `app/src/main/java/com/appletv/clone/data/SubtitleSearchRepository.kt` (new)
  - `app/src/main/java/com/appletv/clone/data/BackendPreferences.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **Exit Criteria:** Tapping any online subtitle result downloads and renders it live within 2s; font size & HDR brightness update `PlayerView.subtitleView` immediately.

---

## Milestone 6 (v28): MediaSession Lockscreen Controls & Continue Watching Home Widget
**Context Brief:** Attach `androidx.media3:media3-session` to `ExoPlayer` for lockscreen/notification playback controls (Play/Pause, ±10s, artwork) during Mini-PiP/background play, and build an Android AppWidget (Glance or RemoteViews) displaying the active **Continue Watching** card with artwork, progress bar, and one-tap deep-link launch into playback.
- **`ALLOWED_FILES`:**
  - `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
  - `app/src/main/java/com/appletv/clone/player/PlaybackSessionHolder.kt` (new)
  - `app/src/main/java/com/appletv/clone/widget/ContinueWatchingWidget.kt` (new)
  - `app/src/main/res/xml/continue_watching_widget_info.xml` (new)
  - `app/src/main/java/com/appletv/clone/MainActivity.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **Exit Criteria:** Lockscreen shows artwork + live controls; home screen widget renders latest Continue Watching item and launches directly into the title.

---

## Milestone 7 (v29): Self-Hosted Servers (Jellyfin / Plex / SMB / WebDAV) & Offline Downloads
**Context Brief:** Extend Plugin Hub with clean connectors for **Jellyfin** (server URL + API key/login), **Plex** (server URL + `X-Plex-Token`), and **WebDAV / SMB** (`smbj` or HTTP WebDAV directory indexing with Basic Auth). Wire the Detail screen's download button (`ic_sf_downloads`) to Android `DownloadManager` / WorkManager to cache cloud episodes locally with live progress ring and offline playback fallback.
- **`ALLOWED_FILES`:**
  - `gradle/libs.versions.toml`, `app/build.gradle.kts`
  - `app/src/main/java/com/appletv/clone/data/MediaServerRepository.kt` (new — Jellyfin, Plex, WebDAV, SMB)
  - `app/src/main/java/com/appletv/clone/data/OfflineDownloadManager.kt` (new)
  - `app/src/main/java/com/appletv/clone/data/AppleTVCatalog.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/SettingsSubPages.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/DetailScreen.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/HomeScreen.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/LibraryScreen.kt`
- **Exit Criteria:** Connecting a Jellyfin/Plex/WebDAV/SMB source populates its shelf on Home and streams in ExoPlayer; tapping Download caches a remote episode locally and plays offline.

---

## Milestone 8 (v30): Real Casting (DLNA / Chromecast)
**Context Brief:** Replace the placeholder Cast sheet with real LAN device discovery (SSDP/UPnP DLNA MediaRenderers + MediaRouter2 / Cast discovery) and a lightweight embedded local HTTP Range server (for casting `content://` local & SAF Drive URIs to TVs on the same Wi-Fi).
- **`ALLOWED_FILES`:**
  - `app/src/main/AndroidManifest.xml` (local network/multicast permissions)
  - `app/src/main/java/com/appletv/clone/cast/LocalMediaHttpServer.kt` (new)
  - `app/src/main/java/com/appletv/clone/cast/DlnaCastController.kt` (new)
  - `app/src/main/java/com/appletv/clone/ui/components/AppleTVComponents.kt` (Cast sheet UI)
  - `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **Exit Criteria:** Tapping Cast discovers live DLNA/TV renderers on local Wi-Fi, starts playback with seek/pause control, and stops the local HTTP server cleanly on disconnect.
