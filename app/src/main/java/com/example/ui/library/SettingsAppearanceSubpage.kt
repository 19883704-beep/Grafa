package com.example.ui.library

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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.AccentSpecialEffectMode
import com.example.core.model.AmbientEffectLevel
import com.example.core.model.AnimationCurvePreset
import com.example.core.model.AnimationSpeedPreset
import com.example.core.model.AppBackdropMode
import com.example.core.model.AppThemePolarity
import com.example.core.model.CardSelectionEffect
import com.example.core.model.HapticIntensityLevel
import com.example.core.model.LoadingAnimationStyle
import com.example.core.model.PageTransitionType
import com.example.core.model.SettingRuleKey
import com.example.core.model.TactileFeedbackMode
import com.example.core.model.VisualThemePreset
import com.example.core.model.WindowOpenStyle
import com.example.ui.components.grafenoPrismaticTapRipple
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent

@Composable
internal fun AppearanceSubpage(
    state: LibraryUiState,
    viewModel: LibraryViewModel,
    onBack: () -> Unit,
) {
    val resolved = state.resolvedSettings
    val raw = resolved.raw
    val effective = resolved.effective
    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val accent = visualConfig.accentColor

    var hexPickerTarget by remember { mutableStateOf<HexPickerTarget?>(null) }

    SubpageHeader(title = "Apariencia y estilos", onBack = onBack)

    AppearanceLivePreview(
        catalogTitles = state.catalogTitles,
        resolvedSettings = resolved,
    )

    VisualStyleCatalogSection(
        raw = raw,
        accent = accent,
        onApplyPreset = viewModel::applyVisualThemePreset,
        onToggleLockPolarity = viewModel::updateLockThemePolarityOnPreset,
        onToggleLockAccent = viewModel::updateLockAccentOnPreset,
        onToggleLockMotion = viewModel::updateLockMotionOnPreset,
    )

    // 2. Fondo y Color de Acento
    SettingsSectionCard(title = "Fondo y color de acento") {
        Text("Tema de interfaz", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = AppThemePolarity.entries,
            selected = effective.themePolarity,
            labelOf = { it.label },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                viewModel.updateThemePolarity(it)
            },
            tagPrefix = "theme_polarity",
        )

        Text("Fondo independiente (10 lienzos)", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppBackdropMode.entries.forEach { mode ->
                val isSelected = raw.backdropMode == mode
                Surface(
                    modifier = Modifier
                        .width(126.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                            viewModel.updateBackdropMode(mode)
                        }
                        .testTag("backdrop_mode_${mode.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) accent.copy(alpha = 0.14f) else visualConfig.subtleSurfaceFill,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else visualConfig.subtleBorderColor,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(mode.gradientStartHex), Color(mode.gradientEndHex)),
                                    ),
                                )
                                .border(1.dp, visualConfig.subtleBorderColor, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            if (mode.hasTexture) {
                                Text(
                                    text = ">2K",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isSelected) accent else visualConfig.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = mode.appearanceDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = visualConfig.inkTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        SettingSliderRow(
            label = "Intensidad de textura y profundidad",
            valueText = "${(effective.backdropIntensity * 100).toInt()}%",
            value = raw.backdropIntensity,
            range = 0f..1f,
            accent = accent,
            onValueChange = viewModel::updateBackdropIntensity,
            testTag = "slider_backdrop_intensity",
        )

        AccentConfigurationBlock(
            resolved = resolved,
            accent = accent,
            onSelectPrimaryPreset = viewModel::updateAccentPreset,
            onSelectSecondaryPreset = viewModel::updateSecondaryAccentPreset,
            onToggleDualPalette = viewModel::updateEnableDualPalette,
            onSelectHarmonyMode = viewModel::updateDynamicHarmonyMode,
            onToggleDualAliveFlow = viewModel::updateEnableDualAliveFlow,
            onOpenHexPicker = { target -> hexPickerTarget = target },
        )
    }

    // 3. Material de Cristal y Halo Ambiental
    SettingsSectionCard(title = "Material de cristal y halo ambiental") {
        androidx.compose.animation.AnimatedVisibility(
            visible = raw.activeVisualPreset == VisualThemePreset.LIQUID_GLASS,
        ) {
            SettingSliderRow(
                label = "Intensidad del cristal líquido",
                valueText = "${(effective.liquidGlassIntensity * 100).toInt()}%",
                value = raw.liquidGlassIntensity,
                range = 0f..1f,
                accent = accent,
                enabled = resolved.isEnabled(SettingRuleKey.LIQUID_GLASS_INTENSITY),
                ruleReason = resolved.reason(SettingRuleKey.LIQUID_GLASS_INTENSITY),
                onValueChange = viewModel::updateLiquidGlassIntensity,
                testTag = "slider_liquid_glass_intensity",
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = raw.activeVisualPreset == VisualThemePreset.MATTE_MINIMAL,
        ) {
            SettingSliderRow(
                label = "Intensidad del mate",
                valueText = "${(effective.matteIntensity * 100).toInt()}%",
                value = raw.matteIntensity,
                range = 0f..1f,
                accent = accent,
                enabled = resolved.isEnabled(SettingRuleKey.MATTE_INTENSITY),
                ruleReason = resolved.reason(SettingRuleKey.MATTE_INTENSITY),
                onValueChange = viewModel::updateMatteIntensity,
                testTag = "slider_matte_intensity",
            )
        }
        SettingSliderRow(
            label = "Opacidad de superficies",
            valueText = if (effective.glassCardOpacity >= 0.99f) "100% (Mate)" else "${(effective.glassCardOpacity * 100).toInt()}%",
            value = raw.glassCardOpacity,
            range = 0.30f..1.0f,
            accent = accent,
            onValueChange = viewModel::updateGlassCardOpacity,
            testTag = "slider_glass_opacity",
        )
        SettingSliderRow(
            label = "Desenfoque de cristal",
            valueText = "${effective.glassBlurDp} dp",
            value = raw.glassBlurDp.toFloat(),
            range = 0f..24f,
            accent = accent,
            enabled = resolved.isEnabled(SettingRuleKey.GLASS_BLUR),
            ruleReason = resolved.reason(SettingRuleKey.GLASS_BLUR),
            onValueChange = { viewModel.updateGlassBlurDp(it.toInt()) },
            testTag = "slider_glass_blur",
        )
        SettingSliderRow(
            label = "Brillo de bordes",
            valueText = "${(effective.glassBorderOpacity * 100).toInt()}%",
            value = raw.glassBorderOpacity,
            range = 0f..0.50f,
            accent = accent,
            onValueChange = viewModel::updateGlassBorderOpacity,
            testTag = "slider_glass_border",
        )
        SettingSliderRow(
            label = "Grosor de bordes",
            valueText = "${String.format(java.util.Locale.US, "%.1f", effective.glassBorderWidthDp)} dp",
            value = raw.glassBorderWidthDp,
            range = 0f..2.0f,
            accent = accent,
            onValueChange = viewModel::updateGlassBorderWidthDp,
            testTag = "slider_glass_border_width",
        )
        SettingSliderRow(
            label = "Intensidad de sombras",
            valueText = "${(effective.glassShadowIntensity * 100).toInt()}%",
            value = raw.glassShadowIntensity,
            range = 0f..1f,
            accent = accent,
            onValueChange = viewModel::updateGlassShadowIntensity,
            testTag = "slider_glass_shadows",
        )
        val isMattePreset = raw.activeVisualPreset == VisualThemePreset.MATTE_MINIMAL
        SettingSliderRow(
            label = "Reflejo especular",
            valueText = "${(effective.glassSpecularIntensity * 100).toInt()}%",
            value = raw.glassSpecularIntensity,
            range = 0f..1f,
            accent = accent,
            enabled = !isMattePreset,
            ruleReason = if (isMattePreset) "Sin reflejo especular en acabado cerámico Minimal Mate" else null,
            onValueChange = viewModel::updateGlassSpecularIntensity,
            testTag = "slider_specular_intensity",
        )
        SettingSliderRow(
            label = "Resplandor ambiental (Halo)",
            valueText = "${(effective.ambientGlowIntensity * 100).toInt()}%",
            value = raw.ambientGlowIntensity,
            range = 0f..1.4f,
            accent = accent,
            enabled = resolved.isEnabled(SettingRuleKey.AMBIENT_GLOW),
            ruleReason = resolved.reason(SettingRuleKey.AMBIENT_GLOW),
            onValueChange = viewModel::updateAmbientGlowIntensity,
            testTag = "slider_ambient_glow",
        )
        SettingSwitchRow(
            title = "Halo solo en elementos seleccionados",
            subtitle = "Conserva el fondo oscuro y enciende el resplandor únicamente en tarjetas activas",
            checked = effective.haloOnlyOnSelected,
            accent = accent,
            onCheckedChange = viewModel::updateHaloOnlyOnSelected,
            testTag = "switch_halo_selected_only",
        )
    }

    // 4. Curvatura y Geometría
    SettingsSectionCard(title = "Curvatura y geometría") {
        Text("Preajustes rápidos de esquinas", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = listOf(8, 12, 16, 20, 24),
            selected = raw.cardCornerRadiusDp,
            labelOf = { "$it dp" },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                viewModel.updateAllCornerRadiiPreset(it)
            },
            tagPrefix = "corner_preset",
        )
        SettingSliderRow(
            label = "Tarjetas y pósters",
            valueText = "${effective.cardCornerRadiusDp} dp",
            value = raw.cardCornerRadiusDp.toFloat(),
            range = 6f..28f,
            accent = accent,
            onValueChange = { viewModel.updateCardCornerRadiusDp(it.toInt()) },
            testTag = "slider_card_radius",
        )
        SettingSliderRow(
            label = "Botones",
            valueText = "${effective.buttonCornerRadiusDp} dp",
            value = raw.buttonCornerRadiusDp.toFloat(),
            range = 4f..28f,
            accent = accent,
            onValueChange = { viewModel.updateButtonCornerRadiusDp(it.toInt()) },
            testTag = "slider_button_radius",
        )
        SettingSliderRow(
            label = "Ventanas y paneles",
            valueText = "${effective.windowCornerRadiusDp} dp",
            value = raw.windowCornerRadiusDp.toFloat(),
            range = 8f..32f,
            accent = accent,
            onValueChange = { viewModel.updateWindowCornerRadiusDp(it.toInt()) },
            testTag = "slider_window_radius",
        )
        SettingSliderRow(
            label = "Controles e indicadores",
            valueText = "${effective.controlCornerRadiusDp} dp",
            value = raw.controlCornerRadiusDp.toFloat(),
            range = 4f..24f,
            accent = accent,
            onValueChange = { viewModel.updateControlCornerRadiusDp(it.toInt()) },
            testTag = "slider_control_radius",
        )
    }

    // 5. Tipografía
    TypographyCatalogSection(
        selectedFont = raw.fontPreset,
        selectedWeight = raw.fontWeightPreset,
        rawTextScale = raw.uiTextScale,
        effectiveTextScale = effective.uiTextScale,
        accent = accent,
        onSelectFont = viewModel::updateFontPreset,
        onSelectWeight = viewModel::updateFontWeightPreset,
        onChangeTextScale = viewModel::updateUiTextScale,
    )

    // 6. Animaciones, Vibrador Sincronizado y Efectos Especiales 2K+
    SettingsSectionCard(title = "Animaciones, vibración y efectos 2K+") {
        SettingSwitchRow(
            title = "Reducir movimiento",
            subtitle = "Suaviza desplazamientos y pausa efectos ambientales continuos",
            checked = effective.reduceMotion,
            accent = accent,
            onCheckedChange = viewModel::updateReduceMotion,
            testTag = "switch_reduce_motion",
        )

        Text("Efectos especiales de acento (2K+)", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = AccentSpecialEffectMode.entries,
            selected = effective.accentSpecialEffectMode,
            labelOf = { it.label },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig)
                viewModel.updateAccentSpecialEffectMode(it)
            },
            enabled = resolved.isEnabled(SettingRuleKey.ACCENT_SPECIAL_EFFECTS),
            ruleReason = resolved.reason(SettingRuleKey.ACCENT_SPECIAL_EFFECTS),
            tagPrefix = "accent_special_effect",
        )
        Text(
            text = effective.accentSpecialEffectMode.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = visualConfig.inkTertiary,
        )

        Text("Velocidad", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = AnimationSpeedPreset.entries,
            selected = raw.animationSpeedPreset,
            labelOf = { "${it.label} (${it.durationMs}ms)" },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.PAGE_TRANSITION, visualConfig)
                viewModel.updateAnimationSpeedPreset(it)
            },
            enabled = resolved.isEnabled(SettingRuleKey.ANIMATION_SPEED),
            ruleReason = resolved.reason(SettingRuleKey.ANIMATION_SPEED),
            tagPrefix = "anim_speed_preset",
        )

        Text("Transición de páginas", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = PageTransitionType.entries,
            selected = effective.pageTransitionType,
            labelOf = { it.label },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.PAGE_TRANSITION, visualConfig)
                viewModel.updatePageTransitionType(it)
            },
            tagPrefix = "page_transition",
        )

        Text("Efecto al seleccionar tarjeta", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = CardSelectionEffect.entries,
            selected = effective.cardSelectionEffect,
            labelOf = { it.label },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                viewModel.updateCardSelectionEffect(it)
            },
            tagPrefix = "card_selection_effect",
        )

        Text("Efectos ambientales de fondo", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = AmbientEffectLevel.entries,
            selected = effective.ambientEffectLevel,
            labelOf = { it.label },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                viewModel.updateAmbientEffectLevel(it)
            },
            tagPrefix = "ambient_effect_level",
        )

        Text("Curva de movimiento", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = AnimationCurvePreset.entries,
            selected = raw.animationCurve,
            labelOf = { it.label },
            onSelect = { curve ->
                val testConfig = visualConfig.copy(animationCurve = curve)
                hapticEngine?.perform(GrafenoHapticEvent.PAGE_TRANSITION, testConfig)
                viewModel.updateAnimationCurve(curve)
            },
            enabled = resolved.isEnabled(SettingRuleKey.ANIMATION_CURVE),
            ruleReason = resolved.reason(SettingRuleKey.ANIMATION_CURVE),
            tagPrefix = "animation_curve",
        )

        Text("Respuesta táctil y vibrador", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = TactileFeedbackMode.entries,
            selected = effective.tactileFeedbackMode,
            labelOf = { it.label },
            onSelect = { mode ->
                val testConfig = visualConfig.copy(tactileFeedbackMode = mode)
                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, testConfig)
                viewModel.updateTactileFeedbackMode(mode)
            },
            tagPrefix = "tactile_feedback",
        )

        Text("Intensidad del vibrador", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = HapticIntensityLevel.entries,
            selected = effective.hapticIntensityLevel,
            labelOf = { it.label },
            onSelect = { level ->
                val testConfig = visualConfig.copy(hapticIntensityLevel = level)
                hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, testConfig)
                viewModel.updateHapticIntensityLevel(level)
            },
            enabled = resolved.isEnabled(SettingRuleKey.HAPTIC_INTENSITY),
            ruleReason = resolved.reason(SettingRuleKey.HAPTIC_INTENSITY),
            tagPrefix = "haptic_intensity",
        )

        OutlinedButton(
            onClick = { hapticEngine?.perform(GrafenoHapticEvent.ACCENT_APPLY, visualConfig) },
            border = BorderStroke(1.dp, visualConfig.secondaryAccentColor.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .grafenoPrismaticTapRipple(cornerRadius = visualConfig.buttonCornerRadiusDp.dp)
                .testTag("test_synced_haptic_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Vibration,
                contentDescription = null,
                tint = visualConfig.secondaryAccentColor,
                modifier = Modifier.sizeIn(maxWidth = 18.dp, maxHeight = 18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Probar vibración sincronizada (${raw.animationCurve.label})",
                color = accent,
            )
        }

        Text("Animación de carga", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = LoadingAnimationStyle.entries,
            selected = effective.loadingAnimationStyle,
            labelOf = { it.label },
            onSelect = {
                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                viewModel.updateLoadingAnimationStyle(it)
            },
            tagPrefix = "loading_anim_style",
        )

        Text("Apertura de ventanas", style = MaterialTheme.typography.bodySmall, color = visualConfig.inkSecondary)
        SegmentedOptionRow(
            options = WindowOpenStyle.entries,
            selected = effective.windowOpenStyle,
            labelOf = { it.label },
            onSelect = { style ->
                val testConfig = visualConfig.copy(windowOpenStyle = style)
                hapticEngine?.perform(GrafenoHapticEvent.WINDOW_OPEN, testConfig)
                viewModel.updateWindowOpenStyle(style)
            },
            tagPrefix = "window_open_style",
        )
    }

    OutlinedButton(
        onClick = {
            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
            viewModel.resetAppearanceToDefaults()
        },
        border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .testTag("reset_appearance_defaults_button"),
    ) {
        Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.sizeIn(maxWidth = 18.dp, maxHeight = 18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Restaurar solo apariencia por defecto",
            color = accent,
        )
    }

    hexPickerTarget?.let { activeTarget ->
        HexColorPickerSheet(
            target = activeTarget,
            initialHex = if (activeTarget == HexPickerTarget.PRIMARY) {
                raw.customPrimaryAccentHex
            } else {
                raw.customSecondaryAccentHex
            },
            companionColor = if (activeTarget == HexPickerTarget.PRIMARY) {
                visualConfig.secondaryAccentColor
            } else {
                accent
            },
            recentHexColors = raw.recentCustomHexColors,
            onDismiss = { hexPickerTarget = null },
            onApplyHex = { chosenHex ->
                if (activeTarget == HexPickerTarget.PRIMARY) {
                    viewModel.updateCustomPrimaryAccentHex(chosenHex)
                } else {
                    viewModel.updateCustomSecondaryAccentHex(chosenHex)
                }
                hexPickerTarget = null
            },
        )
    }
}

