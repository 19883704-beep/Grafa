package com.example.ui.library

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.CoverCandidate
import com.example.core.model.CoverLookupState
import com.example.core.model.EditorLookupContext
import com.example.core.model.MediaCategory
import com.example.core.model.MetadataLookupState
import com.example.core.model.MetadataSource
import com.example.core.model.UserPlayerSettings
import com.example.core.model.VideoItem
import com.example.core.model.VideoMetadataDraft
import com.example.core.util.FormatUtils
import com.example.core.util.UriSecurityValidator
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.components.grafenoSpecularSheen
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent
import com.example.ui.theme.PearlSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetadataEditorSheet(
    video: VideoItem,
    settings: UserPlayerSettings,
    hasSafWriteAccess: Boolean,
    seriesEpisodeCount: Int = 1,
    lookupState: MetadataLookupState,
    coverLookupState: CoverLookupState = CoverLookupState.Idle,
    onDismiss: () -> Unit,
    onLookup: (allowAi: Boolean, editorContext: EditorLookupContext) -> Unit,
    onLookupCovers: (allowAi: Boolean, editorContext: EditorLookupContext) -> Unit = { _, _ -> },
    onResetLookup: () -> Unit,
    onResetCoverLookup: () -> Unit = {},
    onSave: (VideoMetadataDraft) -> Unit,
    onRequestRelinkFolder: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val visualConfig = LocalGrafenoVisualConfig.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedPosterUrl by remember(video.uri) { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val localUri = withContext(Dispatchers.IO) {
                    copyPickedPosterToAppStorage(context, video.uri, uri)
                }
                if (localUri != null) {
                    pickedPosterUrl = localUri
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (visualConfig.isLight) PearlSurface else Color(0xFF0E1420),
        contentColor = visualConfig.inkPrimary,
    ) {
        MetadataEditorContent(
            video = video,
            settings = settings,
            hasSafWriteAccess = hasSafWriteAccess,
            lookupState = lookupState,
            externalPosterOverride = pickedPosterUrl,
            onPickPoster = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onClearExternalPoster = { pickedPosterUrl = null },
            seriesEpisodeCount = seriesEpisodeCount,
            coverLookupState = coverLookupState,
            onDismiss = onDismiss,
            onLookupWithContext = onLookup,
            onLookupCovers = onLookupCovers,
            onResetLookup = onResetLookup,
            onResetCoverLookup = onResetCoverLookup,
            onSave = onSave,
            onRequestRelinkFolder = onRequestRelinkFolder,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetadataEditorContent(
    video: VideoItem,
    settings: UserPlayerSettings,
    hasSafWriteAccess: Boolean,
    lookupState: MetadataLookupState,
    externalPosterOverride: String? = null,
    onPickPoster: () -> Unit = {},
    onClearExternalPoster: () -> Unit = {},
    seriesEpisodeCount: Int = 1,
    coverLookupState: CoverLookupState = CoverLookupState.Idle,
    onDismiss: () -> Unit,
    onLookup: (Boolean) -> Unit = {},
    onLookupWithContext: (Boolean, EditorLookupContext) -> Unit = { allowAi, _ -> onLookup(allowAi) },
    onLookupCovers: (Boolean, EditorLookupContext) -> Unit = { _, _ -> },
    onResetLookup: () -> Unit,
    onResetCoverLookup: () -> Unit = {},
    onSave: (VideoMetadataDraft) -> Unit,
    onRequestRelinkFolder: () -> Unit = {},
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val accent = visualConfig.accentColor

    var title by remember(video.uri) { mutableStateOf(video.title) }
    var category by remember(video.uri) { mutableStateOf(video.inferredCategory) }
    var seasonText by remember(video.uri) { mutableStateOf(video.seasonNumber?.toString().orEmpty()) }
    var episodeText by remember(video.uri) { mutableStateOf(video.episodeNumber?.toString().orEmpty()) }
    var yearText by remember(video.uri) { mutableStateOf(video.releaseYear?.toString().orEmpty()) }
    var genres by remember(video.uri) { mutableStateOf(video.genres.orEmpty()) }
    var studioOrAuthor by remember(video.uri) { mutableStateOf(video.studioOrAuthor.orEmpty()) }
    var synopsis by remember(video.uri) { mutableStateOf(video.synopsis.orEmpty()) }
    var customFileName by remember(video.uri) { mutableStateOf(video.fileName) }
    var posterRemoteUrl by remember(video.uri) { mutableStateOf(video.posterRemoteUrl) }
    var activeSource by remember(video.uri) { mutableStateOf(video.metadataSource) }
    var activeConfidence by remember(video.uri) { mutableFloatStateOf(video.identificationConfidence) }
    var lockManualEdits by remember(video.uri) { mutableStateOf(true) }
    var applyCoverToSeries by remember(video.uri) { mutableStateOf(true) }
    var dirtyManual by remember(video.uri) { mutableStateOf(false) }

    var showUrlField by remember(video.uri) { mutableStateOf(false) }
    var urlDraft by remember(video.uri) {
        mutableStateOf(video.posterRemoteUrl?.takeIf { it.startsWith("https://") }.orEmpty())
    }
    var urlError by remember(video.uri) { mutableStateOf<String?>(null) }
    var userClearedCover by remember(video.uri) { mutableStateOf(false) }

    val effectivePosterUrl = externalPosterOverride ?: posterRemoteUrl

    LaunchedEffect(externalPosterOverride) {
        if (!externalPosterOverride.isNullOrBlank()) {
            userClearedCover = false
            dirtyManual = true
        }
    }

    LaunchedEffect(coverLookupState) {
        if (coverLookupState is CoverLookupState.Ready &&
            coverLookupState.candidates.isNotEmpty() &&
            effectivePosterUrl.isNullOrBlank() &&
            !userClearedCover
        ) {
            val firstUrl = coverLookupState.candidates.first().url
            posterRemoteUrl = firstUrl
            urlDraft = firstUrl.takeIf { it.startsWith("https://") }.orEmpty()
            dirtyManual = true
        }
    }

    fun buildLookupContext(): EditorLookupContext = EditorLookupContext(
        editedTitle = title.trim(),
        editedCategory = category,
        editedSeason = seasonText.toIntOrNull()?.takeIf { it > 0 },
        editedEpisode = episodeText.toIntOrNull()?.takeIf { it > 0 },
        editedYear = yearText.toIntOrNull()?.takeIf { it in 1920..2035 },
    )

    val mergedCoverCandidates = remember(coverLookupState, lookupState) {
        val list = linkedMapOf<String, CoverCandidate>()
        if (coverLookupState is CoverLookupState.Ready) {
            coverLookupState.candidates.forEach { list.putIfAbsent(it.url, it) }
        }
        if (lookupState is MetadataLookupState.PreviewReady) {
            lookupState.coverCandidates.forEach { list.putIfAbsent(it.url, it) }
            lookupState.candidate.posterRemoteUrl
                ?.takeIf { it.isNotBlank() }
                ?.let { primaryUrl ->
                    list.putIfAbsent(
                        primaryUrl,
                        CoverCandidate(
                            url = primaryUrl,
                            sourceLabel = lookupState.candidate.source.label,
                            titleHint = lookupState.candidate.title,
                        ),
                    )
                }
        }
        list.values.toList()
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = visualConfig.subtleBorderColor,
        focusedTextColor = visualConfig.inkPrimary,
        unfocusedTextColor = visualConfig.inkPrimary,
        focusedLabelColor = accent,
        unfocusedLabelColor = visualConfig.inkSecondary,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Header: poster preview + file info + badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = 1.dp,
                        color = if (!effectivePosterUrl.isNullOrBlank()) {
                            accent.copy(alpha = 0.55f)
                        } else {
                            visualConfig.subtleBorderColor
                        },
                        shape = RoundedCornerShape(14.dp),
                    ),
            ) {
                PosterArtwork(
                    thumbnailPath = video.thumbnailPath,
                    posterRemoteUrl = effectivePosterUrl,
                    accentColorArgb = video.accentColorArgb,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Editor de Metadatos",
                    style = MaterialTheme.typography.titleLarge,
                    color = visualConfig.inkPrimary,
                )
                Text(
                    text = "${video.fileName} • ${video.resolutionLabel} • ${FormatUtils.formatFileSize(video.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = visualConfig.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = activeSource.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    val (coverBadgeLabel, coverBadgeColor) = when {
                        effectivePosterUrl.isNullOrBlank() -> "Sin portada" to visualConfig.amberAccent
                        effectivePosterUrl.startsWith("https://") -> "Portada oficial" to visualConfig.emeraldAccent
                        else -> "Portada local" to accent
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = coverBadgeColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = coverBadgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = coverBadgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // 2. Portada / Carátula section (Search Web+IA, Gallery, HTTPS URL, Clear, Candidate picker)
        FrostedGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            containerAlpha = 0.56f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = accent,
                        )
                        Text(
                            text = "Portada y carátula",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = visualConfig.inkPrimary,
                        )
                    }
                    if (!effectivePosterUrl.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                                userClearedCover = true
                                posterRemoteUrl = null
                                urlDraft = ""
                                urlError = null
                                onClearExternalPoster()
                                dirtyManual = true
                            },
                            modifier = Modifier
                                .sizeIn(minHeight = 48.dp)
                                .testTag("metadata_cover_clear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Quitar portada",
                                tint = visualConfig.amberAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Quitar", color = visualConfig.amberAccent)
                        }
                    }
                }

                // Primary cover actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            hapticEngine?.perform(GrafenoHapticEvent.PRIMARY_ACTION, visualConfig)
                            userClearedCover = false
                            onLookupCovers(true, buildLookupContext())
                        },
                        enabled = coverLookupState !is CoverLookupState.Searching,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .grafenoSpecularSheen(accentColor = Color.White, cornerRadius = 12.dp)
                            .testTag("metadata_cover_search_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = visualConfig.onAccentColor,
                        ),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.ImageSearch,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buscar portada", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                            onPickPoster()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("metadata_cover_gallery_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.Collections,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Galería", color = visualConfig.inkPrimary, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                            showUrlField = !showUrlField
                            urlError = null
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("metadata_cover_url_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (showUrlField) accent else visualConfig.subtleBorderColor,
                        ),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "Pegar URL de portada",
                            tint = if (showUrlField) accent else visualConfig.inkPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("URL", color = if (showUrlField) accent else visualConfig.inkPrimary, maxLines = 1)
                    }
                }

                // Inline HTTPS URL editor
                AnimatedVisibility(visible = showUrlField) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = urlDraft,
                                onValueChange = {
                                    urlDraft = it
                                    urlError = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metadata_cover_url_input"),
                                label = { Text("URL HTTPS de portada") },
                                placeholder = { Text("https://...") },
                                singleLine = true,
                                isError = urlError != null,
                                colors = fieldColors,
                                shape = RoundedCornerShape(12.dp),
                            )
                            Button(
                                onClick = {
                                    val sanitized = UriSecurityValidator.sanitizeRemotePosterUrl(urlDraft)
                                    if (sanitized == null) {
                                        urlError = "Ingresa una URL HTTPS pública válida."
                                    } else {
                                        hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                                        userClearedCover = false
                                        onClearExternalPoster()
                                        posterRemoteUrl = sanitized
                                        dirtyManual = true
                                        showUrlField = false
                                        urlError = null
                                    }
                                },
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("metadata_cover_url_apply_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = visualConfig.onAccentColor,
                                ),
                            ) {
                                Text("Usar")
                            }
                        }
                        if (urlError != null) {
                            Text(
                                text = urlError.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = visualConfig.amberAccent,
                            )
                        }
                    }
                }

                // Cover search feedback & candidate strip
                when (coverLookupState) {
                    is CoverLookupState.Idle -> Unit
                    is CoverLookupState.Searching -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                            Text(
                                text = coverLookupState.stage,
                                style = MaterialTheme.typography.labelMedium,
                                color = visualConfig.inkSecondary,
                            )
                        }
                    }

                    is CoverLookupState.Ready -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = coverLookupState.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = visualConfig.emeraldAccent,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onResetCoverLookup,
                                modifier = Modifier.sizeIn(minHeight = 40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Ocultar sugerencias",
                                    tint = visualConfig.inkSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }

                    is CoverLookupState.Error -> {
                        Text(
                            text = coverLookupState.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = visualConfig.amberAccent,
                        )
                    }
                }

                if (mergedCoverCandidates.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        mergedCoverCandidates.forEach { candidate ->
                            val isSelected = effectivePosterUrl == candidate.url
                            Column(
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                                        userClearedCover = false
                                        onClearExternalPoster()
                                        posterRemoteUrl = candidate.url
                                        urlDraft = candidate.url
                                        dirtyManual = true
                                    }
                                    .padding(2.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) accent else visualConfig.subtleBorderColor,
                                            shape = RoundedCornerShape(10.dp),
                                        ),
                                ) {
                                    PosterArtwork(
                                        thumbnailPath = null,
                                        posterRemoteUrl = candidate.url,
                                        accentColorArgb = video.accentColorArgb,
                                        contentDescription = candidate.titleHint.ifBlank { candidate.sourceLabel },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(accent),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Seleccionada",
                                                tint = visualConfig.onAccentColor,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = candidate.sourceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) accent else visualConfig.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (seriesEpisodeCount > 1 && category != MediaCategory.MOVIES) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { applyCoverToSeries = !applyCoverToSeries }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Aplicar portada a toda la serie ($seriesEpisodeCount eps)",
                                style = MaterialTheme.typography.labelMedium,
                                color = visualConfig.inkPrimary,
                            )
                            Text(
                                text = "Sincroniza la carátula en todos los episodios agrupados",
                                style = MaterialTheme.typography.labelSmall,
                                color = visualConfig.inkSecondary,
                            )
                        }
                        Switch(
                            checked = applyCoverToSeries,
                            onCheckedChange = { applyCoverToSeries = it },
                            modifier = Modifier.testTag("metadata_apply_series_cover_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = visualConfig.onAccentColor,
                                checkedTrackColor = accent,
                                uncheckedThumbColor = visualConfig.inkSecondary,
                                uncheckedTrackColor = visualConfig.trackSubtle,
                            ),
                        )
                    }
                }
            }
        }

        // 3. Autocompletar (Web & Gemini) bar
        FrostedGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            containerAlpha = 0.56f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Identificación automática (Ficha + Portada)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = visualConfig.inkPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                            onLookupWithContext(false, buildLookupContext())
                        },
                        enabled = lookupState !is MetadataLookupState.Resolving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("metadata_web_lookup_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
                    ) {
                        GrafenoEnhancedIcon(Icons.Rounded.Public, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Web gratis", color = visualConfig.inkPrimary, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            hapticEngine?.perform(GrafenoHapticEvent.PRIMARY_ACTION, visualConfig)
                            onLookupWithContext(true, buildLookupContext())
                        },
                        enabled = lookupState !is MetadataLookupState.Resolving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .grafenoSpecularSheen(accentColor = Color.White, cornerRadius = 12.dp)
                            .testTag("metadata_autocomplete_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = visualConfig.onAccentColor,
                        ),
                    ) {
                        GrafenoEnhancedIcon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Web + Gemini", maxLines = 1)
                    }
                }

                when (lookupState) {
                    is MetadataLookupState.Idle -> Unit
                    is MetadataLookupState.Resolving -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                            Text(
                                text = lookupState.stage,
                                style = MaterialTheme.typography.labelMedium,
                                color = visualConfig.inkSecondary,
                            )
                        }
                    }

                    is MetadataLookupState.PreviewReady -> {
                        val candidate = lookupState.candidate
                        val previewCoverUrl = candidate.posterRemoteUrl
                            ?: lookupState.coverCandidates.firstOrNull()?.url
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(visualConfig.emeraldAccent.copy(alpha = 0.12f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                if (!previewCoverUrl.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .width(52.dp)
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(8.dp)),
                                    ) {
                                        PosterArtwork(
                                            thumbnailPath = null,
                                            posterRemoteUrl = previewCoverUrl,
                                            accentColorArgb = video.accentColorArgb,
                                            contentDescription = candidate.title,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "${candidate.title} (${candidate.category.label})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = visualConfig.inkPrimary,
                                    )
                                    Text(
                                        text = lookupState.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = visualConfig.emeraldAccent,
                                    )
                                    if (candidate.synopsis.isNotBlank()) {
                                        Text(
                                            text = candidate.synopsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = visualConfig.inkSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        hapticEngine?.perform(GrafenoHapticEvent.PRIMARY_ACTION, visualConfig)
                                        title = candidate.title
                                        category = candidate.category
                                        seasonText = candidate.seasonNumber?.toString().orEmpty()
                                        episodeText = candidate.episodeNumber?.toString().orEmpty()
                                        yearText = candidate.releaseYear?.toString().orEmpty()
                                        genres = candidate.genres
                                        studioOrAuthor = candidate.studioOrAuthor
                                        synopsis = candidate.synopsis
                                        if (!previewCoverUrl.isNullOrBlank()) {
                                            userClearedCover = false
                                            onClearExternalPoster()
                                            posterRemoteUrl = previewCoverUrl
                                            urlDraft = previewCoverUrl
                                        }
                                        if (candidate.customFileName.isNotBlank()) {
                                            customFileName = candidate.customFileName
                                        }
                                        activeSource = candidate.source
                                        activeConfidence = candidate.confidence
                                        dirtyManual = false
                                        onResetLookup()
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("metadata_apply_suggestion_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = visualConfig.emeraldAccent,
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Aplicar sugerencia")
                                }
                                TextButton(
                                    onClick = onResetLookup,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Descartar", color = visualConfig.inkSecondary)
                                }
                            }
                        }
                    }

                    is MetadataLookupState.Error -> {
                        Text(
                            text = lookupState.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = visualConfig.amberAccent,
                        )
                    }
                }
            }
        }

        // 4. Core metadata form
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                dirtyManual = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("metadata_title_input"),
            label = { Text("Título") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
        )

        Text(
            text = "Categoría",
            style = MaterialTheme.typography.labelMedium,
            color = visualConfig.inkSecondary,
        )
        val selectableCategories = listOf(MediaCategory.MOVIES, MediaCategory.SERIES, MediaCategory.ANIME)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            selectableCategories.forEach { cat ->
                val selected = category == cat
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            category = cat
                            dirtyManual = true
                        }
                        .testTag("metadata_category_${cat.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accent else visualConfig.subtleSurfaceFill,
                    border = if (selected) null else BorderStroke(1.dp, visualConfig.subtleBorderColor),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) visualConfig.onAccentColor else visualConfig.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = seasonText,
                onValueChange = { raw ->
                    seasonText = raw.filter { it.isDigit() }.take(3)
                    dirtyManual = true
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("metadata_season_input"),
                label = { Text("Temporada") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = episodeText,
                onValueChange = { raw ->
                    episodeText = raw.filter { it.isDigit() }.take(4)
                    dirtyManual = true
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("metadata_episode_input"),
                label = { Text("Capítulo") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = yearText,
                onValueChange = { raw ->
                    yearText = raw.filter { it.isDigit() }.take(4)
                    dirtyManual = true
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("metadata_year_input"),
                label = { Text("Año") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = studioOrAuthor,
                onValueChange = {
                    studioOrAuthor = it
                    dirtyManual = true
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("metadata_studio_input"),
                label = { Text("Estudio / Autor") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = genres,
                onValueChange = {
                    genres = it
                    dirtyManual = true
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("metadata_genres_input"),
                label = { Text("Géneros") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
            )
        }

        OutlinedTextField(
            value = synopsis,
            onValueChange = {
                synopsis = it
                dirtyManual = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("metadata_synopsis_input"),
            label = { Text("Sinopsis / Descripción") },
            minLines = 3,
            maxLines = 5,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
        )

        // 5. SAF file rename & NFO info
        OutlinedTextField(
            value = customFileName,
            onValueChange = {
                customFileName = it
                dirtyManual = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("metadata_filename_input"),
            label = { Text("Nombre de archivo en almacenamiento") },
            singleLine = true,
            supportingText = {
                val nfoNote = if (settings.syncNfoSidecarFiles) " • Sincroniza .nfo" else ""
                Text(
                    text = if (hasSafWriteAccess) {
                        "Escritura SAF activa$nfoNote"
                    } else {
                        "Solo catálogo local (sin escritura SAF en esta carpeta)$nfoNote"
                    },
                )
            },
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
        )

        if (!hasSafWriteAccess && video.folderUri.startsWith("content://")) {
            OutlinedButton(
                onClick = onRequestRelinkFolder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, visualConfig.amberAccent.copy(alpha = 0.5f)),
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = visualConfig.amberAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Conceder escritura SAF en carpeta", color = visualConfig.amberAccent)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { lockManualEdits = !lockManualEdits }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Column {
                    Text("Proteger frente a reescaneos", style = MaterialTheme.typography.bodyMedium, color = visualConfig.inkPrimary)
                    Text(
                        "Evita que futuros escaneos sobrescriban tus cambios",
                        style = MaterialTheme.typography.labelSmall,
                        color = visualConfig.inkSecondary,
                    )
                }
            }
            Switch(
                checked = lockManualEdits,
                onCheckedChange = { lockManualEdits = it },
                modifier = Modifier.testTag("metadata_lock_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = visualConfig.onAccentColor,
                    checkedTrackColor = accent,
                    uncheckedThumbColor = visualConfig.inkSecondary,
                    uncheckedTrackColor = visualConfig.trackSubtle,
                ),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
            ) {
                Text("Cancelar", color = visualConfig.inkSecondary)
            }

            Button(
                onClick = {
                    hapticEngine?.perform(GrafenoHapticEvent.PRIMARY_ACTION, visualConfig)
                    val finalSource = if (dirtyManual && activeSource == MetadataSource.LOCAL) {
                        MetadataSource.MANUAL
                    } else {
                        activeSource
                    }
                    onSave(
                        VideoMetadataDraft(
                            videoUri = video.uri,
                            title = title.trim().ifBlank { video.title },
                            category = category,
                            synopsis = synopsis,
                            studioOrAuthor = studioOrAuthor,
                            seasonNumber = seasonText.toIntOrNull()?.takeIf { it > 0 },
                            episodeNumber = episodeText.toIntOrNull()?.takeIf { it > 0 },
                            releaseYear = yearText.toIntOrNull()?.takeIf { it in 1920..2035 },
                            genres = genres,
                            posterRemoteUrl = effectivePosterUrl,
                            customFileName = customFileName,
                            source = finalSource,
                            confidence = if (finalSource == MetadataSource.MANUAL) 1.0f else activeConfidence,
                            lockManualEdits = lockManualEdits,
                            applyCoverToSeries = applyCoverToSeries && seriesEpisodeCount > 1 && category != MediaCategory.MOVIES,
                        ),
                    )
                },
                modifier = Modifier
                    .weight(1.4f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .grafenoSpecularSheen(accentColor = Color.White, cornerRadius = 14.dp)
                    .testTag("metadata_save_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = visualConfig.onAccentColor,
                ),
            ) {
                Text("Guardar cambios")
            }
        }
    }
}

private fun copyPickedPosterToAppStorage(
    context: Context,
    videoUri: String,
    sourceImageUri: Uri,
): String? {
    return runCatching {
        val dir = File(context.filesDir, "posters").apply { mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(videoUri.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(20)
        val destFile = File(dir, "poster_${digest}_${System.currentTimeMillis() % 10000}.jpg")
        context.contentResolver.openInputStream(sourceImageUri)?.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        Uri.fromFile(destFile).toString()
    }.getOrNull()
}
