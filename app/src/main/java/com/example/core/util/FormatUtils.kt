package com.example.core.util

import java.util.Locale

object FormatUtils {
    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSeconds = ms / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatWatchTimeHuman(ms: Long): String {
        if (ms <= 0L) return "0 min"
        val totalMinutes = ms / 60_000L
        if (totalMinutes < 1L) {
            val secs = (ms / 1000L).coerceAtLeast(1L)
            return "$secs s"
        }
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "$hours h $minutes min"
            hours > 0L -> "$hours h"
            else -> "$minutes min"
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun cleanTitle(fileName: String): String {
        val withoutExt = fileName.substringBeforeLast('.')
        return withoutExt
            .replace('.', ' ')
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifEmpty { fileName }
    }

    private val genericFolderNames = setOf(
        "descargas", "download", "downloads", "movies", "peliculas", "películas",
        "series", "anime", "animes", "camera", "whatsapp video", "demo",
        "archivos abiertos", "dispositivo", "videos", "video", "dcim",
        "ovas", "ova", "extras", "especiales", "specials", "capitulos", "capítulos",
        "episodios", "episodes",
    )

    private val seasonFolderRegex = Regex(
        """(?i)^(?:temporada|season|temp\.?|t|s)\s*0*(\d{1,2})(?:\s*[-–—:].*)?$""",
    )
    private val knownMediaExtRegex = Regex("""(?i)\.(mp4|mkv|webm|mov|avi|m4v|ts|flv|3gp|wmv|srt|vtt|ass|ssa)$""")
    private val releaseTagsRegex = Regex(
        """(?i)\b(2160p|1440p|1080p|720p|480p|360p|4k|uhd|fhd|hdr10?|dolby|h\.?26[45]|x\.?26[45]|hevc|av1|vp9|webrip|web[\s._-]?dl|bluray|bdrip|dvdrip|hdtv|aac|flac|opus|dts|ac3|10bit|8bit|dual|latino|castellano|espa[ñn]ol|spanish|vose|sub[\s._-]?esp|subtitulado|subbed|sub)\b.*""",
    )
    private val genericEpisodeOnlyTitleRegex = Regex(
        """(?i)^(?:s\d{1,2}\s*[._\- ]?[ex]\s*\d{1,3}|t\d{1,2}\s*[·.\-_ ]?\s*e\d{1,3}|\d{1,2}x\d{1,3}|e\d{1,3}|(?:cap(?:[íi]tulo)?\.?|ep(?:isodio)?\.?|episode|ova|especial|special)\s*#?\d{1,4}|\d{1,4})(?:\s*[-–—:]\s*.*)?$""",
    )

    data class EpisodeCodeHint(
        val seasonNumber: Int? = null,
        val episodeNumber: Int? = null,
    )

    fun isGenericOrSeasonFolder(folderName: String?): Boolean {
        val normalized = folderName?.trim()?.lowercase().orEmpty()
        if (normalized.isBlank()) return true
        return normalized in genericFolderNames || seasonFolderRegex.matches(normalized)
    }

    fun extractSeasonFromFolderName(folderName: String?): Int? {
        val trimmed = folderName?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        return seasonFolderRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..99 }
    }

    fun isGenericEpisodeTitle(title: String, fileName: String = ""): Boolean {
        val cleaned = title
            .replace(knownMediaExtRegex, "")
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(releaseTagsRegex, "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.isNotBlank() && genericEpisodeOnlyTitleRegex.matches(cleaned)) {
            return true
        }
        if (fileName.isNotBlank()) {
            val cleanedFile = cleanTitle(fileName.replace(knownMediaExtRegex, ""))
                .replace(Regex("""\[[^\]]*]"""), " ")
                .replace(Regex("""\([^)]*\)"""), " ")
                .replace(releaseTagsRegex, "")
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (cleanedFile.isNotBlank() && genericEpisodeOnlyTitleRegex.matches(cleanedFile)) {
                return true
            }
        }
        return false
    }

    fun extractEpisodeHint(rawName: String, folderName: String? = null): EpisodeCodeHint {
        val withoutExt = rawName.replace(knownMediaExtRegex, "").trim()
        val normalized = withoutExt
            .replace('.', ' ')
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        val folderSeason = extractSeasonFromFolderName(folderName)

        if (normalized.isBlank()) {
            return EpisodeCodeHint(seasonNumber = folderSeason, episodeNumber = null)
        }

        val seasonEpMatch = Regex("""(?i)\bs(\d{1,2})\s*[._\- ]?[ex]\s*(\d{1,3})\b""").find(normalized)
        if (seasonEpMatch != null) {
            return EpisodeCodeHint(
                seasonNumber = seasonEpMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..99 } ?: folderSeason,
                episodeNumber = seasonEpMatch.groupValues[2].toIntOrNull()?.takeIf { it > 0 },
            )
        }

        val tempEpMatch = Regex("""(?i)\bt(\d{1,2})\s*[·.\-_ ]?\s*e(\d{1,3})\b""").find(normalized)
        if (tempEpMatch != null) {
            return EpisodeCodeHint(
                seasonNumber = tempEpMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..99 } ?: folderSeason,
                episodeNumber = tempEpMatch.groupValues[2].toIntOrNull()?.takeIf { it > 0 },
            )
        }

        val crossEpMatch = Regex("""(?i)\b(\d{1,2})x(\d{1,3})\b""").find(normalized)
        if (crossEpMatch != null) {
            return EpisodeCodeHint(
                seasonNumber = crossEpMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..99 } ?: folderSeason,
                episodeNumber = crossEpMatch.groupValues[2].toIntOrNull()?.takeIf { it > 0 },
            )
        }

        val explicitEpMatch = Regex(
            """(?i)\b(?:cap[íi]tulo|cap|episodio|episode|ep|e)[\s._-]*(\d{1,4})\b""",
        ).find(normalized)
        if (explicitEpMatch != null) {
            return EpisodeCodeHint(
                seasonNumber = folderSeason,
                episodeNumber = explicitEpMatch.groupValues[1].toIntOrNull()?.takeIf { it > 0 },
            )
        }

        val hashEpMatch = Regex("""(?i)(?:^|\s)#(\d{1,4})\b""").find(normalized)
        if (hashEpMatch != null) {
            return EpisodeCodeHint(
                seasonNumber = folderSeason,
                episodeNumber = hashEpMatch.groupValues[1].toIntOrNull()?.takeIf { it > 0 },
            )
        }

        val cleanedForNum = normalized
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(releaseTagsRegex, "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val pureNumber = Regex("""^0*(\d{1,3})(?:\s*[-–—:]\s*\D.*)?$""").find(cleanedForNum)
        if (pureNumber != null) {
            return EpisodeCodeHint(
                seasonNumber = folderSeason,
                episodeNumber = pureNumber.groupValues[1].toIntOrNull()?.takeIf { it > 0 },
            )
        }

        val dashEpMatch = Regex("""\s[-–—]\s*0*(\d{1,4})(?:\s|$)""").find(cleanedForNum)
        if (dashEpMatch != null) {
            val ep = dashEpMatch.groupValues[1].toIntOrNull()
            if (ep != null && ep > 0 && ep !in 1900..2099) {
                return EpisodeCodeHint(seasonNumber = folderSeason, episodeNumber = ep)
            }
        }

        val trailingNum = Regex("""\s+0*(\d{1,3})(?:\s*[-–—:]\s+\D.*|\s*)$""").find(cleanedForNum)
        if (trailingNum != null) {
            val ep = trailingNum.groupValues[1].toIntOrNull()
            if (ep != null && ep > 0) {
                return EpisodeCodeHint(seasonNumber = folderSeason, episodeNumber = ep)
            }
        }

        return EpisodeCodeHint(seasonNumber = folderSeason, episodeNumber = null)
    }

    fun extractSeriesBaseTitle(title: String, fallbackFolderName: String? = null): String {
        val stripped = title
            .replace(knownMediaExtRegex, "")
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(
                Regex(
                    """(?i)\b(s\d{1,2}\s*[._\- ]?[ex]\s*\d{1,3}|t\d{1,2}\s*[·.\-_ ]?\s*e\d{1,3}|\d{1,2}x\d{1,3}|e\d{1,3}|ep\.?\s?\d+|episode\s?\d+|episodio\s?\d+|cap\.?\s?\d+|cap[íi]tulo\s?\d+|temporada\s?\d+|temp\.?\s?\d+|season\s?\d+|\d{1,2}(?:st|nd|rd|th)\s+season|cour\s?\d+|ova\s?\d*|especial\s?\d*|special\s?\d*)\b.*""",
                ),
                "",
            )
            .replace(Regex("""(?i)\bs0?\d{1,2}\b(?:\s*[-–—:]|\s*$).*"""), "")
            .replace(Regex("""(?i)\s+#\d{1,4}(?:\s|$).*"""), "")
            .replace(Regex("""(?i)\s+[-–—]\s*\d{1,4}(?:\s|$).*"""), "")
            .replace(Regex("""\s+(?:0*\d{1,3}|1[0-8]\d{2})\s*[-–—:]\s+.*"""), "")
            .replace(releaseTagsRegex, "")
            .replace(Regex("""\s+(?:0*\d{1,3}|1[0-8]\d{2})$"""), "")
            .replace(Regex("""[-–—:\s]+$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (stripped.isNotBlank() && !stripped.all { it.isDigit() }) {
            return stripped
        }

        val cleanFolder = fallbackFolderName
            ?.trim()
            ?.takeIf { !isGenericOrSeasonFolder(it) }
            ?.let { cleanTitle(it) }

        return cleanFolder ?: stripped.ifBlank { title }
    }
}
