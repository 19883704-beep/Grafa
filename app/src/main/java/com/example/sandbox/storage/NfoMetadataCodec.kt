package com.example.sandbox.storage

import com.example.core.model.MediaCategory
import com.example.core.model.MetadataSource
import com.example.core.model.VideoMetadataDraft
import com.example.core.util.UriSecurityValidator
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.SAXParserFactory

data class ParsedNfoMetadata(
    val title: String? = null,
    val category: MediaCategory? = null,
    val synopsis: String? = null,
    val studioOrAuthor: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val releaseYear: Int? = null,
    val genres: String? = null,
    val posterRemoteUrl: String? = null,
    val source: MetadataSource = MetadataSource.NFO,
)

/**
 * Hardened Kodi / Jellyfin compatible XML .nfo codec with:
 * - DOCTYPE / ENTITY / XXE & Billion-Laughs rejection
 * - Bounded byte, element, and depth limits via hardened SAX streaming parser
 * - Canonical sidecar filename classification (movie.nfo vs episode .nfo)
 */
object NfoMetadataCodec {

    const val CANONICAL_MOVIE_NFO = "movie.nfo"
    const val MAX_NFO_BYTES = 256 * 1024
    private const val MAX_XML_DEPTH = 10
    private const val MAX_XML_ELEMENTS = 320

    fun canonicalNfoFileName(category: MediaCategory, videoFileName: String): String {
        return if (category == MediaCategory.MOVIES) {
            CANONICAL_MOVIE_NFO
        } else {
            val base = UriSecurityValidator.sanitizeStorageNameSegment(
                raw = videoFileName.substringBeforeLast('.'),
                fallback = "episodio",
                maxLength = 140,
            )
            "$base.nfo"
        }
    }

    fun isDuplicateOrLegacySidecar(
        candidateFileName: String,
        canonicalFileName: String,
        videoBaseName: String,
    ): Boolean {
        val lower = candidateFileName.lowercase()
        val canonicalLower = canonicalFileName.lowercase()
        if (lower == canonicalLower) return false

        val cleanBase = Regex.escape(videoBaseName.lowercase())
        val movieDuplicatePattern = Regex("""^movie(\s*\(\d+\))?\.nfo(\.xml)?$""")
        val movieXmlPattern = Regex("""^movie(\s*\(\d+\))?\.xml$""")
        val videoDuplicatePattern = Regex("""^$cleanBase(\s*\(\d+\))?\.(nfo|xml)(\.xml)?$""")
        val escapedNfoXmlPattern = Regex("""^$cleanBase\.nfo(\s*\(\d+\))?\.xml$""")

        return movieDuplicatePattern.matches(lower) ||
            movieXmlPattern.matches(lower) ||
            videoDuplicatePattern.matches(lower) ||
            escapedNfoXmlPattern.matches(lower)
    }

    fun serialize(draft: VideoMetadataDraft): String {
        val rootTag = if (draft.category == MediaCategory.MOVIES) "movie" else "episodedetails"
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
        sb.append("<").append(rootTag).append(">\n")
        sb.append("  <title>").append(escapeXml(UriSecurityValidator.stripBidiAndControl(draft.title))).append("</title>\n")
        if (draft.synopsis.isNotBlank()) {
            sb.append("  <plot>").append(escapeXml(UriSecurityValidator.stripBidiAndControl(draft.synopsis))).append("</plot>\n")
        }
        if (draft.studioOrAuthor.isNotBlank()) {
            sb.append("  <studio>").append(escapeXml(UriSecurityValidator.stripBidiAndControl(draft.studioOrAuthor))).append("</studio>\n")
        }
        draft.seasonNumber?.let {
            sb.append("  <season>").append(it).append("</season>\n")
        }
        draft.episodeNumber?.let {
            sb.append("  <episode>").append(it).append("</episode>\n")
        }
        draft.releaseYear?.let {
            sb.append("  <year>").append(it).append("</year>\n")
        }
        draft.genres.split(',')
            .map { UriSecurityValidator.stripBidiAndControl(it).trim() }
            .filter { it.isNotBlank() }
            .forEach { genre ->
                sb.append("  <genre>").append(escapeXml(genre)).append("</genre>\n")
            }
        draft.posterRemoteUrl?.takeIf { it.isNotBlank() }?.let { thumb ->
            UriSecurityValidator.sanitizeRemotePosterUrl(thumb)?.let { safeThumb ->
                sb.append("  <thumb>").append(escapeXml(safeThumb)).append("</thumb>\n")
            }
        }
        sb.append("  <grafeno_category>").append(draft.category.name).append("</grafeno_category>\n")
        sb.append("  <grafeno_source>").append(draft.source.name).append("</grafeno_source>\n")
        sb.append("</").append(rootTag).append(">\n")
        return sb.toString()
    }

    fun parse(xml: String): ParsedNfoMetadata? {
        if (xml.isBlank() || xml.toByteArray(Charsets.UTF_8).size > MAX_NFO_BYTES) return null

        val lowerHead = xml.take(8192).lowercase()
        if (lowerHead.contains("<!doctype") ||
            lowerHead.contains("<!entity") ||
            lowerHead.contains("<?xml-stylesheet")
        ) {
            return null
        }

        val parsed = runCatching { parseWithHardenedSax(xml) }.getOrNull() ?: return null

        val cleanTitle = parsed.title?.let { UriSecurityValidator.stripBidiAndControl(it).trim() }?.takeIf { it.isNotBlank() }
        val cleanPlot = parsed.plot?.let { UriSecurityValidator.stripBidiAndControl(it).trim() }?.takeIf { it.isNotBlank() }
        val cleanStudio = parsed.studio?.let { UriSecurityValidator.stripBidiAndControl(it).trim() }?.takeIf { it.isNotBlank() }
        val cleanGenres = parsed.genres
            .map { UriSecurityValidator.stripBidiAndControl(it).trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
            .takeIf { it.isNotBlank() }
        val safeThumb = UriSecurityValidator.sanitizeRemotePosterUrl(parsed.thumb)

        val explicitCategory = parsed.grafenoCategory?.let { raw ->
            MediaCategory.entries.firstOrNull { it.name == raw && it != MediaCategory.ALL }
        }
        val category = explicitCategory ?: when (parsed.rootTag) {
            "episodedetails" -> MediaCategory.SERIES
            "movie" -> MediaCategory.MOVIES
            else -> null
        }

        if (cleanTitle == null && cleanPlot == null && cleanStudio == null &&
            parsed.season == null && parsed.episode == null
        ) {
            return null
        }

        return ParsedNfoMetadata(
            title = cleanTitle,
            category = category,
            synopsis = cleanPlot,
            studioOrAuthor = cleanStudio,
            seasonNumber = parsed.season,
            episodeNumber = parsed.episode,
            releaseYear = parsed.year,
            genres = cleanGenres,
            posterRemoteUrl = safeThumb,
            source = MetadataSource.NFO,
        )
    }

    private data class RawXmlNfo(
        val rootTag: String? = null,
        val title: String? = null,
        val plot: String? = null,
        val studio: String? = null,
        val season: Int? = null,
        val episode: Int? = null,
        val year: Int? = null,
        val thumb: String? = null,
        val genres: List<String> = emptyList(),
        val grafenoCategory: String? = null,
    )

    private fun parseWithHardenedSax(xml: String): RawXmlNfo {
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
            isValidating = false
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        val parser = factory.newSAXParser()

        var rootTag: String? = null
        var title: String? = null
        var plot: String? = null
        var outline: String? = null
        var studio: String? = null
        var director: String? = null
        var season: Int? = null
        var episode: Int? = null
        var year: Int? = null
        var thumb: String? = null
        val genres = mutableListOf<String>()
        var grafenoCategory: String? = null

        val handler = object : DefaultHandler() {
            private var depth = 0
            private var elementCount = 0
            private var activeTag: String? = null
            private val textBuffer = StringBuilder()

            override fun resolveEntity(publicId: String?, systemId: String?): InputSource {
                throw SAXException("External entities are forbidden in NFO metadata")
            }

            override fun startElement(
                uri: String?,
                localName: String?,
                qName: String?,
                attributes: Attributes?,
            ) {
                depth++
                elementCount++
                if (depth > MAX_XML_DEPTH || elementCount > MAX_XML_ELEMENTS) {
                    throw SAXException("XML bounds exceeded")
                }
                val tag = (qName ?: localName).orEmpty().lowercase()
                if (depth == 1 && rootTag == null) {
                    rootTag = tag
                } else if (depth == 2) {
                    activeTag = tag
                    textBuffer.setLength(0)
                } else {
                    activeTag = null
                }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (depth == 2 && activeTag != null && textBuffer.length < 32_768) {
                    val allowed = minOf(length, 32_768 - textBuffer.length)
                    textBuffer.append(ch, start, allowed)
                }
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val tag = (qName ?: localName).orEmpty().lowercase()
                if (depth == 2 && activeTag == tag) {
                    val value = textBuffer.toString().trim().takeIf { it.isNotBlank() }
                    when (tag) {
                        "title" -> if (title == null) title = value
                        "plot" -> if (plot == null) plot = value
                        "outline" -> if (outline == null) outline = value
                        "studio" -> if (studio == null) studio = value
                        "director" -> if (director == null) director = value
                        "season" -> if (season == null) season = value?.toIntOrNull()
                        "episode" -> if (episode == null) episode = value?.toIntOrNull()
                        "year" -> if (year == null) year = value?.toIntOrNull()
                        "thumb" -> if (thumb == null) thumb = value
                        "genre" -> value?.let { genres.add(it) }
                        "grafeno_category" -> grafenoCategory = value
                        "lumacine_category" -> if (grafenoCategory == null) grafenoCategory = value
                    }
                    activeTag = null
                    textBuffer.setLength(0)
                }
                depth--
            }
        }

        parser.parse(InputSource(StringReader(xml)), handler)

        return RawXmlNfo(
            rootTag = rootTag,
            title = title,
            plot = plot ?: outline,
            studio = studio ?: director,
            season = season,
            episode = episode,
            year = year,
            thumb = thumb,
            genres = genres,
            grafenoCategory = grafenoCategory,
        )
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
