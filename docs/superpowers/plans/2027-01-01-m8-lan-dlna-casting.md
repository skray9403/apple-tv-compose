# M8 (v30): Real LAN Casting (DLNA/UPnP + Local HTTP Range Server) Implementation Plan

**Goal:** Replace the placeholder `CastToBottomSheet` with pure-Kotlin LAN DLNA/UPnP MediaRenderer discovery, SOAP `AVTransport`/`RenderingControl` playback control, an embedded `0.0.0.0` HTTP/1.1 Range media server/proxy, and a synced Player Cast Mode overlay + in-sheet remote.

**Architecture:** Zero external dependencies. `LocalMediaHttpServer` binds an ephemeral port on `0.0.0.0` (advertising the device's Wi-Fi IPv4) and streams `content://`, `file://`, Google Drive (Bearer), Jellyfin/Plex/WebDAV (custom headers), and `127.0.0.1` SMB proxy URLs with `206 Partial Content` byte-range seeking and random per-session URL tokens. `DlnaCastController` discovers LAN renderers via SSDP multicast (`MulticastLock` guarded), parses UPnP device XML, and drives `SetAVTransportURI` (with DIDL-Lite `DLNA.ORG_OP=01`), `Play`, `Pause`, `Seek`, `Stop`, `GetPositionInfo`, and `SetVolume`.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose Material 3, Android `WifiManager.MulticastLock`, `DatagramSocket`, `ServerSocket`, `HttpURLConnection`, `ContentResolver` (`AssetFileDescriptor` / `FileChannel`).

**Global Constraints:**
- `0` Material Icons (`grep -rn 'material\.icons\|Icons\.' app/src/main/` = `0`). Use SF-style XML drawables only.
- Preserve all 9 SF Pro `.otf` fonts, existing 42+ XML drawables, `ZoomTransitionEngine.kt`, `app/debug.keystore`, `arm64-v8a` ABI filter, and `NewPipeExtractor:v0.27.1`.
- Keep ONE permanently mounted `AndroidView(PlayerView)` inside `PlayerHudScreen.kt` with `Spring.DampingRatioNoBouncy` and `videoCorner.coerceAtLeast(0.dp)`.
- Clean server shutdown on disconnect / activity destroy; never bind `127.0.0.1` for TV-facing URLs.

**Council Verdict Digest (Key Engineering Decisions):**
1. Add `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, and `android:usesCleartextTraffic="true"` to `AndroidManifest.xml` (required on Android 9+/SDK 35 for LAN `http://192.168.x.x` UPnP XML & SOAP calls).
2. Always guard SSDP `M-SEARCH` with `WifiManager.MulticastLock` (`acquire` / `finally { release }`) so Pixel/Android Wi-Fi firmware does not drop multicast UDP replies.
3. Send two staggered SSDP queries (`AVTransport:1` and `MediaRenderer:1`, `MX: 2`) and deduplicate by `USN` / `LOCATION`.
4. Resolve `<controlURL>` relative to the `LOCATION` origin via `URL(URL(location), controlUrl)`.
5. Serve every cast stream through `LocalMediaHttpServer` with a random 128-bit path token and `Accept-Ranges: bytes` + `206 Partial Content`, transparently proxying `content://`, `file://`, Google Drive Bearer, Jellyfin/Plex/WebDAV auth headers, and `127.0.0.1` SMB bridge URLs.
6. Include XML-escaped DIDL-Lite metadata (`DLNA.ORG_OP=01`) in `SetAVTransportURI` so Samsung/LG/Sony TVs enable scrubbing.
7. Pause local `ExoPlayer` when casting starts and show a frosted Apple TV Cast Mode banner + transport controls in `PlayerHudScreen.kt` without unmounting `PlayerView`.

**Review Focus (5 High-Risk Failure Modes):**
1. Android 15 cleartext block on LAN TV HTTP endpoints (`usesCleartextTraffic`).
2. Multicast packet drop without `MulticastLock` or VPN/cellular `NetworkInterface` picked instead of `wlan*`.
3. `content://` SAF URI seeking failing if `InputStream.skip()` is used instead of `FileInputStream.channel.position(start)`.
4. `HEAD` requests from Smart TVs before `GET` (Samsung/LG always probe `HEAD` first — must return `200 OK` + `Content-Length` + `Accept-Ranges: bytes` + `Content-Type` without body).
5. Memory/socket leaks when switching devices or closing the player — `LocalMediaHttpServer.stop()` and polling coroutine cancellation must run deterministically.

---

## Task Charter & Atomic Steps

### Task 1: Manifest Permissions & Cleartext LAN Support
- **ALLOWED_FILES:** `app/src/main/AndroidManifest.xml`
- **DO_NOT_TOUCH:** Activity launchMode, PiP config, widget receiver.
- **Steps:**
  - [ ] Add `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE`, `CHANGE_WIFI_MULTICAST_STATE` permissions.
  - [ ] Add `android:usesCleartextTraffic="true"` on `<application>`.

### Task 2: Embedded Local HTTP/1.1 Range Media Server (`LocalMediaHttpServer.kt`)
- **ALLOWED_FILES:** `app/src/main/java/com/appletv/clone/cast/LocalMediaHttpServer.kt` (new)
- **Produces:**
  - `data class CastMediaSource(val uri: String, val title: String, val mimeType: String, val headers: Map<String, String> = emptyMap())`
  - `object LocalMediaHttpServer { fun startAndRegister(context: Context, source: CastMediaSource): String?; fun stop(); fun resolveLanIpv4(): String? }`
- **Steps:**
  - [ ] Implement `resolveLanIpv4()` preferring `wlan*`/`eth*` non-loopback `Inet4Address`.
  - [ ] Bind `ServerSocket(0, 16, InetAddress.getByName("0.0.0.0"))` with random session token path `/cast/<token>/stream.<ext>`.
  - [ ] Support `HEAD` and `GET` with `Range: bytes=start-end` -> `206 Partial Content` for `content://` (`AssetFileDescriptor` + `FileChannel.position`), `file://` (`RandomAccessFile`), and upstream `http://`/`https://` (forwarding `Range` + auth headers, resolving fresh Google Drive Bearer token if needed).
  - [ ] Clean `stop()` closing socket and clearing active session token.

### Task 3: Pure-Kotlin DLNA/UPnP Discovery & SOAP Controller (`DlnaCastController.kt`)
- **ALLOWED_FILES:** `app/src/main/java/com/appletv/clone/cast/DlnaCastController.kt` (new)
- **Consumes:** `LocalMediaHttpServer`
- **Produces:**
  - `data class DlnaDevice(val id: String, val friendlyName: String, val manufacturer: String, val modelName: String, val locationUrl: String, val avTransportControlUrl: String, val renderingControlUrl: String?)`
  - `data class CastSessionState(val device: DlnaDevice, val mediaTitle: String, val mediaSubtitle: String?, val isPlaying: Boolean, val positionSec: Long, val durationSec: Long, val volumePercent: Int, val transportState: String, val statusMessage: String?)`
  - `object DlnaCastController { suspend fun discoverDevices(context: Context, timeoutMs: Long = 2800L): List<DlnaDevice>; suspend fun castMedia(...); suspend fun play(...); suspend fun pause(...); suspend fun seek(...); suspend fun stop(...); suspend fun setVolume(...); suspend fun getPositionInfo(...); suspend fun getTransportState(...) }`
- **Steps:**
  - [ ] Implement `MulticastLock`-guarded SSDP `M-SEARCH` (`AVTransport:1` + `MediaRenderer:1`) + UPnP XML parser extracting `friendlyName`, `manufacturer`, `modelName`, and resolved `AVTransport`/`RenderingControl` control URLs.
  - [ ] Implement SOAP XML actions (`SetAVTransportURI` with DIDL-Lite + `DLNA.ORG_OP=01`, `Play`, `Pause`, `Stop`, `Seek` `REL_TIME`, `GetPositionInfo`, `GetTransportInfo`, `GetVolume`, `SetVolume`).

### Task 4: App State, Cast Sheet Remote & Player Cast Mode UI
- **ALLOWED_FILES:**
  - `app/src/main/java/com/appletv/clone/data/AppleTVCatalog.kt`
  - `app/src/main/java/com/appletv/clone/ui/components/AppleTVComponents.kt`
  - `app/src/main/java/com/appletv/clone/ui/screens/PlayerHudScreen.kt`
  - `app/src/main/java/com/appletv/clone/MainActivity.kt`
- **DO_NOT_TOUCH:** `ZoomTransitionEngine.kt`, `AndroidView(PlayerView)` single-mount structure in `PlayerHudScreen.kt`, `MediaServerRepository.kt`, `OfflineDownloadManager.kt`.
- **Steps:**
  - [ ] Add `discoveredCastDevices`, `isScanningCastDevices`, `activeCastSession`, `castErrorMessage`, and cast helper methods (`scanCastDevices`, `startCastToDevice`, `toggleCastPlayPause`, `seekCastTo`, `adjustCastVolume`, `disconnectCast`) to `AppleTVAppState` with a 2s position-polling coroutine.
  - [ ] Upgrade `CastToBottomSheet(appState, onDismiss)` in `AppleTVComponents.kt` to auto-scan on open, list live LAN TVs/renderers with Refresh button, connect with one tap (casting active player media if open, or showing "Ready — start any video to cast"), and display the live In-Sheet Remote (Play/Pause, `−15s`/`+15s`, scrubber, Volume `−`/`+`, Disconnect) when connected.
  - [ ] In `PlayerHudScreen.kt`, pause local `exoPlayer` when `appState.activeCastSession != null`, render a sleek frosted **Casting to [TV Name]** overlay & transport controls inside the existing HUD without unmounting `PlayerView`, and highlight the Cast button in accent blue when connected.
  - [ ] Update `MainActivity.kt` to pass `appState` into `CastToBottomSheet` and release `LocalMediaHttpServer.stop()` in `onDestroy()`.

### Task 5: Verification, CI Build & On-Device Install
- **Steps:**
  - [ ] Verify `grep -rn 'material\.icons\|Icons\.' app/src/main/ | wc -l` == `0`.
  - [ ] Commit & push to `main`, verify GitHub Actions `Build Apple TV Compose APK` green.
  - [ ] Download APK via `curl -4`, install with `pm install -r`, launch `com.appletv.clone`, verify `pidof` and `ZERO_CRASHES` in `logcat`.
