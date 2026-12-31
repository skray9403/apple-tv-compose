package com.appletv.clone.player

import com.appletv.clone.data.ExtraClip
import com.appletv.clone.data.MediaTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class ResolvedTrailerStream(
    val videoUrl: String,
    val audioUrl: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val qualityLabel: String = ""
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

            // 1. Prefer adaptive video-only (up to 1080p) + best audio -> ExoPlayer MergingMediaSource
            val bestAudio = info.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                        it.format == MediaFormat.M4A
                    }.thenByDescending { it.averageBitrate }
                )
                .firstOrNull()

            if (bestAudio != null) {
                val bestVideoOnly = info.videoOnlyStreams
                    .filter { !it.content.isNullOrBlank() && it.height in 1..1080 }
                    .sortedWith(
                        compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                            it.format == MediaFormat.MPEG_4
                        }.thenByDescending { it.height }
                            .thenByDescending { it.fps }
                    )
                    .firstOrNull()
                    ?: info.videoOnlyStreams
                        .filter { !it.content.isNullOrBlank() }
                        .sortedByDescending { it.height }
                        .firstOrNull()

                if (bestVideoOnly != null) {
                    val resolved = ResolvedTrailerStream(
                        videoUrl = bestVideoOnly.content,
                        audioUrl = bestAudio.content,
                        headers = defaultHeaders,
                        qualityLabel = bestVideoOnly.resolution.orEmpty()
                    )
                    cache[cleanKey] = CachedEntry(resolved, now)
                    return@runCatching resolved
                }
            }

            // 2. Fallback to muxed progressive video stream (video + audio together)
            val bestMuxed = info.videoStreams
                .filter { !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                        it.format == MediaFormat.MPEG_4
                    }.thenByDescending { it.height }
                )
                .firstOrNull()

            if (bestMuxed != null) {
                val resolved = ResolvedTrailerStream(
                    videoUrl = bestMuxed.content,
                    audioUrl = null,
                    headers = defaultHeaders,
                    qualityLabel = bestMuxed.resolution.orEmpty()
                )
                cache[cleanKey] = CachedEntry(resolved, now)
                return@runCatching resolved
            }

            // 3. Fallback to HLS manifest if available
            val hls = info.hlsUrl
            if (!hls.isNullOrBlank()) {
                val resolved = ResolvedTrailerStream(
                    videoUrl = hls,
                    audioUrl = null,
                    headers = defaultHeaders,
                    qualityLabel = "HLS"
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
        return parent.copy(
            id = "trailer_${clip.youtubeKey ?: clip.id}",
            title = clip.title,
            eyebrow = if (clip.isBonus) "BONUS" else "TRAILER",
            runtimeLabel = stream.qualityLabel.ifBlank { clip.durationLabel },
            episodes = emptyList(),
            localUri = stream.videoUrl,
            secondaryAudioUri = stream.audioUrl,
            streamHeaders = stream.headers,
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
