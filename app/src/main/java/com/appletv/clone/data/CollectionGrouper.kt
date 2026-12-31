package com.appletv.clone.data

import androidx.compose.runtime.Immutable

@Immutable
data class MediaCollection(
    val id: String,
    val name: String,
    val items: List<MediaTitle>,
    val posterUrl: String? = null,
    val backdropUrl: String? = null
)

/**
 * Automatic offline franchise & movie collection grouper (Milestone 2 / v24).
 * Groups 2+ titles sharing a franchise prefix (e.g. "Harry Potter", "Dune",
 * "The Lord of the Rings", "John Wick") in chronological watch order.
 */
object CollectionGrouper {

    private val subtitleSplitRegex = Regex("""(?i)\s*(?::|\s-\s|\sand\sthe\s|\s&\sthe\s|\sPart\s+(?:\d+|I|II|III|IV|V|VI|One|Two|Three)\b|\sChapter\s+(?:\d+|I|II|III|IV|V)\b|\sEpisode\s+(?:\d+|I|II|III|IV|V|VI|VII|VIII|IX)\b)""")
    private val trailingSequelNumRegex = Regex("""(?i)\s+(?:\d{1,2}|II|III|IV|V|VI|VII|VIII|IX|X)$""")

    fun franchiseKey(rawTitle: String): String {
        val cleaned = rawTitle.trim()
        if (cleaned.length < 3) return ""
        val beforeSub = subtitleSplitRegex.split(cleaned, limit = 2).firstOrNull()?.trim().orEmpty()
        val stripped = trailingSequelNumRegex.replace(beforeSub, "").trim()
        val candidate = if (stripped.length >= 3) stripped else beforeSub
        return candidate.lowercase()
            .replace(Regex("""[^a-z0-9\s]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun displayNameFor(titles: List<MediaTitle>): String {
        val first = titles.first().title.trim()
        val beforeSub = subtitleSplitRegex.split(first, limit = 2).firstOrNull()?.trim().orEmpty()
        val base = trailingSequelNumRegex.replace(beforeSub, "").trim().ifBlank { first }
        return if (base.endsWith("Collection", ignoreCase = true)) base else "$base Collection"
    }

    fun groupCollections(titles: List<MediaTitle>): List<MediaCollection> {
        if (titles.size < 2) return emptyList()
        val grouped = linkedMapOf<String, MutableList<MediaTitle>>()

        titles.forEach { item ->
            val key = franchiseKey(item.title)
            if (key.length >= 3) {
                grouped.getOrPut(key) { mutableListOf() }.add(item)
            }
        }

        return grouped.entries
            .filter { it.value.size >= 2 }
            .map { (key, list) ->
                val sorted = list.distinctBy { it.id }.sortedWith(compareBy<MediaTitle> { it.year }.thenBy { it.title })
                val lead = sorted.first()
                MediaCollection(
                    id = "col_${key.hashCode()}",
                    name = displayNameFor(sorted),
                    items = sorted,
                    posterUrl = sorted.firstNotNullOfOrNull { it.posterUrl },
                    backdropUrl = sorted.firstNotNullOfOrNull { it.backdropUrl } ?: lead.posterUrl
                )
            }
            .sortedByDescending { it.items.size }
    }
}
