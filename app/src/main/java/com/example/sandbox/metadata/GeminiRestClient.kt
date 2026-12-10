package com.example.sandbox.metadata

import com.example.core.model.GeminiFreeModel
import com.example.core.model.MediaCategory
import com.example.core.model.MetadataLanguagePreference
import com.example.core.model.MetadataNetworkProfile
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.core.util.UriSecurityValidator
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class GeminiIdentificationResult(
    val title: String,
    val category: MediaCategory,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val studioOrAuthor: String,
    val releaseYear: Int?,
    val genres: String,
    val synopsis: String,
    val searchQueryForCatalog: String,
    val confidence: Float,
    val originalTitle: String = "",
    val alternateCatalogQueries: List<String> = emptyList(),
    val posterUrl: String? = null,
)

data class AiCoverSearchResult(
    val candidateUrls: List<String> = emptyList(),
    val groundedPageUrls: List<String> = emptyList(),
    val aliasQueries: List<String> = emptyList(),
)

/**
 * Hardened direct Gemini Developer API REST client (v1beta) using the user-provided free API Key
 * from Settings via header `x-goog-api-key` (never embedded in source, URLs, or error logs).
 */
class GeminiRestClient(
    private val supervisor: SandboxSupervisor,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(24, TimeUnit.SECONDS)
        .writeTimeout(16, TimeUnit.SECONDS)
        .dns(UriSecurityValidator.SafePublicNetworkDns)
        .followRedirects(false)
        .followSslRedirects(false)
        .build(),
    val circuitBreaker: SourceCircuitBreaker = SourceCircuitBreaker(),
) {

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun testConnection(
        apiKey: String,
        modelId: String,
    ): SandboxResult<String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "Ingresa tu Gemini API Key gratuita primero.",
            )
        }
        if (cleanKey.length < 18 || cleanKey.any { it.isISOControl() || it.isWhitespace() }) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "La clave ingresada parece incompleta o contiene caracteres inválidos.",
            )
        }
        circuitBreaker.reset(MetadataProviderKey.GEMINI)

        return supervisor.runIsolated(
            sandboxId = SandboxId.METADATA_AGENT,
            fallbackMessage = "No se pudo conectar con Gemini",
        ) {
            val payload = buildJsonObject {
                put(
                    "contents",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put(
                                    "parts",
                                    buildJsonArray {
                                        add(buildJsonObject { put("text", "Responde exactamente OK") })
                                    },
                                )
                            },
                        )
                    },
                )
                put("generationConfig", buildJsonObject { put("maxOutputTokens", 16) })
            }
            val effectiveModel = modelId.trim().ifBlank { GeminiFreeModel.FLASH_LITE_35.modelId }
            val result = executeGenerateRequest(
                apiKey = cleanKey,
                modelId = effectiveModel,
                payload = payload,
                profile = MetadataNetworkProfile.BALANCED,
            )
            circuitBreaker.recordSuccess(MetadataProviderKey.GEMINI)
            "Conexión exitosa con $effectiveModel (${result.length} bytes recibidos)"
        }
    }

    suspend fun identifyMedia(
        apiKey: String,
        primaryModelId: String,
        fileName: String,
        folderName: String,
        durationMs: Long,
        audioLanguages: List<String>,
        subtitleExcerpt: String?,
        frameJpegsBase64: List<String>,
        languagePref: MetadataLanguagePreference = MetadataLanguagePreference.SPANISH_FIRST,
        networkProfile: MetadataNetworkProfile = MetadataNetworkProfile.BALANCED,
        editedTitle: String? = null,
        editedCategory: MediaCategory? = null,
        editedYear: Int? = null,
    ): SandboxResult<GeminiIdentificationResult> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "Falta configurar tu Gemini API Key en Ajustes.",
            )
        }
        if (cleanKey.length < 18 || cleanKey.any { it.isISOControl() || it.isWhitespace() }) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "La Gemini API Key configurada no tiene un formato válido.",
            )
        }
        if (!circuitBreaker.isAvailable(MetadataProviderKey.GEMINI)) {
            val snap = circuitBreaker.snapshots().firstOrNull { it.provider == MetadataProviderKey.GEMINI }
            val waitSec = snap?.cooldownRemainingSec ?: 30L
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "Gemini en pausa temporal (${waitSec}s): ${snap?.lastErrorNote ?: "protección de cuota"}",
            )
        }

        return supervisor.runIsolated(
            sandboxId = SandboxId.METADATA_AGENT,
            fallbackMessage = "El agente Gemini no pudo identificar este archivo",
        ) {
            val payload = buildIdentificationPayload(
                fileName = fileName,
                folderName = folderName,
                durationMs = durationMs,
                audioLanguages = audioLanguages,
                subtitleExcerpt = subtitleExcerpt,
                frameJpegsBase64 = frameJpegsBase64,
                languagePref = languagePref,
                editedTitle = editedTitle,
                editedCategory = editedCategory,
                editedYear = editedYear,
            )

            val primary = primaryModelId.trim().ifBlank { GeminiFreeModel.FLASH_LITE_35.modelId }
            val fallback = if (primary == GeminiFreeModel.FLASH_LITE_35.modelId) {
                GeminiFreeModel.FLASH_38.modelId
            } else {
                GeminiFreeModel.FLASH_LITE_35.modelId
            }

            val rawJson = try {
                executeGenerateRequest(cleanKey, primary, payload, networkProfile)
            } catch (e: GeminiTransientException) {
                if (e.isRateLimit && fallback == primary) {
                    throw e
                }
                executeGenerateRequest(cleanKey, fallback, payload, networkProfile)
            }

            circuitBreaker.recordSuccess(MetadataProviderKey.GEMINI)
            parseIdentificationJson(rawJson)
                ?: error("Gemini devolvió una respuesta ilegible o incompleta.")
        }
    }

    suspend fun findOriginalCoverUrlsWithAi(
        apiKey: String,
        primaryModelId: String,
        title: String,
        originalTitle: String = "",
        category: MediaCategory,
        releaseYear: Int? = null,
        studioOrAuthor: String = "",
        networkProfile: MetadataNetworkProfile = MetadataNetworkProfile.BALANCED,
    ): SandboxResult<AiCoverSearchResult> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "Configura tu Gemini API Key en Ajustes para buscar portadas con IA.",
            )
        }
        if (cleanKey.length < 18 || cleanKey.any { it.isISOControl() || it.isWhitespace() }) {
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "La Gemini API Key configurada no tiene un formato válido.",
            )
        }
        if (!circuitBreaker.isAvailable(MetadataProviderKey.GEMINI)) {
            val snap = circuitBreaker.snapshots().firstOrNull { it.provider == MetadataProviderKey.GEMINI }
            val waitSec = snap?.cooldownRemainingSec ?: 30L
            return SandboxResult.IsolatedFailure(
                SandboxId.METADATA_AGENT,
                "Gemini en pausa temporal (${waitSec}s).",
            )
        }

        val safeTitle = MetadataTitleMatcher.sanitizeForPrompt(title, 120)
        val safeOriginal = MetadataTitleMatcher.sanitizeForPrompt(originalTitle, 120)
        val safeStudio = MetadataTitleMatcher.sanitizeForPrompt(studioOrAuthor, 80)
        if (safeTitle.isBlank() && safeOriginal.isBlank()) {
            return SandboxResult.IsolatedFailure(SandboxId.METADATA_AGENT, "Escribe un título antes de buscar portada.")
        }

        return supervisor.runIsolated(
            sandboxId = SandboxId.METADATA_AGENT,
            fallbackMessage = "La IA no pudo localizar portadas originales",
        ) {
            val primary = primaryModelId.trim().ifBlank { GeminiFreeModel.FLASH_LITE_35.modelId }
            val fallback = if (primary == GeminiFreeModel.FLASH_38.modelId) {
                GeminiFreeModel.FLASH_LITE_35.modelId
            } else {
                GeminiFreeModel.FLASH_38.modelId
            }

            val groundedPrompt = buildString {
                appendLine("Busca el póster o carátula oficial original en alta resolución (https://...) para esta obra:")
                appendLine("- Título: ${safeTitle.ifBlank { safeOriginal }}")
                if (safeOriginal.isNotBlank() && !safeOriginal.equals(safeTitle, ignoreCase = true)) {
                    appendLine("- Título original: $safeOriginal")
                }
                appendLine("- Tipo: ${category.label}")
                if (releaseYear != null) appendLine("- Año: $releaseYear")
                if (safeStudio.isNotBlank()) appendLine("- Estudio/Director: $safeStudio")
                appendLine("Devuelve:")
                appendLine("1) Hasta 4 URLs directas HTTPS de imagen del póster oficial (TMDB image.tmdb.org, Amazon/IMDb m.media-amazon.com, AniList s4.anilist.co, MyAnimeList cdn.myanimelist.net, Apple mzstatic, TVMaze, Wikimedia/Wikipedia) o páginas oficiales de IMDb/TMDB/AniList/MAL/Wikipedia.")
                appendLine("2) Una línea ALIASES: título_inglés | título_original_romaji | título_español")
            }

            val groundedPayload = buildJsonObject {
                put(
                    "contents",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("parts", buildJsonArray { add(buildJsonObject { put("text", groundedPrompt) }) })
                            },
                        )
                    },
                )
                put("tools", buildJsonArray { add(buildJsonObject { put("google_search", buildJsonObject {}) }) })
                put("generationConfig", buildJsonObject { put("temperature", 0.1); put("maxOutputTokens", 768) })
            }

            val groundedResult = runCatching {
                executeGroundedCoverRequest(cleanKey, primary, groundedPayload, networkProfile)
            }.recoverCatching {
                if (fallback != primary) {
                    executeGroundedCoverRequest(cleanKey, fallback, groundedPayload, networkProfile)
                } else {
                    throw it
                }
            }.getOrNull()

            if (groundedResult != null &&
                (groundedResult.candidateUrls.isNotEmpty() || groundedResult.groundedPageUrls.isNotEmpty() || groundedResult.aliasQueries.isNotEmpty())
            ) {
                circuitBreaker.recordSuccess(MetadataProviderKey.GEMINI)
                return@runIsolated groundedResult
            }

            // Fallback without search tool (returns canonical original/English/Romaji aliases & well-known catalog URLs)
            val fallbackPayload = buildCoverFallbackPayload(
                title = safeTitle,
                originalTitle = safeOriginal,
                category = category,
                releaseYear = releaseYear,
                studioOrAuthor = safeStudio,
            )
            val rawJson = try {
                executeGenerateRequest(cleanKey, primary, fallbackPayload, networkProfile)
            } catch (_: GeminiTransientException) {
                executeGenerateRequest(cleanKey, fallback, fallbackPayload, networkProfile)
            }
            circuitBreaker.recordSuccess(MetadataProviderKey.GEMINI)
            parseCoverFallbackJson(rawJson)
        }
    }

    private fun executeGenerateRequest(
        apiKey: String,
        modelId: String,
        payload: JsonObject,
        profile: MetadataNetworkProfile,
    ): String {
        val safeModelId = modelId.trim().takeIf { UriSecurityValidator.isValidGeminiModelId(it) }
            ?: GeminiFreeModel.FLASH_LITE_35.modelId
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModelId:generateContent"
        val client = httpClient.newBuilder()
            .connectTimeout(profile.connectTimeoutSec.toLong(), TimeUnit.SECONDS)
            .readTimeout((profile.readTimeoutSec + 10).toLong(), TimeUnit.SECONDS)
            .writeTimeout(18L, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        var attempt = 0
        while (attempt <= profile.maxRetries) {
            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val bodyString = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val root = runCatching { jsonParser.parseToJsonElement(bodyString) as? JsonObject }.getOrNull()
                            ?: error("Respuesta JSON vacía o corrupta de Gemini.")
                        val candidates = root["candidates"] as? JsonArray ?: JsonArray(emptyList())
                        val firstCandidate = candidates.firstOrNull() as? JsonObject
                        val finishReason = firstCandidate?.str("finishReason").orEmpty()
                        if (finishReason == "SAFETY" || finishReason == "RECITATION") {
                            error("Gemini bloqueó la respuesta por filtro de seguridad ($finishReason).")
                        }
                        val parts = (firstCandidate?.get("content") as? JsonObject)?.get("parts") as? JsonArray
                        val text = (parts?.firstOrNull() as? JsonObject)?.str("text").orEmpty()
                        if (text.isBlank()) error("Respuesta vacía de Gemini.")
                        return text
                    }

                    val apiMsg = runCatching {
                        val errRoot = jsonParser.parseToJsonElement(bodyString) as? JsonObject
                        (errRoot?.get("error") as? JsonObject)?.str("message")
                    }.getOrNull().orEmpty().take(120)

                    val retryAfter = response.header("Retry-After")?.toLongOrNull()
                    when (response.code) {
                        400 -> throw IllegalStateException("Solicitud inválida (${apiMsg.ifBlank { "HTTP 400" }})")
                        401, 403 -> {
                            circuitBreaker.recordFailure(
                                MetadataProviderKey.GEMINI,
                                response.code,
                                null,
                                profile,
                                "API Key sin permiso (HTTP ${response.code})",
                            )
                            throw IllegalStateException("API Key inválida o sin permiso (HTTP ${response.code}).")
                        }
                        429 -> {
                            circuitBreaker.recordFailure(
                                MetadataProviderKey.GEMINI,
                                429,
                                retryAfter,
                                profile,
                                "Cuota gratuita limitada (HTTP 429)",
                            )
                            throw GeminiTransientException(
                                "Límite de cuota gratuita alcanzado (HTTP 429). Pausa temporal activada.",
                                isRateLimit = true,
                            )
                        }
                        500, 502, 503, 504 -> {
                            if (attempt >= profile.maxRetries) {
                                circuitBreaker.recordFailure(MetadataProviderKey.GEMINI, response.code, retryAfter, profile)
                                throw GeminiTransientException("Servicio Gemini ocupado temporalmente (HTTP ${response.code}).")
                            }
                        }
                        else -> throw IllegalStateException("Error Gemini HTTP ${response.code}: ${apiMsg.ifBlank { "desconocido" }}")
                    }
                }
            } catch (_: IOException) {
                if (attempt >= profile.maxRetries) {
                    circuitBreaker.recordFailure(MetadataProviderKey.GEMINI, null, null, profile, "Sin respuesta de red")
                    throw GeminiTransientException("Tiempo de espera agotado al conectar con Gemini.")
                }
            }

            attempt++
            val backoffMs = (450L * (1 shl attempt)).coerceAtMost(3200L)
            runCatching { Thread.sleep(backoffMs) }
        }
        error("No se pudo completar la consulta a Gemini.")
    }

    private fun executeGroundedCoverRequest(
        apiKey: String,
        modelId: String,
        payload: JsonObject,
        profile: MetadataNetworkProfile,
    ): AiCoverSearchResult {
        val safeModelId = modelId.trim().takeIf { UriSecurityValidator.isValidGeminiModelId(it) }
            ?: GeminiFreeModel.FLASH_LITE_35.modelId
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModelId:generateContent"
        val client = httpClient.newBuilder()
            .connectTimeout(profile.connectTimeoutSec.toLong(), TimeUnit.SECONDS)
            .readTimeout((profile.readTimeoutSec + 12).toLong(), TimeUnit.SECONDS)
            .writeTimeout(18L, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val bodyString = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Grounded cover search HTTP ${response.code}")
            }
            val root = runCatching { jsonParser.parseToJsonElement(bodyString) as? JsonObject }.getOrNull()
                ?: return AiCoverSearchResult()
            val candidates = root["candidates"] as? JsonArray ?: return AiCoverSearchResult()
            val firstCandidate = candidates.firstOrNull() as? JsonObject ?: return AiCoverSearchResult()
            val parts = (firstCandidate["content"] as? JsonObject)?.get("parts") as? JsonArray
            val fullText = parts
                ?.mapNotNull { (it as? JsonObject)?.str("text")?.takeIf(String::isNotBlank) }
                ?.joinToString("\n")
                .orEmpty()

            val imageUrls = linkedSetOf<String>()
            val pageUrls = linkedSetOf<String>()
            val urlRegex = Regex("""https://[^\s"'<>)\]]+""")
            urlRegex.findAll(fullText).forEach { match ->
                val cleaned = match.value.trimEnd('.', ',', ';', ')', ']', '"', '\'')
                val safe = UriSecurityValidator.sanitizeRemotePosterUrl(cleaned) ?: return@forEach
                if (looksLikeDirectImageUrl(safe)) {
                    imageUrls.add(safe)
                } else {
                    pageUrls.add(safe)
                }
            }

            val groundingMeta = firstCandidate["groundingMetadata"] as? JsonObject
            val chunks = groundingMeta?.get("groundingChunks") as? JsonArray
            chunks?.forEach { chunk ->
                val webObj = (chunk as? JsonObject)?.get("web") as? JsonObject
                val chunkUri = webObj?.str("uri").orEmpty()
                val safe = UriSecurityValidator.sanitizeRemotePosterUrl(chunkUri)
                if (safe != null) {
                    if (looksLikeDirectImageUrl(safe)) imageUrls.add(safe) else pageUrls.add(safe)
                }
            }

            val aliases = linkedSetOf<String>()
            fullText.lineSequence()
                .filter { it.contains("ALIASES:", ignoreCase = true) }
                .forEach { line ->
                    line.substringAfter(':', "").split('|', ',', ';')
                        .map { it.trim().trim('"', '\'', '*') }
                        .filter { it.length >= 2 }
                        .forEach(aliases::add)
                }

            return AiCoverSearchResult(
                candidateUrls = imageUrls.toList(),
                groundedPageUrls = pageUrls.toList(),
                aliasQueries = aliases.toList(),
            )
        }
    }

    private fun buildCoverFallbackPayload(
        title: String,
        originalTitle: String,
        category: MediaCategory,
        releaseYear: Int?,
        studioOrAuthor: String,
    ): JsonObject {
        val prompt = buildString {
            appendLine("Necesito localizar la portada oficial original de esta obra para buscarla en catálogos:")
            appendLine("- Título editado: ${title.ifBlank { originalTitle }}")
            if (originalTitle.isNotBlank()) appendLine("- Título original: $originalTitle")
            appendLine("- Categoría: ${category.label}")
            if (releaseYear != null) appendLine("- Año: $releaseYear")
            if (studioOrAuthor.isNotBlank()) appendLine("- Estudio/Director: $studioOrAuthor")
            appendLine("Proporciona todos sus nombres canónicos (en inglés, idioma original/romaji y español) en aliasQueries, y solo incluye candidatePosterUrls si conoces URLs reales HTTPS verificables.")
            append("Responde ÚNICAMENTE JSON válido.")
        }
        val schema = buildJsonObject {
            put("type", "OBJECT")
            put(
                "properties",
                buildJsonObject {
                    put(
                        "aliasQueries",
                        buildJsonObject {
                            put("type", "ARRAY")
                            put("items", buildJsonObject { put("type", "STRING") })
                        },
                    )
                    put(
                        "candidatePosterUrls",
                        buildJsonObject {
                            put("type", "ARRAY")
                            put("items", buildJsonObject { put("type", "STRING") })
                        },
                    )
                },
            )
            put("required", buildJsonArray { add(JsonPrimitive("aliasQueries")) })
        }
        return buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("parts", buildJsonArray { add(buildJsonObject { put("text", prompt) }) })
                        },
                    )
                },
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("responseMimeType", "application/json")
                    put("responseSchema", schema)
                    put("temperature", 0.1)
                    put("maxOutputTokens", 512)
                },
            )
        }
    }

    private fun parseCoverFallbackJson(rawText: String): AiCoverSearchResult {
        val unwrapped = extractJsonObjectSlice(rawText) ?: return AiCoverSearchResult()
        val obj = runCatching { jsonParser.parseToJsonElement(unwrapped) as? JsonObject }.getOrNull()
            ?: return AiCoverSearchResult()
        val aliases = (obj["aliasQueries"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content?.trim()?.takeIf(String::isNotBlank) }
            .orEmpty()
        val rawUrls = (obj["candidatePosterUrls"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content }
            ?.mapNotNull { UriSecurityValidator.sanitizeRemotePosterUrl(it) }
            .orEmpty()
        return AiCoverSearchResult(
            candidateUrls = rawUrls.filter(::looksLikeDirectImageUrl),
            groundedPageUrls = rawUrls.filterNot(::looksLikeDirectImageUrl),
            aliasQueries = aliases,
        )
    }

    private fun looksLikeDirectImageUrl(url: String): Boolean {
        val lower = url.lowercase().substringBefore('?')
        return lower.endsWith(".jpg") ||
            lower.endsWith(".jpeg") ||
            lower.endsWith(".png") ||
            lower.endsWith(".webp") ||
            lower.contains("image.tmdb.org/t/p/") ||
            lower.contains("m.media-amazon.com/images/") ||
            lower.contains("s4.anilist.co/file/anilistcdn/media/") ||
            lower.contains("cdn.myanimelist.net/images/") ||
            lower.contains("mzstatic.com/image/") ||
            lower.contains("static.tvmaze.com/uploads/images/") ||
            lower.contains("upload.wikimedia.org/wikipedia/") ||
            lower.contains("media.kitsu.app/anime/poster_images/")
    }

    internal fun buildIdentificationPayload(
        fileName: String,
        folderName: String,
        durationMs: Long,
        audioLanguages: List<String>,
        subtitleExcerpt: String?,
        frameJpegsBase64: List<String>,
        languagePref: MetadataLanguagePreference = MetadataLanguagePreference.SPANISH_FIRST,
        editedTitle: String? = null,
        editedCategory: MediaCategory? = null,
        editedYear: Int? = null,
    ): JsonObject {
        val safeFileName = MetadataTitleMatcher.sanitizeForPrompt(fileName, 160)
        val safeFolderName = MetadataTitleMatcher.sanitizeForPrompt(folderName, 100)
        val safeSubSample = subtitleExcerpt?.let { MetadataTitleMatcher.sanitizeForPrompt(it, 420) }
        val safeEditedTitle = editedTitle?.let { MetadataTitleMatcher.sanitizeForPrompt(it, 140) }
        val durationMin = if (durationMs > 0L) durationMs / 60_000L else 0L

        val languageInstruction = when (languagePref) {
            MetadataLanguagePreference.SPANISH_FIRST ->
                "Redacta title, genres y synopsis en ESPAÑOL natural (título oficial en español si existe). En originalTitle pon el título original en inglés/romaji, y en searchQueryForCatalog el título canónico más buscado para encontrar su carátula."
            MetadataLanguagePreference.SMART_BILINGUAL ->
                "Redacta synopsis y genres en ESPAÑOL, conservando título estándar internacional cuando sea anime/serie muy conocida."
            MetadataLanguagePreference.ORIGINAL_FIRST ->
                "Usa el título original o romaji/inglés más reconocido y sinopsis concisa en idioma original."
        }

        val promptText = buildString {
            appendLine("Eres un catalogador experto de Películas, Series y Anime para un reproductor multimedia local.")
            appendLine("Deduce la obra real, sus títulos alternativos para descargar su carátula oficial y el episodio aunque el archivo tenga ruido, abreviaturas o tags de descarga.")
            appendLine(languageInstruction)
            appendLine("Metadatos locales:")
            if (!safeEditedTitle.isNullOrBlank()) {
                appendLine("- Título que el usuario está editando: $safeEditedTitle")
            }
            if (editedCategory != null && editedCategory != MediaCategory.ALL) {
                appendLine("- Categoría seleccionada por el usuario: ${editedCategory.label}")
            }
            if (editedYear != null) {
                appendLine("- Año indicado: $editedYear")
            }
            appendLine("- Archivo: $safeFileName")
            if (safeFolderName.isNotBlank()) {
                appendLine("- Carpeta: $safeFolderName")
            }
            appendLine("- Duración: $durationMin min")
            if (audioLanguages.isNotEmpty()) {
                appendLine("- Audios: ${audioLanguages.take(4).joinToString(", ")}")
            }
            if (!safeSubSample.isNullOrBlank()) {
                appendLine("- Muestra de subtítulos: $safeSubSample")
            }
            if (frameJpegsBase64.isNotEmpty()) {
                appendLine("- Se adjuntan fotogramas del video para ayudar a reconocer personajes o títulos en pantalla.")
            }
            appendLine("Incluye en alternateCatalogQueries 2 a 4 variantes exactas del título (en inglés, romaji/original y español) para localizar la carátula oficial.")
            appendLine("Si no puedes identificar una obra real con certeza, responde confidence <= 0.25 y un título limpio descriptivo.")
            append("Responde ÚNICAMENTE JSON válido.")
        }

        val parts = buildJsonArray {
            add(buildJsonObject { put("text", promptText) })
            frameJpegsBase64.take(2).forEach { b64 ->
                if (b64.length in 100..450_000) {
                    add(
                        buildJsonObject {
                            put(
                                "inlineData",
                                buildJsonObject {
                                    put("mimeType", "image/jpeg")
                                    put("data", b64)
                                },
                            )
                        },
                    )
                }
            }
        }

        val schema = buildJsonObject {
            put("type", "OBJECT")
            put(
                "properties",
                buildJsonObject {
                    put("title", buildJsonObject { put("type", "STRING") })
                    put("originalTitle", buildJsonObject { put("type", "STRING") })
                    put(
                        "category",
                        buildJsonObject {
                            put("type", "STRING")
                            put(
                                "enum",
                                buildJsonArray {
                                    add(JsonPrimitive("MOVIES"))
                                    add(JsonPrimitive("SERIES"))
                                    add(JsonPrimitive("ANIME"))
                                },
                            )
                        },
                    )
                    put("seasonNumber", buildJsonObject { put("type", "INTEGER"); put("nullable", true) })
                    put("episodeNumber", buildJsonObject { put("type", "INTEGER"); put("nullable", true) })
                    put("studioOrAuthor", buildJsonObject { put("type", "STRING") })
                    put("releaseYear", buildJsonObject { put("type", "INTEGER"); put("nullable", true) })
                    put("genres", buildJsonObject { put("type", "STRING") })
                    put("synopsis", buildJsonObject { put("type", "STRING") })
                    put("searchQueryForCatalog", buildJsonObject { put("type", "STRING") })
                    put(
                        "alternateCatalogQueries",
                        buildJsonObject {
                            put("type", "ARRAY")
                            put("items", buildJsonObject { put("type", "STRING") })
                        },
                    )
                    put("posterUrl", buildJsonObject { put("type", "STRING"); put("nullable", true) })
                    put("confidence", buildJsonObject { put("type", "NUMBER") })
                },
            )
            put(
                "required",
                buildJsonArray {
                    add(JsonPrimitive("title"))
                    add(JsonPrimitive("category"))
                    add(JsonPrimitive("studioOrAuthor"))
                    add(JsonPrimitive("genres"))
                    add(JsonPrimitive("synopsis"))
                    add(JsonPrimitive("searchQueryForCatalog"))
                    add(JsonPrimitive("confidence"))
                },
            )
        }

        val generationConfig = buildJsonObject {
            put("responseMimeType", "application/json")
            put("responseSchema", schema)
            put("temperature", 0.2)
            put("maxOutputTokens", 1280)
        }

        return buildJsonObject {
            put("contents", buildJsonArray { add(buildJsonObject { put("parts", parts) }) })
            put("generationConfig", generationConfig)
        }
    }

    internal fun parseIdentificationJson(rawText: String): GeminiIdentificationResult? {
        val unwrapped = extractJsonObjectSlice(rawText) ?: return null
        return runCatching {
            val obj = jsonParser.parseToJsonElement(unwrapped) as? JsonObject ?: return null
            val title = obj.str("title").trim().takeIf { it.isNotBlank() } ?: return null
            val category = when (obj.str("category").uppercase()) {
                "ANIME" -> MediaCategory.ANIME
                "SERIES" -> MediaCategory.SERIES
                else -> MediaCategory.MOVIES
            }
            val season = obj.intOrNull("seasonNumber")?.takeIf { it in 1..99 }
            val episode = obj.intOrNull("episodeNumber")?.takeIf { it in 1..2500 }
            val year = obj.intOrNull("releaseYear")?.takeIf { it in 1920..2035 }

            val confRaw = obj.doubleOrNull("confidence") ?: 0.5
            val confidence = if (confRaw.isNaN() || confRaw.isInfinite()) 0.4f else confRaw.toFloat().coerceIn(0f, 1f)
            val originalTitle = obj.str("originalTitle").trim()
            val alternates = (obj["alternateCatalogQueries"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content?.trim()?.takeIf(String::isNotBlank) }
                .orEmpty()
                .distinct()
            val posterUrl = obj.str("posterUrl").takeIf { it.isNotBlank() }
                ?.let { UriSecurityValidator.sanitizeRemotePosterUrl(it) }

            GeminiIdentificationResult(
                title = title,
                category = category,
                seasonNumber = season,
                episodeNumber = episode,
                studioOrAuthor = obj.str("studioOrAuthor").trim(),
                releaseYear = year,
                genres = obj.str("genres").trim(),
                synopsis = obj.str("synopsis").trim(),
                searchQueryForCatalog = obj.str("searchQueryForCatalog").trim().ifBlank { title },
                confidence = confidence,
                originalTitle = originalTitle,
                alternateCatalogQueries = alternates,
                posterUrl = posterUrl,
            )
        }.getOrNull()
    }

    private fun extractJsonObjectSlice(rawText: String): String? {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val firstBrace = cleaned.indexOf('{')
        val lastBrace = cleaned.lastIndexOf('}')
        if (firstBrace == -1 || lastBrace <= firstBrace) return null
        return cleaned.substring(firstBrace, lastBrace + 1)
    }

    private fun JsonObject.str(key: String): String {
        val prim = this[key] as? JsonPrimitive ?: return ""
        return if (prim is JsonNull) "" else prim.content
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return if (prim is JsonNull) null else prim.intOrNull
    }

    private fun JsonObject.doubleOrNull(key: String): Double? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return if (prim is JsonNull) null else prim.doubleOrNull
    }

    private class GeminiTransientException(
        message: String,
        val isRateLimit: Boolean = false,
    ) : RuntimeException(message)
}
