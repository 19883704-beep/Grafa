package com.example.sandbox.player

import android.content.Context
import android.net.Uri
import com.example.core.model.VideoChapter
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extractor binario ligero sin dependencias externas para capítulos embebidos:
 * - Contenedores ISO-BMFF / MP4 / M4V / MOV (`moov -> udta -> chpl`)
 * - Contenedores Matroska / MKV / WebM (EBML `Segment -> Chapters -> EditionEntry -> ChapterAtom`)
 *
 * Usa lectura con saltos (`FileChannel`) cuando existe un descriptor de archivo para evitar
 * leer bloques `mdat` o `Cluster` de varios gigabytes.
 */
object VideoChapterExtractor {

    private const val MAX_CHAPTERS = 512
    private const val MAX_METADATA_BOX_BYTES = 8 * 1024 * 1024 // 8 MiB
    private const val MAX_CONTAINER_SCAN_BYTES = 16 * 1024 * 1024L // Límite en InputStream secuencial

    suspend fun extractFromUri(context: Context, uriString: String): List<VideoChapter> =
        withContext(Dispatchers.IO) {
            val trimmed = uriString.trim()
            if (trimmed.isEmpty()) return@withContext emptyList()
            val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return@withContext emptyList()
            val scheme = parsed.scheme?.lowercase().orEmpty()
            if (scheme !in setOf("", "file", "content", "android.resource")) {
                return@withContext emptyList()
            }

            if (scheme == "file" || scheme.isEmpty()) {
                val path = parsed.path ?: return@withContext emptyList()
                val file = File(path)
                if (!file.exists() || !file.isFile) return@withContext emptyList()
                return@withContext runCatching {
                    FileInputStream(file).use { fis ->
                        extractFromFileChannel(fis.channel, file.length())
                    }
                }.getOrDefault(emptyList())
            }

            // Intentar abrir FileChannel vía AssetFileDescriptor para saltar mdat/Cluster en O(1)
            val fromAfd = runCatching {
                context.contentResolver.openAssetFileDescriptor(parsed, "r")?.use { afd ->
                    val startOffset = afd.startOffset.coerceAtLeast(0L)
                    val totalLen = if (afd.length >= 0L) afd.length else (afd.parcelFileDescriptor.statSize - startOffset)
                    if (totalLen > 0L) {
                        FileInputStream(afd.fileDescriptor).use { fis ->
                            val channel = fis.channel
                            channel.position(startOffset)
                            extractFromFileChannel(channel, totalLen, baseOffset = startOffset)
                        }
                    } else {
                        null
                    }
                }
            }.getOrNull()
            if (!fromAfd.isNullOrEmpty()) return@withContext fromAfd

            // Fallback secuencial para URIs virtuales / streaming local
            runCatching {
                context.contentResolver.openInputStream(parsed)?.use { stream ->
                    extractFromStream(stream)
                } ?: emptyList()
            }.getOrDefault(emptyList())
        }

    fun extractFromStream(input: InputStream): List<VideoChapter> {
        val buffered = BufferedInputStream(input, 16 * 1024)
        buffered.mark(64)
        val header = ByteArray(16)
        val read = readUpTo(buffered, header)
        if (read < 8) return emptyList()
        buffered.reset()

        return when {
            isEbmlHeader(header, read) -> parseMkvChaptersFromStream(buffered)
            looksLikeIsoBmff(header, read) -> parseMp4ChplFromStream(buffered)
            else -> emptyList()
        }
    }

    private fun extractFromFileChannel(
        channel: FileChannel,
        totalLength: Long,
        baseOffset: Long = 0L
    ): List<VideoChapter> {
        if (totalLength < 8L) return emptyList()
        val header = ByteArray(16)
        channel.position(baseOffset)
        val read = readChannelFully(channel, header, 0, minOf(16, totalLength.toInt()))
        if (read < 8) return emptyList()

        return when {
            isEbmlHeader(header, read) -> parseMkvChaptersFromChannel(channel, baseOffset, baseOffset + totalLength)
            looksLikeIsoBmff(header, read) -> parseMp4ChplFromChannel(channel, baseOffset, baseOffset + totalLength)
            else -> emptyList()
        }
    }

    // -------------------------------------------------------------------------
    // MP4 / ISO-BMFF (moov -> udta -> chpl)
    // -------------------------------------------------------------------------

    private fun looksLikeIsoBmff(header: ByteArray, length: Int): Boolean {
        if (length < 8) return false
        val type = String(header, 4, 4, StandardCharsets.US_ASCII)
        return type in setOf("ftyp", "moov", "mdat", "free", "skip", "wide", "pnot", "uuid")
    }

    private fun parseMp4ChplFromChannel(
        channel: FileChannel,
        startOffset: Long,
        endOffset: Long
    ): List<VideoChapter> {
        var pos = startOffset
        val header = ByteArray(16)
        while (pos + 8 <= endOffset) {
            channel.position(pos)
            if (readChannelFully(channel, header, 0, 8) < 8) break
            val size32 = readUInt32BE(header, 0)
            val boxType = String(header, 4, 4, StandardCharsets.US_ASCII)
            var headerBytes = 8L
            val boxSize = when (size32) {
                0L -> endOffset - pos
                1L -> {
                    if (pos + 16 > endOffset || readChannelFully(channel, header, 8, 8) < 8) break
                    headerBytes = 16L
                    readUInt64BE(header, 8)
                }
                else -> size32
            }
            if (boxSize < headerBytes || pos + boxSize > endOffset) break

            if (boxType == "moov") {
                val payloadStart = pos + headerBytes
                val payloadEnd = pos + boxSize
                val chapters = findUdtaChplInChannel(channel, payloadStart, payloadEnd)
                if (chapters.isNotEmpty()) return chapters
            }
            pos += boxSize
        }
        return emptyList()
    }

    private fun findUdtaChplInChannel(
        channel: FileChannel,
        startOffset: Long,
        endOffset: Long
    ): List<VideoChapter> {
        var pos = startOffset
        val header = ByteArray(16)
        while (pos + 8 <= endOffset) {
            channel.position(pos)
            if (readChannelFully(channel, header, 0, 8) < 8) break
            val size32 = readUInt32BE(header, 0)
            val boxType = String(header, 4, 4, StandardCharsets.US_ASCII)
            var headerBytes = 8L
            val boxSize = when (size32) {
                0L -> endOffset - pos
                1L -> {
                    if (pos + 16 > endOffset || readChannelFully(channel, header, 8, 8) < 8) break
                    headerBytes = 16L
                    readUInt64BE(header, 8)
                }
                else -> size32
            }
            if (boxSize < headerBytes || pos + boxSize > endOffset) break

            val payloadStart = pos + headerBytes
            val payloadEnd = pos + boxSize
            when (boxType) {
                "udta" -> {
                    val found = findUdtaChplInChannel(channel, payloadStart, payloadEnd)
                    if (found.isNotEmpty()) return found
                }
                "chpl" -> {
                    val payloadSize = (payloadEnd - payloadStart).toInt()
                    if (payloadSize in 6..MAX_METADATA_BOX_BYTES) {
                        val bytes = ByteArray(payloadSize)
                        channel.position(payloadStart)
                        if (readChannelFully(channel, bytes, 0, payloadSize) == payloadSize) {
                            val parsed = parseChplPayload(bytes)
                            if (parsed.isNotEmpty()) return parsed
                        }
                    }
                }
            }
            pos += boxSize
        }
        return emptyList()
    }

    private fun parseMp4ChplFromStream(input: InputStream): List<VideoChapter> {
        var consumed = 0L
        val header = ByteArray(8)
        while (consumed < MAX_CONTAINER_SCAN_BYTES) {
            if (readFully(input, header, 0, 8) < 8) break
            consumed += 8L
            val size32 = readUInt32BE(header, 0)
            val boxType = String(header, 4, 4, StandardCharsets.US_ASCII)
            var headerBytes = 8L
            val boxSize = when (size32) {
                0L -> MAX_METADATA_BOX_BYTES.toLong()
                1L -> {
                    val ext = ByteArray(8)
                    if (readFully(input, ext, 0, 8) < 8) break
                    consumed += 8L
                    headerBytes = 16L
                    readUInt64BE(ext, 0)
                }
                else -> size32
            }
            if (boxSize < headerBytes) break
            val payloadSize = boxSize - headerBytes

            if (boxType == "moov" && payloadSize in 8..MAX_METADATA_BOX_BYTES) {
                val payload = ByteArray(payloadSize.toInt())
                if (readFully(input, payload, 0, payload.size) == payload.size) {
                    val found = scanMp4ContainerBytesForChpl(payload, 0, payload.size)
                    if (found.isNotEmpty()) return found
                }
                consumed += payloadSize
            } else {
                if (!skipExactly(input, payloadSize)) break
                consumed += payloadSize
            }
        }
        return emptyList()
    }

    private fun scanMp4ContainerBytesForChpl(
        data: ByteArray,
        start: Int,
        end: Int
    ): List<VideoChapter> {
        var pos = start
        while (pos + 8 <= end) {
            val size32 = readUInt32BE(data, pos)
            val boxType = String(data, pos + 4, 4, StandardCharsets.US_ASCII)
            var headerBytes = 8
            val boxSizeLong = when (size32) {
                0L -> (end - pos).toLong()
                1L -> {
                    if (pos + 16 > end) break
                    headerBytes = 16
                    readUInt64BE(data, pos + 8)
                }
                else -> size32
            }
            if (boxSizeLong < headerBytes || pos + boxSizeLong > end) break
            val boxEnd = pos + boxSizeLong.toInt()
            val payloadStart = pos + headerBytes
            when (boxType) {
                "udta" -> {
                    val found = scanMp4ContainerBytesForChpl(data, payloadStart, boxEnd)
                    if (found.isNotEmpty()) return found
                }
                "chpl" -> {
                    val payload = data.copyOfRange(payloadStart, boxEnd)
                    val parsed = parseChplPayload(payload)
                    if (parsed.isNotEmpty()) return parsed
                }
            }
            pos = boxEnd
        }
        return emptyList()
    }

    /**
     * Decodifica el payload del átomo `chpl` (Nero/MP4Box/FFmpeg):
     * - version (1B), flags (3B)
     * - si version == 1: reserved (4B)
     * - entryCount (1B)
     * - Por capítulo: startTimestamp (uint64 en unidades de 100ns), titleLen (1B), UTF-8 title
     */
    internal fun parseChplPayload(payload: ByteArray): List<VideoChapter> {
        if (payload.size < 6) return emptyList()
        var offset = 0
        val version = payload[offset].toInt() and 0xFF
        offset += 4 // version (1) + flags (3)
        if (version >= 1) {
            if (offset + 4 > payload.size) return emptyList()
            offset += 4 // reserved
        }
        if (offset >= payload.size) return emptyList()
        val count = (payload[offset].toInt() and 0xFF).coerceAtMost(MAX_CHAPTERS)
        offset += 1
        if (count == 0) return emptyList()

        val chapters = ArrayList<VideoChapter>(count)
        for (index in 0 until count) {
            if (offset + 9 > payload.size) break
            val start100Ns = readUInt64BE(payload, offset)
            offset += 8
            val titleLen = payload[offset].toInt() and 0xFF
            offset += 1
            if (offset + titleLen > payload.size) break
            val rawTitle = String(payload, offset, titleLen, StandardCharsets.UTF_8).trim()
            offset += titleLen

            val startMs = (start100Ns / 10_000L).coerceAtLeast(0L)
            chapters += VideoChapter(
                index = index + 1,
                title = rawTitle.ifBlank { "Capítulo ${index + 1}" },
                startTimeMs = startMs
            )
        }
        return finalizeChapters(chapters)
    }

    // -------------------------------------------------------------------------
    // MKV / WebM (EBML Segment -> Chapters -> EditionEntry -> ChapterAtom)
    // -------------------------------------------------------------------------

    private fun isEbmlHeader(header: ByteArray, length: Int): Boolean {
        return length >= 4 &&
            (header[0].toInt() and 0xFF) == 0x1A &&
            (header[1].toInt() and 0xFF) == 0x45 &&
            (header[2].toInt() and 0xFF) == 0xDF &&
            (header[3].toInt() and 0xFF) == 0xA3
    }

    private fun parseMkvChaptersFromChannel(
        channel: FileChannel,
        startOffset: Long,
        endOffset: Long
    ): List<VideoChapter> {
        var pos = startOffset
        while (pos < endOffset) {
            channel.position(pos)
            val id = readEbmlIdFromChannel(channel, endOffset) ?: break
            val size = readEbmlSizeFromChannel(channel, endOffset) ?: break
            val payloadStart = channel.position()
            val elementEnd = if (size.unknown) endOffset else (payloadStart + size.value).coerceAtMost(endOffset)

            when (id) {
                EBML_ID_SEGMENT -> {
                    // Recorrer hijos de primer nivel dentro de Segment, saltando Clusters
                    var childPos = payloadStart
                    while (childPos < elementEnd) {
                        channel.position(childPos)
                        val childId = readEbmlIdFromChannel(channel, elementEnd) ?: break
                        val childSize = readEbmlSizeFromChannel(channel, elementEnd) ?: break
                        val childPayloadStart = channel.position()
                        val childEnd = if (childSize.unknown) {
                            elementEnd
                        } else {
                            (childPayloadStart + childSize.value).coerceAtMost(elementEnd)
                        }

                        if (childId == EBML_ID_CHAPTERS) {
                            val len = (childEnd - childPayloadStart).toInt()
                            if (len in 2..MAX_METADATA_BOX_BYTES) {
                                val buf = ByteArray(len)
                                channel.position(childPayloadStart)
                                if (readChannelFully(channel, buf, 0, len) == len) {
                                    val parsed = parseEbmlChaptersPayload(buf, 0, len)
                                    if (parsed.isNotEmpty()) return parsed
                                }
                            }
                        }
                        if (childSize.unknown || childEnd <= childPos) break
                        childPos = childEnd
                    }
                    return emptyList()
                }
                else -> {
                    if (size.unknown || elementEnd <= pos) break
                    pos = elementEnd
                }
            }
        }
        return emptyList()
    }

    private fun parseMkvChaptersFromStream(input: InputStream): List<VideoChapter> {
        var consumed = 0L
        while (consumed < MAX_CONTAINER_SCAN_BYTES) {
            val idRes = readEbmlIdFromStream(input) ?: break
            consumed += idRes.bytesRead
            val sizeRes = readEbmlSizeFromStream(input) ?: break
            consumed += sizeRes.bytesRead

            when (idRes.value) {
                EBML_ID_SEGMENT -> {
                    // Leer hijos de Segment (hasta MAX_CONTAINER_SCAN_BYTES)
                    while (consumed < MAX_CONTAINER_SCAN_BYTES) {
                        val childId = readEbmlIdFromStream(input) ?: break
                        consumed += childId.bytesRead
                        val childSize = readEbmlSizeFromStream(input) ?: break
                        consumed += childSize.bytesRead

                        if (childId.value == EBML_ID_CHAPTERS && !childSize.unknown && childSize.value in 2..MAX_METADATA_BOX_BYTES) {
                            val buf = ByteArray(childSize.value.toInt())
                            if (readFully(input, buf, 0, buf.size) == buf.size) {
                                return parseEbmlChaptersPayload(buf, 0, buf.size)
                            }
                            return emptyList()
                        } else if (childSize.unknown) {
                            return emptyList()
                        } else {
                            if (!skipExactly(input, childSize.value)) return emptyList()
                            consumed += childSize.value
                        }
                    }
                    return emptyList()
                }
                else -> {
                    if (sizeRes.unknown) break
                    if (!skipExactly(input, sizeRes.value)) break
                    consumed += sizeRes.value
                }
            }
        }
        return emptyList()
    }

    internal fun parseEbmlChaptersPayload(data: ByteArray, start: Int, end: Int): List<VideoChapter> {
        val collected = ArrayList<VideoChapter>()
        var pos = start
        while (pos < end && collected.size < MAX_CHAPTERS) {
            val idRes = readEbmlIdFromArray(data, pos, end) ?: break
            pos += idRes.bytesRead
            val sizeRes = readEbmlSizeFromArray(data, pos, end) ?: break
            pos += sizeRes.bytesRead
            val elemEnd = if (sizeRes.unknown) end else (pos + sizeRes.value.toInt()).coerceAtMost(end)

            if (idRes.value == EBML_ID_EDITION_ENTRY) {
                parseEditionEntry(data, pos, elemEnd, collected)
                if (collected.isNotEmpty()) break // Usar la primera edición con capítulos válidos
            } else if (idRes.value == EBML_ID_CHAPTER_ATOM) {
                parseChapterAtom(data, pos, elemEnd, collected.size + 1)?.let { collected += it }
            }
            if (elemEnd <= pos) break
            pos = elemEnd
        }
        return finalizeChapters(collected)
    }

    private fun parseEditionEntry(
        data: ByteArray,
        start: Int,
        end: Int,
        out: MutableList<VideoChapter>
    ) {
        var pos = start
        while (pos < end && out.size < MAX_CHAPTERS) {
            val idRes = readEbmlIdFromArray(data, pos, end) ?: break
            pos += idRes.bytesRead
            val sizeRes = readEbmlSizeFromArray(data, pos, end) ?: break
            pos += sizeRes.bytesRead
            val elemEnd = if (sizeRes.unknown) end else (pos + sizeRes.value.toInt()).coerceAtMost(end)

            if (idRes.value == EBML_ID_CHAPTER_ATOM) {
                parseChapterAtom(data, pos, elemEnd, out.size + 1)?.let { out += it }
            }
            if (elemEnd <= pos) break
            pos = elemEnd
        }
    }

    private fun parseChapterAtom(
        data: ByteArray,
        start: Int,
        end: Int,
        fallbackIndex: Int
    ): VideoChapter? {
        var pos = start
        var timeStartNs: Long? = null
        var timeEndNs: Long? = null
        var title: String? = null

        while (pos < end) {
            val idRes = readEbmlIdFromArray(data, pos, end) ?: break
            pos += idRes.bytesRead
            val sizeRes = readEbmlSizeFromArray(data, pos, end) ?: break
            pos += sizeRes.bytesRead
            val elemEnd = if (sizeRes.unknown) end else (pos + sizeRes.value.toInt()).coerceAtMost(end)

            when (idRes.value) {
                EBML_ID_CHAPTER_TIME_START -> {
                    timeStartNs = readBigEndianUnsigned(data, pos, elemEnd - pos)
                }
                EBML_ID_CHAPTER_TIME_END -> {
                    timeEndNs = readBigEndianUnsigned(data, pos, elemEnd - pos)
                }
                EBML_ID_CHAPTER_DISPLAY -> {
                    if (title.isNullOrBlank()) {
                        title = parseChapterDisplay(data, pos, elemEnd)
                    }
                }
            }
            if (elemEnd <= pos) break
            pos = elemEnd
        }

        val startNs = timeStartNs ?: return null
        val startMs = (startNs / 1_000_000L).coerceAtLeast(0L)
        val endMs = timeEndNs?.let { (it / 1_000_000L).coerceAtLeast(startMs) }
        return VideoChapter(
            index = fallbackIndex,
            title = title?.takeIf { it.isNotBlank() } ?: "Capítulo $fallbackIndex",
            startTimeMs = startMs,
            endTimeMs = endMs
        )
    }

    private fun parseChapterDisplay(data: ByteArray, start: Int, end: Int): String? {
        var pos = start
        while (pos < end) {
            val idRes = readEbmlIdFromArray(data, pos, end) ?: break
            pos += idRes.bytesRead
            val sizeRes = readEbmlSizeFromArray(data, pos, end) ?: break
            pos += sizeRes.bytesRead
            val elemEnd = if (sizeRes.unknown) end else (pos + sizeRes.value.toInt()).coerceAtMost(end)

            if (idRes.value == EBML_ID_CHAP_STRING && elemEnd > pos) {
                val len = (elemEnd - pos).coerceAtMost(512)
                return String(data, pos, len, StandardCharsets.UTF_8).trim().trimEnd('\u0000')
            }
            if (elemEnd <= pos) break
            pos = elemEnd
        }
        return null
    }

    private fun finalizeChapters(raw: List<VideoChapter>): List<VideoChapter> {
        if (raw.isEmpty()) return emptyList()
        val sorted = raw.sortedBy { it.startTimeMs }
        return sorted.mapIndexed { idx, chapter ->
            val nextStart = sorted.getOrNull(idx + 1)?.startTimeMs
            val resolvedEnd = chapter.endTimeMs ?: nextStart
            chapter.copy(index = idx + 1, endTimeMs = resolvedEnd)
        }
    }

    // -------------------------------------------------------------------------
    // EBML VINT & utilidades binarias
    // -------------------------------------------------------------------------

    private data class VintResult(val value: Long, val bytesRead: Int, val unknown: Boolean = false)

    private fun readEbmlIdFromChannel(channel: FileChannel, limit: Long): Long? {
        val pos = channel.position()
        if (pos >= limit) return null
        val first = ByteArray(1)
        if (readChannelFully(channel, first, 0, 1) < 1) return null
        val b0 = first[0].toInt() and 0xFF
        val len = vintLength(b0) ?: return null
        if (len > 4 || pos + len > limit) return null
        var value = b0.toLong()
        if (len > 1) {
            val rest = ByteArray(len - 1)
            if (readChannelFully(channel, rest, 0, rest.size) < rest.size) return null
            for (b in rest) {
                value = (value shl 8) or (b.toInt() and 0xFF).toLong()
            }
        }
        return value
    }

    private fun readEbmlSizeFromChannel(channel: FileChannel, limit: Long): VintResult? {
        val pos = channel.position()
        if (pos >= limit) return null
        val first = ByteArray(1)
        if (readChannelFully(channel, first, 0, 1) < 1) return null
        val b0 = first[0].toInt() and 0xFF
        val len = vintLength(b0) ?: return null
        if (pos + len > limit) return null
        val mask = 0xFF ushr len
        var value = (b0 and mask).toLong()
        var allOnes = value == mask.toLong()
        if (len > 1) {
            val rest = ByteArray(len - 1)
            if (readChannelFully(channel, rest, 0, rest.size) < rest.size) return null
            for (b in rest) {
                val u = b.toInt() and 0xFF
                if (u != 0xFF) allOnes = false
                value = (value shl 8) or u.toLong()
            }
        }
        return VintResult(value = value, bytesRead = len, unknown = allOnes)
    }

    private fun readEbmlIdFromStream(input: InputStream): VintResult? {
        val b0 = input.read()
        if (b0 < 0) return null
        val len = vintLength(b0) ?: return null
        if (len > 4) return null
        var value = b0.toLong()
        for (i in 1 until len) {
            val b = input.read()
            if (b < 0) return null
            value = (value shl 8) or b.toLong()
        }
        return VintResult(value = value, bytesRead = len)
    }

    private fun readEbmlSizeFromStream(input: InputStream): VintResult? {
        val b0 = input.read()
        if (b0 < 0) return null
        val len = vintLength(b0) ?: return null
        val mask = 0xFF ushr len
        var value = (b0 and mask).toLong()
        var allOnes = value == mask.toLong()
        for (i in 1 until len) {
            val b = input.read()
            if (b < 0) return null
            if (b != 0xFF) allOnes = false
            value = (value shl 8) or b.toLong()
        }
        return VintResult(value = value, bytesRead = len, unknown = allOnes)
    }

    private fun readEbmlIdFromArray(data: ByteArray, offset: Int, end: Int): VintResult? {
        if (offset >= end) return null
        val b0 = data[offset].toInt() and 0xFF
        val len = vintLength(b0) ?: return null
        if (len > 4 || offset + len > end) return null
        var value = b0.toLong()
        for (i in 1 until len) {
            value = (value shl 8) or (data[offset + i].toInt() and 0xFF).toLong()
        }
        return VintResult(value = value, bytesRead = len)
    }

    private fun readEbmlSizeFromArray(data: ByteArray, offset: Int, end: Int): VintResult? {
        if (offset >= end) return null
        val b0 = data[offset].toInt() and 0xFF
        val len = vintLength(b0) ?: return null
        if (offset + len > end) return null
        val mask = 0xFF ushr len
        var value = (b0 and mask).toLong()
        var allOnes = value == mask.toLong()
        for (i in 1 until len) {
            val u = data[offset + i].toInt() and 0xFF
            if (u != 0xFF) allOnes = false
            value = (value shl 8) or u.toLong()
        }
        return VintResult(value = value, bytesRead = len, unknown = allOnes)
    }

    private fun vintLength(firstByte: Int): Int? {
        if (firstByte == 0) return null
        var mask = 0x80
        for (len in 1..8) {
            if ((firstByte and mask) != 0) return len
            mask = mask ushr 1
        }
        return null
    }

    private fun readBigEndianUnsigned(data: ByteArray, offset: Int, length: Int): Long {
        if (length <= 0 || offset + length > data.size) return 0L
        var value = 0L
        for (i in 0 until minOf(length, 8)) {
            value = (value shl 8) or (data[offset + i].toInt() and 0xFF).toLong()
        }
        return value
    }

    private fun readUInt32BE(data: ByteArray, offset: Int): Long {
        return ((data[offset].toLong() and 0xFF) shl 24) or
            ((data[offset + 1].toLong() and 0xFF) shl 16) or
            ((data[offset + 2].toLong() and 0xFF) shl 8) or
            (data[offset + 3].toLong() and 0xFF)
    }

    private fun readUInt64BE(data: ByteArray, offset: Int): Long {
        var value = 0L
        for (i in 0 until 8) {
            value = (value shl 8) or (data[offset + i].toLong() and 0xFF)
        }
        return value
    }

    private fun readChannelFully(channel: FileChannel, dst: ByteArray, offset: Int, length: Int): Int {
        val buf = ByteBuffer.wrap(dst, offset, length)
        var total = 0
        while (total < length) {
            val n = channel.read(buf)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun readUpTo(input: InputStream, dst: ByteArray): Int {
        var total = 0
        while (total < dst.size) {
            val n = input.read(dst, total, dst.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun readFully(input: InputStream, dst: ByteArray, offset: Int, length: Int): Int {
        var total = 0
        while (total < length) {
            val n = input.read(dst, offset + total, length - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun skipExactly(input: InputStream, bytesToSkip: Long): Boolean {
        var remaining = bytesToSkip
        while (remaining > 0L) {
            val skipped = try {
                input.skip(remaining)
            } catch (_: EOFException) {
                return false
            }
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (input.read() < 0) return false
                remaining -= 1L
            }
        }
        return true
    }

    private const val EBML_ID_SEGMENT = 0x18538067L
    private const val EBML_ID_CHAPTERS = 0x1043A770L
    private const val EBML_ID_EDITION_ENTRY = 0x45B9L
    private const val EBML_ID_CHAPTER_ATOM = 0xB6L
    private const val EBML_ID_CHAPTER_TIME_START = 0x91L
    private const val EBML_ID_CHAPTER_TIME_END = 0x92L
    private const val EBML_ID_CHAPTER_DISPLAY = 0x80L
    private const val EBML_ID_CHAP_STRING = 0x85L
}
