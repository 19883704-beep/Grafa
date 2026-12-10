package com.example.core.util

import com.example.core.model.CatalogTitle
import com.example.core.model.ContinueWatchingEntry
import com.example.core.model.MediaCategory
import com.example.core.model.MetadataSource
import com.example.core.model.SeriesGroup
import com.example.core.model.VideoItem

object CatalogGrouper {

    private val dashSeparators = listOf(" - ", " – ", " — ", ": ")

    fun buildCatalogTitles(videos: List<VideoItem>): List<CatalogTitle> {
        if (videos.isEmpty()) return emptyList()

        val canonicalBaseByUri = resolveCanonicalBases(videos)
        val baseCounts = canonicalBaseByUri.values
            .map { it.lowercase() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()

        return videos
            .groupBy { item ->
                val base = canonicalBaseByUri[item.uri].orEmpty()
                val normalized = base.lowercase()
                val isEpisodic = isVideoEpisodic(item) ||
                    (normalized.isNotBlank() && (baseCounts[normalized] ?: 0) > 1 && !isExplicitMovie(item))

                if (isEpisodic && normalized.isNotBlank()) {
                    "series_$normalized"
                } else {
                    "movie_${item.uri}"
                }
            }
            .map { (groupKey, rawItems) ->
                val hintByUri = rawItems.associate { item ->
                    val fileHint = FormatUtils.extractEpisodeHint(item.fileName, item.folderName)
                    val titleHint = FormatUtils.extractEpisodeHint(item.title, item.folderName)
                    item.uri to FormatUtils.EpisodeCodeHint(
                        seasonNumber = item.seasonNumber ?: fileHint.seasonNumber ?: titleHint.seasonNumber,
                        episodeNumber = item.episodeNumber ?: fileHint.episodeNumber ?: titleHint.episodeNumber,
                    )
                }
                val distinctSeasons = hintByUri.values.mapNotNull { it.seasonNumber }.distinct()
                val singleSeasonFallback = if (distinctSeasons.size <= 1) {
                    distinctSeasons.firstOrNull() ?: 1
                } else {
                    Int.MAX_VALUE
                }
                val ordered = rawItems.sortedWith(
                    compareBy<VideoItem>(
                        { hintByUri[it.uri]?.seasonNumber ?: singleSeasonFallback },
                        { hintByUri[it.uri]?.episodeNumber ?: Int.MAX_VALUE },
                        { it.fileName.lowercase() },
                        { it.title.lowercase() },
                    ),
                )
                val first = ordered.first()
                val dominantCategory = resolveGroupCategory(ordered)
                val baseTitle = canonicalBaseByUri[first.uri].orEmpty()
                val displayTitle = if (ordered.size == 1 && dominantCategory == MediaCategory.MOVIES) {
                    first.title
                } else {
                    baseTitle.ifBlank { first.folderName }
                }

                val prioritized = ordered.sortedWith(
                    compareByDescending<VideoItem> { it.isMetadataLocked }
                        .thenByDescending { it.identificationConfidence },
                )
                val coverItem = prioritized.firstOrNull { !it.posterRemoteUrl.isNullOrBlank() }
                    ?: ordered.firstOrNull { !it.posterRemoteUrl.isNullOrBlank() }
                    ?: prioritized.firstOrNull { !it.thumbnailPath.isNullOrBlank() }
                    ?: ordered.firstOrNull { !it.thumbnailPath.isNullOrBlank() }
                    ?: first

                val synopsis = prioritized.firstNotNullOfOrNull { it.synopsis?.takeIf(String::isNotBlank) }
                val studioOrAuthor = prioritized.firstNotNullOfOrNull { it.studioOrAuthor?.takeIf(String::isNotBlank) }
                val genres = prioritized.firstNotNullOfOrNull { it.genres?.takeIf(String::isNotBlank) }
                val releaseYear = prioritized.firstNotNullOfOrNull { it.releaseYear }

                val totalDuration = ordered.sumOf { it.durationMs.coerceAtLeast(0L) }
                val overallProgress = ordered.map { it.progressFraction }.average().toFloat().coerceIn(0f, 1f)
                val lastActivityMs = ordered.maxOf { maxOf(it.lastPlayedAt, it.dateAddedMs) }

                CatalogTitle(
                    groupKey = groupKey,
                    displayTitle = displayTitle,
                    category = dominantCategory,
                    episodes = ordered,
                    synopsis = synopsis,
                    studioOrAuthor = studioOrAuthor,
                    genres = genres,
                    releaseYear = releaseYear,
                    coverThumbnailPath = coverItem.thumbnailPath,
                    coverPosterRemoteUrl = coverItem.posterRemoteUrl,
                    accentColorArgb = coverItem.accentColorArgb,
                    totalDurationMs = totalDuration,
                    overallProgress = overallProgress,
                    lastActivityMs = lastActivityMs,
                )
            }
            .sortedByDescending { it.lastActivityMs }
    }

    fun buildSeriesGroups(candidates: List<VideoItem>): List<SeriesGroup> {
        if (candidates.isEmpty()) return emptyList()
        return buildCatalogTitles(candidates)
            .filter { it.category == MediaCategory.SERIES || it.category == MediaCategory.ANIME }
            .map { title ->
                SeriesGroup(
                    groupKey = title.groupKey,
                    displayTitle = title.displayTitle,
                    episodes = title.episodes,
                    coverThumbnailPath = title.coverThumbnailPath,
                    coverPosterRemoteUrl = title.coverPosterRemoteUrl,
                    accentColorArgb = title.accentColorArgb,
                    totalDurationMs = title.totalDurationMs,
                    overallProgress = title.overallProgress,
                )
            }
            .sortedBy { it.displayTitle.lowercase() }
    }

    fun buildContinueWatching(catalogTitles: List<CatalogTitle>): List<ContinueWatchingEntry> {
        return catalogTitles
            .mapNotNull { title ->
                val activeEpisode = title.episodes
                    .filter { it.lastPlayedAt > 0L && it.lastPositionMs > 3_000L && it.progressFraction < 0.96f }
                    .maxByOrNull { it.lastPlayedAt }
                    ?: return@mapNotNull null
                ContinueWatchingEntry(
                    catalogTitle = title,
                    activeVideo = activeEpisode,
                )
            }
            .sortedByDescending { it.activeVideo.lastPlayedAt }
    }

    fun selectFeaturedTitle(
        catalogTitles: List<CatalogTitle>,
        categoryFilter: MediaCategory,
    ): CatalogTitle? {
        val pool = if (categoryFilter == MediaCategory.ALL) {
            catalogTitles
        } else {
            catalogTitles.filter { it.category == categoryFilter }
        }
        if (pool.isEmpty()) return null

        val inProgress = pool
            .filter { title ->
                title.episodes.any { it.lastPlayedAt > 0L && it.lastPositionMs > 3_000L && it.progressFraction < 0.96f }
            }
            .maxByOrNull { title -> title.episodes.maxOf { it.lastPlayedAt } }
        if (inProgress != null) return inProgress

        return pool.maxByOrNull { title ->
            val hasPoster = if (!title.coverPosterRemoteUrl.isNullOrBlank()) 4_000_000_000_000L else 0L
            val hasThumb = if (!title.coverThumbnailPath.isNullOrBlank()) 1_500_000_000_000L else 0L
            val hasSynopsis = if (!title.synopsis.isNullOrBlank()) 2_000_000_000_000L else 0L
            val hasStudio = if (!title.studioOrAuthor.isNullOrBlank()) 1_000_000_000_000L else 0L
            hasPoster + hasThumb + hasSynopsis + hasStudio + title.lastActivityMs
        }
    }

    private fun resolveCanonicalBases(videos: List<VideoItem>): Map<String, String> {
        val rawBaseByUri = videos.associate { item ->
            item.uri to FormatUtils.extractSeriesBaseTitle(item.title, item.folderName)
        }
        val fileBaseByUri = videos.associate { item ->
            val cleanFile = FormatUtils.cleanTitle(item.fileName)
            item.uri to FormatUtils.extractSeriesBaseTitle(cleanFile, item.folderName)
        }

        // Cross-link items in the same folderUri sharing a non-generic filename base
        // (e.g. Ep 1 identified to English title while Ep 2..N kept original/romaji filenames)
        val sameFolderFileBaseGroups = videos
            .filter { !isExplicitMovie(it) }
            .groupBy { item ->
                val fb = fileBaseByUri[item.uri].orEmpty().trim().lowercase()
                if (fb.isBlank() || FormatUtils.isGenericOrSeasonFolder(fb) || FormatUtils.isGenericEpisodeTitle(fb)) {
                    ""
                } else {
                    "${item.folderUri}::$fb"
                }
            }
            .filterKeys { it.isNotEmpty() }

        val canonicalByFileBaseBucket = mutableMapOf<String, String>()
        for ((bucketKey, items) in sameFolderFileBaseGroups) {
            if (items.size >= 2 && items.any { isLikelyEpisodicItem(it) }) {
                canonicalByFileBaseBucket[bucketKey] = pickPreferredSeriesTitle(
                    items = items,
                    baseByUri = rawBaseByUri,
                    fallback = fileBaseByUri[items.first().uri].orEmpty(),
                )
            }
        }

        val effectiveBaseByUri = videos.associate { item ->
            val fb = fileBaseByUri[item.uri].orEmpty().trim().lowercase()
            val mapped = canonicalByFileBaseBucket["${item.folderUri}::$fb"]
                ?: rawBaseByUri[item.uri].orEmpty()
            item.uri to mapped
        }

        // Consolidate dedicated single-series folders (including numeric/generic episode filenames
        // like "01.mkv" or "Capítulo 2.mkv" before duration extraction or with partial metadata)
        val dedicatedFolderGroups = videos
            .filter { !isExplicitMovie(it) && !FormatUtils.isGenericOrSeasonFolder(it.folderName) }
            .groupBy { "${it.folderUri}::${it.folderName.trim().lowercase()}" }

        val dedicatedFolderCanonicalTitle = mutableMapOf<String, String>()
        val dedicatedFolderIsSingleSeries = mutableMapOf<String, Boolean>()
        for ((folderKey, items) in dedicatedFolderGroups) {
            val folderClean = FormatUtils.cleanTitle(items.first().folderName).trim()
            val folderLower = folderClean.lowercase()
            val hasEpisodicSibling = items.any { isLikelyEpisodicItem(it) }
            if (!hasEpisodicSibling && items.size < 2) continue

            val distinctShowBases = items.mapNotNull { item ->
                val base = effectiveBaseByUri[item.uri].orEmpty().trim()
                val candidate = extractPrefixBeforeSeparator(base) ?: base
                candidate.takeIf {
                    it.isNotBlank() &&
                        !FormatUtils.isGenericEpisodeTitle(it) &&
                        !FormatUtils.isGenericOrSeasonFolder(it)
                }?.lowercase()
            }.distinct()

            val folderMatchesShow = items.any { item ->
                val raw = effectiveBaseByUri[item.uri].orEmpty().lowercase()
                val fileRaw = fileBaseByUri[item.uri].orEmpty().lowercase()
                raw == folderLower || raw.startsWith("$folderLower ") || raw.startsWith("$folderLower -") ||
                    fileRaw == folderLower || fileRaw.startsWith("$folderLower ") || fileRaw.startsWith("$folderLower -")
            }

            if (folderMatchesShow || distinctShowBases.size <= 1) {
                dedicatedFolderIsSingleSeries[folderKey] = true
                dedicatedFolderCanonicalTitle[folderKey] = pickPreferredSeriesTitle(
                    items = items,
                    baseByUri = effectiveBaseByUri,
                    fallback = folderClean,
                    preferTitleMatching = if (folderMatchesShow) folderClean else null,
                )
            }
        }

        val episodicRawBases = videos
            .filter { isLikelyEpisodicItem(it) }
            .mapNotNull { effectiveBaseByUri[it.uri]?.trim()?.takeIf(String::isNotBlank) }
            .map { it.lowercase() }
            .toSet()

        val prefixCounts = videos
            .filter { isLikelyEpisodicItem(it) }
            .mapNotNull { item ->
                extractPrefixBeforeSeparator(effectiveBaseByUri[item.uri].orEmpty())?.lowercase()
            }
            .groupingBy { it }
            .eachCount()

        return videos.associate { item ->
            val rawBase = effectiveBaseByUri[item.uri].orEmpty()
            val folderKey = "${item.folderUri}::${item.folderName.trim().lowercase()}"
            val inSingleShowFolder = dedicatedFolderIsSingleSeries[folderKey] == true
            val isGenericEp = FormatUtils.isGenericEpisodeTitle(item.title, item.fileName)
            if (!isLikelyEpisodicItem(item) && !(inSingleShowFolder && !isExplicitMovie(item) && isGenericEp)) {
                return@associate item.uri to rawBase
            }

            val folderIsDedicated = !FormatUtils.isGenericOrSeasonFolder(item.folderName)
            val folderClean = if (folderIsDedicated) FormatUtils.cleanTitle(item.folderName).trim() else ""
            val dashPrefix = extractPrefixBeforeSeparator(rawBase)
            val bucketFb = fileBaseByUri[item.uri].orEmpty().trim().lowercase()
            val bucketMatched = canonicalByFileBaseBucket["${item.folderUri}::$bucketFb"]

            val consolidated = when {
                bucketMatched != null -> bucketMatched

                inSingleShowFolder && !isExplicitMovie(item) ->
                    dedicatedFolderCanonicalTitle[folderKey] ?: folderClean

                folderIsDedicated &&
                    dashPrefix != null &&
                    dashPrefix.equals(folderClean, ignoreCase = true) -> folderClean

                dashPrefix != null &&
                    (dashPrefix.lowercase() in episodicRawBases || (prefixCounts[dashPrefix.lowercase()] ?: 0) >= 2) ->
                    dashPrefix

                else -> rawBase
            }

            item.uri to consolidated
        }
    }

    private fun pickPreferredSeriesTitle(
        items: List<VideoItem>,
        baseByUri: Map<String, String>,
        fallback: String,
        preferTitleMatching: String? = null,
    ): String {
        val candidates = items.mapNotNull { item ->
            val raw = baseByUri[item.uri].orEmpty().trim()
            val clean = extractPrefixBeforeSeparator(raw) ?: raw
            if (clean.isBlank() ||
                FormatUtils.isGenericEpisodeTitle(clean) ||
                FormatUtils.isGenericOrSeasonFolder(clean)
            ) {
                null
            } else {
                item to clean
            }
        }
        if (candidates.isEmpty()) return fallback

        val best = candidates.maxWithOrNull(
            compareBy<Pair<VideoItem, String>>(
                { (item, _) -> if (item.isMetadataLocked) 1 else 0 },
                { (item, _) -> if (item.metadataSource != MetadataSource.LOCAL) 1 else 0 },
                { (item, _) -> item.identificationConfidence },
                { (_, title) ->
                    if (preferTitleMatching != null && title.equals(preferTitleMatching, ignoreCase = true)) 1 else 0
                },
                { (_, title) -> -title.length },
            ),
        )
        return best?.second ?: fallback
    }

    private fun extractPrefixBeforeSeparator(base: String): String? {
        for (sep in dashSeparators) {
            val idx = base.indexOf(sep)
            if (idx >= 2) {
                val prefix = base.substring(0, idx).trim()
                if (prefix.length >= 2 && !prefix.all { it.isDigit() }) {
                    return prefix
                }
            }
        }
        return null
    }

    private fun isExplicitMovie(item: VideoItem): Boolean {
        return item.detectedCategory == MediaCategory.MOVIES &&
            item.seasonNumber == null &&
            item.episodeNumber == null
    }

    private fun isLikelyEpisodicItem(item: VideoItem): Boolean {
        if (isExplicitMovie(item)) return false
        return isVideoEpisodic(item) ||
            FormatUtils.isGenericEpisodeTitle(item.title, item.fileName)
    }

    private fun isVideoEpisodic(item: VideoItem): Boolean {
        return item.inferredCategory == MediaCategory.SERIES ||
            item.inferredCategory == MediaCategory.ANIME ||
            item.seasonNumber != null ||
            item.episodeNumber != null
    }

    private fun resolveGroupCategory(items: List<VideoItem>): MediaCategory {
        val categories = items.map { it.inferredCategory }
        val animeCount = categories.count { it == MediaCategory.ANIME }
        val seriesCount = categories.count { it == MediaCategory.SERIES }
        return when {
            animeCount > 0 && animeCount >= seriesCount -> MediaCategory.ANIME
            seriesCount > 0 || items.size > 1 -> MediaCategory.SERIES
            else -> MediaCategory.MOVIES
        }
    }
}
