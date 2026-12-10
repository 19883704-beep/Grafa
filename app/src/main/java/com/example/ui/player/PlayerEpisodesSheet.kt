package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.model.EpisodeCarouselState
import com.example.core.model.VideoChapter
import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NetflixRed
import java.io.File

private val CarouselCardBg = Color(0xFF1A1A1A)
private val CarouselSubtleBorder = Color(0x1CFFFFFF)

@Composable
fun EpisodeCarouselSheetContent(
    carouselState: EpisodeCarouselState,
    chapters: List<VideoChapter> = emptyList(),
    currentPositionMs: Long = 0L,
    accentColor: Color = NetflixRed,
    onSelectSeason: (Int?) -> Unit,
    onSelectEpisode: (VideoItem) -> Unit,
    onSelectChapter: (VideoChapter) -> Unit = {},
) {
    val visibleEpisodes = carouselState.visibleEpisodes
    val listState = rememberLazyListState()
    val chapterListState = rememberLazyListState()

    val episodeUris = remember(visibleEpisodes) { visibleEpisodes.map { it.uri } }
    var lastAutoScrolledEpisodeKey by remember {
        mutableStateOf<Triple<String, Int?, List<String>>?>(null)
    }
    LaunchedEffect(carouselState.currentVideoUri, carouselState.selectedSeason, episodeUris) {
        val key = Triple(carouselState.currentVideoUri, carouselState.selectedSeason, episodeUris)
        if (lastAutoScrolledEpisodeKey == key) return@LaunchedEffect
        val activeIndex = episodeUris.indexOf(carouselState.currentVideoUri)
        if (activeIndex >= 0) {
            listState.scrollToItem(activeIndex)
        } else if (episodeUris.isNotEmpty() && lastAutoScrolledEpisodeKey?.second != carouselState.selectedSeason) {
            listState.scrollToItem(0)
        }
        lastAutoScrolledEpisodeKey = key
    }

    val chapterKeys = remember(chapters) { chapters.map { it.startTimeMs to it.title } }
    var lastAutoScrolledChapterKey by remember {
        mutableStateOf<Pair<String, List<Pair<Long, String>>>?>(null)
    }
    val latestPositionMs by rememberUpdatedState(currentPositionMs)
    LaunchedEffect(carouselState.currentVideoUri, chapterKeys) {
        val key = carouselState.currentVideoUri to chapterKeys
        if (lastAutoScrolledChapterKey == key) return@LaunchedEffect
        val activeChapterIdx = chapters.indexOfLast { latestPositionMs >= it.startTimeMs }
        if (activeChapterIdx >= 0) {
            chapterListState.scrollToItem(activeChapterIdx)
        }
        lastAutoScrolledChapterKey = key
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 0.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (chapters.isNotEmpty()) {
            LazyRow(
                state = chapterListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("embedded_chapters_row"),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    items = chapters,
                    key = { idx, ch -> "ch_${idx}_${ch.startTimeMs}" },
                ) { index, chapter ->
                    val nextStart = chapters.getOrNull(index + 1)?.startTimeMs ?: Long.MAX_VALUE
                    val isActiveChapter = currentPositionMs >= chapter.startTimeMs &&
                        currentPositionMs < (chapter.endTimeMs ?: nextStart)
                    EmbeddedChapterCard(
                        chapter = chapter,
                        index = index,
                        isCurrent = isActiveChapter,
                        accentColor = accentColor,
                        onClick = { onSelectChapter(chapter) },
                    )
                }
            }
        }

        if (visibleEpisodes.isEmpty() && chapters.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                shape = RoundedCornerShape(10.dp),
                color = CarouselCardBg,
                border = BorderStroke(1.dp, CarouselSubtleBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = InkSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "No hay capítulos vinculados ni marcas de tiempo incrustadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
        } else if (visibleEpisodes.isNotEmpty()) {
            LazyRow(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("episodes_carousel_row"),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    items = visibleEpisodes,
                    key = { _, item -> item.uri },
                ) { index, episode ->
                    val isCurrent = episode.uri == carouselState.currentVideoUri
                    NetflixEpisodeCarouselCard(
                        episode = episode,
                        index = index,
                        seriesTitle = carouselState.seriesTitle,
                        isCurrent = isCurrent,
                        accentColor = accentColor,
                        onClick = { onSelectEpisode(episode) },
                    )
                }
            }
        }

        // Optional Season Selector Pills placed below the cards so the container top stays flush with the cards
        if (carouselState.seasons.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SeasonChip(
                    label = "Todos",
                    selected = carouselState.selectedSeason == null,
                    accentColor = accentColor,
                    onClick = { onSelectSeason(null) },
                )
                carouselState.seasons.forEach { season ->
                    SeasonChip(
                        label = "Temporada $season",
                        selected = carouselState.selectedSeason == season,
                        accentColor = accentColor,
                        onClick = { onSelectSeason(season) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmbeddedChapterCard(
    chapter: VideoChapter,
    index: Int,
    isCurrent: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(196.dp)
            .sizeIn(minHeight = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("embedded_chapter_card_$index"),
        shape = RoundedCornerShape(10.dp),
        color = if (isCurrent) {
            Color(
                red = 0.11f + accentColor.red * 0.14f,
                green = 0.11f + accentColor.green * 0.14f,
                blue = 0.11f + accentColor.blue * 0.14f,
                alpha = 1f,
            )
        } else {
            CarouselCardBg
        },
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) accentColor else CarouselSubtleBorder,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = if (isCurrent) accentColor else Color.Black.copy(alpha = 0.68f),
                ) {
                    Text(
                        text = FormatUtils.formatDuration(chapter.startTimeMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "#${chapter.index}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = InkSecondary,
                )
            }
            Text(
                text = chapter.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.90f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NetflixEpisodeCarouselCard(
    episode: VideoItem,
    index: Int,
    seriesTitle: String,
    isCurrent: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val (epTag, episodeLabel) = remember(
        episode.uri,
        episode.title,
        episode.fileName,
        episode.folderName,
        episode.seasonNumber,
        episode.episodeNumber,
        seriesTitle,
        index,
    ) {
        val fileHint = FormatUtils.extractEpisodeHint(episode.fileName, episode.folderName)
        val titleHint = FormatUtils.extractEpisodeHint(episode.title, episode.folderName)
        val effectiveSeason = episode.seasonNumber ?: fileHint.seasonNumber ?: titleHint.seasonNumber
        val effectiveEpisode = episode.episodeNumber ?: fileHint.episodeNumber ?: titleHint.episodeNumber ?: (index + 1)
        val tag = buildString {
            effectiveSeason?.let { append("T$it · ") }
            append("E$effectiveEpisode")
        }
        val cleanLabel = resolveCardEpisodeLabel(
            rawTitle = episode.title,
            fileName = episode.fileName,
            seriesTitle = seriesTitle,
            episodeNumber = effectiveEpisode,
        )
        tag to cleanLabel
    }
    val model: File? = remember(episode.thumbnailPath) {
        episode.thumbnailPath
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
    }

    Surface(
        modifier = Modifier
            .width(228.dp)
            .sizeIn(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("episode_carousel_card_$index"),
        shape = RoundedCornerShape(10.dp),
        color = if (isCurrent) {
            Color(
                red = 0.11f + accentColor.red * 0.13f,
                green = 0.11f + accentColor.green * 0.13f,
                blue = 0.11f + accentColor.blue * 0.13f,
                alpha = 1f,
            )
        } else {
            CarouselCardBg
        },
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) accentColor else CarouselSubtleBorder,
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF0E0E0E)),
            ) {
                if (model != null) {
                    AsyncImage(
                        model = model,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.20f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.55f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.82f),
                            ),
                        ),
                )

                // Episode tag top-left
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = if (isCurrent) accentColor else Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = epTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }

                // Active / Play center badge
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCurrent) accentColor.copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.54f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = if (isCurrent) "Reproduciendo" else "Reproducir capítulo",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Duration bottom-right
                if (episode.durationMs > 0L) {
                    Text(
                        text = FormatUtils.formatDuration(episode.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                    )
                }

                // Watch progress bar at bottom edge of thumbnail
                if (episode.progressFraction > 0.02f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.22f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(episode.progressFraction)
                                .height(3.dp)
                                .background(accentColor),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = episodeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun SeasonChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (selected) accentColor.copy(alpha = 0.22f) else CarouselCardBg,
            border = BorderStroke(1.dp, if (selected) accentColor else CarouselSubtleBorder),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) Color.White else InkSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

private fun resolveCardEpisodeLabel(
    rawTitle: String,
    fileName: String,
    seriesTitle: String,
    episodeNumber: Int,
): String {
    val trimmed = rawTitle.trim()
    if (trimmed.isBlank()) return "Capítulo $episodeNumber"

    var remainder = trimmed
    val cleanSeries = seriesTitle.trim()
    if (cleanSeries.isNotBlank() && remainder.startsWith(cleanSeries, ignoreCase = true)) {
        remainder = remainder.substring(cleanSeries.length)
            .trimStart(' ', '-', '–', '—', ':', '·', '.')
    }

    remainder = remainder
        .replace(Regex("""(?i)^(?:s\d{1,2}\s*[._\- ]?[ex]\s*\d{1,3}|t\d{1,2}\s*[·.\-_ ]?\s*e\d{1,3}|\d{1,2}x\d{1,3}|e\d{1,3}|(?:cap(?:[íi]tulo)?\.?|ep(?:isodio)?\.?|episode)\s*#?\d{1,4})\b"""), "")
        .trimStart(' ', '-', '–', '—', ':', '·', '.')
        .trim()

    if (remainder.isBlank() ||
        remainder.all { it.isDigit() } ||
        FormatUtils.isGenericEpisodeTitle(remainder)
    ) {
        return "Capítulo $episodeNumber"
    }

    if (remainder.equals(trimmed, ignoreCase = true) && FormatUtils.isGenericEpisodeTitle(trimmed, fileName)) {
        return "Capítulo $episodeNumber"
    }

    return remainder
}
