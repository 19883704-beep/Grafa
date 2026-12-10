package com.example.sandbox.metadata

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import com.example.core.model.AiMetadataMode
import com.example.core.model.CoverCandidate
import com.example.core.model.EditorLookupContext
import com.example.core.model.MediaCategory
import com.example.core.model.MetadataLanguagePreference
import com.example.core.model.MetadataNetworkProfile
import com.example.core.model.MetadataSource
import com.example.core.model.UserPlayerSettings
import com.example.core.model.VideoItem
import com.example.core.model.VideoMetadataDraft
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.core.util.FormatUtils
import com.example.core.util.UriSecurityValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit

data class FilenameHints(
    val cleanQuery: String,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val releaseYear: Int?,
    val isIncoherent: Boolean,
)

data class IdentifiedMetadataOutcome(
    val draft: VideoMetadataDraft,
    val coverCandidates: List<CoverCandidate> = emptyList(),
)

data class CoverSearchOutcome(
    val candidates: List<CoverCandidate>,
    val usedAi: Boolean,
    val note: String,
)

/**
 * Cascading 4-level hardened metadata identifier with Spanish-first open catalogs,
 * fuzzy matching, query cache, connectivity pre-check, circuit breaking, and Gemini fallback:
 * Level 0: Local filename normalization & heuristics (+ user editor context)
 * Level 1: Zero-key Spanish & international catalogs (Wikipedia ES/EN, iTunes ES/US, TVMaze, AniList, Jikan MAL, Kitsu)
 * Level 2: User-keyed Gemini REST (Text + sanitized Subtitle excerpt)
 * Level 3: User-keyed Gemini REST Vision + AI Grounded Cover Rescue when free catalogs lack artwork
 */
class MetadataAgentOrchestrator(
    private val context: Context,
    private val openCatalog: OpenCatalogClient,
    private val geminiClient: GeminiRestClient,
    private val supervisor: SandboxSupervisor,
) {
    private val probeHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun getProviderHealthSnapshots(): List<ProviderHealthSnapshot> {
        val openMap = openCatalog.circuitBreaker.snapshots().associateBy { it.provider }
        val gemMap = geminiClient.circuitBreaker.snapshots().associateBy { it.provider }
        return MetadataProviderKey.entries.map { key ->
            if (key == MetadataProviderKey.GEMINI) {
                gemMap[key] ?: ProviderHealthSnapshot(key, true, 0L)
            } else {
                openMap[key] ?: ProviderHealthSnapshot(key, true, 0L)
            }
        }
    }

    fun getCachedQueryCount(): Int = openCatalog.queryCache.size()

    fun clearCatalogCache() {
        openCatalog.queryCache.clear()
        openCatalog.circuitBreaker.reset()
        geminiClient.circuitBreaker.reset()
    }

    fun resetProviderCircuitBreakers() {
        openCatalog.circuitBreaker.reset()
        geminiClient.circuitBreaker.reset()
    }

    fun extractFilenameHints(
        fileName: String,
        title: String,
        folderName: String,
    ): FilenameHints {
        val raw = fileName.substringBeforeLast('.').ifBlank { title }
        val seasonEpRegex = Regex("""(?i)\bs(\d{1,2})[\s._-]?e(\d{1,3})\b|\b(\d{1,2})x(\d{2,3})\b""")
        val epOnlyRegex = Regex("""(?i)(?:\bep?|\bcap|\bepisodio|\bcap[íi]tulo)[\s._-]*(\d{1,3})\b|\s-\s(\d{2,3})(?:\s|\[|$)""")
        val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")

        val sMatch = seasonEpRegex.find(raw)
        val season = sMatch?.let { (it.groupValues[1].ifBlank { it.groupValues[3] }).toIntOrNull() }
        val episodeFromSE = sMatch?.let { (it.groupValues[2].ifBlank { it.groupValues[4] }).toIntOrNull() }
        val epOnlyMatch = epOnlyRegex.find(raw)
        val episode = episodeFromSE ?: epOnlyMatch?.let { (it.groupValues[1].ifBlank { it.groupValues[2] }).toIntOrNull() }
        val year = yearRegex.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()

        val cleanedA = MetadataTitleMatcher.cleanSearchTitle(raw)
        val strippedBase = if (cleanedA.isNotBlank()) cleanedA else FormatUtils.extractSeriesBaseTitle(FormatUtils.cleanTitle(raw))
        val stripped = strippedBase
            .replace(yearRegex, "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val lowerBase = raw.lowercase()
        val incoherentPrefix = lowerBase.startsWith("vid_") ||
            lowerBase.startsWith("mov_") ||
            lowerBase.startsWith("img_") ||
            lowerBase.startsWith("pxl_") ||
            lowerBase.startsWith("whatsapp") ||
            lowerBase.startsWith("screen") ||
            lowerBase.startsWith("video") ||
            lowerBase.startsWith("descarga") ||
            lowerBase.startsWith("download")
        val lettersOnly = stripped.filter { it.isLetter() }
        val looksHexOrDigits = stripped.replace(" ", "").length >= 6 &&
            stripped.count { it.isDigit() } > lettersOnly.length
        val isIncoherent = incoherentPrefix || looksHexOrDigits || lettersOnly.length < 3

        val query = if (isIncoherent && folderName.isNotBlank() && !FormatUtils.isGenericOrSeasonFolder(folderName)) {
            MetadataTitleMatcher.cleanSearchTitle(folderName).ifBlank { FormatUtils.cleanTitle(folderName) }
        } else {
            stripped
        }

        return FilenameHints(
            cleanQuery = query,
            seasonNumber = season,
            episodeNumber = episode,
            releaseYear = year,
            isIncoherent = isIncoherent && query == stripped,
        )
    }

    suspend fun identifyVideo(
        video: VideoItem,
        settings: UserPlayerSettings,
        allowAi: Boolean,
        audioLanguages: List<String> = emptyList(),
        onStage: (String) -> Unit = {},
    ): SandboxResult<VideoMetadataDraft> {
        return when (val res = identifyVideoWithCovers(video, settings, allowAi, audioLanguages, null, onStage)) {
            is SandboxResult.Success -> SandboxResult.Success(res.data.draft)
            is SandboxResult.IsolatedFailure -> res
        }
    }

    suspend fun identifyVideoWithCovers(
        video: VideoItem,
        settings: UserPlayerSettings,
        allowAi: Boolean,
        audioLanguages: List<String> = emptyList(),
        editorContext: EditorLookupContext? = null,
        onStage: (String) -> Unit = {},
    ): SandboxResult<IdentifiedMetadataOutcome> {
        val rawHints = extractFilenameHints(video.fileName, video.title, video.folderName)
        val editedCleanTitle = editorContext?.editedTitle?.trim()?.takeIf { it.isNotBlank() }
        val hints = FilenameHints(
            cleanQuery = editedCleanTitle ?: rawHints.cleanQuery,
            seasonNumber = editorContext?.editedSeason ?: rawHints.seasonNumber,
            episodeNumber = editorContext?.editedEpisode ?: rawHints.episodeNumber,
            releaseYear = editorContext?.editedYear ?: rawHints.releaseYear,
            isIncoherent = if (editedCleanTitle != null) false else rawHints.isIncoherent,
        )
        val preliminaryCategory = editorContext?.editedCategory?.takeIf { it != MediaCategory.ALL }
            ?: video.inferredCategory

        if (settings.aiMetadataMode == AiMetadataMode.OFFLINE_ONLY) {
            val offlineDraft = VideoMetadataDraft(
                videoUri = video.uri,
                title = hints.cleanQuery.ifBlank { video.title },
                category = preliminaryCategory,
                synopsis = video.synopsis.orEmpty(),
                studioOrAuthor = video.studioOrAuthor.orEmpty(),
                seasonNumber = video.seasonNumber ?: hints.seasonNumber,
                episodeNumber = video.episodeNumber ?: hints.episodeNumber,
                releaseYear = video.releaseYear ?: hints.releaseYear,
                genres = video.genres.orEmpty(),
                posterRemoteUrl = video.posterRemoteUrl,
                customFileName = video.fileName,
                source = MetadataSource.LOCAL,
                confidence = if (hints.isIncoherent) 0.25f else 0.65f,
            )
            return SandboxResult.Success(IdentifiedMetadataOutcome(offlineDraft))
        }

        if (!isNetworkAvailable()) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "Sin conexión a internet. Cambia a Solo offline o conéctate para consultar catálogos.",
            )
        }

        val minConfidence = settings.metadataMinConfidence.coerceIn(0.45f, 0.90f)

        // Level 1: Zero-key public catalogs in Spanish & international databases
        if (!hints.isIncoherent && hints.cleanQuery.isNotBlank()) {
            onStage("Buscando en catálogos gratuitos en español…")
            val catalogHit = withContext(Dispatchers.IO) {
                queryOpenCatalogs(
                    video = video,
                    query = hints.cleanQuery,
                    preferredCategory = preliminaryCategory,
                    hints = hints,
                    settings = settings,
                    minConfidence = minConfidence,
                )
            }
            if (catalogHit != null) {
                supervisor.markHealthy(SandboxId.METADATA_AGENT)
                val baseTitleForCover = catalogHit.title
                    .replace(Regex("""(?i)\s+S\d{1,2}E\d{1,3}.*$"""), "")
                    .trim()
                val coverQueries = listOf(baseTitleForCover, hints.cleanQuery).distinct()
                val covers = linkedMapOf<String, CoverCandidate>()
                catalogHit.posterRemoteUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    covers[url] = CoverCandidate(url = url, sourceLabel = catalogHit.source.label, titleHint = baseTitleForCover)
                }

                if (catalogHit.posterRemoteUrl.isNullOrBlank() || (editorContext != null && covers.size < 3)) {
                    onStage("Completando carátula oficial HD…")
                    val extraCovers = withContext(Dispatchers.IO) {
                        openCatalog.collectPosterCandidates(
                            queries = coverQueries,
                            preferredCategory = catalogHit.category,
                            yearHint = catalogHit.releaseYear ?: hints.releaseYear,
                            settings = settings,
                            minConfidence = 0.48f,
                            maxCandidates = 6,
                        )
                    }
                    extraCovers.forEach { covers.putIfAbsent(it.url, it) }

                    if (covers.isEmpty() && allowAi && settings.geminiApiKey.isNotBlank()) {
                        onStage("Sitios gratis sin portada: buscando portada original con IA…")
                        val aiCovers = resolvePosterCandidatesWithAi(
                            title = baseTitleForCover.ifBlank { hints.cleanQuery },
                            originalTitle = hints.cleanQuery,
                            category = catalogHit.category,
                            year = catalogHit.releaseYear ?: hints.releaseYear,
                            studio = catalogHit.studioOrAuthor,
                            settings = settings,
                        )
                        aiCovers.forEach { covers.putIfAbsent(it.url, it) }
                    }
                }

                val finalPoster = catalogHit.posterRemoteUrl ?: covers.values.firstOrNull()?.url ?: video.posterRemoteUrl
                val finalDraft = catalogHit.copy(posterRemoteUrl = finalPoster)
                return SandboxResult.Success(
                    IdentifiedMetadataOutcome(
                        draft = finalDraft,
                        coverCandidates = covers.values.toList(),
                    ),
                )
            }
        }

        // Level 2 & 3: Gemini REST Agent (User API Key from Settings)
        val canUseGemini = allowAi && settings.geminiApiKey.isNotBlank()
        if (!canUseGemini) {
            val reason = if (settings.geminiApiKey.isBlank()) {
                "Sin coincidencia suficiente (≥${(minConfidence * 100).toInt()}%) en catálogos gratis. Configura tu Gemini API Key para nombres difíciles o fotogramas."
            } else {
                "Sin coincidencia (≥${(minConfidence * 100).toInt()}%) en catálogos gratis y Gemini está en modo manual."
            }
            return SandboxResult.IsolatedFailure(SandboxId.METADATA_AGENT, reason)
        }

        onStage(
            if (hints.isIncoherent && settings.enableVisualFrameFallback) {
                "Nombre incoherente: extrayendo fotogramas seguros para Gemini…"
            } else {
                "Consultando Agente Gemini…"
            },
        )

        val subtitleSample = withContext(Dispatchers.IO) {
            readSubtitleSample(video.sidecarSubtitleUri)
        }
        val framesBase64 = if (hints.isIncoherent && settings.enableVisualFrameFallback) {
            withContext(Dispatchers.IO) {
                extractCompressedFramesBase64(video.uri, video.durationMs)
            }
        } else {
            emptyList()
        }

        val geminiRes = geminiClient.identifyMedia(
            apiKey = settings.geminiApiKey,
            primaryModelId = settings.geminiModelId,
            fileName = video.fileName,
            folderName = video.folderName,
            durationMs = video.durationMs,
            audioLanguages = audioLanguages,
            subtitleExcerpt = subtitleSample,
            frameJpegsBase64 = framesBase64,
            languagePref = settings.metadataLanguagePreference,
            networkProfile = settings.metadataNetworkProfile,
            editedTitle = editedCleanTitle,
            editedCategory = editorContext?.editedCategory?.takeIf { it != MediaCategory.ALL },
            editedYear = editorContext?.editedYear,
        )

        return when (geminiRes) {
            is SandboxResult.IsolatedFailure -> geminiRes
            is SandboxResult.Success -> {
                val ai = geminiRes.data
                onStage("Cruzando carátula oficial HD…")
                val candidateQueries = (
                    listOf(ai.searchQueryForCatalog, ai.originalTitle, ai.title) +
                        ai.alternateCatalogQueries +
                        listOfNotNull(editedCleanTitle)
                    )
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()

                val officialOverlay = withContext(Dispatchers.IO) {
                    var found: VideoMetadataDraft? = null
                    for (q in candidateQueries.take(4)) {
                        found = queryOpenCatalogs(
                            video = video,
                            query = q,
                            preferredCategory = ai.category,
                            hints = FilenameHints(
                                cleanQuery = q,
                                seasonNumber = ai.seasonNumber ?: hints.seasonNumber,
                                episodeNumber = ai.episodeNumber ?: hints.episodeNumber,
                                releaseYear = ai.releaseYear ?: hints.releaseYear,
                                isIncoherent = false,
                            ),
                            settings = settings,
                            minConfidence = 0.50f,
                        )
                        if (found != null) break
                    }
                    found
                }

                val effectiveConfidence = maxOf(ai.confidence, officialOverlay?.confidence ?: 0f)
                if (effectiveConfidence < minConfidence && officialOverlay == null) {
                    return SandboxResult.IsolatedFailure(
                        SandboxId.METADATA_AGENT,
                        "Coincidencia descartada por umbral (${(effectiveConfidence * 100).toInt()}% < ${(minConfidence * 100).toInt()}%).",
                    )
                }

                val covers = linkedMapOf<String, CoverCandidate>()
                officialOverlay?.posterRemoteUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    covers[url] = CoverCandidate(url = url, sourceLabel = officialOverlay.source.label, titleHint = officialOverlay.title)
                }

                val extraCatalogCovers = withContext(Dispatchers.IO) {
                    openCatalog.collectPosterCandidates(
                        queries = candidateQueries,
                        preferredCategory = ai.category,
                        yearHint = ai.releaseYear ?: officialOverlay?.releaseYear ?: hints.releaseYear,
                        settings = settings,
                        minConfidence = 0.46f,
                        maxCandidates = 6,
                    )
                }
                extraCatalogCovers.forEach { covers.putIfAbsent(it.url, it) }

                ai.posterUrl?.let { rawAiPoster ->
                    withContext(Dispatchers.IO) { verifyImageUrl(rawAiPoster) }?.let { verified ->
                        covers.putIfAbsent(verified, CoverCandidate(url = verified, sourceLabel = "Gemini IA", titleHint = ai.title))
                    }
                }

                // If free catalogs didn't return any poster, let Gemini search the original cover actively
                if (covers.isEmpty()) {
                    onStage("Sitios gratis sin portada: buscando portada original con IA…")
                    val aiRescued = resolvePosterCandidatesWithAi(
                        title = ai.title,
                        originalTitle = ai.originalTitle.ifBlank { ai.searchQueryForCatalog },
                        category = ai.category,
                        year = ai.releaseYear ?: hints.releaseYear,
                        studio = ai.studioOrAuthor,
                        settings = settings,
                    )
                    aiRescued.forEach { covers.putIfAbsent(it.url, it) }
                }

                val usedVision = framesBase64.isNotEmpty()
                val preferredTitle = when {
                    settings.metadataLanguagePreference == MetadataLanguagePreference.SPANISH_FIRST ->
                        ai.title.ifBlank { officialOverlay?.title.orEmpty() }
                    officialOverlay != null && ai.confidence >= 0.5f -> officialOverlay.title
                    else -> ai.title
                }
                val preferredSynopsis = when {
                    settings.metadataLanguagePreference != MetadataLanguagePreference.ORIGINAL_FIRST ->
                        ai.synopsis.ifBlank { officialOverlay?.synopsis.orEmpty() }
                    else -> officialOverlay?.synopsis?.ifBlank { ai.synopsis } ?: ai.synopsis
                }
                val finalPosterUrl = covers.values.firstOrNull()?.url ?: video.posterRemoteUrl

                SandboxResult.Success(
                    IdentifiedMetadataOutcome(
                        draft = VideoMetadataDraft(
                            videoUri = video.uri,
                            title = preferredTitle,
                            category = ai.category,
                            synopsis = preferredSynopsis,
                            studioOrAuthor = ai.studioOrAuthor.ifBlank { officialOverlay?.studioOrAuthor.orEmpty() },
                            seasonNumber = ai.seasonNumber ?: officialOverlay?.seasonNumber ?: hints.seasonNumber,
                            episodeNumber = ai.episodeNumber ?: officialOverlay?.episodeNumber ?: hints.episodeNumber,
                            releaseYear = ai.releaseYear ?: officialOverlay?.releaseYear ?: hints.releaseYear,
                            genres = ai.genres.ifBlank { officialOverlay?.genres.orEmpty() },
                            posterRemoteUrl = finalPosterUrl,
                            customFileName = buildSuggestedFileName(
                                title = preferredTitle,
                                category = ai.category,
                                season = ai.seasonNumber ?: hints.seasonNumber,
                                episode = ai.episodeNumber ?: hints.episodeNumber,
                                originalFileName = video.fileName,
                                confidence = effectiveConfidence,
                            ),
                            source = if (usedVision) MetadataSource.GEMINI_VISION else MetadataSource.GEMINI_TEXT,
                            confidence = effectiveConfidence,
                        ),
                        coverCandidates = covers.values.toList(),
                    ),
                )
            }
        }
    }

    suspend fun searchCoversForEditing(
        video: VideoItem,
        settings: UserPlayerSettings,
        allowAi: Boolean,
        editorContext: EditorLookupContext,
        onStage: (String) -> Unit = {},
    ): SandboxResult<CoverSearchOutcome> {
        if (settings.aiMetadataMode == AiMetadataMode.OFFLINE_ONLY) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "Modo Solo offline activo. Elige una carátula desde Galería o activa red.",
            )
        }
        if (!isNetworkAvailable()) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "Sin conexión a internet para buscar portadas.",
            )
        }

        val rawHints = extractFilenameHints(video.fileName, video.title, video.folderName)
        val editedTitle = editorContext.editedTitle.trim()
        val effectiveCategory = editorContext.editedCategory?.takeIf { it != MediaCategory.ALL }
            ?: video.inferredCategory
        val effectiveYear = editorContext.editedYear ?: rawHints.releaseYear

        val baseQueries = buildList {
            if (editedTitle.isNotBlank()) {
                add(editedTitle)
                val stripped = MetadataTitleMatcher.cleanSearchTitle(editedTitle)
                if (stripped.isNotBlank() && !stripped.equals(editedTitle, ignoreCase = true)) {
                    add(stripped)
                }
            }
            if (rawHints.cleanQuery.isNotBlank() && !rawHints.isIncoherent) {
                add(rawHints.cleanQuery)
            }
        }.distinct()

        val covers = linkedMapOf<String, CoverCandidate>()
        if (baseQueries.isNotEmpty()) {
            onStage("Buscando portadas en catálogos gratuitos…")
            val catalogCovers = withContext(Dispatchers.IO) {
                openCatalog.collectPosterCandidates(
                    queries = baseQueries,
                    preferredCategory = effectiveCategory,
                    yearHint = effectiveYear,
                    settings = settings,
                    minConfidence = 0.44f,
                    maxCandidates = 6,
                )
            }
            catalogCovers.forEach { covers.putIfAbsent(it.url, it) }
        }

        var usedAi = false
        val canUseAi = allowAi && settings.geminiApiKey.isNotBlank()
        if (canUseAi && covers.size < 2) {
            usedAi = true
            val searchTitle = editedTitle.ifBlank { rawHints.cleanQuery.ifBlank { video.title } }
            onStage(
                if (covers.isEmpty()) {
                    "Sitios gratis sin portada: buscando portada original con IA…"
                } else {
                    "Ampliando opciones de portada original con IA…"
                },
            )
            val aiCovers = resolvePosterCandidatesWithAi(
                title = searchTitle,
                originalTitle = rawHints.cleanQuery,
                category = effectiveCategory,
                year = effectiveYear,
                studio = video.studioOrAuthor.orEmpty(),
                settings = settings,
            )
            aiCovers.forEach { covers.putIfAbsent(it.url, it) }
        }

        if (covers.isEmpty()) {
            val msg = if (canUseAi) {
                "No se encontraron portadas verificables para «${editedTitle.ifBlank { video.title }}». Prueba ajustando el título, usando Galería o pegando una URL."
            } else {
                "Sin portadas en sitios gratis para «${editedTitle.ifBlank { video.title }}». Configura tu Gemini API Key o usa Galería/URL."
            }
            return SandboxResult.IsolatedFailure(SandboxId.METADATA_AGENT, msg)
        }

        val finalCovers = covers.values.take(8)
        val note = if (usedAi) {
            "${finalCovers.size} portada(s) encontradas (Web + Gemini IA)"
        } else {
            "${finalCovers.size} portada(s) oficiales encontradas"
        }
        return SandboxResult.Success(
            CoverSearchOutcome(
                candidates = finalCovers,
                usedAi = usedAi,
                note = note,
            ),
        )
    }

    private suspend fun resolvePosterCandidatesWithAi(
        title: String,
        originalTitle: String,
        category: MediaCategory,
        year: Int?,
        studio: String,
        settings: UserPlayerSettings,
    ): List<CoverCandidate> {
        val aiRes = geminiClient.findOriginalCoverUrlsWithAi(
            apiKey = settings.geminiApiKey,
            primaryModelId = settings.geminiModelId,
            title = title,
            originalTitle = originalTitle,
            category = category,
            releaseYear = year,
            studioOrAuthor = studio,
            networkProfile = settings.metadataNetworkProfile,
        )
        val aiSearch = aiRes.getOrNull() ?: return emptyList()
        val found = linkedMapOf<String, CoverCandidate>()

        val aliasList = (aiSearch.aliasQueries + listOf(originalTitle, title))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        withContext(Dispatchers.IO) {
            if (aliasList.isNotEmpty()) {
                openCatalog.collectPosterCandidates(
                    queries = aliasList,
                    preferredCategory = category,
                    yearHint = year,
                    settings = settings,
                    minConfidence = 0.42f,
                    maxCandidates = 5,
                ).forEach { candidate ->
                    found.putIfAbsent(candidate.url, candidate.copy(sourceLabel = "${candidate.sourceLabel} (IA)"))
                }
            }

            for (rawUrl in aiSearch.candidateUrls.take(5)) {
                if (found.size >= 6) break
                verifyImageUrl(rawUrl)?.let { verifiedUrl ->
                    found.putIfAbsent(verifiedUrl, CoverCandidate(url = verifiedUrl, sourceLabel = "Gemini IA", titleHint = title))
                }
            }

            for (pageUrl in aiSearch.groundedPageUrls.take(4)) {
                if (found.size >= 6) break
                extractOgImageFromSafePage(pageUrl)?.let { ogImageUrl ->
                    found.putIfAbsent(ogImageUrl, CoverCandidate(url = ogImageUrl, sourceLabel = "Web IA", titleHint = title))
                }
            }
        }
        return found.values.take(6)
    }

    private fun verifyImageUrl(rawUrl: String): String? {
        var current = UriSecurityValidator.sanitizeRemotePosterUrl(rawUrl) ?: return null
        for (hop in 0..2) {
            val req = Request.Builder()
                .url(current)
                .header("User-Agent", "Mozilla/5.0 (Android; Grafeno)")
                .header("Accept", "image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8")
                .header("Range", "bytes=0-16383")
                .get()
                .build()
            val outcome = runCatching {
                probeHttpClient.newCall(req).execute().use { resp ->
                    if (resp.code in 300..399) {
                        val loc = resp.header("Location")?.let { rawLoc ->
                            runCatching { URI(current).resolve(rawLoc).toString() }.getOrNull()
                        }
                        return@use "REDIRECT:${loc.orEmpty()}"
                    }
                    if (!resp.isSuccessful) return@use null
                    val contentType = resp.header("Content-Type").orEmpty().lowercase()
                    val bodyBytes = resp.body?.byteStream()?.use { stream ->
                        val buf = ByteArray(4096)
                        val out = ByteArrayOutputStream()
                        var readTotal = 0
                        while (readTotal < 8192) {
                            val r = stream.read(buf, 0, minOf(buf.size, 8192 - readTotal))
                            if (r <= 0) break
                            out.write(buf, 0, r)
                            readTotal += r
                        }
                        out.toByteArray()
                    } ?: return@use null
                    if (bodyBytes.size < 32) return@use null
                    val isImageHeader = contentType.startsWith("image/") && !contentType.contains("svg")
                    val isImageMagic = looksLikeRasterImageMagic(bodyBytes)
                    if (isImageHeader || isImageMagic) "OK" else null
                }
            }.getOrNull() ?: return null

            if (outcome == "OK") return current
            if (outcome.startsWith("REDIRECT:")) {
                val nextUrl = outcome.removePrefix("REDIRECT:")
                current = UriSecurityValidator.sanitizeRemotePosterUrl(nextUrl) ?: return null
                continue
            }
            return null
        }
        return null
    }

    private fun extractOgImageFromSafePage(pageUrl: String): String? {
        var currentPage = UriSecurityValidator.sanitizeRemotePosterUrl(pageUrl) ?: return null
        var html: String? = null
        for (hop in 0..2) {
            val req = Request.Builder()
                .url(currentPage)
                .header("User-Agent", "Mozilla/5.0 (Android; Grafeno)")
                .header("Accept", "text/html,application/xhtml+xml")
                .get()
                .build()
            val outcome = runCatching {
                probeHttpClient.newCall(req).execute().use { resp ->
                    if (resp.code in 300..399) {
                        val loc = resp.header("Location")?.let { rawLoc ->
                            runCatching { URI(currentPage).resolve(rawLoc).toString() }.getOrNull()
                        }
                        return@use "REDIRECT:${loc.orEmpty()}" to null
                    }
                    if (!resp.isSuccessful) return@use null
                    val ctype = resp.header("Content-Type").orEmpty().lowercase()
                    if (!ctype.contains("html") && ctype.isNotBlank()) return@use null
                    val body = resp.body?.byteStream()?.use { stream ->
                        UriSecurityValidator.readTextBounded(stream, maxBytes = 128 * 1024, truncateOnLimit = true)
                    } ?: return@use null
                    "OK" to body
                }
            }.getOrNull() ?: return null

            if (outcome.first == "OK") {
                html = outcome.second
                break
            }
            if (outcome.first.startsWith("REDIRECT:")) {
                val nextUrl = outcome.first.removePrefix("REDIRECT:")
                currentPage = UriSecurityValidator.sanitizeRemotePosterUrl(nextUrl) ?: return null
                continue
            }
            return null
        }

        val safeHtml = html ?: return null
        val patterns = listOf(
            Regex("""<meta[^>]+(?:property|name)=["'](?:og:image|twitter:image)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:image|twitter:image)["']""", RegexOption.IGNORE_CASE),
        )
        for (regex in patterns) {
            for (match in regex.findAll(safeHtml)) {
                val rawAttr = match.groupValues.getOrNull(1)
                    ?.trim()
                    ?.replace("&amp;", "&")
                    ?: continue
                val resolved = runCatching { URI(currentPage).resolve(rawAttr).toString() }.getOrNull() ?: rawAttr
                val verified = verifyImageUrl(resolved)
                if (verified != null) return verified
            }
        }
        return null
    }

    private fun looksLikeRasterImageMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isJpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isWebp = bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        return isJpeg || isPng || isWebp
    }

    private fun queryOpenCatalogs(
        video: VideoItem,
        query: String,
        preferredCategory: MediaCategory,
        hints: FilenameHints,
        settings: UserPlayerSettings,
        minConfidence: Float,
    ): VideoMetadataDraft? {
        val lang = settings.metadataLanguagePreference
        val netProfile = settings.metadataNetworkProfile
        val enrichWikiEs = settings.enableWikipediaEsSource

        return when (preferredCategory) {
            MediaCategory.ANIME -> {
                val ani = if (settings.enableAniListSource) {
                    openCatalog.searchAniListAnime(
                        videoUri = video.uri,
                        query = query,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        originalFileName = video.fileName,
                        yearHint = hints.releaseYear,
                        languagePref = lang,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                        enrichWithWikipediaEs = enrichWikiEs,
                    )
                } else null
                val jikan = ani ?: if (settings.enableJikanSource) {
                    openCatalog.searchJikanAnime(
                        videoUri = video.uri,
                        query = query,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        originalFileName = video.fileName,
                        yearHint = hints.releaseYear,
                        languagePref = lang,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                        enrichWithWikipediaEs = enrichWikiEs,
                    )
                } else null
                val wikiEs = jikan ?: if (settings.enableWikipediaEsSource && lang != MetadataLanguagePreference.ORIGINAL_FIRST) {
                    openCatalog.searchWikipediaSpanish(
                        videoUri = video.uri,
                        query = query,
                        preferredCategory = MediaCategory.ANIME,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        yearHint = hints.releaseYear,
                        originalFileName = video.fileName,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                    )
                } else null
                wikiEs ?: if (settings.enableTvMazeSource) {
                    openCatalog.searchTvMazeSeries(
                        videoUri = video.uri,
                        query = query,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        originalFileName = video.fileName,
                        yearHint = hints.releaseYear,
                        languagePref = lang,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                        enrichWithWikipediaEs = enrichWikiEs,
                    )
                } else null
            }

            MediaCategory.SERIES -> {
                val tv = if (settings.enableTvMazeSource) {
                    openCatalog.searchTvMazeSeries(
                        videoUri = video.uri,
                        query = query,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        originalFileName = video.fileName,
                        yearHint = hints.releaseYear,
                        languagePref = lang,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                        enrichWithWikipediaEs = enrichWikiEs,
                    )
                } else null
                val wikiEs = tv ?: if (settings.enableWikipediaEsSource) {
                    openCatalog.searchWikipediaSpanish(
                        videoUri = video.uri,
                        query = query,
                        preferredCategory = MediaCategory.SERIES,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        yearHint = hints.releaseYear,
                        originalFileName = video.fileName,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                    )
                } else null
                wikiEs ?: if (settings.enableJikanSource && hints.episodeNumber != null) {
                    openCatalog.searchJikanAnime(
                        videoUri = video.uri,
                        query = query,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        originalFileName = video.fileName,
                        yearHint = hints.releaseYear,
                        languagePref = lang,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                        enrichWithWikipediaEs = enrichWikiEs,
                    )
                } else null
            }

            else -> {
                val movie = if (settings.enableOpenMovieSource) {
                    openCatalog.searchOpenMovieCatalog(
                        videoUri = video.uri,
                        query = query,
                        yearHint = hints.releaseYear,
                        originalFileName = video.fileName,
                        languagePref = lang,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                    )
                } else null
                val wikiEs = movie ?: if (settings.enableWikipediaEsSource) {
                    openCatalog.searchWikipediaSpanish(
                        videoUri = video.uri,
                        query = query,
                        preferredCategory = MediaCategory.MOVIES,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        yearHint = hints.releaseYear,
                        originalFileName = video.fileName,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                    )
                } else null
                wikiEs ?: if (settings.enableTvMazeSource && hints.episodeNumber != null) {
                    openCatalog.searchTvMazeSeries(
                        videoUri = video.uri,
                        query = query,
                        season = hints.seasonNumber,
                        episode = hints.episodeNumber,
                        originalFileName = video.fileName,
                        yearHint = hints.releaseYear,
                        languagePref = lang,
                        minConfidence = minConfidence,
                        networkProfile = netProfile,
                        enrichWithWikipediaEs = enrichWikiEs,
                    )
                } else null
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun buildSuggestedFileName(
        title: String,
        category: MediaCategory,
        season: Int?,
        episode: Int?,
        originalFileName: String,
        confidence: Float,
    ): String {
        if (confidence < 0.55f) return originalFileName
        val ext = originalFileName.substringAfterLast('.', "mp4").lowercase()
        val cleanBase = title.replace(Regex("""[\\/:*?"<>|]"""), " ").replace(Regex("""\s+"""), " ").trim()
        if (cleanBase.isBlank()) return originalFileName
        return when {
            category != MediaCategory.MOVIES && episode != null -> {
                val s = season ?: 1
                "$cleanBase - S%02dE%02d.$ext".format(s, episode)
            }
            else -> "$cleanBase.$ext"
        }
    }

    private fun readSubtitleSample(subUriString: String?): String? {
        if (subUriString.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(subUriString)
            val rawText = if (uri.scheme == "file") {
                uri.path?.let {
                    File(it).takeIf { f -> f.exists() }?.inputStream()?.use { stream ->
                        UriSecurityValidator.readTextBounded(stream, maxBytes = 128 * 1024, truncateOnLimit = true)
                    }
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    UriSecurityValidator.readTextBounded(stream, maxBytes = 128 * 1024, truncateOnLimit = true)
                }
            } ?: return null
            val lines = rawText.lineSequence()

            lines.asSequence()
                .map { it.trim() }
                .filter { line ->
                    line.isNotBlank() &&
                        !line.all { c -> c.isDigit() } &&
                        !line.contains("-->") &&
                        !line.startsWith("[") &&
                        !line.startsWith("Dialogue:", ignoreCase = true) &&
                        !line.startsWith("WEBVTT")
                }
                .take(10)
                .joinToString(" | ")
                .take(420)
                .takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun extractCompressedFramesBase64(videoUriString: String, durationMs: Long): List<String> {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(videoUriString)
            if (uri.scheme == "file") {
                val path = uri.path ?: return emptyList()
                if (!File(path).exists()) return emptyList()
                retriever.setDataSource(path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val actualDurationUs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.times(1000L)
                ?: (durationMs.coerceAtLeast(10_000L) * 1000L)

            val samplePointsUs = listOf(
                (actualDurationUs * 0.12).toLong().coerceAtLeast(1_000_000L),
                (actualDurationUs * 0.36).toLong().coerceAtLeast(3_000_000L),
            )
            samplePointsUs.mapNotNull { timeUs ->
                var rawBitmap: Bitmap? = null
                var scaled: Bitmap? = null
                try {
                    rawBitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: return@mapNotNull null
                    scaled = scaleBitmapForVision(rawBitmap, maxWidth = 512)
                    if (scaled !== rawBitmap) {
                        rawBitmap.recycle()
                        rawBitmap = null
                    }
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                } catch (_: OutOfMemoryError) {
                    null
                } catch (_: Throwable) {
                    null
                } finally {
                    runCatching { scaled?.recycle() }
                    runCatching { rawBitmap?.recycle() }
                }
            }
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleBitmapForVision(src: Bitmap, maxWidth: Int): Bitmap {
        if (src.width <= maxWidth) return src
        val ratio = maxWidth.toFloat() / src.width.toFloat()
        val targetH = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, maxWidth, targetH, true)
    }
}
