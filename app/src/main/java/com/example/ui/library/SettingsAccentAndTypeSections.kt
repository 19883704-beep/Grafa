package com.example.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.unit.sp
import com.example.core.model.AppFontPreset
import com.example.core.model.AppFontWeightPreset
import com.example.core.model.DynamicColorHarmonyMode
import com.example.core.model.GlobalAccentPreset
import com.example.core.model.ResolvedPlayerSettings
import com.example.core.model.SettingRuleKey
import com.example.ui.components.grafenoAnamorphicAccentSweep
import com.example.ui.components.grafenoDualChromaticBorder
import com.example.ui.components.grafenoPrismaticTapRipple
import com.example.ui.theme.DynamicColorEngine
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent
import com.example.ui.theme.previewDisplayFamilyFor

@Composable
internal fun AccentConfigurationBlock(
    resolved: ResolvedPlayerSettings,
    accent: Color,
    onSelectPrimaryPreset: (GlobalAccentPreset) -> Unit,
    onSelectSecondaryPreset: (GlobalAccentPreset?) -> Unit,
    onToggleDualPalette: (Boolean) -> Unit,
    onSelectHarmonyMode: (DynamicColorHarmonyMode) -> Unit,
    onToggleDualAliveFlow: (Boolean) -> Unit,
    onOpenHexPicker: (HexPickerTarget) -> Unit,
) {
    val raw = resolved.raw
    val effective = resolved.effective
    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current

    Text("Color de acento principal", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
    AccentColorRow(
        selected = raw.accentPreset,
        includeDynamic = true,
        includeAutoHarmonic = false,
        dynamicSeed = visualConfig.dynamicSeedColor,
        customHexOverride = raw.customPrimaryAccentHex,
        harmonyMode = raw.dynamicHarmonyMode,
        isLight = visualConfig.isLight,
        onSelect = { preset ->
            hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
            onSelectPrimaryPreset(preset)
            if (preset == GlobalAccentPreset.CUSTOM_HEX) {
                onOpenHexPicker(HexPickerTarget.PRIMARY)
            }
        },
        onSelectAutoHarmonic = {},
        tagPrefix = "accent",
    )

    SettingSwitchRow(
        title = "Paleta dual armónica",
        subtitle = "Combina color principal en controles con un color secundario en reflejos y halos",
        checked = effective.enableDualPalette,
        accent = accent,
        onCheckedChange = {
            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
            onToggleDualPalette(it)
        },
        testTag = "switch_dual_palette",
    )

    AnimatedVisibility(visible = effective.enableDualPalette) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Acento secundario (halos, bordes y reflejos)",
                style = MaterialTheme.typography.bodySmall,
                color = visualConfig.inkSecondary,
            )
            AccentColorRow(
                selected = raw.secondaryAccentPreset,
                includeDynamic = true,
                includeAutoHarmonic = true,
                dynamicSeed = visualConfig.accentColor,
                customHexOverride = raw.customSecondaryAccentHex,
                harmonyMode = raw.dynamicHarmonyMode,
                isLight = visualConfig.isLight,
                onSelect = { preset ->
                    hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
                    onSelectSecondaryPreset(preset)
                    if (preset == GlobalAccentPreset.CUSTOM_HEX) {
                        onOpenHexPicker(HexPickerTarget.SECONDARY)
                    }
                },
                onSelectAutoHarmonic = {
                    hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
                    onSelectSecondaryPreset(null)
                },
                tagPrefix = "secondary_accent",
            )

            SettingSwitchRow(
                title = "Flujo dual vivo sincronizado",
                subtitle = "Respira en fase entre halos, bordes cromáticos y barras de progreso",
                checked = effective.enableDualAliveFlow,
                accent = visualConfig.secondaryAccentColor,
                enabled = resolved.isEnabled(SettingRuleKey.DUAL_ALIVE_FLOW),
                ruleReason = resolved.reason(SettingRuleKey.DUAL_ALIVE_FLOW),
                onCheckedChange = {
                    hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                    onToggleDualAliveFlow(it)
                },
                testTag = "switch_dual_alive_flow",
            )
        }
    }

    val usesSmartHarmony = raw.accentPreset == GlobalAccentPreset.DYNAMIC_POSTER ||
        (effective.enableDualPalette && (raw.secondaryAccentPreset == null || raw.secondaryAccentPreset == GlobalAccentPreset.DYNAMIC_POSTER))
    AnimatedVisibility(visible = usesSmartHarmony) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Armonización dinámica inteligente",
                style = MaterialTheme.typography.bodySmall,
                color = visualConfig.inkSecondary,
            )
            SegmentedOptionRow(
                options = DynamicColorHarmonyMode.entries,
                selected = raw.dynamicHarmonyMode,
                labelOf = { it.label },
                onSelect = { mode ->
                    hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
                    onSelectHarmonyMode(mode)
                },
                tagPrefix = "dynamic_harmony",
            )
            Text(
                text = raw.dynamicHarmonyMode.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = visualConfig.inkTertiary,
            )
        }
    }

    // Living Dual Accent Banner with direct #HEX editors
    val summaryRadius = visualConfig.buttonCornerRadiusDp.dp.coerceIn(10.dp, 22.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(summaryRadius))
            .grafenoDualChromaticBorder(cornerRadius = summaryRadius, strokeWidth = 1.4.dp)
            .grafenoAnamorphicAccentSweep(cornerRadius = summaryRadius),
        shape = RoundedCornerShape(summaryRadius),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.26f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(accent, visualConfig.secondaryAccentColor)),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                )
                Column(modifier = Modifier.weight(1f)) {
                    val primaryCode = DynamicColorEngine.colorToHex(accent)
                    val secondaryCode = DynamicColorEngine.colorToHex(visualConfig.secondaryAccentColor)
                    val secLabel = if (effective.enableDualPalette) {
                        " + ${raw.secondaryAccentPreset?.label ?: "Armónico"}"
                    } else {
                        " • Monocromo"
                    }
                    Text(
                        text = "${raw.accentPreset.label}$secLabel",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = visualConfig.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (effective.enableDualPalette) {
                            "$primaryCode  ⇄  $secondaryCode"
                        } else {
                            "$primaryCode • ${raw.accentPreset.moodSubtitle}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = visualConfig.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = visualConfig.secondaryAccentColor,
                    modifier = Modifier.size(16.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HexEditChipButton(
                    label = "Código #HEX 1",
                    swatch = accent,
                    modifier = Modifier.weight(1f),
                    testTag = "edit_primary_hex_button",
                    onClick = {
                        hapticEngine?.perform(GrafenoHapticEvent.WINDOW_OPEN, visualConfig)
                        onOpenHexPicker(HexPickerTarget.PRIMARY)
                    },
                )
                if (effective.enableDualPalette) {
                    HexEditChipButton(
                        label = "Código #HEX 2",
                        swatch = visualConfig.secondaryAccentColor,
                        modifier = Modifier.weight(1f),
                        testTag = "edit_secondary_hex_button",
                        onClick = {
                            hapticEngine?.perform(GrafenoHapticEvent.WINDOW_OPEN, visualConfig)
                            onOpenHexPicker(HexPickerTarget.SECONDARY)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HexEditChipButton(
    label: String,
    swatch: Color,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val radius = visualConfig.controlCornerRadiusDp.dp.coerceIn(8.dp, 16.dp)
    Surface(
        modifier = modifier
            .sizeIn(minHeight = 48.dp)
            .clip(RoundedCornerShape(radius))
            .grafenoPrismaticTapRipple(cornerRadius = radius)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(radius),
        color = visualConfig.subtleSurfaceFill,
        border = BorderStroke(1.dp, swatch.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(swatch),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = visualConfig.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = swatch,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun AccentColorRow(
    selected: GlobalAccentPreset?,
    includeDynamic: Boolean,
    includeAutoHarmonic: Boolean,
    dynamicSeed: Color,
    customHexOverride: String,
    harmonyMode: DynamicColorHarmonyMode,
    isLight: Boolean,
    onSelect: (GlobalAccentPreset) -> Unit,
    onSelectAutoHarmonic: () -> Unit,
    tagPrefix: String,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val items = if (includeDynamic) {
        GlobalAccentPreset.entries
    } else {
        GlobalAccentPreset.entries.filter { it != GlobalAccentPreset.DYNAMIC_POSTER }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (includeAutoHarmonic) {
            val isAutoSelected = selected == null
            val autoSec = DynamicColorEngine.computeHarmonicSecondary(
                primary = dynamicSeed,
                isLight = isLight,
                harmonyMode = harmonyMode,
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .sizeIn(minWidth = 64.dp, minHeight = 62.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isAutoSelected) autoSec.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable(onClick = onSelectAutoHarmonic)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("${tagPrefix}_auto_harmonic"),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(dynamicSeed, autoSec)),
                        )
                        .border(
                            width = if (isAutoSelected) 2.5.dp else 1.dp,
                            color = if (isAutoSelected) visualConfig.inkPrimary else visualConfig.subtleBorderColor,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isAutoSelected) Icons.Rounded.Check else Icons.Rounded.AutoAwesome,
                        contentDescription = "Armónico automático",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "Armónico",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isAutoSelected) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (isAutoSelected) visualConfig.inkPrimary else visualConfig.inkSecondary,
                    maxLines = 1,
                )
            }
        }

        items.forEach { preset ->
            val dualPair = DynamicColorEngine.resolveDualAccentPair(
                preset = preset,
                dynamicPosterAccent = dynamicSeed,
                isLight = isLight,
                customPrimaryHex = customHexOverride,
                customSecondaryHex = customHexOverride,
                dynamicHarmonyMode = harmonyMode,
            )
            val isSelected = selected == preset
            val isCustom = preset == GlobalAccentPreset.CUSTOM_HEX
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .sizeIn(minWidth = 60.dp, minHeight = 62.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isSelected) dualPair.primary.copy(alpha = 0.14f) else Color.Transparent,
                    )
                    .clickable { onSelect(preset) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("${tagPrefix}_${preset.name.lowercase()}"),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                preset == GlobalAccentPreset.DYNAMIC_POSTER -> Brush.sweepGradient(
                                    listOf(
                                        dualPair.primary,
                                        dualPair.secondaryGlow,
                                        visualConfig.amberAccent,
                                        dualPair.primary,
                                    ),
                                )
                                isCustom -> Brush.linearGradient(
                                    listOf(
                                        dualPair.primary,
                                        dualPair.secondaryGlow,
                                    ),
                                )
                                else -> Brush.linearGradient(listOf(dualPair.primary, dualPair.secondaryGlow))
                            },
                        )
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) visualConfig.inkPrimary else visualConfig.subtleBorderColor,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        isSelected -> Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = dualPair.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        isCustom -> Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Elegir código HEX",
                            tint = dualPair.onPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Text(
                    text = if (isCustom && isSelected) customHexOverride else preset.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (isSelected) visualConfig.inkPrimary else visualConfig.inkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun TypographyCatalogSection(
    selectedFont: AppFontPreset,
    selectedWeight: AppFontWeightPreset,
    rawTextScale: Float,
    effectiveTextScale: Float,
    accent: Color,
    onSelectFont: (AppFontPreset) -> Unit,
    onSelectWeight: (AppFontWeightPreset) -> Unit,
    onChangeTextScale: (Float) -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current

    SettingsSectionCard(title = "Tipografía") {
        Text(
            text = "Estilos tipográficos (${AppFontPreset.entries.size} familias nativas)",
            style = MaterialTheme.typography.bodySmall,
            color = visualConfig.inkSecondary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppFontPreset.entries.forEach { preset ->
                val isSelected = selectedFont == preset
                val previewFamily = previewDisplayFamilyFor(preset)
                val radius = visualConfig.cardCornerRadiusDp.dp.coerceIn(10.dp, 18.dp)
                Surface(
                    modifier = Modifier
                        .width(146.dp)
                        .sizeIn(minHeight = 90.dp)
                        .clip(RoundedCornerShape(radius))
                        .then(
                            if (isSelected) {
                                Modifier.grafenoDualChromaticBorder(cornerRadius = radius, strokeWidth = 1.5.dp)
                            } else {
                                Modifier
                            },
                        )
                        .grafenoPrismaticTapRipple(cornerRadius = radius)
                        .clickable {
                            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                            onSelectFont(preset)
                        }
                        .testTag("font_preset_${preset.name.lowercase()}"),
                    shape = RoundedCornerShape(radius),
                    color = if (isSelected) accent.copy(alpha = 0.14f) else visualConfig.subtleSurfaceFill,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else visualConfig.subtleBorderColor,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Aa Cine",
                                fontFamily = previewFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (preset == AppFontPreset.BEBAS_CINEMA) 20.sp else 17.sp,
                                letterSpacing = if (preset == AppFontPreset.BEBAS_CINEMA) 0.7.sp else 0.sp,
                                color = if (isSelected) accent else visualConfig.inkPrimary,
                                maxLines = 1,
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) {
                                    visualConfig.secondaryAccentColor.copy(alpha = 0.22f)
                                } else {
                                    visualConfig.subtleSurfaceFill
                                },
                            ) {
                                Text(
                                    text = preset.sampleTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = if (isSelected) visualConfig.secondaryAccentColor else visualConfig.inkTertiary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = visualConfig.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Text("Grosor del texto", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = AppFontWeightPreset.entries,
            selected = selectedWeight,
            labelOf = { it.label },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                onSelectWeight(it)
            },
            tagPrefix = "font_weight",
        )
        SettingSliderRow(
            label = "Tamaño de texto",
            valueText = "${(effectiveTextScale * 100).toInt()}%",
            value = rawTextScale,
            range = 0.85f..1.20f,
            accent = accent,
            onValueChange = onChangeTextScale,
            testTag = "slider_ui_text_scale",
        )
    }
}
