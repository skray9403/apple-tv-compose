package com.appletv.clone.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL

@Immutable
data class StremioCatalogRef(
    val type: String,
    val id: String,
    val name: String,
    val requiresSearch: Boolean = false
)

@Immutable
data class StremioAddon(
    val id: String,
    val name: String,
    val description: String,
    val manifestUrl: String,
    val baseUrl: String,
    val types: List<String>,
    val resources: List<String>,
    val idPrefixes: List<String>,
    val catalogs: List<StremioCatalogRef>,
    val enabled: Boolean = true
)

@Immutable
data class StremioStreamItem(
    val addonName: String,
    val title: String,
    val description: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val isPlayableDirect: Boolean = true
)

object StremioAddonRepository {
    private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024 // 2 MB
    private const val MAX_HEADERS = 12
    private const val MAX_HEADER_VALUE_LEN = 2048
    private val BLOCKED_HEADERS = setOf("host", "content-length", "transfer-encoding", "connection")

    fun normalizeManifestUrl(rawInput: String): String {
        var cleaned = rawInput.trim()
        if (cleaned.startsWith("stremio://", ignoreCase = true)) {
            cleaned = "https://" + cleaned.removePrefix("stremio://").removePrefix("STREMIO://")
        }
        if (!cleaned.startsWith("https://", ignoreCase = true) && !cleaned.startsWith("http://", ignoreCase = true)) {
            cleaned = "https://$cleaned"
        }
        val uri = URI(cleaned)
        val path = uri.rawPath.orEmpty()
        return if (path.endsWith("/manifest.json", ignoreCase = true)) {
            cleaned
        } else {
            cleaned.trimEnd('/') + "/manifest.json"
        }
    }

    fun deriveBaseUrl(manifestUrl: String): String {
        return manifestUrl
            .substringBefore("?")
            .substringBefore("#")
            .removeSuffix("/manifest.json")
            .trimEnd('/')
    }

    private fun validateRemoteUrl(urlStr: String) {
        val uri = URI(urlStr)
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "https" && scheme != "http") {
            error("Only https:// or http:// URLs are allowed.")
        }
        if (!uri.userInfo.isNullOrBlank()) {
            error("URLs with embedded credentials are not allowed.")
        }
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) error("Invalid host in URL.")
        if (host == "localhost" || host == "0.0.0.0" || host == "::1") {
            error("Loopback addresses are blocked.")
        }
        // SSRF guard: reject loopback, link-local (169.254.x.x cloud metadata), and unspecified addresses
        val addrs = runCatching { InetAddress.getAllByName(host) }.getOrDefault(emptyArray())
        for (addr in addrs) {
            if (addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress || addr.isMulticastAddress) {
                error("Blocked unsafe address for host $host.")
            }
        }
    }

    private fun fetchUrlText(urlStr: String): String {
        var currentUrl = urlStr
        var redirects = 0
        while (redirects < 4) {
            validateRemoteUrl(currentUrl)
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "AppleTVCompose-PluginHub/3.2")
            }
            try {
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location") ?: error("Redirect missing Location")
                    currentUrl = URI(currentUrl).resolve(loc).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    error("HTTP $code from addon")
                }
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                conn.inputStream.use { input ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        val allowed = (MAX_RESPONSE_BYTES - total).coerceAtMost(n)
                        if (allowed > 0) {
                            out.write(buf, 0, allowed)
                            total += allowed
                        }
                        if (total >= MAX_RESPONSE_BYTES) break
                    }
                }
                return out.toString(Charsets.UTF_8.name())
            } finally {
                conn.disconnect()
            }
        }
        error("Too many redirects")
    }

    suspend fun installAddon(rawManifestUrl: String): Result<StremioAddon> = withContext(Dispatchers.IO) {
        runCatching {
            val manifestUrl = normalizeManifestUrl(rawManifestUrl)
            val raw = fetchUrlText(manifestUrl)
            val json = JSONObject(raw)
            val id = json.optString("id").ifBlank { error("Invalid manifest.json: missing id") }
            val name = json.optString("name").ifBlank { id }
            val description = json.optString("description")
            val types = parseStringArray(json.optJSONArray("types"))
            val idPrefixes = parseStringArray(json.optJSONArray("idPrefixes"))

            val resources = buildList {
                val resArr = json.optJSONArray("resources")
                if (resArr != null) {
                    for (i in 0 until resArr.length()) {
                        val item = resArr.opt(i)
                        when (item) {
                            is String -> add(item)
                            is JSONObject -> item.optString("name").takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
            }.distinct()

            val catalogs = buildList {
                val catArr = json.optJSONArray("catalogs")
                if (catArr != null) {
                    for (i in 0 until catArr.length()) {
                        val c = catArr.optJSONObject(i) ?: continue
                        val cType = c.optString("type")
                        val cId = c.optString("id")
                        if (cType.isBlank() || cId.isBlank()) continue
                        val cName = c.optString("name").ifBlank { "$name ($cType)" }
                        val extraReq = parseStringArray(c.optJSONArray("extraRequired"))
                        val extraArr = c.optJSONArray("extra")
                        var searchRequired = extraReq.any { it.equals("search", ignoreCase = true) }
                        if (!searchRequired && extraArr != null) {
                            for (eIdx in 0 until extraArr.length()) {
                                val ex = extraArr.optJSONObject(eIdx) ?: continue
                                if (ex.optString("name").equals("search", ignoreCase = true) && ex.optBoolean("isRequired", false)) {
                                    searchRequired = true
                                }
                            }
                        }
                        add(StremioCatalogRef(cType, cId, cName, searchRequired))
                    }
                }
            }

            StremioAddon(
                id = id,
                name = name,
                description = description,
                manifestUrl = manifestUrl,
                baseUrl = deriveBaseUrl(manifestUrl),
                types = types,
                resources = resources,
                idPrefixes = idPrefixes,
                catalogs = catalogs,
                enabled = true
            )
        }
    }

    suspend fun fetchCatalogShelves(addons: List<StremioAddon>): List<Pair<String, List<MediaTitle>>> =
        withContext(Dispatchers.IO) {
            val shelves = mutableListOf<Pair<String, List<MediaTitle>>>()
            for (addon in addons.filter { it.enabled }) {
                val homeCats = addon.catalogs.filter { !it.requiresSearch }.take(2)
                for (cat in homeCats) {
                    ensureActive()
                    runCatching {
                        val url = "${addon.baseUrl}/catalog/${cat.type}/${cat.id}.json"
                        val json = JSONObject(fetchUrlText(url))
                        val metas = json.optJSONArray("metas") ?: return@runCatching
                        val titles = buildList {
                            for (i in 0 until minOf(metas.length(), 15)) {
                                val m = metas.optJSONObject(i) ?: continue
                                val mId = m.optString("id").trim()
                                val mName = m.optString("name").trim()
                                if (mId.isBlank() || mName.isBlank()) continue
                                val isTv = cat.type.equals("series", ignoreCase = true)
                                val poster = m.optString("poster").takeIf { it.startsWith("http") }
                                val bg = m.optString("background").takeIf { it.startsWith("http") }
                                val logo = m.optString("logo").takeIf { it.startsWith("http") }
                                val year = m.optString("releaseInfo").take(4).toIntOrNull() ?: 2025
                                val desc = m.optString("description").ifBlank { "From ${addon.name} Stremio plugin." }
                                val genres = parseStringArray(m.optJSONArray("genres")).firstOrNull() ?: addon.name
                                val imdb = mId.takeIf { it.startsWith("tt") }
                                val tmdb = mId.removePrefix("tmdb:").toIntOrNull()
                                val pal = paletteFor(mName.hashCode())
                                add(
                                    MediaTitle(
                                        id = "stremio_${addon.id.hashCode()}_$mId",
                                        title = mName,
                                        eyebrow = addon.name.uppercase(),
                                        category = if (isTv) "TV Show" else "Movie",
                                        genre = genres,
                                        rating = m.optString("imdbRating").takeIf { it.isNotBlank() }?.let { "IMDb $it" } ?: addon.name,
                                        year = year,
                                        runtimeLabel = m.optString("runtime").ifBlank { year.toString() },
                                        synopsis = desc,
                                        heroTint = pal.first,
                                        artPrimary = pal.first,
                                        artSecondary = pal.second,
                                        artHighlight = pal.third,
                                        resumeLabel = "Play",
                                        badges = listOf(addon.name),
                                        tmdbId = tmdb,
                                        tmdbMediaType = if (isTv) "tv" else "movie",
                                        posterUrl = poster,
                                        backdropUrl = bg ?: poster,
                                        logoUrl = logo,
                                        sourceType = "STREMIO",
                                        imdbId = imdb
                                    )
                                )
                            }
                        }
                        if (titles.isNotEmpty()) {
                            shelves.add("${addon.name} · ${cat.name}" to titles)
                        }
                    }
                }
            }
            shelves
        }

    suspend fun fetchStreamsForTitle(
        addons: List<StremioAddon>,
        title: MediaTitle,
        season: Int? = null,
        episode: Int? = null
    ): List<StremioStreamItem> = withContext(Dispatchers.IO) {
        val isTv = title.tmdbMediaType == "tv" || !title.category.equals("Movie", ignoreCase = true)
        val stremioType = if (isTv) "series" else "movie"
        val out = mutableListOf<StremioStreamItem>()

        for (addon in addons.filter { it.enabled }) {
            ensureActive()
            if (addon.resources.isNotEmpty() && addon.resources.none { it.equals("stream", ignoreCase = true) }) {
                continue
            }
            if (addon.types.isNotEmpty() && addon.types.none { it.equals(stremioType, ignoreCase = true) }) {
                continue
            }
            val rawContentId = resolveStremioIdForAddon(addon, title) ?: continue
            val queryId = if (isTv) {
                val s = season ?: 1
                val e = episode ?: 1
                "$rawContentId:$s:$e"
            } else {
                rawContentId
            }

            runCatching {
                val url = "${addon.baseUrl}/stream/$stremioType/$queryId.json"
                val json = JSONObject(fetchUrlText(url))
                val streamsArr = json.optJSONArray("streams") ?: return@runCatching
                for (i in 0 until minOf(streamsArr.length(), 15)) {
                    val sObj = streamsArr.optJSONObject(i) ?: continue
                    val directUrl = sObj.optString("url").trim()
                    if (!directUrl.startsWith("https://", ignoreCase = true) &&
                        !directUrl.startsWith("http://", ignoreCase = true)
                    ) {
                        // Skip P2P infoHash-only or externalUrl entries that ExoPlayer cannot stream directly
                        continue
                    }
                    val headers = sanitizeHeaders(
                        sObj.optJSONObject("behaviorHints")
                            ?.optJSONObject("proxyHeaders")
                            ?.optJSONObject("request")
                    )
                    val sName = sObj.optString("name").ifBlank { addon.name }.trim()
                    val sDesc = sObj.optString("description")
                        .ifBlank { sObj.optString("title") }
                        .ifBlank { "Direct HTTP stream" }
                        .trim()
                    out.add(
                        StremioStreamItem(
                            addonName = addon.name,
                            title = sName,
                            description = sDesc,
                            url = directUrl,
                            headers = headers,
                            isPlayableDirect = true
                        )
                    )
                }
            }
        }
        out
    }

    private fun resolveStremioIdForAddon(addon: StremioAddon, title: MediaTitle): String? {
        val prefixes = addon.idPrefixes
        val imdb = title.imdbId?.takeIf { it.startsWith("tt") }
        val tmdb = title.tmdbId?.let { "tmdb:$it" }
        if (imdb != null && (prefixes.isEmpty() || prefixes.any { imdb.startsWith(it) })) {
            return imdb
        }
        if (tmdb != null && prefixes.any { it.equals("tmdb:", ignoreCase = true) }) {
            return tmdb
        }
        return null
    }

    private fun sanitizeHeaders(raw: JSONObject?): Map<String, String> {
        if (raw == null) return emptyMap()
        val result = LinkedHashMap<String, String>()
        val keys = raw.keys()
        while (keys.hasNext() && result.size < MAX_HEADERS) {
            val k = keys.next().trim()
            if (k.isBlank() || k.lowercase() in BLOCKED_HEADERS) continue
            if (k.any { it == '\r' || it == '\n' || it == '\u0000' }) continue
            val v = raw.optString(k, "").trim()
            if (v.isBlank() || v.length > MAX_HEADER_VALUE_LEN) continue
            if (v.any { it == '\r' || it == '\n' || it == '\u0000' }) continue
            result[k] = v
        }
        return result
    }

    fun serializeAddons(addons: List<StremioAddon>): String {
        val arr = JSONArray()
        addons.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("name", a.name)
                put("description", a.description)
                put("manifestUrl", a.manifestUrl)
                put("baseUrl", a.baseUrl)
                put("types", JSONArray(a.types))
                put("resources", JSONArray(a.resources))
                put("idPrefixes", JSONArray(a.idPrefixes))
                put("enabled", a.enabled)
                val cats = JSONArray()
                a.catalogs.forEach { c ->
                    cats.put(JSONObject().apply {
                        put("type", c.type)
                        put("id", c.id)
                        put("name", c.name)
                        put("requiresSearch", c.requiresSearch)
                    })
                }
                put("catalogs", cats)
            })
        }
        return arr.toString()
    }

    fun deserializeAddons(rawJson: String): List<StremioAddon> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val catsArr = o.optJSONArray("catalogs")
                    val cats = buildList {
                        if (catsArr != null) {
                            for (k in 0 until catsArr.length()) {
                                val c = catsArr.optJSONObject(k) ?: continue
                                add(
                                    StremioCatalogRef(
                                        type = c.optString("type"),
                                        id = c.optString("id"),
                                        name = c.optString("name"),
                                        requiresSearch = c.optBoolean("requiresSearch", false)
                                    )
                                )
                            }
                        }
                    }
                    add(
                        StremioAddon(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            description = o.optString("description"),
                            manifestUrl = o.optString("manifestUrl"),
                            baseUrl = o.optString("baseUrl"),
                            types = parseStringArray(o.optJSONArray("types")),
                            resources = parseStringArray(o.optJSONArray("resources")),
                            idPrefixes = parseStringArray(o.optJSONArray("idPrefixes")),
                            catalogs = cats,
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) add(s)
            }
        }
    }

    private fun paletteFor(seed: Int): Triple<Color, Color, Color> {
        val palettes = listOf(
            Triple(Color(0xFF1E1636), Color(0xFF0D0A1A), Color(0xFF8A5AAB)),
            Triple(Color(0xFF152538), Color(0xFF0A111A), Color(0xFF4CA8FF)),
            Triple(Color(0xFF1F271B), Color(0xFF0E130B), Color(0xFF66D17A))
        )
        return palettes[(seed and 0x7FFFFFFF) % palettes.size]
    }
}
