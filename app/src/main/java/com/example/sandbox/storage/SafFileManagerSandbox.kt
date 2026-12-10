package com.example.sandbox.storage

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.example.core.model.MediaCategory
import com.example.core.model.VideoMetadataDraft
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.core.util.FormatUtils
import com.example.core.util.MediaClassifier
import com.example.core.util.UriSecurityValidator
import com.example.data.local.VideoEntryEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class SafOperationResult(
    val updatedUri: String,
    val updatedFileName: String,
    val updatedFolderName: String,
    val updatedSidecarSubtitleUri: String?,
    val nfoWritten: Boolean,
    val renamedPhysically: Boolean,
    val movedToSubfolder: Boolean,
    val duplicatesCleaned: Int,
    val message: String,
)

data class SafOrganizedVideoUpdate(
    val oldUri: String,
    val newUri: String,
    val updatedFileName: String,
    val updatedFolderName: String,
    val updatedSidecarSubtitleUri: String?,
    val duplicatesCleaned: Int,
)

/**
 * Isolated SAF & local-file manager that:
 * - Serializes writes per tree root via Mutex (prevents edit/scan races)
 * - Organizes movies & series into dedicated per-title subfolders
 * - Writes a SINGLE canonical `movie.nfo` (or `<episode>.nfo`) using `application/octet-stream`
 *   so Android SAF never appends `.xml`, while deleting any legacy/duplicate `.xml` sidecars.
 */
class SafFileManagerSandbox(
    private val context: Context,
    private val supervisor: SandboxSupervisor,
) {
    private val treeMutexes = ConcurrentHashMap<String, Mutex>()

    private fun mutexForTree(treeKey: String): Mutex {
        val normalized = treeKey.trim().ifBlank { "default_tree" }
        return treeMutexes.getOrPut(normalized) { Mutex() }
    }

    fun sanitizeFileName(rawName: String, originalFileName: String): String {
        val rawExt = originalFileName.substringAfterLast('.', "mp4").lowercase()
            .replace(Regex("""[^a-z0-9]"""), "")
            .ifBlank { "mp4" }
        val stripped = UriSecurityValidator.stripBidiAndControl(rawName)
            .trim()
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace("..", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimStart('.')
            .ifBlank {
                UriSecurityValidator.stripBidiAndControl(originalFileName.substringBeforeLast('.'))
                    .replace("..", " ")
                    .trimStart('.')
                    .trim()
            }

        val withoutSameExt = if (stripped.lowercase().endsWith(".$rawExt")) {
            stripped.dropLast(rawExt.length + 1)
        } else {
            stripped
        }
        val safeBase = UriSecurityValidator.sanitizeStorageNameSegment(
            raw = withoutSameExt,
            fallback = "Video",
            maxLength = 160,
        )
        return "$safeBase.$rawExt"
    }

    fun resolveSubfolderSegments(
        title: String,
        category: MediaCategory,
        releaseYear: Int?,
        seasonNumber: Int?,
        fallbackFolderName: String? = null,
    ): List<String> {
        return if (category == MediaCategory.MOVIES) {
            val cleanTitle = UriSecurityValidator.sanitizeStorageNameSegment(
                raw = FormatUtils.cleanTitle(title),
                fallback = "Pelicula",
                maxLength = 90,
            )
            val folderSegment = if (
                releaseYear != null &&
                releaseYear in 1888..2100 &&
                !cleanTitle.contains("($releaseYear)")
            ) {
                "$cleanTitle ($releaseYear)"
            } else {
                cleanTitle
            }
            listOf(folderSegment)
        } else {
            val baseSeries = FormatUtils.extractSeriesBaseTitle(title, fallbackFolderName)
            val cleanSeries = UriSecurityValidator.sanitizeStorageNameSegment(
                raw = baseSeries,
                fallback = "Serie",
                maxLength = 90,
            )
            if (seasonNumber != null && seasonNumber in 1..99) {
                val seasonFolder = "Temporada ${seasonNumber.toString().padStart(2, '0')}"
                listOf(cleanSeries, seasonFolder)
            } else {
                listOf(cleanSeries)
            }
        }
    }

    fun hasWriteAccessForVideo(entry: VideoEntryEntity): Boolean {
        val uri = Uri.parse(entry.uri)
        if (uri.scheme == "file") {
            return uri.path?.let { File(it).parentFile?.canWrite() } == true
        }
        if (entry.folderUri.startsWith("content://")) {
            val tree = DocumentFile.fromTreeUri(context, Uri.parse(entry.folderUri))
            return tree?.canWrite() == true
        }
        return false
    }

    suspend fun persistNfoAndOptionalRename(
        entry: VideoEntryEntity,
        draft: VideoMetadataDraft,
        writeNfo: Boolean,
    ): SandboxResult<SafOperationResult> {
        return supervisor.runIsolated(
            sandboxId = SandboxId.STORAGE,
            fallbackMessage = "No se pudo actualizar el archivo físico por SAF",
        ) {
            val mutexKey = entry.folderUri.takeIf { it.isNotBlank() } ?: entry.uri
            mutexForTree(mutexKey).withLock {
                val targetFileName = if (draft.customFileName.isNotBlank()) {
                    sanitizeFileName(draft.customFileName, entry.fileName)
                } else {
                    entry.fileName
                }
                val wantsRename = targetFileName != entry.fileName
                val videoUri = Uri.parse(entry.uri)

                if (videoUri.scheme == "file") {
                    return@withLock handleLocalFileUri(entry, videoUri, targetFileName, wantsRename, draft, writeNfo)
                }

                if (entry.folderUri.startsWith("content://")) {
                    return@withLock handleSafTreeVideo(entry, videoUri, targetFileName, wantsRename, draft, writeNfo)
                }

                SafOperationResult(
                    updatedUri = entry.uri,
                    updatedFileName = entry.fileName,
                    updatedFolderName = entry.folderName,
                    updatedSidecarSubtitleUri = entry.sidecarSubtitleUri,
                    nfoWritten = false,
                    renamedPhysically = false,
                    movedToSubfolder = false,
                    duplicatesCleaned = 0,
                    message = "Metadatos guardados en catálogo local",
                )
            }
        }
    }

    suspend fun organizeLooseVideosInSafTree(
        treeUri: Uri,
        videos: List<VideoEntryEntity>,
    ): SandboxResult<List<SafOrganizedVideoUpdate>> {
        return supervisor.runIsolated(
            sandboxId = SandboxId.STORAGE,
            fallbackMessage = "No se pudo organizar las subcarpetas de la carpeta SAF",
        ) {
            mutexForTree(treeUri.toString()).withLock {
                val rootTree = DocumentFile.fromTreeUri(context, treeUri) ?: return@withLock emptyList()
                if (!rootTree.exists() || !rootTree.canWrite()) return@withLock emptyList()

                val rootChildren = runCatching { rootTree.listFiles().toList() }.getOrElse { emptyList() }
                val updates = mutableListOf<SafOrganizedVideoUpdate>()

                for (entry in videos) {
                    val videoUri = Uri.parse(entry.uri)
                    if (videoUri.scheme != "content") continue

                    // Check if the video sits loosely directly inside rootTree
                    val looseDoc = rootChildren.firstOrNull {
                        it.isFile && (it.uri == videoUri || it.name == entry.fileName)
                    } ?: continue

                    val inferredCat = MediaClassifier.classify(
                        title = entry.title,
                        fileName = entry.fileName,
                        folderName = entry.folderName,
                        durationMs = entry.durationMs,
                        sidecarSubtitleMime = entry.sidecarSubtitleMime,
                        sidecarSubtitleUri = entry.sidecarSubtitleUri,
                    )
                    val category = entry.detectedCategory?.let { raw ->
                        MediaCategory.entries.firstOrNull { it.name == raw && it != MediaCategory.ALL }
                    } ?: inferredCat

                    val subfolderSegments = resolveSubfolderSegments(
                        title = entry.title,
                        category = category,
                        releaseYear = entry.releaseYear,
                        seasonNumber = entry.seasonNumber,
                        fallbackFolderName = entry.folderName,
                    )
                    val targetDir = ensureSafSubfolderChain(rootTree, subfolderSegments) ?: continue
                    if (targetDir.uri == rootTree.uri) continue

                    val movedVideo = moveSafDocumentSafely(
                        sourceDoc = looseDoc,
                        sourceParent = rootTree,
                        targetParent = targetDir,
                        targetFileName = entry.fileName,
                    ) ?: continue

                    val oldBase = entry.fileName.substringBeforeLast('.')
                    val updatedSubUri = moveSafSiblingSubtitle(
                        sourceParent = rootTree,
                        targetParent = targetDir,
                        oldBase = oldBase,
                        newBase = oldBase,
                        currentSubUri = entry.sidecarSubtitleUri,
                    )

                    // Consolidate legacy loose .nfo / .xml into single canonical movie.nfo (or episode.nfo)
                    val canonicalNfoName = NfoMetadataCodec.canonicalNfoFileName(category, entry.fileName)
                    val movedOrParsedXml = findAndConsumeBestLegacyNfo(
                        dir = rootTree,
                        videoBaseName = oldBase,
                    )
                    var cleaned = cleanupDuplicateSafNfoFiles(rootTree, canonicalNfoName, oldBase, onlyMatchingVideoBase = true)
                    if (movedOrParsedXml != null) {
                        writeSafCanonicalNfo(targetDir, canonicalNfoName, movedOrParsedXml)
                    }
                    cleaned += cleanupDuplicateSafNfoFiles(targetDir, canonicalNfoName, oldBase, onlyMatchingVideoBase = false)

                    updates.add(
                        SafOrganizedVideoUpdate(
                            oldUri = entry.uri,
                            newUri = movedVideo.uri.toString(),
                            updatedFileName = movedVideo.name ?: entry.fileName,
                            updatedFolderName = subfolderSegments.firstOrNull()?.takeIf { it.isNotBlank() } ?: entry.folderName,
                            updatedSidecarSubtitleUri = updatedSubUri,
                            duplicatesCleaned = cleaned,
                        ),
                    )
                }
                updates
            }
        }
    }

    private fun handleLocalFileUri(
        entry: VideoEntryEntity,
        videoUri: Uri,
        targetFileName: String,
        wantsRename: Boolean,
        draft: VideoMetadataDraft,
        writeNfo: Boolean,
    ): SafOperationResult {
        val currentFile = videoUri.path?.let { File(it) }
            ?: return SafOperationResult(
                updatedUri = entry.uri,
                updatedFileName = entry.fileName,
                updatedFolderName = entry.folderName,
                updatedSidecarSubtitleUri = entry.sidecarSubtitleUri,
                nfoWritten = false,
                renamedPhysically = false,
                movedToSubfolder = false,
                duplicatesCleaned = 0,
                message = "Guardado en catálogo",
            )
        val currentParent = currentFile.parentFile
        var activeDir = currentParent
        var activeFile = currentFile
        var renamed = false
        var movedToSubfolder = false
        var newSubUri = entry.sidecarSubtitleUri
        var updatedFolderName = entry.folderName
        var duplicatesCleaned = 0

        val isBundledDemo = entry.folderUri.startsWith("demo://")
        val targetSegments = if (!isBundledDemo) {
            resolveSubfolderSegments(
                title = draft.title,
                category = draft.category,
                releaseYear = draft.releaseYear,
                seasonNumber = draft.seasonNumber,
                fallbackFolderName = entry.folderName,
            )
        } else {
            emptyList()
        }

        if (currentParent != null && currentParent.canWrite() && targetSegments.isNotEmpty()) {
            val expectedLeaf = targetSegments.last()
            val alreadyInDedicatedSubfolder = currentParent.name.equals(expectedLeaf, ignoreCase = true) ||
                FormatUtils.cleanTitle(currentParent.name).equals(FormatUtils.cleanTitle(expectedLeaf), ignoreCase = true)
            if (!alreadyInDedicatedSubfolder && currentParent.listFiles().orEmpty().count { it.isFile } >= 1) {
                var subDir: File = currentParent
                for (segment in targetSegments) {
                    val nextDir = UriSecurityValidator.resolveConfinedFile(subDir, segment) ?: break
                    if (!nextDir.exists()) nextDir.mkdirs()
                    if (nextDir.isDirectory) subDir = nextDir
                }
                if (subDir != currentParent && subDir.isDirectory && subDir.canWrite()) {
                    val movedDest = UriSecurityValidator.resolveConfinedFile(subDir, targetFileName)
                    if (movedDest != null && !movedDest.exists() && currentFile.renameTo(movedDest)) {
                        val oldBase = currentFile.nameWithoutExtension
                        activeFile = movedDest
                        activeDir = subDir
                        movedToSubfolder = true
                        renamed = targetFileName != currentFile.name
                        updatedFolderName = targetSegments.firstOrNull()?.takeIf { it.isNotBlank() } ?: subDir.name
                        newSubUri = moveOrRenameLocalSiblingSubtitle(
                            oldBase = oldBase,
                            newBase = movedDest.nameWithoutExtension,
                            sourceDir = currentParent,
                            targetDir = subDir,
                            currentSubUri = entry.sidecarSubtitleUri,
                        )
                        val canonicalName = NfoMetadataCodec.canonicalNfoFileName(draft.category, activeFile.name)
                        duplicatesCleaned += cleanupDuplicateLocalNfoFiles(currentParent, canonicalName, oldBase, onlyMatchingVideoBase = true)
                    }
                }
            }
        }

        if (!movedToSubfolder && wantsRename && activeDir != null && activeDir.canWrite()) {
            val destFile = UriSecurityValidator.resolveConfinedFile(activeDir, targetFileName)
            if (destFile != null && !destFile.exists() && activeFile.renameTo(destFile)) {
                val oldBase = activeFile.nameWithoutExtension
                renamed = true
                activeFile = destFile
                newSubUri = moveOrRenameLocalSiblingSubtitle(
                    oldBase = oldBase,
                    newBase = destFile.nameWithoutExtension,
                    sourceDir = activeDir,
                    targetDir = activeDir,
                    currentSubUri = newSubUri,
                )
            }
        }

        val canonicalNfoName = NfoMetadataCodec.canonicalNfoFileName(draft.category, activeFile.name)
        val nfoWritten = if (writeNfo && activeDir != null && activeDir.canWrite()) {
            val nfoFile = UriSecurityValidator.resolveConfinedFile(activeDir, canonicalNfoName)
            if (nfoFile != null) {
                runCatching {
                    val tempFile = UriSecurityValidator.resolveConfinedFile(activeDir, ".$canonicalNfoName.tmp")
                    if (tempFile != null) {
                        tempFile.writeText(NfoMetadataCodec.serialize(draft), Charsets.UTF_8)
                        if (nfoFile.exists()) nfoFile.delete()
                        if (!tempFile.renameTo(nfoFile)) {
                            nfoFile.writeText(NfoMetadataCodec.serialize(draft), Charsets.UTF_8)
                            tempFile.delete()
                        }
                    } else {
                        nfoFile.writeText(NfoMetadataCodec.serialize(draft), Charsets.UTF_8)
                    }
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        } else {
            false
        }

        if (activeDir != null && activeDir.canWrite()) {
            val baseName = activeFile.nameWithoutExtension
            duplicatesCleaned += cleanupDuplicateLocalNfoFiles(
                dir = activeDir,
                canonicalFileName = canonicalNfoName,
                videoBaseName = baseName,
                onlyMatchingVideoBase = draft.category != MediaCategory.MOVIES,
            )
            // Also clean legacy <oldBase>.nfo if renamed inside same folder for a movie
            if (draft.category == MediaCategory.MOVIES) {
                val origBase = entry.fileName.substringBeforeLast('.')
                duplicatesCleaned += cleanupDuplicateLocalNfoFiles(
                    dir = activeDir,
                    canonicalFileName = canonicalNfoName,
                    videoBaseName = origBase,
                    onlyMatchingVideoBase = true,
                )
            }
        }

        return SafOperationResult(
            updatedUri = Uri.fromFile(activeFile).toString(),
            updatedFileName = activeFile.name,
            updatedFolderName = updatedFolderName,
            updatedSidecarSubtitleUri = newSubUri,
            nfoWritten = nfoWritten,
            renamedPhysically = renamed,
            movedToSubfolder = movedToSubfolder,
            duplicatesCleaned = duplicatesCleaned,
            message = buildStatusMessage(renamed, nfoWritten, wantsRename, movedToSubfolder, duplicatesCleaned),
        )
    }

    private fun handleSafTreeVideo(
        entry: VideoEntryEntity,
        videoUri: Uri,
        targetFileName: String,
        wantsRename: Boolean,
        draft: VideoMetadataDraft,
        writeNfo: Boolean,
    ): SafOperationResult {
        val rootTree = DocumentFile.fromTreeUri(context, Uri.parse(entry.folderUri))
        if (rootTree == null || !rootTree.canWrite()) {
            return SafOperationResult(
                updatedUri = entry.uri,
                updatedFileName = entry.fileName,
                updatedFolderName = entry.folderName,
                updatedSidecarSubtitleUri = entry.sidecarSubtitleUri,
                nfoWritten = false,
                renamedPhysically = false,
                movedToSubfolder = false,
                duplicatesCleaned = 0,
                message = "Guardado en catálogo (carpeta sin permiso de escritura SAF)",
            )
        }

        val located = findDocumentAndParent(rootTree, videoUri, entry.fileName, depth = 0)
        val videoDoc = located?.first ?: DocumentFile.fromSingleUri(context, videoUri)
        val currentParent = located?.second ?: rootTree

        var activeVideoUri = videoUri
        var activeFileName = entry.fileName
        var activeParent = currentParent
        var activeFolderName = entry.folderName
        var renamed = false
        var movedToSubfolder = false
        var updatedSubUri = entry.sidecarSubtitleUri
        var duplicatesCleaned = 0

        val subfolderSegments = resolveSubfolderSegments(
            title = draft.title,
            category = draft.category,
            releaseYear = draft.releaseYear,
            seasonNumber = draft.seasonNumber,
            fallbackFolderName = entry.folderName,
        )

        // Automatically migrate loose root files into dedicated per-movie / series subfolder
        val isDirectlyInRoot = currentParent.uri == rootTree.uri
        if (isDirectlyInRoot && videoDoc != null && videoDoc.canWrite() && subfolderSegments.isNotEmpty()) {
            val targetSubdir = ensureSafSubfolderChain(rootTree, subfolderSegments)
            if (targetSubdir != null && targetSubdir.uri != currentParent.uri) {
                val movedDoc = moveSafDocumentSafely(
                    sourceDoc = videoDoc,
                    sourceParent = currentParent,
                    targetParent = targetSubdir,
                    targetFileName = targetFileName,
                )
                if (movedDoc != null) {
                    val oldBase = entry.fileName.substringBeforeLast('.')
                    val newBase = targetFileName.substringBeforeLast('.')
                    activeVideoUri = movedDoc.uri
                    activeFileName = movedDoc.name ?: targetFileName
                    activeParent = targetSubdir
                    activeFolderName = subfolderSegments.firstOrNull()?.takeIf { it.isNotBlank() } ?: entry.folderName
                    movedToSubfolder = true
                    renamed = activeFileName != entry.fileName
                    updatedSubUri = moveSafSiblingSubtitle(
                        sourceParent = currentParent,
                        targetParent = targetSubdir,
                        oldBase = oldBase,
                        newBase = newBase,
                        currentSubUri = entry.sidecarSubtitleUri,
                    )
                    val canonicalName = NfoMetadataCodec.canonicalNfoFileName(draft.category, activeFileName)
                    duplicatesCleaned += cleanupDuplicateSafNfoFiles(
                        dir = currentParent,
                        canonicalFileName = canonicalName,
                        videoBaseName = oldBase,
                        onlyMatchingVideoBase = true,
                    )
                }
            }
        }

        if (!movedToSubfolder && wantsRename && videoDoc != null && videoDoc.canWrite()) {
            val oldBase = entry.fileName.substringBeforeLast('.')
            val newBase = targetFileName.substringBeforeLast('.')
            val collision = activeParent.findFile(targetFileName)
            if (collision == null) {
                val renamedUri = runCatching {
                    DocumentsContract.renameDocument(context.contentResolver, videoDoc.uri, targetFileName)
                }.getOrNull() ?: if (videoDoc.renameTo(targetFileName)) videoDoc.uri else null

                if (renamedUri != null) {
                    activeVideoUri = renamedUri
                    activeFileName = targetFileName
                    renamed = true
                    updatedSubUri = moveSafSiblingSubtitle(
                        sourceParent = activeParent,
                        targetParent = activeParent,
                        oldBase = oldBase,
                        newBase = newBase,
                        currentSubUri = entry.sidecarSubtitleUri,
                    )
                }
            }
        }

        val activeBase = activeFileName.substringBeforeLast('.')
        val canonicalNfoName = NfoMetadataCodec.canonicalNfoFileName(draft.category, activeFileName)

        if (activeParent.canWrite()) {
            // 1) Purge all duplicate / legacy .xml or numbered .nfo files in active folder
            duplicatesCleaned += cleanupDuplicateSafNfoFiles(
                dir = activeParent,
                canonicalFileName = canonicalNfoName,
                videoBaseName = activeBase,
                onlyMatchingVideoBase = draft.category != MediaCategory.MOVIES,
            )
            val origBase = entry.fileName.substringBeforeLast('.')
            if (!origBase.equals(activeBase, ignoreCase = true) || draft.category == MediaCategory.MOVIES) {
                duplicatesCleaned += cleanupDuplicateSafNfoFiles(
                    dir = activeParent,
                    canonicalFileName = canonicalNfoName,
                    videoBaseName = origBase,
                    onlyMatchingVideoBase = true,
                )
            }
        }

        // 2) Write single canonical movie.nfo (or <episode>.nfo) using application/octet-stream so Android NEVER appends .xml
        val nfoWritten = if (writeNfo && activeParent.canWrite()) {
            writeSafCanonicalNfo(
                parentDir = activeParent,
                canonicalFileName = canonicalNfoName,
                xmlContent = NfoMetadataCodec.serialize(draft),
            )
        } else {
            false
        }

        return SafOperationResult(
            updatedUri = activeVideoUri.toString(),
            updatedFileName = activeFileName,
            updatedFolderName = activeFolderName,
            updatedSidecarSubtitleUri = updatedSubUri,
            nfoWritten = nfoWritten,
            renamedPhysically = renamed,
            movedToSubfolder = movedToSubfolder,
            duplicatesCleaned = duplicatesCleaned,
            message = buildStatusMessage(renamed, nfoWritten, wantsRename, movedToSubfolder, duplicatesCleaned),
        )
    }

    private fun writeSafCanonicalNfo(
        parentDir: DocumentFile,
        canonicalFileName: String,
        xmlContent: String,
    ): Boolean {
        val bytes = xmlContent.toByteArray(Charsets.UTF_8)
        val existingExact = parentDir.listFiles().firstOrNull {
            it.isFile && it.name.equals(canonicalFileName, ignoreCase = true)
        }
        val targetDoc = if (existingExact != null) {
            val truncatedOk = runCatching {
                context.contentResolver.openOutputStream(existingExact.uri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                true
            }.getOrDefault(false)
            if (truncatedOk) {
                return true
            }
            // If provider rejects "wt" truncate, delete & recreate cleanly
            runCatching { existingExact.delete() }
            parentDir.createFile("application/octet-stream", canonicalFileName)
        } else {
            parentDir.createFile("application/octet-stream", canonicalFileName)
        }

        if (targetDoc == null) return false

        // Ensure Android provider didn't sneak an unwanted extension onto DISPLAY_NAME
        val createdName = targetDoc.name
        if (createdName != null && !createdName.equals(canonicalFileName, ignoreCase = true)) {
            runCatching {
                DocumentsContract.renameDocument(context.contentResolver, targetDoc.uri, canonicalFileName)
            }
        }

        return runCatching {
            context.contentResolver.openOutputStream(targetDoc.uri, "w")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    private fun cleanupDuplicateLocalNfoFiles(
        dir: File,
        canonicalFileName: String,
        videoBaseName: String,
        onlyMatchingVideoBase: Boolean,
    ): Int {
        var cleaned = 0
        dir.listFiles().orEmpty().forEach { child ->
            if (!child.isFile) return@forEach
            val name = child.name
            val matches = if (onlyMatchingVideoBase) {
                val lower = name.lowercase()
                val baseLower = videoBaseName.lowercase()
                (lower.startsWith(baseLower) || NfoMetadataCodec.isDuplicateOrLegacySidecar(name, canonicalFileName, videoBaseName)) &&
                    !name.equals(canonicalFileName, ignoreCase = true) &&
                    (lower.endsWith(".nfo") || lower.endsWith(".xml"))
            } else {
                NfoMetadataCodec.isDuplicateOrLegacySidecar(name, canonicalFileName, videoBaseName)
            }
            if (matches && child.delete()) {
                cleaned++
            }
        }
        return cleaned
    }

    private fun cleanupDuplicateSafNfoFiles(
        dir: DocumentFile,
        canonicalFileName: String,
        videoBaseName: String,
        onlyMatchingVideoBase: Boolean,
    ): Int {
        var cleaned = 0
        val children = runCatching { dir.listFiles() }.getOrElse { emptyArray() }
        for (child in children) {
            if (!child.isFile) continue
            val name = child.name ?: continue
            val matches = if (onlyMatchingVideoBase) {
                val lower = name.lowercase()
                val baseLower = videoBaseName.lowercase()
                !name.equals(canonicalFileName, ignoreCase = true) &&
                    (lower.endsWith(".nfo") || lower.endsWith(".xml")) &&
                    (lower.startsWith(baseLower) || NfoMetadataCodec.isDuplicateOrLegacySidecar(name, canonicalFileName, videoBaseName))
            } else {
                NfoMetadataCodec.isDuplicateOrLegacySidecar(name, canonicalFileName, videoBaseName)
            }
            if (matches && runCatching { child.delete() }.getOrDefault(false)) {
                cleaned++
            }
        }
        return cleaned
    }

    private fun findAndConsumeBestLegacyNfo(
        dir: DocumentFile,
        videoBaseName: String,
    ): String? {
        val children = runCatching { dir.listFiles() }.getOrElse { emptyArray() }
        val match = children.firstOrNull { child ->
            val name = child.name ?: return@firstOrNull false
            val lower = name.lowercase()
            child.isFile && (lower == "${videoBaseName.lowercase()}.nfo" ||
                lower == "${videoBaseName.lowercase()}.nfo.xml" ||
                lower == "${videoBaseName.lowercase()}.xml")
        } ?: return null

        val xml = runCatching {
            context.contentResolver.openInputStream(match.uri)?.use { stream ->
                UriSecurityValidator.readTextBounded(stream, maxBytes = NfoMetadataCodec.MAX_NFO_BYTES)
            }
        }.getOrNull()
        runCatching { match.delete() }
        return xml
    }

    private fun ensureSafSubfolderChain(
        rootDir: DocumentFile,
        segments: List<String>,
    ): DocumentFile? {
        var cursor = rootDir
        for (rawSegment in segments) {
            val safeName = UriSecurityValidator.sanitizeStorageNameSegment(rawSegment, "Carpeta", 90)
            val existing = cursor.listFiles().firstOrNull {
                it.isDirectory && it.name.equals(safeName, ignoreCase = true)
            }
            val next = existing ?: runCatching { cursor.createDirectory(safeName) }.getOrNull()
            if (next == null || !next.isDirectory) return null
            cursor = next
        }
        return cursor
    }

    private fun moveSafDocumentSafely(
        sourceDoc: DocumentFile,
        sourceParent: DocumentFile,
        targetParent: DocumentFile,
        targetFileName: String,
    ): DocumentFile? {
        val collision = targetParent.findFile(targetFileName)
        if (collision != null) {
            return if (collision.uri == sourceDoc.uri) sourceDoc else null
        }

        // Fast path: native DocumentsContract.moveDocument (API 24+)
        val movedUri = runCatching {
            DocumentsContract.moveDocument(
                context.contentResolver,
                sourceDoc.uri,
                sourceParent.uri,
                targetParent.uri,
            )
        }.getOrNull()

        if (movedUri != null) {
            val movedDoc = DocumentFile.fromSingleUri(context, movedUri)
            val currentName = movedDoc?.name ?: sourceDoc.name
            if (currentName != targetFileName) {
                val renamedUri = runCatching {
                    DocumentsContract.renameDocument(context.contentResolver, movedUri, targetFileName)
                }.getOrNull()
                if (renamedUri != null) {
                    return DocumentFile.fromSingleUri(context, renamedUri)
                }
            }
            return movedDoc
        }

        // Fallback path for DocumentProviders that don't implement moveDocument: verified stream copy + delete
        val sourceSize = sourceDoc.length()
        val mime = sourceDoc.type ?: "application/octet-stream"
        val destDoc = targetParent.createFile(mime, targetFileName) ?: return null
        val copiedOk = runCatching {
            var copiedBytes = 0L
            context.contentResolver.openInputStream(sourceDoc.uri)?.use { input ->
                context.contentResolver.openOutputStream(destDoc.uri, "w")?.use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copiedBytes += read
                    }
                    output.flush()
                } ?: return@runCatching false
            } ?: return@runCatching false
            sourceSize <= 0L || copiedBytes == sourceSize
        }.getOrDefault(false)

        if (!copiedOk) {
            runCatching { destDoc.delete() }
            return null
        }
        runCatching { sourceDoc.delete() }
        return destDoc
    }

    private fun findDocumentAndParent(
        dir: DocumentFile,
        targetUri: Uri,
        fallbackName: String,
        depth: Int,
    ): Pair<DocumentFile, DocumentFile>? {
        if (depth > 5) return null
        val children = runCatching { dir.listFiles() }.getOrElse { emptyArray() }
        for (child in children) {
            if (child.isFile && (child.uri == targetUri || child.name == fallbackName)) {
                return child to dir
            }
        }
        for (child in children) {
            if (child.isDirectory) {
                findDocumentAndParent(child, targetUri, fallbackName, depth + 1)?.let { return it }
            }
        }
        return null
    }

    private fun moveOrRenameLocalSiblingSubtitle(
        oldBase: String,
        newBase: String,
        sourceDir: File,
        targetDir: File,
        currentSubUri: String?,
    ): String? {
        if (currentSubUri == null) return null
        val subPath = Uri.parse(currentSubUri).path ?: return currentSubUri
        val subFile = File(subPath)
        if (!subFile.exists() || !subFile.nameWithoutExtension.equals(oldBase, ignoreCase = true)) {
            return currentSubUri
        }
        val subExt = subFile.extension.replace(Regex("""[^a-zA-Z0-9]"""), "")
        if (subExt.isBlank()) return currentSubUri
        val dest = UriSecurityValidator.resolveConfinedFile(targetDir, "$newBase.$subExt") ?: return currentSubUri
        if (subFile.canonicalFile == dest.canonicalFile) return currentSubUri
        return if (!dest.exists() && subFile.renameTo(dest)) Uri.fromFile(dest).toString() else currentSubUri
    }

    private fun moveSafSiblingSubtitle(
        sourceParent: DocumentFile,
        targetParent: DocumentFile,
        oldBase: String,
        newBase: String,
        currentSubUri: String?,
    ): String? {
        if (currentSubUri == null) return null
        val subUri = Uri.parse(currentSubUri)
        val subDoc = sourceParent.listFiles().firstOrNull {
            it.isFile && (it.uri == subUri || it.name?.substringBeforeLast('.')?.equals(oldBase, ignoreCase = true) == true)
        } ?: return currentSubUri

        val ext = subDoc.name?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() } ?: return currentSubUri
        val targetSubName = "$newBase.$ext"

        if (sourceParent.uri != targetParent.uri) {
            val movedSub = moveSafDocumentSafely(
                sourceDoc = subDoc,
                sourceParent = sourceParent,
                targetParent = targetParent,
                targetFileName = targetSubName,
            )
            return movedSub?.uri?.toString() ?: currentSubUri
        }

        if (targetParent.findFile(targetSubName) != null) return currentSubUri
        val renamedSub = runCatching {
            DocumentsContract.renameDocument(context.contentResolver, subDoc.uri, targetSubName)
        }.getOrNull() ?: if (subDoc.renameTo(targetSubName)) subDoc.uri else null
        return renamedSub?.toString() ?: currentSubUri
    }

    private fun buildStatusMessage(
        renamed: Boolean,
        nfoWritten: Boolean,
        wantsRename: Boolean,
        movedToSubfolder: Boolean,
        duplicatesCleaned: Int,
    ): String = when {
        movedToSubfolder && nfoWritten ->
            "Organizado en subcarpeta y guardado en movie.nfo único" +
                if (duplicatesCleaned > 0) " ($duplicatesCleaned duplicados limpiados)" else ""
        renamed && nfoWritten -> "Archivo renombrado y metadato único guardado"
        renamed -> "Archivo renombrado por SAF"
        nfoWritten && wantsRename -> "Metadato único guardado; no se pudo renombrar archivo (sin escritura o colisión)"
        nfoWritten && duplicatesCleaned > 0 -> "Metadato único guardado ($duplicatesCleaned XML duplicados eliminados)"
        nfoWritten -> "Metadato único .nfo actualizado"
        wantsRename -> "Guardado en catálogo (sin permiso SAF para renombrar)"
        else -> "Metadatos guardados en catálogo"
    }
}
