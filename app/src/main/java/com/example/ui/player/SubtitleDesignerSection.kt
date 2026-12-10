package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.SubtitleBackgroundMode
import com.example.core.model.SubtitleColorPreset
import com.example.core.model.SubtitleEdgeStyle
import com.example.core.model.SubtitleFontStyle
import com.example.core.model.SubtitleStylePreset
import com.example.core.model.SubtitleVerticalPosition
import com.example.core.model.UserPlayerSettings
import com.example.ui.theme.InkSecondary
import kotlin.math.abs

@Composable
fun SubtitleStyleDesignerPanel(
    settings: UserPlayerSettings,
    accentColor: Color,
    isCompactLandscape: Boolean,
    onApplyPreset: (SubtitleStylePreset) -> Unit,
    onSelectColor: (SubtitleColorPreset) -> Unit,
    onSelectFont: (SubtitleFontStyle) -> Unit,
    onSelectBackgroundMode: (SubtitleBackgroundMode) -> Unit,
    onSelectEdgeStyle: (SubtitleEdgeStyle) -> Unit,
    onSelectVerticalPosition: (SubtitleVerticalPosition) -> Unit,
    onSelectBottomMarginDp: (Int) -> Unit,
    onChangeScale: (Float) -> Unit,
    onChangeBackdrop: (Float) -> Unit,
    onToggleDualLine: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 5.dp else 6.dp),
    ) {
        // 1. Live Preview Cinema Strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF0A0D13),
            border = BorderStroke(1.dp, SheetSubtleBorder),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(
                        if (isCompactLandscape) {
                            if (settings.subtitleDualLineMode) 48.dp else 38.dp
                        } else {
                            if (settings.subtitleDualLineMode) 52.dp else 40.dp
                        },
                    )
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0B131E),
                                Color(0xFF1D283A),
                                Color(0xFF16131D),
                            ),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = when (settings.subtitleVerticalPosition) {
                    SubtitleVerticalPosition.TOP -> Alignment.TopCenter
                    SubtitleVerticalPosition.LOWER_MID -> Alignment.Center
                    SubtitleVerticalPosition.BOTTOM -> Alignment.BottomCenter
                },
            ) {
                StyledSubtitleBlock(
                    primaryLines = listOf(
                        if (settings.subtitleDualLineMode) {
                            "¿Te encuentras bien ahora?"
                        } else {
                            "Vista previa de subtítulos"
                        },
                    ),
                    secondaryOriginLines = if (settings.subtitleDualLineMode) {
                        listOf("今は大丈夫ですか？")
                    } else {
                        emptyList()
                    },
                    colorPreset = settings.subtitleColorPreset,
                    fontStyle = settings.subtitleFontStyle,
                    backgroundMode = settings.subtitleBackgroundMode,
                    edgeStyle = settings.subtitleEdgeStyle,
                    textScale = settings.subtitleTextScale,
                    backdropOpacity = settings.subtitleBackdropOpacity,
                    baseFontSizeSp = 11.5f,
                    isCompactPreview = true,
                )
            }
        }

        // 2. Horizontal Preset Style Gallery
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subtitle_presets_gallery"),
            contentPadding = PaddingValues(horizontal = 1.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            items(
                items = SubtitleStylePreset.selectablePresets,
                key = { it.name },
            ) { preset ->
                val selected = settings.subtitleStylePreset == preset
                SubtitlePresetCard(
                    preset = preset,
                    selected = selected,
                    accentColor = accentColor,
                    onClick = { onApplyPreset(preset) },
                )
            }
        }

        // 3. Quick Fine-Tuning Controls Strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = SheetCardBgSubtle,
            border = BorderStroke(1.dp, SheetSubtleBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // Row A: Color Swatches + Anime Dual-Line Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SubtitleColorPreset.entries.forEach { swatch ->
                            val selected = settings.subtitleColorPreset == swatch
                            val color = subtitleColorFor(swatch)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { onSelectColor(swatch) }
                                    .testTag("subtitle_color_${swatch.name.lowercase()}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) accentColor else Color.White.copy(alpha = 0.28f),
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = swatch.label,
                                            tint = Color(0xFF0A0D13),
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    NetflixDarkChip(
                        label = "Doble línea",
                        selected = settings.subtitleDualLineMode,
                        accentColor = accentColor,
                        onClick = { onToggleDualLine(!settings.subtitleDualLineMode) },
                        modifier = Modifier.testTag("subtitle_dual_line_toggle"),
                    )
                }

                // Row B: Typography Selector (using real bundled FontFamilies)
                StyleOptionStrip(label = "Fuente") {
                    SubtitleFontStyle.entries.forEach { font ->
                        val selected = settings.subtitleFontStyle == font
                        SubtitleFontChip(
                            font = font,
                            selected = selected,
                            accentColor = accentColor,
                            onClick = { onSelectFont(font) },
                        )
                    }
                }

                // Row C: Edge Style (Outline / Shadow / Clean)
                StyleOptionStrip(label = "Borde") {
                    SubtitleEdgeStyle.entries.forEach { edge ->
                        NetflixDarkChip(
                            label = edge.label,
                            selected = settings.subtitleEdgeStyle == edge,
                            accentColor = accentColor,
                            onClick = { onSelectEdgeStyle(edge) },
                            showSelectedDot = false,
                            modifier = Modifier.testTag("subtitle_edge_${edge.name.lowercase()}"),
                        )
                    }
                }

                // Row D: Background Style + Opacity
                StyleOptionStrip(label = "Fondo") {
                    SubtitleBackgroundMode.entries.forEach { bgMode ->
                        NetflixDarkChip(
                            label = bgMode.label,
                            selected = settings.subtitleBackgroundMode == bgMode,
                            accentColor = accentColor,
                            onClick = { onSelectBackgroundMode(bgMode) },
                            showSelectedDot = false,
                            modifier = Modifier.testTag("subtitle_bg_${bgMode.name.lowercase()}"),
                        )
                    }
                    if (settings.subtitleBackgroundMode != SubtitleBackgroundMode.NONE) {
                        listOf("Suave" to 0.38f, "Medio" to 0.58f, "Oscuro" to 0.84f).forEach { (lbl, alpha) ->
                            val selected = abs(settings.subtitleBackdropOpacity - alpha) < 0.12f
                            NetflixDarkChip(
                                label = lbl,
                                selected = selected,
                                accentColor = accentColor,
                                onClick = { onChangeBackdrop(alpha) },
                                showSelectedDot = false,
                            )
                        }
                    }
                }

                // Row E: Size + Vertical Position + Margin
                StyleOptionStrip(label = "Tamaño") {
                    listOf("S" to 0.82f, "M" to 1.0f, "L" to 1.22f, "XL" to 1.42f).forEachIndexed { idx, (lbl, scale) ->
                        val selected = abs(settings.subtitleTextScale - scale) < 0.09f
                        NetflixDarkChip(
                            label = lbl,
                            selected = selected,
                            accentColor = accentColor,
                            onClick = { onChangeScale(scale) },
                            showSelectedDot = false,
                            modifier = Modifier.testTag("subtitle_scale_$idx"),
                        )
                    }
                }

                StyleOptionStrip(label = "Posición") {
                    SubtitleVerticalPosition.entries.forEach { pos ->
                        NetflixDarkChip(
                            label = pos.label,
                            selected = settings.subtitleVerticalPosition == pos,
                            accentColor = accentColor,
                            onClick = { onSelectVerticalPosition(pos) },
                            showSelectedDot = false,
                            modifier = Modifier.testTag("subtitle_pos_${pos.name.lowercase()}"),
                        )
                    }
                    if (settings.subtitleVerticalPosition == SubtitleVerticalPosition.BOTTOM) {
                        listOf("Bajo" to 14, "Normal" to 24, "Alto" to 48).forEach { (lbl, margin) ->
                            val selected = abs(settings.subtitleBottomMarginDp - margin) <= 6
                            NetflixDarkChip(
                                label = lbl,
                                selected = selected,
                                accentColor = accentColor,
                                onClick = { onSelectBottomMarginDp(margin) },
                                showSelectedDot = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitlePresetCard(
    preset: SubtitleStylePreset,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val activeBg = activeSheetSurfaceColor(accentColor)
    Surface(
        modifier = Modifier
            .width(78.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("subtitle_preset_${preset.name.lowercase()}"),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) activeBg else SheetCardBg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accentColor else SheetSubtleBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(25.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0A0D13)),
                contentAlignment = Alignment.Center,
            ) {
                StyledSubtitleBlock(
                    primaryLines = listOf(if (preset.dualLineRecommended) "あ / Aa" else "Aa"),
                    colorPreset = preset.color,
                    fontStyle = preset.font,
                    backgroundMode = preset.backgroundMode,
                    edgeStyle = preset.edgeStyle,
                    textScale = 0.92f,
                    backdropOpacity = preset.backdropOpacity,
                    baseFontSizeSp = 11.5f,
                    isCompactPreview = true,
                )
            }
            Text(
                text = preset.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) Color.White else InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SubtitleFontChip(
    font: SubtitleFontStyle,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val activeBg = activeSheetSurfaceColor(accentColor)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("subtitle_font_${font.name.lowercase()}"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (selected) activeBg else SheetCardBg,
            border = BorderStroke(if (selected) 1.2.dp else 1.dp, if (selected) accentColor else SheetSubtleBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = font.tag,
                    style = TextStyle(
                        fontFamily = subtitleFontFamilyFor(font),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) accentColor else Color.White.copy(alpha = 0.78f),
                    ),
                )
                Text(
                    text = font.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) Color.White else InkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StyleOptionStrip(
    label: String,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = InkSecondary,
            modifier = Modifier.width(50.dp),
            maxLines = 1,
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
fun DualLineModeBannerCard(
    enabled: Boolean,
    accentColor: Color,
    onToggle: (Boolean) -> Unit,
) {
    val activeBg = activeSheetSurfaceColor(accentColor)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggle(!enabled) }
            .testTag("offline_dual_line_toggle_card"),
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) activeBg else SheetCardBg,
        border = BorderStroke(1.dp, if (enabled) accentColor else SheetSubtleBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Subtitles,
                contentDescription = null,
                tint = if (enabled) accentColor else InkSecondary,
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Modo Anime · Doble línea",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
                Text(
                    text = "Muestra texto original arriba y traducción simultánea abajo",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = if (enabled) accentColor else Color(0xFF282828),
            ) {
                Text(
                    text = if (enabled) "ON" else "OFF",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}
