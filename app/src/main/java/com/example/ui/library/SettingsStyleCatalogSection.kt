package com.example.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.AppBackdropMode
import com.example.core.model.UserPlayerSettings
import com.example.core.model.VisualThemePreset
import com.example.ui.components.grafenoDualChromaticBorder
import com.example.ui.theme.DynamicColorEngine
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VisualStyleCatalogSection(
    raw: UserPlayerSettings,
    accent: Color,
    onApplyPreset: (VisualThemePreset) -> Unit,
    onToggleLockPolarity: (Boolean) -> Unit,
    onToggleLockAccent: (Boolean) -> Unit,
    onToggleLockMotion: (Boolean) -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current

    SettingsSectionCard(title = "Estilos visuales rápidos") {
        Text(
            text = "Cada estilo cambia el fondo, acentos, material, tipografía, curvatura y animaciones como una identidad completa.",
            style = MaterialTheme.typography.bodySmall,
            color = visualConfig.inkSecondary,
        )

        // Optional preset lock toggles
        Text(
            text = "Bloqueos opcionales al aplicar un estilo",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = visualConfig.inkPrimary,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PresetLockChip(
                label = "Conservar Claro/Oscuro",
                locked = raw.lockThemePolarityOnPreset,
                accent = accent,
                onClick = { onToggleLockPolarity(!raw.lockThemePolarityOnPreset) },
                testTag = "lock_theme_polarity",
            )
            PresetLockChip(
                label = "Conservar Acento",
                locked = raw.lockAccentOnPreset,
                accent = accent,
                onClick = { onToggleLockAccent(!raw.lockAccentOnPreset) },
                testTag = "lock_accent",
            )
            PresetLockChip(
                label = "Conservar Movimiento",
                locked = raw.lockMotionOnPreset,
                accent = accent,
                onClick = { onToggleLockMotion(!raw.lockMotionOnPreset) },
                testTag = "lock_motion",
            )
        }

        // Top 5 Favorites Block
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Recomendados (Tus 5 favoritos)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = visualConfig.inkPrimary,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            VisualThemePreset.topFavorites.forEach { preset ->
                VisualThemePresetCard(
                    preset = preset,
                    isSelected = raw.activeVisualPreset == preset,
                    isCustomized = isPresetCustomized(raw, preset),
                    accent = accent,
                    modifier = Modifier.width(204.dp),
                    onClick = {
                        hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
                        onApplyPreset(preset)
                    },
                    testTag = "favorite_preset_${preset.name.lowercase()}",
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Catálogo completo (${VisualThemePreset.entries.size} estilos)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = visualConfig.inkPrimary,
            )
            Text(
                text = "${raw.activeVisualPreset.numberTag}/${VisualThemePreset.entries.size}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
            )
        }

        val catalogListState = rememberLazyListState()
        LazyRow(
            state = catalogListState,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = catalogListState),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("full_style_catalog_carousel"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                items = VisualThemePreset.entries,
                key = { it.name },
            ) { preset ->
                VisualThemePresetCard(
                    preset = preset,
                    isSelected = raw.activeVisualPreset == preset,
                    isCustomized = isPresetCustomized(raw, preset),
                    accent = accent,
                    modifier = Modifier.width(204.dp),
                    onClick = {
                        hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
                        onApplyPreset(preset)
                    },
                    testTag = "preset_${preset.name.lowercase()}",
                )
            }
        }
    }
}

@Composable
private fun PresetLockChip(
    label: String,
    locked: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val radius = visualConfig.controlCornerRadiusDp.dp
    Surface(
        modifier = Modifier
            .sizeIn(minHeight = 48.dp)
            .clip(RoundedCornerShape(radius))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(radius),
        color = if (locked) accent.copy(alpha = 0.16f) else visualConfig.subtleSurfaceFill,
        border = BorderStroke(1.dp, if (locked) accent else visualConfig.subtleBorderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = if (locked) accent else visualConfig.inkSecondary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (locked) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (locked) accent else visualConfig.inkPrimary,
            )
        }
    }
}

@Composable
private fun VisualThemePresetCard(
    preset: VisualThemePreset,
    isSelected: Boolean,
    isCustomized: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    testTag: String,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val resolvedIsLight = if (preset.adaptivePolarity) visualConfig.isLight else preset.themePolarity.isLight
    val primaryPair = DynamicColorEngine.resolveDualAccentPair(
        preset = preset.primaryAccent,
        isLight = resolvedIsLight,
        enableDualPalette = preset.enableDualPalette,
        secondaryPreset = preset.secondaryAccent,
    )
    val gradStart = if (preset.adaptivePolarity && visualConfig.isLight) {
        Color(AppBackdropMode.CRYSTAL_MIST.gradientStartHex)
    } else {
        Color(preset.gradientStartHex)
    }
    val gradEnd = if (preset.adaptivePolarity && visualConfig.isLight) {
        Color(AppBackdropMode.CRYSTAL_MIST.gradientEndHex)
    } else {
        Color(preset.gradientEndHex)
    }
    val cardRadius = preset.cornerRadiusDp.dp.coerceIn(10.dp, 22.dp)

    Surface(
        modifier = modifier
            .sizeIn(minHeight = 82.dp)
            .clip(RoundedCornerShape(cardRadius))
            .then(
                if (isSelected) {
                    Modifier.grafenoDualChromaticBorder(cornerRadius = cardRadius, strokeWidth = 1.5.dp)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(cardRadius),
        color = if (isSelected) accent.copy(alpha = 0.14f) else visualConfig.subtleSurfaceFill,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) accent else visualConfig.subtleBorderColor,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Miniature live palette & gradient swatch
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape((preset.cornerRadiusDp / 2).coerceIn(6, 14).dp))
                    .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
                    .border(
                        width = 1.dp,
                        color = primaryPair.primary.copy(alpha = 0.65f),
                        shape = RoundedCornerShape((preset.cornerRadiusDp / 2).coerceIn(6, 14).dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(primaryPair.primary),
                    )
                    if (preset.enableDualPalette) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(primaryPair.secondaryGlow),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${preset.numberTag}. ${preset.label}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) accent else visualConfig.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (preset.isPrimaryRecommendation) {
                        Surface(
                            shape = CircleShape,
                            color = primaryPair.primary.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = "Principal",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = primaryPair.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    } else if (isCustomized) {
                        Text(
                            text = "• ajustado",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                }

                Text(
                    text = preset.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = visualConfig.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = "${preset.materialName} • ${preset.cornerRadiusDp}dp • ${preset.fontPreset.label} • ${preset.animSpeedPreset.durationMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = visualConfig.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Seleccionado",
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun isPresetCustomized(raw: UserPlayerSettings, preset: VisualThemePreset): Boolean {
    return kotlin.math.abs(raw.glassCardOpacity - preset.cardOpacity) > 0.03f ||
        kotlin.math.abs(raw.glassBlurDp - preset.blurDp) > 2 ||
        raw.showGlassSpecularHighlight != preset.specularHighlight ||
        raw.fontPreset != preset.fontPreset ||
        raw.cardCornerRadiusDp != preset.cornerRadiusDp ||
        raw.animationCurve != preset.animationCurve
}
