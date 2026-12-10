package com.example.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.SettingRuleKey
import com.example.core.model.SortOption
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxStatus
import com.example.core.util.FormatUtils
import com.example.sandbox.storage.FolderScannerSandbox
import com.example.ui.theme.LocalGrafenoVisualConfig

@Composable
internal fun StorageLibrarySections(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    onAddFolder: () -> Unit,
    onPickVideos: () -> Unit,
    onAddHttpsStream: (() -> Unit)? = null,
) {
    val resolved = state.resolvedSettings
    val raw = resolved.raw
    val effective = resolved.effective
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor

    var showMediaStoreRationale by remember { mutableStateOf(false) }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        showMediaStoreRationale = false
        if (granted) {
            viewModel.rescanAfterMediaStorePermissionGranted()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris: List<Uri> ->
        showMediaStoreRationale = false
        if (uris.isNotEmpty()) {
            viewModel.importDirectVideos(uris)
        }
    }

    if (showMediaStoreRationale) {
        AlertDialog(
            onDismissRequest = { showMediaStoreRationale = false },
            title = { Text(stringResource(R.string.mediastore_permission_title)) },
            text = { Text(stringResource(R.string.mediastore_permission_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        mediaPermissionLauncher.launch(FolderScannerSandbox.requiredMediaStorePermission())
                    },
                    modifier = Modifier.testTag("mediastore_grant_permission_button"),
                ) {
                    Text(stringResource(R.string.mediastore_permission_grant))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                        )
                    },
                    modifier = Modifier.testTag("mediastore_photo_picker_button"),
                ) {
                    Text(stringResource(R.string.mediastore_permission_picker))
                }
            },
            modifier = Modifier.testTag("mediastore_permission_dialog"),
        )
    }

    SettingsSectionCard(title = "Orígenes locales") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onAddFolder,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("settings_add_folder_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = visualConfig.onAccentColor),
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_add_folder), style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onPickVideos,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("settings_pick_videos_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
            ) {
                Icon(Icons.Rounded.VideoFile, contentDescription = null, tint = visualConfig.inkPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_pick_videos), color = visualConfig.inkPrimary)
            }
        }

        OutlinedButton(
            onClick = viewModel::rescanAll,
            enabled = !state.isScanning,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_rescan_all_button"),
            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
            border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = visualConfig.inkPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_rescan), color = visualConfig.inkPrimary)
        }

        if (onAddHttpsStream != null) {
            OutlinedButton(
                onClick = onAddHttpsStream,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_add_https_stream_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
            ) {
                Icon(Icons.Rounded.Link, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.https_stream_title), color = visualConfig.inkPrimary)
            }
        }

        SettingSwitchRow(
            title = "Video demo integrado (30s • 2K)",
            subtitle = "Activa o desactiva el clip de prueba de 30 segundos (2560×1440 a 60 fps) con subtítulos y audio estéreo",
            checked = effective.enableDemoVideo,
            accent = accent,
            onCheckedChange = viewModel::updateEnableDemoVideo,
            testTag = "switch_enable_demo_video",
        )
    }

    SettingsSectionCard(title = "Indexación y organización") {
        Text("Orden predeterminado del catálogo", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = SortOption.entries,
            selected = raw.defaultCatalogSort,
            labelOf = { it.label },
            onSelect = viewModel::updateDefaultCatalogSort,
            tagPrefix = "catalog_sort",
        )

        Text("Filtrar clips menores a", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = listOf(0, 15, 30, 60),
            selected = raw.minVideoDurationSeconds,
            labelOf = { if (it == 0) "Sin filtro" else "${it}s" },
            onSelect = viewModel::updateMinVideoDurationSeconds,
            tagPrefix = "min_duration",
        )

        SettingSwitchRow(
            title = "Detectar videos de galería (MediaStore)",
            subtitle = "Incluye automáticamente videos públicos de Descargas, DCIM y Películas",
            checked = effective.scanMediaStoreVideos,
            accent = accent,
            onCheckedChange = { enable ->
                if (!enable || viewModel.hasMediaStoreVideoPermission()) {
                    viewModel.updateScanMediaStoreVideos(enable)
                } else {
                    showMediaStoreRationale = true
                }
            },
            testTag = "switch_scan_mediastore",
        )

        SettingSwitchRow(
            title = "Escaneo automático al abrir Grafeno",
            subtitle = "Actualiza carpetas SAF y nuevos archivos al iniciar la aplicación",
            checked = effective.autoScanOnLaunch,
            accent = accent,
            onCheckedChange = viewModel::updateAutoScanOnLaunch,
            testTag = "switch_auto_scan_launch",
        )

        resolved.reason(SettingRuleKey.AUTO_SCAN_NOTICE)?.let { notice ->
            RuleNoticeBanner(text = notice, isLockNotice = false)
        }
    }

    if (state.linkedFolders.isNotEmpty()) {
        SettingsSectionCard(title = "Carpetas vinculadas (${state.linkedFolders.size})") {
            state.linkedFolders.forEach { folder ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(visualConfig.subtleSurfaceFill)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (folder.isAccessible) Icons.Rounded.FolderOpen else Icons.Rounded.WarningAmber,
                        contentDescription = folder.displayName,
                        tint = if (folder.isAccessible) accent else visualConfig.amberAccent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = visualConfig.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (folder.isAccessible) {
                                "${folder.videoCount} archivos • ${FormatUtils.formatFileSize(folder.totalSizeBytes)}"
                            } else {
                                stringResource(R.string.error_folder_access)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (folder.isAccessible) visualConfig.inkSecondary else visualConfig.amberAccent,
                        )
                    }
                    IconButton(
                        onClick = { viewModel.unlinkFolder(folder.treeUri) },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar carpeta", tint = visualConfig.inkTertiary)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SystemDiagnosticsSubpage(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    onBack: () -> Unit,
) {
    val resolved = state.resolvedSettings
    val raw = resolved.raw
    val effective = resolved.effective
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val report = state.diagnosticsReport
    val activeRules = resolved.activeRuleSummaries

    SubpageHeader(title = "Sistema y caché", onBack = onBack)

    SettingsSectionCard(title = "Auditoría en vivo: almacenamiento, códecs y caché") {
        Text(
            text = report.summaryMessage,
            style = MaterialTheme.typography.bodySmall,
            color = visualConfig.inkPrimary,
            modifier = Modifier.testTag("diagnostics_summary_text"),
        )

        if (report.checkedAtMs > 0L) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DiagnosticMetricTile(
                    label = "Carpetas SAF",
                    value = "${report.accessibleFolders}/${report.totalFolders}",
                    sub = "${report.writableFolders} con escritura",
                    accent = if (report.revokedFolders > 0) visualConfig.amberAccent else visualConfig.emeraldAccent,
                    modifier = Modifier.weight(1f),
                )
                DiagnosticMetricTile(
                    label = "Códecs HW",
                    value = "${report.hardwareVideoDecoderCount}",
                    sub = if (report.ffmpegExtensionReady) "FFmpeg listo" else "FFmpeg no detectado",
                    accent = accent,
                    modifier = Modifier.weight(1f),
                )
                DiagnosticMetricTile(
                    label = "Caché total",
                    value = "${report.cacheFilesCount + report.coilCacheFilesCount + report.tempCacheFilesCount}",
                    sub = FormatUtils.formatFileSize(report.totalCacheBytes),
                    accent = visualConfig.amberAccent,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (report.autoHealActionsApplied.isNotEmpty()) {
            RuleNoticeBanner(
                text = "Autorreparación: ${report.autoHealActionsApplied.joinToString(" • ")}",
                isLockNotice = false,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { viewModel.runSystemDiagnosticsCheck(cleanOrphans = false) },
                enabled = !state.isRunningDiagnostics,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("run_diagnostics_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = visualConfig.onAccentColor),
            ) {
                if (state.isRunningDiagnostics) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = visualConfig.onAccentColor)
                } else {
                    Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (effective.autoSelfHealEnabled) "Diagnosticar" else "Comprobar",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            OutlinedButton(
                onClick = viewModel::cleanOrphanedThumbnails,
                enabled = !state.isRunningDiagnostics,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("clean_orphan_cache_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
            ) {
                Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = visualConfig.inkPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Limpiar huérfanas", color = visualConfig.inkPrimary, maxLines = 1)
            }
        }
    }

    ErrorAuthorizationAndLogSection(state = state, viewModel = viewModel)

    SettingsSectionCard(title = "Caché de miniaturas e IA") {
        Text("Límite máximo en disco", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = listOf(100, 250, 500, 0),
            selected = raw.maxThumbnailCacheMb,
            labelOf = { if (it == 0) "Ilimitado" else "$it MB" },
            onSelect = viewModel::updateMaxThumbnailCacheMb,
            tagPrefix = "thumb_cache_limit",
        )

        SettingSwitchRow(
            title = "Pausar extracción al reproducir",
            subtitle = "Evita picos térmicos y micro-cortes pausando miniaturas mientras ves un video",
            checked = effective.pauseThumbnailsDuringPlayback,
            accent = accent,
            enabled = resolved.isEnabled(SettingRuleKey.PAUSE_THUMBS_PLAYBACK),
            ruleReason = resolved.reason(SettingRuleKey.PAUSE_THUMBS_PLAYBACK),
            onCheckedChange = viewModel::updatePauseThumbnailsDuringPlayback,
            testTag = "switch_pause_thumbs_playback",
        )

        CacheLayerBreakdownRows(state = state, viewModel = viewModel)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = viewModel::clearThumbnailCache,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("clear_thumb_cache_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
            ) {
                Text("Vaciar miniaturas", color = visualConfig.coralAccent)
            }
            Button(
                onClick = viewModel::regenerateAllThumbnails,
                enabled = !state.isScanning,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("regen_thumbs_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = visualConfig.onAccentColor),
            ) {
                Text("Regenerar", style = MaterialTheme.typography.labelLarge)
            }
        }

        OutlinedButton(
            onClick = viewModel::clearMetadataQueryCache,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("system_clear_metadata_cache_button"),
            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
            border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        ) {
            Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reiniciar caché de metadatos IA (${state.metadataCacheEntries})", color = visualConfig.inkPrimary)
        }
    }

    SettingsSectionCard(title = "Reglas de coherencia activas (${activeRules.size})") {
        if (activeRules.isEmpty()) {
            Text(
                text = "No hay conflictos entre tus ajustes actuales: todas las funciones están desbloqueadas.",
                style = MaterialTheme.typography.bodySmall,
                color = visualConfig.emeraldAccent,
            )
        } else {
            activeRules.forEach { summary ->
                RuleNoticeBanner(text = summary, isLockNotice = false)
            }
        }
    }

    SettingsSectionCard(
        title = "Estado de módulos aislados",
        onTitleClick = viewModel::onSystemModulesHeaderTap,
        titleTestTag = "system_modules_header",
    ) {
        SandboxId.entries.forEach { id ->
            val diag = state.sandboxDiagnostics[id]
            val healthy = diag == null || diag.status == SandboxStatus.HEALTHY
            val statusColor = if (healthy) visualConfig.emeraldAccent else visualConfig.coralAccent
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(visualConfig.subtleSurfaceFill)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(id.label, style = MaterialTheme.typography.titleSmall, color = visualConfig.inkPrimary)
                    Text(
                        text = diag?.message ?: "Operativo",
                        style = MaterialTheme.typography.labelSmall,
                        color = visualConfig.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!healthy) {
                    TextButton(
                        onClick = { viewModel.repairModule(id) },
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("repair_module_${id.name.lowercase()}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = "Reparar ${id.label}",
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reparar", style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                        )
                    }
                }
            }
        }
    }

    SettingsSectionCard(title = "Mantenimiento y restablecimiento") {
        OutlinedButton(
            onClick = viewModel::clearWatchStats,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("clear_stats_button"),
            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
            border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        ) {
            Text("Reiniciar estadísticas de tiempo", color = visualConfig.amberAccent)
        }

        OutlinedButton(
            onClick = viewModel::resetAppearanceToDefaults,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("system_reset_appearance_button"),
            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
            border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        ) {
            Text("Restaurar solo apariencia por defecto", color = accent)
        }

        OutlinedButton(
            onClick = viewModel::resetAllSettingsToDefaults,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("reset_defaults_button"),
            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
            border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        ) {
            Icon(Icons.Rounded.Restore, contentDescription = null, tint = visualConfig.coralAccent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Restablecer ajustes de fábrica", color = visualConfig.coralAccent)
        }
    }
}

@Composable
private fun DiagnosticMetricTile(
    label: String,
    value: String,
    sub: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(visualConfig.subtleSurfaceFill)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = visualConfig.inkTertiary, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = accent)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = visualConfig.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
