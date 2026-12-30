# Apple TV Compose v6 (1:1 Screen, Sub-Menu & Motion Parity) Implementation Plan

- **Goal:** Achieve 1:1 structural, visual, copy, and motion parity with real Apple TV Android v3.2.0 (`3020050`) across every screen, sub-page, bottom sheet, modal dialog, and transition captured in `/sdcard/atv_audit/deep_sweep/` (45 XML dumps, 44 screenshots, 3 transition MP4s, 3 `gfxinfo` logs).
- **Architecture:** Replace the flat `selectedDetail` state with a typed per-tab navigation stack (`AppRoute`) + `SettingsRoute` sub-stack + global `CastToSheet` / action-sheet layer, keeping all 41 authentic SF Symbol XML vectors, 9 static SF Pro `.otf` weights, and verified DEX spring/bezier motion curves (`AppleTVMotion.kt`). Every task is boundary-locked by an Agent-1 Task Charter and gated by the 4-Agent Visual & Motion QA Loop (`<= 3%` landmark-grid drift against `/sdcard/atv_audit/deep_sweep/`).
- **Tech Stack:** Kotlin, Jetpack Compose (Material 3), `AppleTVTokens.kt`, `AppleTVMotion.kt`, GitHub Actions CI (`latest-debug` signed with `app/debug.keystore`), Plonkdroid Relay (`pm install -r`, `uiautomator`, `screencap`, `screenrecord`, `dumpsys gfxinfo`), Python landmark-grid comparator.
- **Spec Reference:** `/sdcard/atv_audit/deep_sweep/{xml,screens,motion,gfxinfo}/` + `/sdcard/Download/apple_tv_compose_exact_constants.md`.

## Global Constraints
1. **Zero Material Icons:** 0 occurrences of `Icons.*` or `material.icons` across `app/src/main/`; use only authentic XML vectors in `app/src/main/res/drawable/`.
2. **Exact SF Pro Optical Split:** `SFProDisplayFamily` (`>= 19.sp`), `SFProTextFamily` (`<= 16.sp`), `SFProRoundedFamily` (badges/accents).
3. **Draw/Layer-Phase Motion Only:** All press-scale, fade, and scroll-bar morphs use `graphicsLayer` / `drawBehind` / `offset { }` — zero composition-phase per-frame animation reads.
4. **Touch Target Floor:** All interactive buttons, circular discs, switches, and `MORE` (`⋮`) buttons >= `48.dp` (`126px` at 420 dpi).
5. **In-Place Updates:** Never modify `app/debug.keystore` or signing config.
6. **Landmark-Grid Parity Gate:** Every primary landmark (top bar height/title Y, hero CTA Y, shelf header Y, row height `68.dp`/`92.dp`, bottom bar height) must stay within `<= 3%` of real-app XML bounds.

## Review Focus (Top 5 Failure Modes Pinned by Verification)
1. **Back-stack state leaks:** Switching bottom tabs or pressing system Back from deep sub-pages (`Home → Detail → Cast & Crew → Person Detail → Show Detail`) must pop one level at a time without stranding overlays.
2. **Bottom-bar visibility mismatch:** Bottom bar MUST stay visible on Show Detail, Episode Detail, See All, Cast & Crew, Person Detail, Search Category, MLS Schedule, and MLS Match Detail — and MUST hide on Settings (+ all 12 Settings sub-pages) and Video Player.
3. **Top-bar disc count & legibility:** Episode Detail and MLS Match Detail require 3 right circular discs (`Cast`, `Download`, `Share`), Show Detail requires 2 (`Cast`, `Share`), Settings sub-pages require `Back` + centered title (plus `Edit` on Download Languages).
4. **Landscape Player sheet clipping:** Audio (`Original: English`, `Original: English AD`) and Subtitles (`On (Mute)`, `Off`, `Language: English SDH`) sheets and the `Continue Watching` drawer must not clip or overlap scrubber/controls in landscape.
5. **Regressive jank or stale QA artifacts:** Every QA round must clear `/sdcard/atv_audit/v6_qa/` before capturing fresh PNGs/XMLs/`gfxinfo`.

---

### Task 1: Typed Navigation Stack, Settings Sub-Stack & Global Cast Sheet
- **ALLOWED_FILES:** `MainActivity.kt`, `data/AppleTVCatalog.kt`, `ui/components/AppleTVComponents.kt`, `ui/motion/AppleTVMotion.kt`
- **DO_NOT_TOUCH:** `app/debug.keystore`, `app/build.gradle.kts`, `res/drawable/*`, `res/font/*`
- **INTERFACE_INVARIANTS:** Existing screens compile cleanly; `BackHandler` pops modal sheets -> settings sub-routes -> tab back-stack -> overlays.
- **COUNCIL_SKILLS:** `plan-kit`, `motion-kit`, `ux-kit`
- **Steps:**
  - [ ] Add `sealed interface AppRoute` (`ShowDetail`, `EpisodeDetail`, `SeeAllShelf`, `CastCrewList`, `PersonDetail`, `SearchCategory`, `MlsSchedule`, `MlsMatchDetail`) and `sealed interface SettingsRoute` (all 12 sub-pages + root) to `AppleTVCatalog.kt`.
  - [ ] Add `showCastSheet: Boolean` and per-tab back-stack helpers (`pushRoute`, `popRoute`, `popToRoot`) in `AppleTVAppState`.
  - [ ] Implement `CastToBottomSheet` (`03_cast_sheet.xml`: scrim `Close sheet`, title `Cast To`, empty state `No devices found.`) in `AppleTVComponents.kt`.
  - [ ] Wire `AnimatedContent` route transitions in `MainActivity.kt` using `AppleTVMotion.mediumLowSpring()` + `AppleSnappyLift` matching `motion/02_detail_push_pop.mp4` and `03_sheets_menus.mp4`.
  - [ ] Commit `feat(v6-t1): typed multi-level navigation stack and global Cast To sheet`.

### Task 2: Complete Settings Hierarchy (8 Categories + All 12 Sub-Pages & Modals)
- **ALLOWED_FILES:** `ui/screens/SettingsScreen.kt`, `ui/screens/SettingsSubPages.kt` (new), `data/AppleTVCatalog.kt`, `MainActivity.kt`
- **DO_NOT_TOUCH:** `HomeScreen.kt`, `DetailScreen.kt`, `PlayerHudScreen.kt`, `MlsScreen.kt`, `SearchScreen.kt`
- **INTERFACE_INVARIANTS:** All switches and radio choices persist in `AppleTVAppState` and update summary subtitles live.
- **COUNCIL_SKILLS:** `design-kit`, `ux-kit`
- **Steps:**
  - [ ] Update `SettingsScreen.kt` to match all 8 categories from `02_settings_{top,bottom,end,about}.xml` + `Version 3.2.0 (3020050) (22C50)` / `Copyright © 2026 Apple Inc.` footer.
  - [ ] Create `SettingsSubPages.kt` implementing all 12 verified sub-pages/modals (`02a`–`02l`).
  - [ ] Commit `feat(v6-t2): complete 8-category Settings and all 12 sub-pages/modals`.

### Task 3: Detail Sub-Pages, Episode Detail, Cast & Crew, Person Detail & See-All Shelves
- **ALLOWED_FILES:** `ui/screens/DetailScreen.kt`, `ui/screens/SubPages.kt` (new), `ui/screens/HomeScreen.kt`, `data/AppleTVCatalog.kt`, `MainActivity.kt`
- **DO_NOT_TOUCH:** `SettingsScreen.kt`, `PlayerHudScreen.kt`, `MlsScreen.kt`, `SearchScreen.kt`
- **INTERFACE_INVARIANTS:** `EpisodeMoreSheet` has exact 5 rows (`Download`, `Go to Episode`, `Mark as Watched`, `Share Episode`, `Share Show`); tapping `Go to Episode` pushes `EpisodeDetailScreen`; shelf headers push full list sub-pages.
- **COUNCIL_SKILLS:** `design-kit`, `ux-kit`, `motion-kit`
- **Steps:**
  - [ ] Implement `SeeAllShelfScreen` (`04_see_all_shelf.xml`, `05d_trailers_all.xml`: `68.dp` rows, `85x48.dp` 16:9 thumbs, right `MORE` `⋮` button).
  - [ ] Implement `EpisodeDetailScreen` (`05e_episode_detail.xml`: 3 right top-bar discs, centered Show eyebrow + Episode title, `47m` play button, synopsis, date/runtime + 6 aligned badges, `Information`).
  - [ ] Implement `CastCrewListScreen` (`05a_cast_crew_all.xml`, `48.dp` circular avatars) and `PersonDetailScreen` (`05b_person_detail.xml`, `Shows` + `Producer` shelves).
  - [ ] Wire shelf headers, Cast & Crew cards, `CastToSheet`, and `EpisodeMoreSheet` -> `Go to Episode`.
  - [ ] Commit `feat(v6-t3): See All shelves, Episode Detail, Cast & Crew, and Person Detail`.

### Task 4: Video Player HUD Sub-Menus (Audio, Subtitles, Continue Watching)
- **ALLOWED_FILES:** `ui/screens/PlayerHudScreen.kt`, `data/AppleTVCatalog.kt`
- **DO_NOT_TOUCH:** `HomeScreen.kt`, `DetailScreen.kt`, `SettingsScreen.kt`
- **INTERFACE_INVARIANTS:** Landscape HUD matches `06a_player_hud_paused.xml`; Audio (`06b`), Subtitles (`06c`), Info (`16_player_info_sheet`), and Continue Watching (`06d`) open/dismiss cleanly without overlapping controls.
- **COUNCIL_SKILLS:** `design-kit`, `motion-kit`, `ux-kit`
- **Steps:**
  - [ ] Add interactive `PlayerAudioSheet` (`Original: English`, `Original: English AD`) and `PlayerSubtitlesSheet` (`On (Mute)`, `Off`, `Language: English SDH`).
  - [ ] Upgrade `Continue Watching` drawer to match `06d_player_continue_watching.xml` (`257x179.dp` horizontal cards with `MORE` `⋮` button).
  - [ ] Wire Cast icon in Player HUD to `CastToSheet`.
  - [ ] Commit `feat(v6-t4): Player Audio/Subtitles sheets and Continue Watching drawer`.

### Task 5: Search Autocomplete, Category Channel Page & MLS Sub-Pages
- **ALLOWED_FILES:** `ui/screens/SearchScreen.kt`, `ui/screens/MlsScreen.kt`, `ui/screens/SubPages.kt`, `data/AppleTVCatalog.kt`, `MainActivity.kt`
- **DO_NOT_TOUCH:** `SettingsScreen.kt`, `PlayerHudScreen.kt`, `HomeScreen.kt`
- **INTERFACE_INVARIANTS:** Search focus shows full-width top bar (`Back`, `Clear`, suggestion rows, `Top Results` `92.dp` rows with `48x72.dp` portrait thumbs + `MORE`); Browse tiles push `SearchCategoryScreen`; MLS Schedule & Match Detail match `07a`/`07b`.
- **COUNCIL_SKILLS:** `design-kit`, `ux-kit`
- **Steps:**
  - [ ] Upgrade `SearchScreen.kt` active focused mode (`09a_search_autocomplete.xml`).
  - [ ] Implement `SearchCategoryScreen` (`09b_search_category_page.xml`), `MlsScheduleScreen` (`07a_mls_schedule.xml`), and `MlsMatchDetailScreen` (`07b_mls_match_detail.xml`: `68.dp` club crests, `Final`/`19/12`, `Watch` + `Add to Watchlist`, 3 right top-bar discs).
  - [ ] Commit `feat(v6-t5): Search autocomplete/category page and MLS Schedule/Match Detail`.

### Task 6: CI Build + On-Device 4-Agent Visual & Motion QA Loop (Until 1:1 PASS)
- **ALLOWED_FILES:** Any files flagged in Agent 3/Agent 4 discrepancy reports
- **DO_NOT_TOUCH:** `app/debug.keystore`
- **Steps:**
  - [ ] Push to `main`, wait for green CI run, download `app-debug.apk`, and `pm install -r` in-place on device.
  - [ ] Clear `/sdcard/atv_audit/v6_qa/` before each iteration.
  - [ ] Capture fresh XML dumps, PNG screenshots, transition MP4s, and `dumpsys gfxinfo framestats` across all screens, sub-pages, sheets, and Settings sub-menus.
  - [ ] Run Python **Full-Screen Landmark-Grid Comparator** (`<= 3%` drift threshold) + **Agent 3 (Blind Code/Semantics/Touch Verifier)** + **Agent 4 (Pixels, Landmark-Grid & Motion Comparator)**.
  - [ ] Loop fix -> rebuild -> re-capture -> re-grade (max 3 iterations per pass) until `VERDICT: PASS (0 BLOCKING DISCREPANCIES)`.
