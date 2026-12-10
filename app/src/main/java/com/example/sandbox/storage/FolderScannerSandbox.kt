package com.example.sandbox.storage

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaCodecList
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MimeTypes
import com.example.core.model.MediaCategory
import com.example.core.model.MetadataSource
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.core.util.FormatUtils
import com.example.core.util.MediaClassifier
import com.example.core.util.UriSecurityValidator
import com.example.data.local.LinkedFolderEntity
import com.example.data.local.VideoEntryEntity
import java.io.File

data class ScannedFolderPayload(
    val folder: LinkedFolderEntity,
    val videos: List<VideoEntryEntity>,
)

data class StorageCodecDiagnostics(
    val accessibleFolders: Int,
    val writableFolders: Int,
    val revokedFolders: Int,
    val hardwareVideoDecoderCount: Int,
    val ffmpegReady: Boolean,
)

class FolderScannerSandbox(
    private val context: Context,
    private val supervisor: SandboxSupervisor,
) {
    private val supportedVideoExtensions = setOf(
        "mp4", "mkv", "webm", "mov", "avi", "m4v", "ts", "flv", "3gp", "wmv",
    )

    private val subtitleMimeByExt = mapOf(
        "srt" to MimeTypes.APPLICATION_SUBRIP,
        "vtt" to MimeTypes.TEXT_VTT,
        "ass" to MimeTypes.TEXT_SSA,
        "ssa" to MimeTypes.TEXT_SSA,
    )

    fun cleanupBundledDemoFiles() {
        runCatching {
            val demoDir = File(context.filesDir, "demo")
            if (demoDir.exists()) {
                demoDir.deleteRecursively()
            }
        }
    }

    fun createBundledDemoVideoEntity(): VideoEntryEntity {
        val pkg = context.packageName
        val videoUri = "android.resource://$pkg/raw/grafeno_demo_30s"
        val subtitleUri = "android.resource://$pkg/raw/grafeno_demo_30s_sub"
        return VideoEntryEntity(
            uri = videoUri,
            folderUri = DEMO_FOLDER_URI,
            folderName = "Demo Grafeno",
            title = "Grafeno Demo 2K",
            fileName = "Grafeno_Demo_2K_60fps_30s.mp4",
            containerFormat = "MP4",
            durationMs = 30_000L,
            sizeBytes = 2_398_013L,
            width = 2560,
            height = 1440,
            thumbnailPath = null,
            accentColorArgb = 0xFF35C5F4L,
            sidecarSubtitleUri = subtitleUri,
            sidecarSubtitleMime = MimeTypes.APPLICATION_SUBRIP,
            dateAddedMs = 1_733_700_000_000L,
            isPinnedDirectPick = false,
            detectedCategory = MediaCategory.MOVIES.name,
            synopsis = "Video de prueba nativo 2K (2560×1440 a 60 fps) de 30 segundos con audio estéreo y subtítulos integrados para probar HDR, zoom inteligente, mezclador de audio y traducción offline.",
            studioOrAuthor = "Grafeno Reference",
            releaseYear = 2026,
            genres = "Demo • 2K 60fps • Estéreo",
            metadataSource = MetadataSource.LOCAL.name,
            identificationConfidence = 1.0f,
            isMetadataLocked = false,
        )
    }

    companion object {
        const val DEMO_FOLDER_URI = "demo://bundled"

        fun requiredMediaStorePermission(): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_VIDEO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

        fun hasMediaStoreVideoPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                requiredMediaStorePermission(),
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasMediaStoreVideoPermission(): Boolean = hasMediaStoreVideoPermission(context)

    suspend fun linkAndScanFolder(treeUri: Uri): SandboxResult<ScannedFolderPayload> {
        return supervisor.runIsolated(
            sandboxId = SandboxId.STORAGE,
            fallbackMessage = "No se pudo acceder a la carpeta seleccionada",
        ) {
            val rwFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val tookRw = runCatching {
                context.contentResolver.takePersistableUriPermission(treeUri, rwFlags)
                true
            }.getOrDefault(false)
            if (!tookRw) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
            scanTreeUriInternal(treeUri)
        }
    }

    suspend fun rescanFolder(treeUriString: String): SandboxResult<ScannedFolderPayload> {
        return supervisor.runIsolated(
            sandboxId = SandboxId.STORAGE,
            fallbackMessage = "Carpeta temporalmente inaccesible",
        ) {
            scanTreeUriInternal(Uri.parse(treeUriString))
        }
    }

    suspend fun importPickedVideos(uris: List<Uri>): SandboxResult<List<VideoEntryEntity>> {
        return supervisor.runIsolated(
            sandboxId = SandboxId.STORAGE,
            fallbackMessage = "Error al importar los videos seleccionados",
        ) {
            uris.mapNotNull { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                buildDirectVideoEntity(uri)
            }
        }
    }

    suspend fun scanAccessibleMediaStoreVideos(): SandboxResult<List<VideoEntryEntity>> {
        if (!hasMediaStoreVideoPermission()) {
            return SandboxResult.Success(emptyList())
        }
        return supervisor.runIsolated(
            sandboxId = SandboxId.STORAGE,
            fallbackMessage = "Escaneo MediaStore omitido",
        ) {
            val discovered = mutableListOf<VideoEntryEntity>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.DATE_ADDED,
            )
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val fileName = cursor.getString(nameCol) ?: "Video_$id.mp4"
                    val ext = fileName.substringAfterLast('.', "mp4").lowercase()
                    if (ext !in supportedVideoExtensions) continue

                    val bucketName = cursor.getString(bucketCol) ?: "Dispositivo"
                    val cleanName = FormatUtils.cleanTitle(fileName)
                    val durMs = cursor.getLong(durCol).coerceAtLeast(0L)
                    val classified = MediaClassifier.classify(
                        title = cleanName,
                        fileName = fileName,
                        folderName = bucketName,
                        durationMs = durMs,
                    )
                    val hint = if (classified != MediaCategory.MOVIES) {
                        FormatUtils.extractEpisodeHint(fileName, bucketName)
                    } else {
                        FormatUtils.EpisodeCodeHint()
                    }
                    discovered.add(
                        VideoEntryEntity(
                            uri = contentUri.toString(),
                            folderUri = "mediastore://$bucketName",
                            folderName = bucketName,
                            title = cleanName,
                            fileName = fileName,
                            containerFormat = ext.uppercase(),
                            durationMs = durMs,
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            width = cursor.getInt(wCol).coerceAtLeast(0),
                            height = cursor.getInt(hCol).coerceAtLeast(0),
                            thumbnailPath = null,
                            accentColorArgb = 0xFF0E293BL,
                            sidecarSubtitleUri = null,
                            sidecarSubtitleMime = null,
                            dateAddedMs = cursor.getLong(addedCol) * 1000L,
                            isPinnedDirectPick = false,
                            seasonNumber = hint.seasonNumber,
                            episodeNumber = hint.episodeNumber,
                        ),
                    )
                }
            }
            discovered
        }
    }

    private fun scanTreeUriInternal(treeUri: Uri): ScannedFolderPayload {
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("Carpeta SAF inválida o revocada")
        if (!root.exists() || !root.canRead()) {
            error("Permiso de lectura no disponible para esta carpeta")
        }
        val folderName = root.name?.takeIf { it.isNotBlank() }
            ?: DocumentsContract.getTreeDocumentId(treeUri).substringAfterLast(':')
        val now = System.currentTimeMillis()
        val foundVideos = mutableListOf<VideoEntryEntity>()

        collectDirectory(
            dir = root,
            rootTreeUri = treeUri.toString(),
            folderDisplayName = folderName,
            folderSeasonHint = FormatUtils.extractSeasonFromFolderName(folderName),
            depth = 0,
            outVideos = foundVideos,
        )

        return ScannedFolderPayload(
            folder = LinkedFolderEntity(
                treeUri = treeUri.toString(),
                displayName = folderName,
                lastScannedAt = now,
                isAccessible = true,
            ),
            videos = foundVideos,
        )
    }

    private fun collectDirectory(
        dir: DocumentFile,
        rootTreeUri: String,
        folderDisplayName: String,
        folderSeasonHint: Int?,
        depth: Int,
        outVideos: MutableList<VideoEntryEntity>,
    ) {
        if (depth > 5) return
        val children = runCatching { dir.listFiles() }.getOrElse { emptyArray() }
        val subtitleFiles = mutableMapOf<String, Pair<String, String>>()
        val nfoFiles = mutableMapOf<String, DocumentFile>()
        val localPosterImages = mutableMapOf<String, String>()
        val videoFiles = mutableListOf<DocumentFile>()
        val posterImageExts = setOf("jpg", "jpeg", "png", "webp")

        for (child in children) {
            val name = child.name ?: continue
            if (name.startsWith(".")) continue
            if (child.isDirectory) {
                val childSeasonHint = FormatUtils.extractSeasonFromFolderName(name)
                val nextFolderDisplayName = if (childSeasonHint != null || FormatUtils.isGenericOrSeasonFolder(name)) {
                    if (!FormatUtils.isGenericOrSeasonFolder(folderDisplayName)) folderDisplayName else name
                } else {
                    name
                }
                collectDirectory(
                    dir = child,
                    rootTreeUri = rootTreeUri,
                    folderDisplayName = nextFolderDisplayName,
                    folderSeasonHint = childSeasonHint ?: folderSeasonHint,
                    depth = depth + 1,
                    outVideos = outVideos,
                )
            } else if (child.isFile) {
                val lowerName = name.lowercase()
                val ext = lowerName.substringAfterLast('.', "")
                when {
                    ext in supportedVideoExtensions -> videoFiles.add(child)
                    lowerName == NfoMetadataCodec.CANONICAL_MOVIE_NFO -> nfoFiles["__movie_canonical__"] = child
                    ext == "nfo" -> nfoFiles[lowerName.substringBeforeLast('.')] = child
                    lowerName.endsWith(".nfo.xml") -> {
                        val legacyBase = lowerName.removeSuffix(".nfo.xml")
                        nfoFiles.putIfAbsent(legacyBase, child)
                    }
                    ext in subtitleMimeByExt -> {
                        val base = lowerName.substringBeforeLast('.')
                        subtitleFiles[base] = child.uri.toString() to subtitleMimeByExt.getValue(ext)
                    }
                    ext in posterImageExts -> {
                        val base = lowerName.substringBeforeLast('.')
                        localPosterImages[base] = child.uri.toString()
                    }
                }
            }
        }

        val folderFallbackPoster = localPosterImages["poster"]
            ?: localPosterImages["cover"]
            ?: localPosterImages["folder"]

        for (videoDoc in videoFiles) {
            val fileName = videoDoc.name ?: continue
            val ext = fileName.substringAfterLast('.', "mp4").lowercase()
            val videoBase = fileName.substringBeforeLast('.').lowercase()
            val matchedSub = subtitleFiles[videoBase]
                ?: subtitleFiles.entries.firstOrNull { (subBase, _) ->
                    subBase.startsWith("$videoBase.")
                }?.value
            val matchingNfoDoc = nfoFiles[videoBase]
                ?: if (videoFiles.size == 1) nfoFiles["__movie_canonical__"] else null
            val parsedNfo = matchingNfoDoc?.let { nfoDoc ->
                runCatching {
                    context.contentResolver.openInputStream(nfoDoc.uri)?.use { stream ->
                        UriSecurityValidator.readTextBounded(stream, maxBytes = NfoMetadataCodec.MAX_NFO_BYTES)?.let { xml ->
                            NfoMetadataCodec.parse(xml)
                        }
                    }
                }.getOrNull()
            }
            val sidecarPoster = localPosterImages["$videoBase-poster"]
                ?: localPosterImages[videoBase]
                ?: folderFallbackPoster

            val cleanTitle = FormatUtils.cleanTitle(fileName)
            val classified = MediaClassifier.classify(
                title = parsedNfo?.title ?: cleanTitle,
                fileName = fileName,
                folderName = folderDisplayName,
                durationMs = 0L,
                sidecarSubtitleMime = matchedSub?.second,
                sidecarSubtitleUri = matchedSub?.first,
            )
            val shouldInferEpisode = parsedNfo == null && (
                folderSeasonHint != null ||
                    classified != MediaCategory.MOVIES ||
                    FormatUtils.isGenericEpisodeTitle(cleanTitle, fileName) ||
                    (!FormatUtils.isGenericOrSeasonFolder(folderDisplayName) && videoFiles.size > 1)
                )
            val inferredHint = if (shouldInferEpisode) {
                FormatUtils.extractEpisodeHint(
                    rawName = fileName,
                    folderName = if (folderSeasonHint != null) "Temporada $folderSeasonHint" else folderDisplayName,
                )
            } else {
                FormatUtils.EpisodeCodeHint()
            }
            val effectiveSeason = parsedNfo?.seasonNumber ?: inferredHint.seasonNumber ?: folderSeasonHint
            val effectiveEpisode = parsedNfo?.episodeNumber ?: inferredHint.episodeNumber

            outVideos.add(
                VideoEntryEntity(
                    uri = videoDoc.uri.toString(),
                    folderUri = rootTreeUri,
                    folderName = folderDisplayName,
                    title = parsedNfo?.title ?: cleanTitle,
                    fileName = fileName,
                    containerFormat = ext.uppercase(),
                    durationMs = 0L,
                    sizeBytes = videoDoc.length().coerceAtLeast(0L),
                    width = 0,
                    height = 0,
                    thumbnailPath = null,
                    accentColorArgb = 0xFF0F2C3EL,
                    sidecarSubtitleUri = matchedSub?.first,
                    sidecarSubtitleMime = matchedSub?.second,
                    dateAddedMs = videoDoc.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                    isPinnedDirectPick = false,
                    detectedCategory = parsedNfo?.category?.name,
                    synopsis = parsedNfo?.synopsis,
                    studioOrAuthor = parsedNfo?.studioOrAuthor,
                    seasonNumber = effectiveSeason,
                    episodeNumber = effectiveEpisode,
                    releaseYear = parsedNfo?.releaseYear,
                    genres = parsedNfo?.genres,
                    posterRemoteUrl = parsedNfo?.posterRemoteUrl ?: sidecarPoster,
                    metadataSource = parsedNfo?.source?.name,
                    identificationConfidence = if (parsedNfo != null) 0.95f else 0f,
                ),
            )
        }
    }

    private fun buildDirectVideoEntity(uri: Uri): VideoEntryEntity? {
        var displayName: String? = null
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0) displayName = c.getString(nIdx)
                    if (sIdx >= 0) size = c.getLong(sIdx)
                }
            }
        }
        val fileName = displayName ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Video.mp4"
        val ext = fileName.substringAfterLast('.', "mp4").lowercase()
        val cleanName = FormatUtils.cleanTitle(fileName)
        val classified = MediaClassifier.classify(
            title = cleanName,
            fileName = fileName,
            folderName = "Archivos abiertos",
            durationMs = 0L,
        )
        val hint = if (classified != MediaCategory.MOVIES) {
            FormatUtils.extractEpisodeHint(fileName, null)
        } else {
            FormatUtils.EpisodeCodeHint()
        }
        return VideoEntryEntity(
            uri = uri.toString(),
            folderUri = "direct://picked",
            folderName = "Archivos abiertos",
            title = cleanName,
            fileName = fileName,
            containerFormat = ext.uppercase(),
            durationMs = 0L,
            sizeBytes = size.coerceAtLeast(0L),
            width = 0,
            height = 0,
            thumbnailPath = null,
            accentColorArgb = 0xFF102B3FL,
            sidecarSubtitleUri = null,
            sidecarSubtitleMime = null,
            dateAddedMs = System.currentTimeMillis(),
            isPinnedDirectPick = true,
            seasonNumber = hint.seasonNumber,
            episodeNumber = hint.episodeNumber,
        )
    }

    fun inspectStorageAndCodecs(folders: List<LinkedFolderEntity>): StorageCodecDiagnostics {
        var accessible = 0
        var writable = 0
        var revoked = 0
        folders.forEach { folder ->
            val doc = runCatching {
                DocumentFile.fromTreeUri(context, Uri.parse(folder.treeUri))
            }.getOrNull()
            val canRead = doc != null && doc.exists() && doc.canRead()
            if (canRead) {
                accessible++
                if (doc?.canWrite() == true) writable++
            } else {
                revoked++
            }
        }

        val hwDecoders = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.count { info ->
                if (info.isEncoder) return@count false
                val hasVideo = info.supportedTypes.any { it.startsWith("video/", ignoreCase = true) }
                if (!hasVideo) return@count false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isHardwareAccelerated
                } else {
                    !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                        !info.name.startsWith("c2.android.", ignoreCase = true)
                }
            }
        }.getOrDefault(0)

        val ffmpegReady = runCatching {
            Class.forName("io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory")
            true
        }.getOrDefault(false)

        return StorageCodecDiagnostics(
            accessibleFolders = accessible,
            writableFolders = writable,
            revokedFolders = revoked,
            hardwareVideoDecoderCount = hwDecoders,
            ffmpegReady = ffmpegReady,
        )
    }
}
