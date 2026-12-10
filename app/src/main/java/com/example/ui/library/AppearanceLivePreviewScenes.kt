package com.example.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.AmbientEffectLevel
import com.example.core.model.CardDensityMode
import com.example.core.model.CardSelectionEffect
import com.example.core.model.CatalogTitle
import com.example.core.model.HeroBannerStyle
import com.example.core.model.LoadingAnimationStyle
import com.example.core.model.TactileFeedbackMode
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.components.GrafenoLoadingIndicator
import com.example.ui.components.grafenoAnamorphicAccentSweep
import com.example.ui.components.grafenoDualChromaticBorder
import com.example.ui.components.grafenoLiquidTouchPulse
import com.example.ui.components.grafenoPrismaticTapRipple
import com.example.ui.components.grafenoSpecularSheen
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEngine
import com.example.ui.theme.GrafenoHapticEvent
import com.example.ui.theme.GrafenoTransitions
import com.example.ui.theme.GrafenoVisualConfig

@Immutable
internal data class CanvasSceneSample(
    val title: String,
    val subtitle: String,
    val badge: String,
    val progress: Float,
    val seedArgb: Long,
    val thumbnailPath: String? = null,
    val posterRemoteUrl: String? = null,
)

internal fun buildCanvasScenes(catalogTitles: List<CatalogTitle>): List<CanvasSceneSample> {
    val fromLibrary = catalogTitles.take(4).map { title ->
        val year = title.releaseYear?.toString() ?: title.category.label
        CanvasSceneSample(
            title = title.displayTitle,
            subtitle = "$year • ${title.episodes.size} ep.",
            badge = title.primaryPlayableVideo.resolutionLabel,
            progress = title.overallProgress.coerceIn(0.22f, 0.90f),
            seedArgb = title.accentColorArgb,
            thumbnailPath = title.coverThumbnailPath,
            posterRemoteUrl = title.coverPosterRemoteUrl,
        )
    }
    if (fromLibrary.size >= 4) return fromLibrary
    val defaults = listOf(
        CanvasSceneSample("Horizonte Nocturno", "Sci-Fi • 2h 14m", "4K", 0.68f, 0xFF38BDF8L),
        CanvasSceneSample("Nebula Zero", "Thriller • HDR10+", "HDR", 0.44f, 0xFFFB7185L),
        CanvasSceneSample("Ecos de Kioto", "Drama • T1 E08", "1080p", 0.82f, 0xFFA855F7L),
        CanvasSceneSample("Órbita Silenciosa", "Animación • Atmos", "4K", 0.56f, 0xFF10B981L),
    )
    return (fromLibrary + defaults).take(4)
}

internal fun performPreviewTactileFeedback(
    visualConfig: GrafenoVisualConfig,
    hapticEngine: GrafenoHapticEngine?,
    haptic: HapticFeedback,
    event: GrafenoHapticEvent = GrafenoHapticEvent.CARD_SELECT,
) {
    val mode = visualConfig.tactileFeedbackMode
    if (mode == TactileFeedbackMode.HAPTIC || mode == TactileFeedbackMode.SYNCED) {
        if (hapticEngine != null) {
            hapticEngine.perform(event, visualConfig)
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}

@Composable
internal fun PreviewTopChromeBar(
    activeTitle: String,
    isTransitionLoading: Boolean,
    onOpenWindow: () -> Unit,
    onSearchTap: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val controlRadius = visualConfig.controlCornerRadiusDp.dp.coerceIn(4.dp, 20.dp)
    val showLoader = visualConfig.loadingAnimationStyle != LoadingAnimationStyle.NONE

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(controlRadius),
            containerAlpha = 0.74f,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(controlRadius))
                        .background(accent)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = activeTitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = visualConfig.onAccentColor,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(7.dp)
                        .clip(RoundedCornerShape(controlRadius))
                        .background(visualConfig.inkTertiary.copy(alpha = 0.30f)),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showLoader) {
                val loaderAlpha by animateFloatAsState(
                    targetValue = if (isTransitionLoading) 1.0f else 0.72f,
                    animationSpec = GrafenoTransitions.floatSpec(visualConfig, baseMs = 180),
                    label = "preview_loader_alpha",
                )
                Box(
                    modifier = Modifier
                        .width(if (visualConfig.loadingAnimationStyle == LoadingAnimationStyle.CIRCULAR) 20.dp else 40.dp)
                        .alpha(loaderAlpha),
                    contentAlignment = Alignment.Center,
                ) {
                    GrafenoLoadingIndicator(
                        color = accent,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            val windowInteraction = remember { MutableInteractionSource() }
            FrostedGlassSurface(
                modifier = Modifier
                    .grafenoLiquidTouchPulse(
                        interactionSource = windowInteraction,
                        accentColor = accent,
                        cornerRadius = controlRadius,
                    )
                    .clip(RoundedCornerShape(controlRadius))
                    .clickable(
                        interactionSource = windowInteraction,
                        indication = LocalIndication.current,
                        onClick = onOpenWindow,
                    )
                    .testTag("appearance_preview_window_button"),
                shape = RoundedCornerShape(controlRadius),
                containerAlpha = 0.78f,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GrafenoEnhancedIcon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = "Abrir ventana de prueba",
                        tint = accent,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = "Ventana",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = visualConfig.inkPrimary,
                        maxLines = 1,
                    )
                }
            }

            val searchInteraction = remember { MutableInteractionSource() }
            FrostedGlassSurface(
                modifier = Modifier
                    .grafenoLiquidTouchPulse(
                        interactionSource = searchInteraction,
                        accentColor = accent,
                        cornerRadius = controlRadius,
                    )
                    .clip(RoundedCornerShape(controlRadius))
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = LocalIndication.current,
                        onClick = onSearchTap,
                    ),
                shape = RoundedCornerShape(controlRadius),
                containerAlpha = 0.74f,
            ) {
                Box(
                    modifier = Modifier.padding(5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = visualConfig.inkSecondary,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PreviewCatalogPage(
    scenes: List<CanvasSceneSample>,
    activeSceneIndex: Int,
    selectedCardIdx: Int,
    columns: Int,
    heroStyle: HeroBannerStyle,
    density: CardDensityMode,
    isTransitionLoading: Boolean,
    onSelectCard: (Int) -> Unit,
    onOpenWindow: () -> Unit,
    onCycleScene: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val secondary = visualConfig.secondaryAccentColor
    val haptic = LocalHapticFeedback.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val scene = scenes[activeSceneIndex % scenes.size]
    val gap: Dp = when (density) {
        CardDensityMode.COMPACT -> 5.dp
        CardDensityMode.BALANCED -> 7.dp
        CardDensityMode.COMFORT -> 10.dp
    }
    val cardCorner = (visualConfig.cardCornerRadiusDp * 0.68f).dp.coerceIn(5.dp, 20.dp)
    val buttonCorner = visualConfig.buttonCornerRadiusDp.dp.coerceIn(4.dp, 20.dp)
    val controlCorner = visualConfig.controlCornerRadiusDp.dp.coerceIn(3.dp, 14.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        PreviewTopChromeBar(
            activeTitle = "Inicio",
            isTransitionLoading = isTransitionLoading,
            onOpenWindow = {
                performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.WINDOW_OPEN)
                onOpenWindow()
            },
            onSearchTap = {
                performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.PAGE_TRANSITION)
                onCycleScene()
            },
        )

        AnimatedVisibility(
            visible = heroStyle != HeroBannerStyle.HIDDEN,
            enter = fadeIn(GrafenoTransitions.floatSpec(visualConfig, 180)) + expandVertically(),
            exit = fadeOut(GrafenoTransitions.floatSpec(visualConfig, 160)) + shrinkVertically(),
        ) {
            val heroHeight by animateDpAsState(
                targetValue = if (heroStyle == HeroBannerStyle.IMMERSIVE) 66.dp else 40.dp,
                animationSpec = GrafenoTransitions.dpSpec(visualConfig, baseMs = 200),
                label = "canvas_hero_height",
            )
            FrostedGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .grafenoDualChromaticBorder(cornerRadius = cardCorner, strokeWidth = 1.2.dp)
                    .grafenoAnamorphicAccentSweep(cornerRadius = cardCorner)
                    .grafenoSpecularSheen(accentColor = accent, cornerRadius = cardCorner),
                shape = RoundedCornerShape(cardCorner),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    PosterArtwork(
                        thumbnailPath = scene.thumbnailPath,
                        posterRemoteUrl = scene.posterRemoteUrl,
                        accentColorArgb = scene.seedArgb,
                        contentDescription = scene.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.32f),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accent.copy(alpha = if (visualConfig.isLight) 0.16f else 0.24f),
                                        secondary.copy(alpha = if (visualConfig.isLight) 0.08f else 0.14f),
                                        Color.Transparent,
                                    ),
                                ),
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                if (visualConfig.showPosterBadges && heroStyle == HeroBannerStyle.IMMERSIVE) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(controlCorner))
                                                .background(accent.copy(alpha = 0.22f))
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = scene.badge,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = accent,
                                                maxLines = 1,
                                            )
                                        }
                                        Text(
                                            text = scene.subtitle,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = visualConfig.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = scene.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = visualConfig.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            val heroPlayInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .grafenoLiquidTouchPulse(
                                        interactionSource = heroPlayInteraction,
                                        accentColor = accent,
                                        cornerRadius = buttonCorner,
                                    )
                                    .grafenoPrismaticTapRipple(cornerRadius = buttonCorner)
                                    .clip(RoundedCornerShape(buttonCorner))
                                    .background(accent)
                                    .clickable(
                                        interactionSource = heroPlayInteraction,
                                        indication = LocalIndication.current,
                                    ) {
                                        performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.WINDOW_OPEN)
                                        onOpenWindow()
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                            ) {
                                GrafenoEnhancedIcon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Probar ventana",
                                    tint = visualConfig.onAccentColor,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive poster cards row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            repeat(columns) { idx ->
                val blockScene = scenes[(activeSceneIndex + idx) % scenes.size]
                val blockAccent = when (idx) {
                    0 -> accent
                    1 -> secondary
                    else -> Color(blockScene.seedArgb)
                }
                val isBlockSelected = idx == (selectedCardIdx % columns)

                PreviewPosterCard(
                    scene = blockScene,
                    cardAccent = blockAccent,
                    isSelected = isBlockSelected,
                    cardCorner = cardCorner,
                    controlCorner = controlCorner,
                    onClick = {
                        performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.CARD_SELECT)
                        onSelectCard(idx)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun PreviewPosterCard(
    scene: CanvasSceneSample,
    cardAccent: Color,
    isSelected: Boolean,
    cardCorner: Dp,
    controlCorner: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val interactionSource = remember { MutableInteractionSource() }
    val indication = if (visualConfig.tactileFeedbackMode == TactileFeedbackMode.VISUAL) {
        ripple(color = cardAccent)
    } else {
        null
    }

    val previewScale by animateFloatAsState(
        targetValue = if (isSelected && visualConfig.cardSelectionEffect == CardSelectionEffect.SCALE) 1.05f else 1.0f,
        animationSpec = GrafenoTransitions.floatSpec(visualConfig, baseMs = 200),
        label = "preview_card_scale",
    )

    val showSelectedHalo = isSelected &&
        (visualConfig.ambientGlowIntensity > 0.02f || visualConfig.haloOnlyOnSelected) &&
        (visualConfig.ambientEffectLevel != AmbientEffectLevel.OFF || visualConfig.haloOnlyOnSelected)

    val haloAlpha = if (showSelectedHalo) {
        (0.38f * visualConfig.ambientGlowIntensity.coerceAtLeast(0.45f)).coerceIn(0.14f, 0.58f)
    } else {
        0f
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = previewScale
                scaleY = previewScale
            }
            .drawBehind {
                if (haloAlpha > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                cardAccent.copy(alpha = haloAlpha),
                                visualConfig.secondaryAccentColor.copy(alpha = haloAlpha * 0.45f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = size.maxDimension * 0.85f,
                        ),
                        radius = size.maxDimension * 0.85f,
                        center = center,
                    )
                }
            },
    ) {
        FrostedGlassSurface(
            modifier = Modifier
                .fillMaxSize()
                .grafenoLiquidTouchPulse(
                    interactionSource = interactionSource,
                    accentColor = cardAccent,
                    cornerRadius = cardCorner,
                )
                .grafenoPrismaticTapRipple(cornerRadius = cardCorner)
                .then(
                    if (isSelected) {
                        Modifier
                            .grafenoDualChromaticBorder(cornerRadius = cardCorner, strokeWidth = 1.3.dp)
                            .grafenoAnamorphicAccentSweep(cornerRadius = cardCorner)
                    } else {
                        Modifier
                    },
                )
                .clip(RoundedCornerShape(cardCorner))
                .clickable(
                    interactionSource = interactionSource,
                    indication = indication,
                    onClick = onClick,
                ),
            shape = RoundedCornerShape(cardCorner),
            isSelected = isSelected,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                PosterArtwork(
                    thumbnailPath = scene.thumbnailPath,
                    posterRemoteUrl = scene.posterRemoteUrl,
                    accentColorArgb = scene.seedArgb,
                    contentDescription = scene.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (visualConfig.glassCardOpacity >= 0.99f) 0.14f else 0.36f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    cardAccent.copy(alpha = if (visualConfig.isLight) 0.12f else 0.22f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (visualConfig.isLight) 0.06f else 0.36f),
                                ),
                            ),
                        )
                        .padding(6.dp),
                ) {
                    if (visualConfig.showPosterBadges) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .clip(RoundedCornerShape(controlCorner))
                                .background(
                                    if (visualConfig.isLight) {
                                        cardAccent.copy(alpha = 0.18f)
                                    } else {
                                        Color.Black.copy(alpha = 0.52f)
                                    },
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = scene.badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (visualConfig.isLight) cardAccent else Color.White,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = scene.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = visualConfig.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (visualConfig.showPosterProgressBars) {
                            val barBrush = if (visualConfig.enableDualPalette) {
                                Brush.horizontalGradient(listOf(cardAccent, visualConfig.secondaryAccentColor))
                            } else {
                                Brush.horizontalGradient(listOf(cardAccent, cardAccent))
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(visualConfig.trackSubtle),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(scene.progress)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(barBrush),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PreviewDetailPage(
    scene: CanvasSceneSample,
    isTransitionLoading: Boolean,
    onOpenWindow: () -> Unit,
    onCycleScene: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val secondary = visualConfig.secondaryAccentColor
    val haptic = LocalHapticFeedback.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val cardCorner = (visualConfig.cardCornerRadiusDp * 0.72f).dp.coerceIn(6.dp, 22.dp)
    val buttonCorner = visualConfig.buttonCornerRadiusDp.dp.coerceIn(4.dp, 20.dp)
    val controlCorner = visualConfig.controlCornerRadiusDp.dp.coerceIn(3.dp, 14.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PreviewTopChromeBar(
            activeTitle = "Detalle",
            isTransitionLoading = isTransitionLoading,
            onOpenWindow = {
                performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.WINDOW_OPEN)
                onOpenWindow()
            },
            onSearchTap = {
                performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.PAGE_TRANSITION)
                onCycleScene()
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Left featured poster card
            FrostedGlassSurface(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .grafenoDualChromaticBorder(cornerRadius = cardCorner, strokeWidth = 1.3.dp)
                    .grafenoAnamorphicAccentSweep(cornerRadius = cardCorner)
                    .grafenoSpecularSheen(accentColor = accent, cornerRadius = cardCorner),
                shape = RoundedCornerShape(cardCorner),
                isSelected = true,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    PosterArtwork(
                        thumbnailPath = scene.thumbnailPath,
                        posterRemoteUrl = scene.posterRemoteUrl,
                        accentColorArgb = scene.seedArgb,
                        contentDescription = scene.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.45f),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        accent.copy(alpha = 0.20f),
                                        Color.Black.copy(alpha = if (visualConfig.isLight) 0.08f else 0.44f),
                                    ),
                                ),
                            )
                            .padding(8.dp),
                    ) {
                        if (visualConfig.showPosterBadges) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .clip(RoundedCornerShape(controlCorner))
                                    .background(accent)
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = scene.badge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = visualConfig.onAccentColor,
                                )
                            }
                        }
                        if (visualConfig.showPosterProgressBars) {
                            val barBrush = if (visualConfig.enableDualPalette) {
                                Brush.horizontalGradient(listOf(accent, secondary))
                            } else {
                                Brush.horizontalGradient(listOf(accent, accent))
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .height(3.5.dp)
                                    .clip(CircleShape)
                                    .background(visualConfig.trackSubtle),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(scene.progress)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(barBrush),
                                )
                            }
                        }
                    }
                }
            }

            // Right typography & controls showcase
            FrostedGlassSurface(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(cardCorner),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = scene.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = visualConfig.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = scene.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = visualConfig.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val materialReadout = when {
                            visualConfig.isLiquidGlassActive -> "Cristal Líquido ${(visualConfig.liquidGlassIntensity * 100).toInt()}% • Blur ${visualConfig.glassBlurDp}dp"
                            visualConfig.isCeramicMatteActive -> "Cerámica Mate ${(visualConfig.matteIntensity * 100).toInt()}% • Sombra ${(visualConfig.glassShadowIntensity * 100).toInt()}%"
                            else -> "Cristal ${(visualConfig.glassCardOpacity * 100).toInt()}% • Blur ${visualConfig.glassBlurDp}dp"
                        }
                        Text(
                            text = materialReadout,
                            style = MaterialTheme.typography.labelSmall,
                            color = secondary,
                            maxLines = 1,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val nextInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .grafenoLiquidTouchPulse(
                                    interactionSource = nextInteraction,
                                    accentColor = accent,
                                    cornerRadius = buttonCorner,
                                )
                                .grafenoPrismaticTapRipple(cornerRadius = buttonCorner)
                                .clip(RoundedCornerShape(buttonCorner))
                                .background(accent)
                                .clickable(
                                    interactionSource = nextInteraction,
                                    indication = LocalIndication.current,
                                ) {
                                    performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.PRIMARY_ACTION)
                                    onCycleScene()
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Siguiente",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = visualConfig.onAccentColor,
                                maxLines = 1,
                            )
                        }
                        val tuneInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .grafenoLiquidTouchPulse(
                                    interactionSource = tuneInteraction,
                                    accentColor = accent,
                                    cornerRadius = buttonCorner,
                                )
                                .grafenoPrismaticTapRipple(cornerRadius = buttonCorner)
                                .clip(RoundedCornerShape(buttonCorner))
                                .background(visualConfig.subtleSurfaceFill)
                                .clickable(
                                    interactionSource = tuneInteraction,
                                    indication = LocalIndication.current,
                                ) {
                                    performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.WINDOW_OPEN)
                                    onOpenWindow()
                                }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            GrafenoEnhancedIcon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Abrir ventana",
                                tint = accent,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PreviewStatsPage(
    isTransitionLoading: Boolean,
    onOpenWindow: () -> Unit,
    onCycleScene: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val secondary = visualConfig.secondaryAccentColor
    val haptic = LocalHapticFeedback.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val cardCorner = (visualConfig.cardCornerRadiusDp * 0.72f).dp.coerceIn(6.dp, 22.dp)
    val buttonCorner = visualConfig.buttonCornerRadiusDp.dp.coerceIn(4.dp, 20.dp)
    val controlCorner = visualConfig.controlCornerRadiusDp.dp.coerceIn(3.dp, 14.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PreviewTopChromeBar(
            activeTitle = "Resumen",
            isTransitionLoading = isTransitionLoading,
            onOpenWindow = {
                performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.WINDOW_OPEN)
                onOpenWindow()
            },
            onSearchTap = {
                performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.PAGE_TRANSITION)
                onCycleScene()
            },
        )

        FrostedGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(cardCorner),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Actividad de cine",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = visualConfig.inkPrimary,
                        )
                        Text(
                            text = "Curva ${visualConfig.animationCurve.label} • ${visualConfig.animationSpeedPreset.durationMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = visualConfig.inkSecondary,
                        )
                    }
                    val statsWindowInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .grafenoLiquidTouchPulse(
                                interactionSource = statsWindowInteraction,
                                accentColor = accent,
                                cornerRadius = buttonCorner,
                            )
                            .grafenoPrismaticTapRipple(cornerRadius = buttonCorner)
                            .clip(RoundedCornerShape(buttonCorner))
                            .background(accent.copy(alpha = 0.16f))
                            .clickable(
                                interactionSource = statsWindowInteraction,
                                indication = LocalIndication.current,
                            ) {
                                performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.WINDOW_OPEN)
                                onOpenWindow()
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Ver ventana",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent,
                        )
                    }
                }

                // Dual-accent graphic bar chart
                val barHeights = remember { listOf(0.45f, 0.72f, 0.58f, 0.92f, 0.64f, 0.84f, 0.52f) }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                ) {
                    val slotW = size.width / barHeights.size
                    val barW = (slotW * 0.48f).coerceAtLeast(8.dp.toPx())
                    barHeights.forEachIndexed { idx, frac ->
                        val x = idx * slotW + (slotW - barW) * 0.5f
                        val h = size.height * frac
                        val color = if (idx % 2 == 0) accent else secondary
                        drawRoundRect(
                            color = color.copy(alpha = 0.88f),
                            topLeft = Offset(x, size.height - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(controlCorner.toPx(), controlCorner.toPx()),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "Borde" to "${String.format(java.util.Locale.US, "%.1f", visualConfig.glassBorderWidthDp)}dp",
                        "Halo" to "${(visualConfig.ambientGlowIntensity * 100).toInt()}%",
                        "Sombra" to "${(visualConfig.glassShadowIntensity * 100).toInt()}%",
                    ).forEach { (k, v) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(controlCorner))
                                .background(visualConfig.subtleSurfaceFill)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "$k $v",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = visualConfig.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
