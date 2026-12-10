package com.example.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.CatalogTitle
import com.example.core.model.CinephilePassportCalculator
import com.example.core.model.MotionProfile
import com.example.core.model.WatchStatistics
import com.example.core.util.FormatUtils
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.theme.AbyssalObsidian
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElectricVioletLight
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent
import com.example.ui.theme.GrafenoTransitions
import java.util.Locale

@Composable
internal fun CineOracleDialog(
    candidates: List<CatalogTitle>,
    winner: CatalogTitle,
    spinId: Long,
    onPlay: (String) -> Unit,
    onRespin: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler { onDismiss() }

    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val accent = visualConfig.accentColor

    val wheel = remember(candidates, winner) {
        val base = candidates.ifEmpty { listOf(winner) }
        if (base.size == 1) listOf(winner, winner, winner) else base
    }
    var highlightedIndex by remember(spinId) { mutableIntStateOf(0) }
    var spinComplete by remember(spinId) { mutableIntStateOf(0) }
    val spinProgress = remember(spinId) { Animatable(0f) }

    LaunchedEffect(spinId, visualConfig.reduceMotion, visualConfig.motionProfile) {
        val winnerIdx = wheel.indexOfFirst { it.groupKey == winner.groupKey }.coerceAtLeast(0)
        if (visualConfig.reduceMotion || visualConfig.motionProfile == MotionProfile.INSTANT) {
            highlightedIndex = winnerIdx
            spinComplete = 1
            return@LaunchedEffect
        }
        val targetStep = (wheel.size * 2 + winnerIdx).toFloat()
        spinProgress.snapTo(0f)
        var lastSlot = -1
        spinProgress.animateTo(
            targetValue = targetStep,
            animationSpec = GrafenoTransitions.floatSpec(
                config = visualConfig,
                baseMs = 950,
                dampingRatio = 0.84f,
                stiffness = 190f,
            ),
        ) {
            val slot = value.toInt().coerceAtLeast(0) % wheel.size
            if (slot != lastSlot) {
                lastSlot = slot
                highlightedIndex = slot
                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
            }
        }
        highlightedIndex = winnerIdx
        spinComplete = 1
        hapticEngine?.perform(GrafenoHapticEvent.PRIMARY_ACTION, visualConfig)
    }

    val displayTitle = if (spinComplete == 1) winner else wheel[highlightedIndex.coerceIn(wheel.indices)]
    val primaryVideo = remember(displayTitle) { displayTitle.primaryPlayableVideo }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalObsidian.copy(alpha = 0.72f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        FrostedGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("cine_oracle_dialog"),
            shape = RoundedCornerShape(visualConfig.windowCornerRadiusDp.dp),
            containerAlpha = if (visualConfig.isLight) 0.94f else 0.88f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            GrafenoEnhancedIcon(
                                imageVector = Icons.Rounded.Casino,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "CINE-ORÁCULO",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.9.sp,
                                ),
                                color = accent,
                            )
                            Text(
                                text = if (spinComplete == 1) "Selección del destino lista" else "Consultando la bobina…",
                                style = MaterialTheme.typography.labelSmall,
                                color = visualConfig.inkSecondary,
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("oracle_close_button"),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar Cine-Oráculo",
                            tint = visualConfig.inkSecondary,
                        )
                    }
                }

                // Roulette slot dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    wheel.forEachIndexed { idx, _ ->
                        val active = idx == highlightedIndex
                        Box(
                            modifier = Modifier
                                .size(if (active) 10.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) accent else visualConfig.trackSubtle),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(width = 168.dp, height = 242.dp)
                        .clip(RoundedCornerShape(18.dp)),
                ) {
                    PosterArtwork(
                        thumbnailPath = displayTitle.coverThumbnailPath,
                        posterRemoteUrl = displayTitle.coverPosterRemoteUrl,
                        accentColorArgb = displayTitle.accentColorArgb,
                        contentDescription = displayTitle.displayTitle,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = displayTitle.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = visualConfig.inkPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        add(displayTitle.category.label)
                        displayTitle.releaseYear?.let { add(it.toString()) }
                        add(primaryVideo.resolutionLabel)
                        if (primaryVideo.durationMs > 0L) {
                            add(FormatUtils.formatWatchTimeHuman(primaryVideo.durationMs))
                        }
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onRespin,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("oracle_respin_button"),
                        shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                        border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = visualConfig.inkPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Girar otra", color = visualConfig.inkPrimary, maxLines = 1)
                    }

                    Button(
                        onClick = { onPlay(winner.primaryPlayableVideo.uri) },
                        enabled = spinComplete == 1,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("oracle_play_button"),
                        shape = RoundedCornerShape(visualConfig.buttonCornerRadiusDp.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = visualConfig.onAccentColor,
                        ),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reproducir", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CinephilePassportSheet(
    stats: WatchStatistics,
    catalogTitles: List<CatalogTitle>,
    onDismiss: () -> Unit,
) {
    BackHandler { onDismiss() }

    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val secondary = visualConfig.secondaryAccentColor
    val animeTint = if (visualConfig.isLight) ElectricVioletLight else ElectricViolet
    val metrics = remember(stats, catalogTitles) {
        CinephilePassportCalculator.compute(stats, catalogTitles)
    }

    val radarReveal = remember(metrics) { Animatable(0f) }
    LaunchedEffect(metrics, visualConfig.reduceMotion, visualConfig.motionProfile) {
        if (visualConfig.reduceMotion || visualConfig.motionProfile == MotionProfile.INSTANT) {
            radarReveal.snapTo(1f)
        } else {
            radarReveal.snapTo(0.15f)
            radarReveal.animateTo(
                targetValue = 1f,
                animationSpec = GrafenoTransitions.floatSpec(
                    config = visualConfig,
                    baseMs = 460,
                    dampingRatio = 0.84f,
                    stiffness = 260f,
                ),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalObsidian.copy(alpha = 0.74f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        FrostedGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("cinephile_passport_sheet"),
            shape = RoundedCornerShape(visualConfig.windowCornerRadiusDp.dp),
            containerAlpha = if (visualConfig.isLight) 0.95f else 0.90f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(visualConfig.amberAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            GrafenoEnhancedIcon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = visualConfig.amberAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "PASAPORTE DE CINEASTA",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = visualConfig.amberAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Historial global • ${metrics.archetypeBadge}",
                                style = MaterialTheme.typography.labelSmall,
                                color = visualConfig.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("passport_close_button"),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar Pasaporte",
                            tint = visualConfig.inkSecondary,
                        )
                    }
                }

                Surface(
                    color = accent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = metrics.archetypeTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = visualConfig.inkPrimary,
                            )
                            Text(
                                text = metrics.archetypeSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = visualConfig.inkSecondary,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val slotText = if (metrics.peakSlotSharePercent > 0) {
                                "${metrics.peakSlotLabel} (${metrics.peakSlotSharePercent}%)"
                            } else {
                                metrics.peakSlotLabel
                            }
                            PassportBehaviorChip(
                                label = slotText,
                                accent = visualConfig.amberAccent,
                                modifier = Modifier.weight(1.4f),
                            )
                            PassportBehaviorChip(
                                label = String.format(Locale.US, "%.2fx media", metrics.averageSpeed),
                                accent = accent,
                                modifier = Modifier.weight(0.9f),
                            )
                            PassportBehaviorChip(
                                label = "Racha ${metrics.bestStreakDays}d",
                                accent = visualConfig.emeraldAccent,
                                modifier = Modifier.weight(0.8f),
                            )
                        }
                    }
                }

                // 4-axis Constellation Radar Chart (Top=Cine, Right=Series, Bottom=Constancia, Left=Anime)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(206.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val reveal = radarReveal.value.coerceIn(0f, 1f)
                    PassportConstellationRadar(
                        moviesScore = metrics.moviesScore * reveal,
                        seriesScore = metrics.seriesScore * reveal,
                        consistencyScore = metrics.consistencyScore * reveal,
                        animeScore = metrics.animeScore * reveal,
                        accent = accent,
                        secondary = secondary,
                        gridColor = visualConfig.subtleBorderColor,
                        modifier = Modifier.size(164.dp),
                    )
                    PassportAxisLabel(
                        title = "CINE",
                        percentText = "${metrics.moviesSharePercent}%",
                        color = accent,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                    PassportAxisLabel(
                        title = "SERIES",
                        percentText = "${metrics.seriesSharePercent}%",
                        color = visualConfig.amberAccent,
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                    )
                    PassportAxisLabel(
                        title = "CONSTANCIA",
                        percentText = "${metrics.completionRatePercent}%",
                        color = visualConfig.emeraldAccent,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                    PassportAxisLabel(
                        title = "ANIME",
                        percentText = "${metrics.animeSharePercent}%",
                        color = animeTint,
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PassportMetricCard(
                        label = "Proyección global",
                        value = String.format(Locale.US, "%.1f h", metrics.totalHoursWatched),
                        sub = "${metrics.totalMinutesWatched} min acumulados",
                        accent = secondary,
                        modifier = Modifier.weight(1f),
                    )
                    PassportMetricCard(
                        label = "Completado",
                        value = "${metrics.completionRatePercent}%",
                        sub = "${metrics.completedTitlesCount}/${metrics.totalLibraryTitlesCount} títulos",
                        accent = visualConfig.emeraldAccent,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PassportMetricCard(
                        label = "Metraje 35mm",
                        value = "${metrics.reelMeters35mm} m",
                        sub = "Longitud equivalente",
                        accent = visualConfig.amberAccent,
                        modifier = Modifier.weight(1f),
                    )
                    PassportMetricCard(
                        label = "Tiempo optimizado",
                        value = "${metrics.minutesSavedBySpeed} min",
                        sub = if (metrics.currentStreakDays > 0) {
                            "Racha actual: ${metrics.currentStreakDays}d"
                        } else {
                            "Por velocidad >1.0x"
                        },
                        accent = accent,
                        modifier = Modifier.weight(1f),
                    )
                }

                val topTitle = metrics.topTitleName
                if (!topTitle.isNullOrBlank() && metrics.topTitleMinutes > 0) {
                    Surface(
                        color = visualConfig.subtleSurfaceFill,
                        border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Título más visto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = visualConfig.inkTertiary,
                                )
                                Text(
                                    text = topTitle,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = visualConfig.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${metrics.topTitleMinutes} min",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportBehaviorChip(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    Surface(
        modifier = modifier,
        color = visualConfig.subtleSurfaceFill,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = visualConfig.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun PassportAxisLabel(
    title: String,
    percentText: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
        )
        Text(
            text = percentText,
            style = MaterialTheme.typography.labelSmall,
            color = visualConfig.inkTertiary,
        )
    }
}

@Composable
private fun PassportConstellationRadar(
    moviesScore: Float,
    seriesScore: Float,
    consistencyScore: Float,
    animeScore: Float,
    accent: Color,
    secondary: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val maxR = size.minDimension * 0.42f

        for (ring in 1..4) {
            val r = maxR * (ring / 4f)
            val diamond = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r, cy)
                close()
            }
            drawPath(
                path = diamond,
                color = gridColor.copy(alpha = if (ring == 4) 0.72f else 0.42f),
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        drawLine(gridColor.copy(alpha = 0.45f), Offset(cx, cy - maxR), Offset(cx, cy + maxR), strokeWidth = 1.dp.toPx())
        drawLine(gridColor.copy(alpha = 0.45f), Offset(cx - maxR, cy), Offset(cx + maxR, cy), strokeWidth = 1.dp.toPx())

        val topPt = Offset(cx, cy - maxR * moviesScore)
        val rightPt = Offset(cx + maxR * seriesScore, cy)
        val bottomPt = Offset(cx, cy + maxR * consistencyScore)
        val leftPt = Offset(cx - maxR * animeScore, cy)

        val constellation = Path().apply {
            moveTo(topPt.x, topPt.y)
            lineTo(rightPt.x, rightPt.y)
            lineTo(bottomPt.x, bottomPt.y)
            lineTo(leftPt.x, leftPt.y)
            close()
        }

        drawPath(
            path = constellation,
            brush = Brush.linearGradient(
                colors = listOf(accent.copy(alpha = 0.34f), secondary.copy(alpha = 0.28f)),
                start = topPt,
                end = bottomPt,
            ),
        )
        drawPath(
            path = constellation,
            brush = Brush.linearGradient(
                colors = listOf(accent, secondary),
                start = topPt,
                end = bottomPt,
            ),
            style = Stroke(width = 2.dp.toPx()),
        )

        val dotRadius = 3.5.dp.toPx()
        listOf(topPt, rightPt, bottomPt, leftPt).forEach { pt ->
            drawCircle(color = Color.White, radius = dotRadius + 1.dp.toPx(), center = pt)
            drawCircle(color = accent, radius = dotRadius, center = pt)
        }
    }
}

@Composable
private fun PassportMetricCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    Surface(
        modifier = modifier,
        color = visualConfig.subtleSurfaceFill,
        border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = visualConfig.inkTertiary, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = accent)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = visualConfig.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
