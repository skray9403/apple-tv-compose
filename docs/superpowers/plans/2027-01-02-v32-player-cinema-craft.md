# v32 Player & Cinema Craft Implementation Plan

**Goal:** Upgrade `PlayerHudScreen` to flagship cinema-player craft with hold-for-2× speed + tactile haptics, global & per-title audio/subtitle language memory, real Media3-decoded video/audio technical badges, and MKV/MP4 chapter ticks with a floating scrub label—with zero new Gradle dependencies and zero regressions.

**Architecture:** All four features build strictly on existing Media3 ExoPlayer 1.5.1 (`Tracks`, `TrackSelectionParameters`, `Metadata`/`ChapterFrame`, `Format.colorInfo`), Compose pointer/haptic APIs (`detectTapGestures`, `LocalHapticFeedback`), and `BackendPreferences` SharedPreferences. The single permanently mounted `AndroidView(PlayerView)` and `ZoomTransitionEngine` remain completely untouched.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Media3 ExoPlayer 1.5.1, SharedPreferences (`BackendPreferences`).

**Global Constraints:**
- `0` Material Icons (`grep -rn 'material\.icons\|Icons\.' app/src/main/` = `0`).
- `0` new Gradle dependencies; keep `NewPipeExtractor:v0.27.1`, `arm64-v8a`, `app/debug.keystore`, all 9 SF Pro `.otf` fonts, existing XML drawables, and `ZoomTransitionEngine.kt` untouched.
- Preserve the single permanently mounted `AndroidView(PlayerView)` in `PlayerHudScreen.kt` with `Spring.DampingRatioNoBouncy` and `videoCorner.coerceAtLeast(0.dp)`.
- Strictly derive HDR/Dolby Vision/Atmos/4K badges from Media3 `Format` / `ColorInfo`, never from filenames.

**Task Charter Boundaries:**
- `ALLOWED_FILES`:
  - Modify: `app/src/main/java/com/appletv/clone/data/BackendPreferences.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/SettingsSubPages.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- `DO_NOT_TOUCH`: `ZoomTransitionEngine.kt`, `AppleTVComponents.kt`, `DetailScreen.kt`, `HomeScreen.kt`, `RatingsRepository.kt`, `HeroPreviewPlayer.kt`, `AmbientColorExtractor.kt`, `build.gradle.kts`, `AndroidManifest.xml`.

**Review Focus (5 High-Risk Failure Modes):**
1. **Stuck 2× speed on gesture cancellation:** If a finger slides off-screen, a system dialog appears, or pointer input cancels mid-hold, `isHoldBoostActive` MUST reset in a `finally` block around `tryAwaitRelease()` so `exoPlayer.setPlaybackSpeed(playbackSpeed)` always restores cleanly.
2. **Hold-for-2× vs. Double-tap / Single-tap conflict:** `onLongPress` + `tryAwaitRelease` must NOT break single-tap HUD toggle, double-tap `±10s` seek, vertical brightness/volume drags, or pull-down mini-PiP drag.
3. **Per-title track memory overriding user switches:** Track memory auto-selection must apply ONCE per media session (guarded by `appliedTrackMemoryForUri`), and any manual selection in Audio/Subtitle sheets must persist immediately to `BackendPreferences`.
4. **Strict real HDR/codec gating:** Never infer `Dolby Vision`, `HDR10`, `HLG`, or `Atmos` from filenames; inspect `Format.sampleMimeType`, `Format.colorInfo`, `Format.height`, and `Format.channelCount` on selected tracks only.
5. **Chapter tick division-by-zero:** Guard chapter marker X-positions with `durationMs > 0L` and `coerceIn(0f, 1f)` so streams with unknown duration never throw `NaN` layout exceptions.

---

### Task 1: Hold-for-2× Speed Gesture & Tactile Haptic Feedback
- **Files:**
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **Steps:**
  - [ ] Add `var isHoldSpeedBoost by remember { mutableStateOf(false) }` and drive `exoPlayer.setPlaybackSpeed(if (isHoldSpeedBoost) 2.0f else playbackSpeed)` in `LaunchedEffect(exoPlayer, playbackSpeed, isHoldSpeedBoost)`.
  - [ ] Wire `LocalHapticFeedback.current` into `detectTapGestures` (`onPress` + `onLongPress` using `try { tryAwaitRelease() } finally { isHoldSpeedBoost = false }`), double-tap `±10s` seek (`TextHandleMove`), and Skip Intro tap (`LongPress`).
  - [ ] Render a sleek translucent top-center `"2× Speed"` capsule (`AnimatedVisibility` fade) while `isHoldSpeedBoost` is active.

### Task 2: Global Preferred Language & Per-Title Track Memory
- **Files:**
  - Modify: `app/src/main/java/com/appletv/clone/data/BackendPreferences.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/SettingsSubPages.kt`
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **Interfaces:**
  - Produces in `BackendPreferences`:
    - `loadPreferredAudioLang(context): String` / `savePreferredAudioLang(context, lang)`
    - `loadPreferredSubLang(context): String` / `savePreferredSubLang(context, lang)`
    - `data class TitleTrackMemory(val audioLang: String?, val subLang: String?, val subDisabled: Boolean, val subOffsetMs: Long, val speed: Float)`
    - `loadTitleTrackMemory(context, titleId): TitleTrackMemory?` / `saveTitleTrackMemory(context, titleId, memory)`
- **Steps:**
  - [ ] Add global preferred audio/subtitle language + per-title track memory helpers in `BackendPreferences.kt`.
  - [ ] Add compact **Preferred Audio Language** and **Preferred Subtitle Language** pill selectors inside `PlaybackSubPage` in `SettingsSubPages.kt` (`48.dp` touch targets, `Role.Button`).
  - [ ] Apply preferred/remembered languages on `exoPlayer` init (`TrackSelectionParameters`) and restore `subOffsetMs` / `playbackSpeed` per title in `PlayerHudScreen.kt`, saving changes whenever the user switches tracks, offset, or speed.

### Task 3: Real Media3-Decoded Technical Badges
- **Files:**
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **Steps:**
  - [ ] Add `var decodedTechBadges by remember(mediaUriString) { mutableStateOf<List<String>>(emptyList()) }`.
  - [ ] Inside `onTracksChanged(tracks: Tracks)`, inspect selected `VIDEO` and `AUDIO` `Format`s to emit verified badges (`4K` / `HD`, `Dolby Vision` / `HDR10` / `HLG`, `Dolby Atmos` / `5.1` / `DTS` / `TrueHD`).
  - [ ] Surface `decodedTechBadges` in `effectiveBadges` (`TechBadgeRow` in Portrait & Landscape HUD Info sheets).

### Task 4: MKV/MP4 Chapter Markers & Floating Scrub Label
- **Files:**
  - Modify: `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
- **Steps:**
  - [ ] Add `private data class MediaChapter(val title: String, val startMs: Long, val endMs: Long)` and collect ID3 `ChapterFrame` entries in `Player.Listener.onMetadata(metadata: Metadata)` (deduplicated & sorted by `startMs`).
  - [ ] Draw crisp white chapter tick notches along the custom scrubber track (`durationMs > 0L`) and show the current chapter title above the scrubber while scrubbing or in the HUD header.
  - [ ] Run full verification audit (`MATERIAL_ICONS=0`, single `AndroidView(PlayerView)` intact, CI build green, on-device install + `ZERO_CRASHES`).
