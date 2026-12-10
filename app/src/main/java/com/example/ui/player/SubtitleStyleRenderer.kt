package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.SubtitleBackgroundMode
import com.example.core.model.SubtitleColorPreset
import com.example.core.model.SubtitleEdgeStyle
import com.example.core.model.SubtitleFontStyle
import com.example.core.model.UserPlayerSettings
import com.example.ui.theme.BebasNeueFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NunitoFamily
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PlayfairDisplayFamily

fun subtitleFontFamilyFor(fontStyle: SubtitleFontStyle): FontFamily = when (fontStyle) {
    SubtitleFontStyle.MODERN_SANS -> InterFamily
    SubtitleFontStyle.CINEMA_GEOMETRIC -> OutfitFamily
    SubtitleFontStyle.ANIME_ROUNDED -> NunitoFamily
    SubtitleFontStyle.EDITORIAL_SERIF -> PlayfairDisplayFamily
    SubtitleFontStyle.POSTER_CONDENSED -> BebasNeueFamily
    SubtitleFontStyle.TECH_MONO -> JetBrainsMonoFamily
}

fun subtitleColorFor(preset: SubtitleColorPreset): Color = Color(preset.argbHex.toInt())

@Composable
fun StyledSubtitleBlock(
    primaryLines: List<String>,
    secondaryOriginLines: List<String> = emptyList(),
    colorPreset: SubtitleColorPreset,
    fontStyle: SubtitleFontStyle,
    backgroundMode: SubtitleBackgroundMode,
    edgeStyle: SubtitleEdgeStyle,
    textScale: Float,
    backdropOpacity: Float,
    baseFontSizeSp: Float = 18f,
    isCompactPreview: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cleanPrimary = primaryLines.map { it.trim() }.filter { it.isNotEmpty() }
    val cleanSecondary = secondaryOriginLines.map { it.trim() }.filter { it.isNotEmpty() }
    if (cleanPrimary.isEmpty() && cleanSecondary.isEmpty()) return

    val fontFamily = subtitleFontFamilyFor(fontStyle)
    val textColor = subtitleColorFor(colorPreset)
    val clampedScale = textScale.coerceIn(0.75f, 1.55f)
    val fontBoost = when (fontStyle) {
        SubtitleFontStyle.POSTER_CONDENSED -> 1.12f
        SubtitleFontStyle.EDITORIAL_SERIF -> 1.03f
        SubtitleFontStyle.TECH_MONO -> 0.94f
        else -> 1.0f
    }
    val effectiveSizeSp = baseFontSizeSp * clampedScale * fontBoost
    val lineHeightSp = effectiveSizeSp * 1.28f

    val effectiveAlpha = when (backgroundMode) {
        SubtitleBackgroundMode.NONE -> 0f
        SubtitleBackgroundMode.SOFT_PILL -> backdropOpacity.coerceIn(0.24f, 0.88f)
        SubtitleBackgroundMode.DARK_BOX -> backdropOpacity.coerceIn(0.36f, 0.92f)
        SubtitleBackgroundMode.CINEMA_BAR -> backdropOpacity.coerceIn(0.45f, 0.94f)
    }

    val containerShape = when (backgroundMode) {
        SubtitleBackgroundMode.NONE -> RoundedCornerShape(0.dp)
        SubtitleBackgroundMode.SOFT_PILL -> RoundedCornerShape(if (isCompactPreview) 10.dp else 16.dp)
        SubtitleBackgroundMode.DARK_BOX -> RoundedCornerShape(if (isCompactPreview) 5.dp else 7.dp)
        SubtitleBackgroundMode.CINEMA_BAR -> RoundedCornerShape(4.dp)
    }

    val containerPaddingH = when (backgroundMode) {
        SubtitleBackgroundMode.NONE -> 4.dp
        SubtitleBackgroundMode.SOFT_PILL -> if (isCompactPreview) 10.dp else 14.dp
        SubtitleBackgroundMode.DARK_BOX -> if (isCompactPreview) 8.dp else 11.dp
        SubtitleBackgroundMode.CINEMA_BAR -> 16.dp
    }
    val containerPaddingV = when (backgroundMode) {
        SubtitleBackgroundMode.NONE -> 1.dp
        SubtitleBackgroundMode.SOFT_PILL -> if (isCompactPreview) 3.dp else 5.dp
        SubtitleBackgroundMode.DARK_BOX -> if (isCompactPreview) 3.dp else 4.dp
        SubtitleBackgroundMode.CINEMA_BAR -> if (isCompactPreview) 4.dp else 6.dp
    }

    val contentColumn: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .then(
                    if (backgroundMode == SubtitleBackgroundMode.CINEMA_BAR) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = containerPaddingH, vertical = containerPaddingV),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompactPreview) 1.dp else 3.dp),
        ) {
            cleanSecondary.forEach { originLine ->
                LayeredSubtitleLineText(
                    text = originLine,
                    color = Color.White.copy(alpha = 0.86f),
                    fontFamily = fontFamily,
                    fontSizeSp = (effectiveSizeSp * 0.78f).coerceAtLeast(10f),
                    lineHeightSp = (lineHeightSp * 0.78f).coerceAtLeast(13f),
                    fontWeight = FontWeight.Normal,
                    edgeStyle = edgeStyle,
                    letterSpacingSp = if (fontStyle == SubtitleFontStyle.POSTER_CONDENSED) 0.5f else 0.15f,
                )
            }
            cleanPrimary.forEach { line ->
                LayeredSubtitleLineText(
                    text = line,
                    color = textColor,
                    fontFamily = fontFamily,
                    fontSizeSp = effectiveSizeSp,
                    lineHeightSp = lineHeightSp,
                    fontWeight = if (fontStyle == SubtitleFontStyle.POSTER_CONDENSED) FontWeight.Bold else FontWeight.SemiBold,
                    edgeStyle = edgeStyle,
                    letterSpacingSp = if (fontStyle == SubtitleFontStyle.POSTER_CONDENSED) 0.8f else 0f,
                )
            }
        }
    }

    if (backgroundMode == SubtitleBackgroundMode.NONE) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            contentColumn()
        }
    } else {
        Surface(
            modifier = modifier.then(
                if (backgroundMode == SubtitleBackgroundMode.CINEMA_BAR) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier
                },
            ),
            shape = containerShape,
            color = Color.Black.copy(alpha = effectiveAlpha),
            border = if (backgroundMode == SubtitleBackgroundMode.SOFT_PILL) {
                BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f))
            } else {
                null
            },
        ) {
            contentColumn()
        }
    }
}

@Composable
fun LayeredSubtitleLineText(
    text: String,
    color: Color,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    lineHeightSp: Float,
    fontWeight: FontWeight,
    edgeStyle: SubtitleEdgeStyle,
    letterSpacingSp: Float = 0f,
) {
    val dropShadow = when (edgeStyle) {
        SubtitleEdgeStyle.SHADOW_SOFT -> Shadow(
            color = Color.Black.copy(alpha = 0.94f),
            offset = Offset(1.5f, 2.5f),
            blurRadius = 6f,
        )
        SubtitleEdgeStyle.OUTLINE_THIN -> Shadow(
            color = Color.Black.copy(alpha = 0.75f),
            offset = Offset(0.5f, 1.5f),
            blurRadius = 3f,
        )
        SubtitleEdgeStyle.OUTLINE_BOLD -> Shadow(
            color = Color.Black.copy(alpha = 0.85f),
            offset = Offset(1f, 2f),
            blurRadius = 4f,
        )
        SubtitleEdgeStyle.CLEAN_NONE -> null
    }

    val strokeWidthPx = when (edgeStyle) {
        SubtitleEdgeStyle.OUTLINE_THIN -> (fontSizeSp * 0.22f).coerceIn(3f, 6f)
        SubtitleEdgeStyle.OUTLINE_BOLD -> (fontSizeSp * 0.38f).coerceIn(5.5f, 10f)
        else -> 0f
    }

    Box(contentAlignment = Alignment.Center) {
        if (strokeWidthPx > 0f) {
            Text(
                text = text,
                textAlign = TextAlign.Center,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = fontSizeSp.sp,
                    lineHeight = lineHeightSp.sp,
                    fontWeight = fontWeight,
                    letterSpacing = letterSpacingSp.sp,
                    color = Color(0xFF050507),
                    drawStyle = Stroke(
                        width = strokeWidthPx,
                        join = StrokeJoin.Round,
                    ),
                ),
            )
        }
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontFamily = fontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp.sp,
                fontWeight = fontWeight,
                letterSpacing = letterSpacingSp.sp,
                color = color,
                shadow = dropShadow,
            ),
        )
    }
}

fun UserPlayerSettings.hasCustomSubtitleStyle(): Boolean =
    subtitleStylePreset == com.example.core.model.SubtitleStylePreset.CUSTOM
