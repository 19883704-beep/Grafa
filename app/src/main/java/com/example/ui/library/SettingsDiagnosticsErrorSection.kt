package com.example.ui.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.diagnostics.ErrorSeverity
import com.example.core.util.FormatUtils
import com.example.ui.theme.LocalGrafenoVisualConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ErrorAuthorizationAndLogSection(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val context = LocalContext.current
    val effective = state.resolvedSettings.effective
    val report = state.diagnosticsReport
    val autoRepairedCount = state.errorEntries.count { it.wasAutoRepaired }
    val timeFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    SettingsSectionCard(title = "Autorización de errores y autorreparación") {
        SettingSwitchRow(
            title = "Autorizar registro local de errores",
            subtitle = "Guarda trazas sanitizadas (sin claves API ni rutas privadas) en tu dispositivo para soporte y diagnóstico",
            checked = effective.errorLoggingAuthorized,
            accent = accent,
            onCheckedChange = viewModel::updateErrorLoggingAuthorized,
            testTag = "switch_error_logging_authorized",
        )

        SettingSwitchRow(
            title = "Autorreparación automática de fallos",
            subtitle = "Cambia a FFmpeg ante errores de códec, purga miniaturas dañadas y restablece proveedores en enfriamiento",
            checked = effective.autoSelfHealEnabled,
            accent = visualConfig.emeraldAccent,
            onCheckedChange = viewModel::updateAutoSelfHealEnabled,
            testTag = "switch_auto_self_heal",
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(visualConfig.subtleSurfaceFill)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Incidentes", style = MaterialTheme.typography.labelSmall, color = visualConfig.inkTertiary)
                    Text(
                        text = "${state.errorEntries.size}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (state.errorEntries.any { !it.wasAutoRepaired }) visualConfig.amberAccent else visualConfig.emeraldAccent,
                    )
                    Text(
                        text = FormatUtils.formatFileSize(report.errorLogBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = visualConfig.inkSecondary,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(visualConfig.subtleSurfaceFill)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Autorreparados", style = MaterialTheme.typography.labelSmall, color = visualConfig.inkTertiary)
                    Text(
                        text = "$autoRepairedCount",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = visualConfig.emeraldAccent,
                    )
                    Text(
                        text = if (effective.autoSelfHealEnabled) "Escudo activo" else "Manual",
                        style = MaterialTheme.typography.labelSmall,
                        color = visualConfig.inkSecondary,
                    )
                }
            }
        }

        if (state.errorEntries.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(visualConfig.emeraldAccent.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = visualConfig.emeraldAccent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (effective.errorLoggingAuthorized) {
                        "Sin errores registrados: Grafeno opera dentro de los parámetros estables."
                    } else {
                        "Registro pausado por autorización del usuario."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = visualConfig.inkPrimary,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.errorEntries.take(5).forEach { entry ->
                    val badgeColor = when {
                        entry.wasAutoRepaired -> visualConfig.emeraldAccent
                        entry.severity == ErrorSeverity.CRITICAL -> visualConfig.coralAccent
                        else -> visualConfig.amberAccent
                    }
                    val badgeLabel = when {
                        entry.wasAutoRepaired -> "Autorreparado"
                        entry.occurrences > 1 -> "${entry.severity.label} x${entry.occurrences}"
                        else -> entry.severity.label
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(visualConfig.subtleSurfaceFill)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${entry.sandboxId?.label ?: entry.sandboxIdName} • ${timeFormatter.format(Date(entry.timestampMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = visualConfig.inkTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(badgeColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = badgeColor,
                                )
                            }
                        }
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = visualConfig.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!entry.repairActionApplied.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    tint = visualConfig.emeraldAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = entry.repairActionApplied,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = visualConfig.emeraldAccent,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    val reportText = viewModel.buildSanitizedDiagnosticsReport()
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Informe Grafeno", reportText))
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Informe de diagnóstico Grafeno")
                        putExtra(Intent.EXTRA_TEXT, reportText)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Exportar informe Grafeno"))
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_error_report_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = visualConfig.onAccentColor),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Exportar informe", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
            OutlinedButton(
                onClick = viewModel::clearErrorHistory,
                enabled = state.errorEntries.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("clear_error_history_button"),
                shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = visualConfig.inkPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Limpiar log", color = visualConfig.inkPrimary, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun CacheLayerBreakdownRows(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val report = state.diagnosticsReport

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(visualConfig.subtleSurfaceFill)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CacheLayerLine(
            label = "Miniaturas 2K",
            detail = "${state.thumbnailCacheFiles} archivos • ${FormatUtils.formatFileSize(state.thumbnailCacheBytes)}",
            accent = accent,
        )
        CacheLayerLine(
            label = "Portadas en disco",
            detail = "${report.coilCacheFilesCount} archivos • ${FormatUtils.formatFileSize(report.coilCacheBytes)}",
            accent = visualConfig.secondaryAccentColor,
        )
        CacheLayerLine(
            label = "Temporales y subtítulos",
            detail = "${report.tempCacheFilesCount} archivos • ${FormatUtils.formatFileSize(report.tempCacheBytes)}",
            accent = visualConfig.amberAccent,
        )
        CacheLayerLine(
            label = "Consultas IA / catálogos",
            detail = "${state.metadataCacheEntries} entradas en RAM",
            accent = visualConfig.emeraldAccent,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = viewModel::clearCoilAndTempCache,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("clear_coil_temp_cache_button"),
            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
            border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        ) {
            Text("Limpiar portadas", color = visualConfig.inkPrimary, maxLines = 1)
        }
        OutlinedButton(
            onClick = viewModel::clearAllUnifiedCaches,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("clear_all_caches_button"),
            shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
            border = BorderStroke(1.dp, visualConfig.coralAccent.copy(alpha = 0.45f)),
        ) {
            Text("Vaciar todo", color = visualConfig.coralAccent, maxLines = 1)
        }
    }
}

@Composable
private fun CacheLayerLine(
    label: String,
    detail: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        Text(detail, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = accent)
    }
}
