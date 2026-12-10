package com.example.sandbox.thumbnail

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import com.example.core.model.ResourcePowerMode
import com.example.core.model.ThumbnailQualityMode
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.ui.theme.DynamicColorEngine
import com.example.ui.theme.GlacialCyan
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class ExtractedMediaPreview(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val thumbnailPath: String?,
    val accentColorArgb: Long,
)

class ThumbnailSandbox(
    private val context: Context,
    private val supervisor: SandboxSupervisor,
    private val isPlaybackActive: () -> Boolean = { false },
) {
    private val ecoSemaphore = Semaphore(permits = ResourcePowerMode.BATTERY_SAVER.maxThumbnailPermits)
    private val balancedSemaphore = Semaphore(permits = ResourcePowerMode.BALANCED.maxThumbnailPermits)
    private val turboSemaphore = Semaphore(permits = ResourcePowerMode.HIGH_PERFORMANCE.maxThumbnailPermits)
    private val lruMutex = Mutex()

    private val cacheDir: File by lazy {
        val target = File(context.cacheDir, "grafeno_thumbs").apply { mkdirs() }
        val legacy = File(context.cacheDir, "lumacine_thumbs")
        if (legacy.exists() && legacy.isDirectory) {
            runCatching {
                legacy.listFiles().orEmpty().forEach { file ->
                    if (file.isFile) {
                        val dest = File(target, file.name)
                        if (!dest.exists()) {
                            file.renameTo(dest)
                        } else {
                            file.delete()
                        }
                    }
                }
                legacy.deleteRecursively()
            }
        }
        target
    }

    private fun semaphoreFor(powerMode: ResourcePowerMode): Semaphore = when (powerMode) {
        ResourcePowerMode.BATTERY_SAVER -> ecoSemaphore
        ResourcePowerMode.BALANCED -> balancedSemaphore
        ResourcePowerMode.HIGH_PERFORMANCE -> turboSemaphore
    }

    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            supervisor.isolatedScope.launch(supervisor.serialStorageDispatcher) {
                pruneCacheToLimit(maxCacheMb = 120)
            }
        }
    }

    suspend fun extractMetadataAndThumbnail(
        uriString: String,
        qualityMode: ThumbnailQualityMode = ThumbnailQualityMode.ULTRA_1440P,
        powerMode: ResourcePowerMode = ResourcePowerMode.BALANCED,
        maxCacheMb: Int = 250,
        pauseDuringPlayback: Boolean = false,
    ): SandboxResult<ExtractedMediaPreview> {
        if (pauseDuringPlayback) {
            while (isPlaybackActive()) {
                kotlinx.coroutines.delay(1_200L)
            }
        }
        return semaphoreFor(powerMode).withPermit {
            supervisor.runIsolated(
                sandboxId = SandboxId.THUMBNAIL,
                dispatcher = supervisor.boundedMediaDispatcher,
                fallbackMessage = "Miniatura omitida para archivo complejo",
            ) {
                val thumbFile = File(cacheDir, "${sha256("${uriString}_${qualityMode.maxWidthPx}")}.jpg")
                val result = withTimeoutOrNull(12_000L) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        val parsedUri = Uri.parse(uriString)
                        var opened = false
                        if (parsedUri.scheme == "file" && !parsedUri.path.isNullOrBlank()) {
                            opened = runCatching { retriever.setDataSource(parsedUri.path) }.isSuccess
                        }
                        if (!opened) {
                            opened = runCatching { retriever.setDataSource(context, parsedUri) }.isSuccess
                        }
                        if (!opened) {
                            opened = runCatching {
                                context.contentResolver.openFileDescriptor(parsedUri, "r")?.use { pfd ->
                                    retriever.setDataSource(pfd.fileDescriptor)
                                }
                            }.isSuccess
                        }

                        var durationMs = if (opened) {
                            runCatching {
                                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                    ?.toLongOrNull()?.coerceAtLeast(0L)
                            }.getOrNull() ?: 0L
                        } else {
                            0L
                        }

                        var width = if (opened) {
                            runCatching {
                                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                                    ?.toIntOrNull()?.coerceIn(0, 16_384)
                            }.getOrNull() ?: 0
                        } else {
                            0
                        }

                        var height = if (opened) {
                            runCatching {
                                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                                    ?.toIntOrNull()?.coerceIn(0, 16_384)
                            }.getOrNull() ?: 0
                        } else {
                            0
                        }

                        if (durationMs == 0L || width == 0 || height == 0) {
                            val fallbackMeta = extractBasicTrackInfoWithExtractor(parsedUri)
                            if (durationMs == 0L && fallbackMeta.first > 0L) durationMs = fallbackMeta.first
                            if (width == 0 && fallbackMeta.second > 0) width = fallbackMeta.second
                            if (height == 0 && fallbackMeta.third > 0) height = fallbackMeta.third
                        }

                        var accentColor = 0xFF0E293BL
                        val savedPath = if (thumbFile.exists() && thumbFile.length() > 0L) {
                            runCatching { thumbFile.setLastModified(System.currentTimeMillis()) }
                            thumbFile.absolutePath
                        } else if (opened) {
                            val candidateTimesUs = buildCandidateFrameTimesUs(durationMs)
                            var chosenFrame: Bitmap? = null
                            var fallbackDarkFrame: Bitmap? = null

                            for (timeUs in candidateTimesUs) {
                                val frame = extractFrameSafe(retriever, timeUs, qualityMode.maxWidthPx)
                                    ?: continue
                                if (frame.width !in 1..16_384 || frame.height !in 1..16_384) {
                                    frame.recycle()
                                    continue
                                }
                                if (!isMostlyDarkFrame(frame)) {
                                    fallbackDarkFrame?.recycle()
                                    chosenFrame = frame
                                    break
                                } else if (fallbackDarkFrame == null) {
                                    fallbackDarkFrame = frame
                                } else {
                                    frame.recycle()
                                }
                            }

                            val rawFrame = chosenFrame ?: fallbackDarkFrame
                            if (rawFrame != null) {
                                val scaled = downscaleBitmap(rawFrame, maxWidth = qualityMode.maxWidthPx)
                                if (scaled !== rawFrame) rawFrame.recycle()
                                accentColor = extractDominantGlowColor(scaled)
                                FileOutputStream(thumbFile).use { fos ->
                                    scaled.compress(Bitmap.CompressFormat.JPEG, qualityMode.jpegQuality, fos)
                                }
                                scaled.recycle()
                                if (maxCacheMb > 0) {
                                    pruneCacheToLimit(maxCacheMb)
                                }
                                thumbFile.absolutePath
                            } else {
                                null
                            }
                        } else {
                            null
                        }

                        ExtractedMediaPreview(
                            durationMs = durationMs,
                            width = width,
                            height = height,
                            thumbnailPath = savedPath,
                            accentColorArgb = accentColor,
                        )
                    } finally {
                        runCatching { retriever.release() }
                    }
                }
                result ?: error("Tiempo de espera agotado al extraer fotograma")
            }
        }
    }

    private fun buildCandidateFrameTimesUs(durationMs: Long): List<Long> {
        if (durationMs <= 0L) {
            return listOf(25_000_000L, 10_000_000L, 2_000_000L, 0L, -1L)
        }
        val durUs = durationMs * 1000L
        return buildList {
            if (durationMs > 8_000L) {
                add(durUs / 7L)
                add(durUs / 3L)
                add(durUs / 2L)
            } else if (durationMs > 1_500L) {
                add(durUs / 3L)
                add(1_000_000L)
            }
            add(0L)
            add(-1L)
        }.distinct()
    }

    private fun extractFrameSafe(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        maxWidthPx: Int,
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && maxWidthPx > 0) {
            val scaled = runCatching {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    maxWidthPx,
                    maxWidthPx,
                )
            }.getOrNull()
            if (scaled != null) return scaled
        }
        return runCatching {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull()
    }

    private fun isMostlyDarkFrame(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return true
        val stepX = (w / 8).coerceAtLeast(1)
        val stepY = (h / 8).coerceAtLeast(1)
        var samples = 0
        var brightSamples = 0
        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                val pixel = bitmap.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                val luma = (r * 299 + g * 587 + b * 114) / 1000
                if (luma > 24) brightSamples++
                samples++
                x += stepX
            }
            y += stepY
        }
        return samples > 0 && (brightSamples.toFloat() / samples.toFloat()) < 0.12f
    }

    private fun extractBasicTrackInfoWithExtractor(parsedUri: Uri): Triple<Long, Int, Int> {
        val extractor = android.media.MediaExtractor()
        return try {
            val setOk = if (parsedUri.scheme == "file" && !parsedUri.path.isNullOrBlank()) {
                runCatching { extractor.setDataSource(parsedUri.path!!) }.isSuccess
            } else {
                runCatching { extractor.setDataSource(context, parsedUri, null) }.isSuccess
            }
            if (!setOk) return Triple(0L, 0, 0)
            var durationMs = 0L
            var width = 0
            var height = 0
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    if (format.containsKey(android.media.MediaFormat.KEY_WIDTH)) {
                        width = format.getInteger(android.media.MediaFormat.KEY_WIDTH).coerceIn(0, 16_384)
                    }
                    if (format.containsKey(android.media.MediaFormat.KEY_HEIGHT)) {
                        height = format.getInteger(android.media.MediaFormat.KEY_HEIGHT).coerceIn(0, 16_384)
                    }
                    if (format.containsKey(android.media.MediaFormat.KEY_DURATION)) {
                        durationMs = (format.getLong(android.media.MediaFormat.KEY_DURATION) / 1000L).coerceAtLeast(0L)
                    }
                    break
                }
            }
            Triple(durationMs, width, height)
        } catch (_: Throwable) {
            Triple(0L, 0, 0)
        } finally {
            runCatching { extractor.release() }
        }
    }

    suspend fun pruneCacheToLimit(maxCacheMb: Int): Int {
        if (maxCacheMb <= 0) return 0
        val maxBytes = maxCacheMb.toLong() * 1024L * 1024L
        return lruMutex.withLock {
            val files = cacheDir.listFiles()
                .orEmpty()
                .filter { it.isFile }
                .sortedBy { it.lastModified() }
            var total = files.sumOf { it.length().coerceAtLeast(0L) }
            var removed = 0
            for (file in files) {
                if (total <= maxBytes) break
                val len = file.length().coerceAtLeast(0L)
                if (file.delete()) {
                    total -= len
                    removed++
                }
            }
            removed
        }
    }

    suspend fun cleanOrphanedThumbnails(referencedPaths: Set<String>): Pair<Int, Long> {
        return lruMutex.withLock {
            var count = 0
            var freed = 0L
            cacheDir.listFiles().orEmpty().forEach { file ->
                if (file.isFile && file.absolutePath !in referencedPaths) {
                    val len = file.length().coerceAtLeast(0L)
                    if (file.delete()) {
                        count++
                        freed += len
                    }
                }
            }
            count to freed
        }
    }

    suspend fun repairCorruptedThumbnails(): Pair<Int, Long> {
        return lruMutex.withLock {
            var removed = 0
            var freed = 0L
            cacheDir.listFiles().orEmpty().forEach { file ->
                if (!file.isFile) return@forEach
                val len = file.length().coerceAtLeast(0L)
                val isCorrupted = if (len <= 0L) {
                    true
                } else {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    runCatching {
                        BitmapFactory.decodeFile(file.absolutePath, opts)
                        opts.outWidth <= 0 || opts.outHeight <= 0
                    }.getOrDefault(true)
                }
                if (isCorrupted && file.delete()) {
                    removed++
                    freed += len
                }
            }
            removed to freed
        }
    }

    fun getCacheStats(): Pair<Int, Long> {
        val files = cacheDir.listFiles().orEmpty().filter { it.isFile }
        return files.size to files.sumOf { it.length().coerceAtLeast(0L) }
    }

    suspend fun clearCache(): SandboxResult<Long> {
        return supervisor.runIsolated(
            sandboxId = SandboxId.THUMBNAIL,
            fallbackMessage = "No se pudo limpiar la caché de miniaturas",
        ) {
            lruMutex.withLock {
                var freed = 0L
                cacheDir.listFiles().orEmpty().forEach { file ->
                    if (file.isFile) {
                        val len = file.length().coerceAtLeast(0L)
                        if (file.delete()) freed += len
                    }
                }
                freed
            }
        }
    }

    private fun downscaleBitmap(source: Bitmap, maxWidth: Int): Bitmap {
        if (source.width <= maxWidth) return source
        val ratio = maxWidth.toFloat() / source.width.toFloat()
        val targetHeight = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, maxWidth, targetHeight, true)
    }

    private fun extractDominantGlowColor(bitmap: Bitmap): Long {
        val palette = Palette.from(bitmap).maximumColorCount(12).generate()
        val pickedRgb = palette.vibrantSwatch?.rgb
            ?: palette.lightVibrantSwatch?.rgb
            ?: palette.mutedSwatch?.takeIf { it.hsl[1] >= 0.18f }?.rgb
            ?: palette.darkVibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: GlacialCyan.toArgb()
        val normalized = DynamicColorEngine.normalizeDynamicAccent(
            seed = Color(pickedRgb),
            isLight = false,
        )
        return (normalized.toArgb().toLong() and 0xFFFFFFFFL)
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
