package com.appletv.clone.data

data class ParsedMediaFile(
    val cleanTitle: String,
    val isTvShow: Boolean,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val year: Int? = null,
    val detectedBadges: List<String> = emptyList()
)

/**
 * Nova-inspired cascade filename parser:
 * 1. TV episode patterns (S01E02, 1x02, Season 1 Episode 2) + folder fallback
 * 2. Movie patterns (Title (2024) / Title.2024.2160p.DV.Atmos.mkv)
 * 3. Codec/HDR/Audio badge extraction from filename tokens
 */
object FilenameParser {
    private val tvSxxEyy = Regex("""(?i)[.\s_-]S(\d{1,2})[.\s_-]?E(\d{1,3})""")
    private val tvXPattern = Regex("""(?i)[.\s_-](\d{1,2})x(\d{2,3})(?:[.\s_-]|$)""")
    private val tvSeasonEp = Regex("""(?i)Season[.\s_-]?(\d{1,2})[.\s_-]+(?:Ep|Episode)[.\s_-]?(\d{1,3})""")
    private val yearPattern = Regex("""(?<!\d)(19\d{2}|20[0-3]\d)(?!\d)""")
    private val junkSplitPattern = Regex(
        """(?i)\b(2160p|1080p|720p|480p|4k|uhd|hdr10\+?|hdr|dv|dovi|dolby[.\s]?vision|atmos|ddp5\.?1|dd5\.?1|eac3|ac3|dts|truehd|x264|x265|h\.?264|h\.?265|hevc|av1|web[-.]?dl|webrip|bluray|bdrip|remux|proper|repack|aac|10bit|esub|hc|multi)\b"""
    )

    fun parse(displayName: String, relativePath: String = ""): ParsedMediaFile {
        val noExt = displayName.substringBeforeLast('.')
        val badges = extractBadgesFromName(noExt)

        // 1. Try TV episode match
        val tvMatch = tvSxxEyy.find(noExt) ?: tvXPattern.find(noExt) ?: tvSeasonEp.find(noExt)
        if (tvMatch != null) {
            val season = tvMatch.groupValues[1].toIntOrNull() ?: 1
            val episode = tvMatch.groupValues[2].toIntOrNull() ?: 1
            var rawTitle = noExt.substring(0, tvMatch.range.first)
            if (rawTitle.isBlank()) {
                // Fallback to parent folder name (e.g., Movies/Severance/Season 1/)
                val folders = relativePath.split('/').filter { it.isNotBlank() }
                rawTitle = folders.lastOrNull { !it.matches(Regex("(?i)season\\s*\\d+|movies|video|videos|downloads|dcim")) }.orEmpty()
            }
            val yearMatch = yearPattern.findAll(rawTitle).lastOrNull()
            val year = yearMatch?.groupValues?.get(1)?.toIntOrNull()
            val rawBeforeYear = if (yearMatch != null && yearMatch.range.first > 2) {
                rawTitle.substring(0, yearMatch.range.first)
            } else {
                rawTitle
            }
            val junkMatch = junkSplitPattern.find(rawBeforeYear)
            val trimmedRaw = if (junkMatch != null && junkMatch.range.first > 1) {
                rawBeforeYear.substring(0, junkMatch.range.first)
            } else {
                rawBeforeYear
            }
            val cleaned = cleanTitleString(trimmedRaw)
            return ParsedMediaFile(
                cleanTitle = cleaned.ifBlank { cleanTitleString(rawTitle) }.ifBlank { cleanTitleString(noExt) },
                isTvShow = true,
                seasonNumber = season,
                episodeNumber = episode,
                year = year,
                detectedBadges = badges
            )
        }

        // 2. Movie match
        val yearMatch = yearPattern.findAll(noExt).lastOrNull()
        val year = yearMatch?.groupValues?.get(1)?.toIntOrNull()
        val rawBeforeYear = if (yearMatch != null && yearMatch.range.first > 2) {
            noExt.substring(0, yearMatch.range.first)
        } else {
            noExt
        }
        val junkMatch = junkSplitPattern.find(rawBeforeYear)
        val rawTitle = if (junkMatch != null && junkMatch.range.first > 1) {
            rawBeforeYear.substring(0, junkMatch.range.first)
        } else {
            rawBeforeYear
        }
        return ParsedMediaFile(
            cleanTitle = cleanTitleString(rawTitle).ifBlank { cleanTitleString(noExt) },
            isTvShow = false,
            year = year,
            detectedBadges = badges
        )
    }

    private fun cleanTitleString(raw: String): String {
        return raw
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""[()\[\]{}]"""), " ")
            .replace('.', ' ')
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun extractBadgesFromName(name: String): List<String> {
        val u = name.uppercase()
        val out = linkedSetOf<String>()
        if (u.contains("2160P") || u.contains("4K") || u.contains("UHD")) out.add("4K")
        else if (u.contains("1080P") || u.contains("720P")) out.add("HD")
        if (u.contains("DOVI") || u.contains("DOLBY.VISION") || u.contains("DOLBY VISION") || Regex("""\bDV\b""").containsMatchIn(u)) {
            out.add("Dolby Vision")
        } else if (u.contains("HDR10+")) {
            out.add("HDR10+")
        } else if (u.contains("HDR")) {
            out.add("HDR")
        }
        if (u.contains("ATMOS")) out.add("Dolby Atmos")
        if (u.contains("ESUB") || u.contains("SUB")) out.add("CC")
        return out.toList()
    }
}
