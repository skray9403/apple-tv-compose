package com.appletv.clone.player

import com.appletv.clone.data.ExtraClip
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.QualityOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.VideoStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class ResolvedTrailerStream(
    val videoUrl: String,
    val audioUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val qualityLabel: String = "",
    val height: Int = 0,
    val isHdr: Boolean = false,
    val videoTitle: String = "",
    val uploaderName: String = "",
    val qualityOptions: List<QualityOption> = emptyList()
)

object TrailerStreamResolver {
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val CACHE_TTL_MS = 15L * 60L * 1000L

    private data class CachedEntry(val stream: ResolvedTrailerStream, val cachedAtMs: Long)

    private val initialized = AtomicBoolean(false)
    private val cache = ConcurrentHashMap<String, CachedEntry>()

    private fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            NewPipe.init(SimpleHttpDownloader)
        }
    }

    private fun isStreamHdr(stream: VideoStream): Boolean {
        val res = stream.resolution.orEmpty()
        val codec = stream.codec.orEmpty().lowercase()
        return res.contains("HDR", ignoreCase = true) ||
            codec.contains("vp9.2") ||
            codec.contains("vp09.02") ||
            codec.contains("av01.0.09") ||
            codec.contains("av01.0.12")
    }

    private fun formatQualityOption(
        stream: VideoStream,
        audioUrl: String?
    ): QualityOption {
        val h = stream.height.coerceAtLeast(0)
        val fps = stream.fps.coerceAtLeast(0)
        val hdr = isStreamHdr(stream)
        val baseLabel = when {
            h >= 2160 -> "2160p (4K)"
            h > 0 -> "${h}p"
            else -> stream.resolution.orEmpty().ifBlank { "Auto" }
        }
        val label = buildString {
            append(baseLabel)
            if (fps >= 50) append(" $fps")
            if (hdr) append(" HDR")
        }
        val fmtName = when (stream.format) {
            MediaFormat.MPEG_4 -> "MP4"
            MediaFormat.WEBM -> "VP9/WebM"
            else -> stream.format?.name ?: "Video"
        }
        val detail = listOfNotNull(
            if (fps > 0) "${fps}fps" else null,
            fmtName,
            if (hdr) "HDR" else null,
            if (audioUrl != null) "DASH" else "Muxed"
        ).joinToString(" · ")
        return QualityOption(
            label = label,
            detail = detail,
            height = h,
            fps = fps,
            videoUrl = stream.content,
            audioUrl = audioUrl,
            isHdr = hdr
        )
    }

    suspend fun resolve(youtubeKey: String): Result<ResolvedTrailerStream> = withContext(Dispatchers.IO) {
        val cleanKey = youtubeKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Missing YouTube video ID"))
        }

        val now = System.currentTimeMillis()
        cache[cleanKey]?.let { entry ->
            if (now - entry.cachedAtMs < CACHE_TTL_MS) {
                return@withContext Result.success(entry.stream)
            }
        }

        runCatching {
            ensureInitialized()
            val watchUrl = "https://www.youtube.com/watch?v=$cleanKey"
            val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
            val defaultHeaders = mapOf("User-Agent" to USER_AGENT)
            val realTitle = info.name.orEmpty().trim()
            val uploader = info.uploaderName.orEmpty().trim()

            val bestAudio = info.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<AudioStream> { it.format == MediaFormat.M4A }
                        .thenByDescending { it.averageBitrate }
                )
                .firstOrNull()

            // Collect deduplicated quality options (up to 4K/2160p), preferring MP4 at each height
            val byKey = linkedMapOf<String, QualityOption>()

            if (bestAudio != null) {
                info.videoOnlyStreams
                    .filter { !it.content.isNullOrBlank() && it.height in 144..2160 }
                    .sortedWith(
                        compareByDescending<VideoStream> { it.height }
                            .thenByDescending { it.format == MediaFormat.MPEG_4 }
                            .thenByDescending { it.fps }
                    )
                    .forEach { vs ->
                        val dedupKey = "${vs.height}_${if (isStreamHdr(vs)) "hdr" else "sdr"}"
                        if (!byKey.containsKey(dedupKey)) {
                            byKey[dedupKey] = formatQualityOption(vs, bestAudio.content)
                        }
                    }
            }

            // Add muxed streams for any resolution not already covered
            info.videoStreams
                .filter { !it.content.isNullOrBlank() && it.height >= 144 }
                .sortedWith(
                    compareByDescending<VideoStream> { it.height }
                        .thenByDescending { it.format == MediaFormat.MPEG_4 }
                )
                .forEach { vs ->
                    val dedupKey = "${vs.height}_${if (isStreamHdr(vs)) "hdr" else "sdr"}"
                    if (!byKey.containsKey(dedupKey)) {
                        byKey[dedupKey] = formatQualityOption(vs, null)
                    }
                }

            val allOptions = byKey.values.sortedWith(
                compareByDescending<QualityOption> { it.height }
                    .thenByDescending { it.fps }
            )

            // Default to best <= 1080p for fast startup; user can switch to 1440p/4K or lower anytime
            val preferred = allOptions.firstOrNull { it.height in 1..1080 && !it.isHdr }
                ?: allOptions.firstOrNull { it.height in 1..1080 }
                ?: allOptions.firstOrNull()

            if (preferred != null) {
                val resolved = ResolvedTrailerStream(
                    videoUrl = preferred.videoUrl,
                    audioUrl = preferred.audioUrl,
                    headers = defaultHeaders,
                    qualityLabel = preferred.label,
                    height = preferred.height,
                    isHdr = preferred.isHdr,
                    videoTitle = realTitle,
                    uploaderName = uploader,
                    qualityOptions = allOptions
                )
                cache[cleanKey] = CachedEntry(resolved, now)
                return@runCatching resolved
            }

            // Fallback to HLS manifest if available
            val hls = info.hlsUrl
            if (!hls.isNullOrBlank()) {
                val resolved = ResolvedTrailerStream(
                    videoUrl = hls,
                    audioUrl = null,
                    headers = defaultHeaders,
                    qualityLabel = "Auto (HLS)",
                    height = 0,
                    isHdr = false,
                    videoTitle = realTitle,
                    uploaderName = uploader,
                    qualityOptions = emptyList()
                )
                cache[cleanKey] = CachedEntry(resolved, now)
                return@runCatching resolved
            }

            throw IOException("No playable trailer streams found")
        }
    }

    fun buildTrailerMediaTitle(
        parent: MediaTitle,
        clip: ExtraClip,
        stream: ResolvedTrailerStream
    ): MediaTitle {
        val thumbUrl = clip.youtubeKey?.takeIf { it.isNotBlank() }?.let {
            "https://img.youtube.com/vi/$it/hqdefault.jpg"
        }
        val cleanSubtitle = listOfNotNull(
            stream.uploaderName.takeIf { it.isNotBlank() },
            stream.qualityLabel.takeIf { it.isNotBlank() }
        ).joinToString(" · ").ifBlank { if (clip.isBonus) "Bonus Clip" else "Trailer" }

        val realBadges = buildList {
            if (stream.height >= 2160) add("4K")
            if (stream.isHdr) add("HDR")
        }

        return parent.copy(
            id = "trailer_${clip.youtubeKey ?: clip.id}",
            title = stream.videoTitle.ifBlank { clip.title },
            eyebrow = if (clip.isBonus) "BONUS" else "TRAILER",
            rating = "",
            runtimeLabel = stream.qualityLabel.ifBlank { clip.durationLabel },
            synopsis = stream.uploaderName.takeIf { it.isNotBlank() }
                ?.let { "${clip.title} · $it" }
                ?: clip.title,
            badges = realBadges,
            contentAdvisory = "",
            episodes = emptyList(),
            localUri = stream.videoUrl,
            fileName = cleanSubtitle,
            secondaryAudioUri = stream.audioUrl,
            streamHeaders = stream.headers,
            qualityOptions = stream.qualityOptions,
            sourceType = "TRAILER",
            backdropUrl = thumbUrl ?: parent.backdropUrl,
            resumeProgress = 0f,
            resumeRemaining = null
        )
    }

    private object SimpleHttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            val httpMethod = request.httpMethod()
            val url = request.url()
            val headers = request.headers()
            val dataToSend = request.dataToSend()

            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = httpMethod
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                headers.forEach { (headerName, headerValues) ->
                    if (headerValues.isNotEmpty()) {
                        setRequestProperty(headerName, headerValues.joinToString(", "))
                    }
                }
            }

            if (dataToSend != null && dataToSend.isNotEmpty()) {
                conn.doOutput = true
                conn.outputStream.use { it.write(dataToSend) }
            }

            val responseCode = conn.responseCode
            if (responseCode == 429) {
                conn.disconnect()
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }

            val responseMessage = conn.responseMessage ?: ""
            val stream = if (responseCode in 200..399) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""

            val responseHeaders = linkedMapOf<String, MutableList<String>>()
            conn.headerFields?.forEach { (key, values) ->
                if (key != null && values != null) {
                    responseHeaders[key] = values.toMutableList()
                }
            }
            val latestUrl = conn.url?.toString() ?: url
            conn.disconnect()

            return Response(responseCode, responseMessage, responseHeaders, body, latestUrl)
        }
    }
}
