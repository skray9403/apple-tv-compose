package com.appletv.clone.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Immutable
data class PlaybackProgressEntry(
    val titleId: String,
    val episodeId: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
    val completed: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val remainingLabel: String
        get() {
            val remMs = (durationMs - positionMs).coerceAtLeast(0L)
            val mins = (remMs / 60_000L).coerceAtLeast(1L)
            return if (mins >= 60L) "${mins / 60L}h ${mins % 60L}m left" else "${mins}m left"
        }
}

data class PlaybackStoreSnapshot(
    val entries: Map<String, PlaybackProgressEntry> = emptyMap(),
    val watchedTitleIds: Set<String> = emptySet()
)

/**
 * Atomic, Mutex-serialized playback progress & watched-state persistence
 * (filesDir/playback_progress.json). Uses an app-scoped SupervisorJob IO scope
 * so player onDispose flushes never cancel on screen exit.
 */
object PlaybackProgressStore {
    private const val FILE_NAME = "playback_progress.json"
    private val writeMutex = Mutex()
    val appIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun canonicalKey(titleId: String, episodeId: String?): String =
        if (!episodeId.isNullOrBlank()) "$titleId::$episodeId" else titleId

    suspend fun load(context: Context): PlaybackStoreSnapshot = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) return@runCatching PlaybackStoreSnapshot()
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val entriesMap = LinkedHashMap<String, PlaybackProgressEntry>()
            val arr = root.optJSONArray("entries")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val tid = o.optString("titleId")
                    if (tid.isBlank()) continue
                    val eid = o.optString("episodeId").takeIf { it.isNotBlank() }
                    val entry = PlaybackProgressEntry(
                        titleId = tid,
                        episodeId = eid,
                        positionMs = o.optLong("positionMs", 0L).coerceAtLeast(0L),
                        durationMs = o.optLong("durationMs", 0L).coerceAtLeast(0L),
                        updatedAtMs = o.optLong("updatedAtMs", 0L),
                        completed = o.optBoolean("completed", false)
                    )
                    entriesMap[canonicalKey(tid, eid)] = entry
                }
            }
            val watchedSet = LinkedHashSet<String>()
            val wArr = root.optJSONArray("watchedIds")
            if (wArr != null) {
                for (i in 0 until wArr.length()) {
                    val id = wArr.optString(i)
                    if (id.isNotBlank()) watchedSet.add(id)
                }
            }
            PlaybackStoreSnapshot(entriesMap, watchedSet)
        }.getOrDefault(PlaybackStoreSnapshot())
    }

    fun saveAsync(
        context: Context,
        entries: Map<String, PlaybackProgressEntry>,
        watchedTitleIds: Set<String>
    ) {
        val appCtx = context.applicationContext
        val entriesCopy = entries.values.toList()
        val watchedCopy = watchedTitleIds.toList()
        appIoScope.launch {
            writeMutex.withLock {
                runCatching {
                    val root = JSONObject()
                    val arr = JSONArray()
                    entriesCopy.forEach { e ->
                        arr.put(JSONObject().apply {
                            put("titleId", e.titleId)
                            put("episodeId", e.episodeId ?: "")
                            put("positionMs", e.positionMs)
                            put("durationMs", e.durationMs)
                            put("updatedAtMs", e.updatedAtMs)
                            put("completed", e.completed)
                        })
                    }
                    root.put("entries", arr)
                    root.put("watchedIds", JSONArray(watchedCopy))

                    val tmp = File(appCtx.filesDir, "$FILE_NAME.tmp")
                    val dst = File(appCtx.filesDir, FILE_NAME)
                    tmp.writeText(root.toString(), Charsets.UTF_8)
                    tmp.renameTo(dst)
                }
            }
        }
    }
}
