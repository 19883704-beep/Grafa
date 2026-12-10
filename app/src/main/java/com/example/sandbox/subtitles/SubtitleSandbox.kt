package com.example.sandbox.subtitles

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.core.util.UriSecurityValidator

data class ExternalSubtitleSpec(
    val uri: String,
    val mimeType: String,
    val label: String,
)

class SubtitleSandbox(
    private val context: Context,
    private val supervisor: SandboxSupervisor,
) {
    companion object {
        const val MAX_SUBTITLE_BYTES = 5 * 1024 * 1024 // 5 MB anti-OOM bomb cap
    }

    suspend fun validateAndBuildExternalSubtitle(uri: Uri): SandboxResult<ExternalSubtitleSpec> {
        return supervisor.runIsolated(
            sandboxId = SandboxId.SUBTITLE,
            fallbackMessage = "Formato de subtítulo no compatible o ilegible",
        ) {
            if (!UriSecurityValidator.isSafeIncomingVideoUri(context, uri)) {
                error("Origen de subtítulo no autorizado")
            }
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val rawName = queryDisplayName(uri) ?: uri.lastPathSegment ?: "Subtitulo.srt"
            val fileName = UriSecurityValidator.stripBidiAndControl(rawName).ifBlank { "Subtitulo.srt" }
            val ext = fileName.substringAfterLast('.', "").lowercase()
            val mimeType = when (ext) {
                "srt" -> MimeTypes.APPLICATION_SUBRIP
                "vtt" -> MimeTypes.TEXT_VTT
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                "ttml", "dfxp" -> MimeTypes.APPLICATION_TTML
                else -> {
                    val resolverMime = context.contentResolver.getType(uri)
                    when {
                        resolverMime?.contains("vtt") == true -> MimeTypes.TEXT_VTT
                        resolverMime?.contains("ssa") == true || resolverMime?.contains("ass") == true -> MimeTypes.TEXT_SSA
                        resolverMime?.contains("ttml") == true -> MimeTypes.APPLICATION_TTML
                        else -> MimeTypes.APPLICATION_SUBRIP
                    }
                }
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                if (!UriSecurityValidator.isStreamWithinByteLimit(stream, MAX_SUBTITLE_BYTES)) {
                    error("El archivo de subtítulos está vacío o supera el límite seguro de 5 MB")
                }
            } ?: error("No se pudo abrir el archivo de subtítulos")

            ExternalSubtitleSpec(
                uri = uri.toString(),
                mimeType = mimeType,
                label = fileName,
            )
        }
    }

    fun toMedia3SubtitleConfig(spec: ExternalSubtitleSpec): MediaItem.SubtitleConfiguration {
        return MediaItem.SubtitleConfiguration.Builder(Uri.parse(spec.uri))
            .setMimeType(spec.mimeType)
            .setLabel(spec.label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
