package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.AudioChannelMixMode
import com.example.core.model.AudioTrackInfo
import com.example.core.model.OfflineSubtitleLanguage
import com.example.core.model.SubtitleBackgroundMode
import com.example.core.model.SubtitleColorPreset
import com.example.core.model.SubtitleEdgeStyle
import com.example.core.model.SubtitleFontStyle
import com.example.core.model.SubtitleStylePreset
import com.example.core.model.SubtitleTrackInfo
import com.example.core.model.SubtitleVerticalPosition
import com.example.core.model.UserPlayerSettings
import com.example.sandbox.player.PlayerEngineState
import com.example.sandbox.subtitles.OfflineLiveSubtitleSandbox
import com.example.sandbox.subtitles.OfflineSubtitleState
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NetflixRed

@Composable
fun AudioAndSubtitlesSheetContent(
    audioTracks: List<AudioTrackInfo>,
    subtitleTracks: List<SubtitleTrackInfo>,
    subtitlesEnabled: Boolean,
    engineState: PlayerEngineState,
    offlineSubtitleState: OfflineSubtitleState,
    settings: UserPlayerSettings,
    accentColor: Color = NetflixRed,
    onSelectAudioTrack: (Int, Int) -> Unit,
    onSelectSubtitleTrack: (Int, Int) -> Unit,
    onDisableSubtitles: () -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onApplySubtitlePreset: (SubtitleStylePreset) -> Unit,
    onSelectSubtitleColor: (SubtitleColorPreset) -> Unit,
    onSelectSubtitleFont: (SubtitleFontStyle) -> Unit,
    onSelectSubtitleBackgroundMode: (SubtitleBackgroundMode) -> Unit,
    onSelectSubtitleEdgeStyle: (SubtitleEdgeStyle) -> Unit,
    onSelectSubtitleVerticalPosition: (SubtitleVerticalPosition) -> Unit,
    onSelectSubtitleBottomMarginDp: (Int) -> Unit,
    onChangeScale: (Float) -> Unit,
    onChangeBackdrop: (Float) -> Unit,
    onToggleSubtitleDualLine: (Boolean) -> Unit,
    onSelectAudioMixMode: (AudioChannelMixMode) -> Unit,
    onToggleDialogueBoost: (Boolean) -> Unit,
    onToggleNightModeDrc: (Boolean) -> Unit,
    onToggleOfflineSubtitles: (Boolean) -> Unit,
    onSelectOfflineLanguages: (OfflineSubtitleLanguage, OfflineSubtitleLanguage) -> Unit,
    onPrepareOfflinePacks: () -> Unit,
    onClose: () -> Unit,
) {
    var selectedTab by remember {
        mutableIntStateOf(
            when {
                offlineSubtitleState.isEnabled -> 2
                subtitlesEnabled -> 1
                else -> 0
            },
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        val hasBoundedHeight = constraints.hasBoundedHeight
        val isLandscapeColumns = maxWidth >= 560.dp
        val showInlineTitle = maxWidth >= 700.dp

        Column(
            modifier = if (hasBoundedHeight) Modifier.fillMaxWidth().fillMaxHeight() else Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isLandscapeColumns) 4.dp else 6.dp),
        ) {
            if (isLandscapeColumns) {
                // Single unified 44dp top bar for Landscape phones: Title + Segmented Tabs + SRT + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showInlineTitle) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 3.dp, height = 13.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accentColor),
                            )
                            Text(
                                text = "Audio y subtítulos",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                ),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }

                    AudioSubtitlesSegmentedTabs(
                        selectedTab = selectedTab,
                        audioCount = audioTracks.size,
                        subtitleCount = subtitleTracks.size,
                        offlineEnabled = offlineSubtitleState.isEnabled,
                        accentColor = accentColor,
                        onSelectTab = { selectedTab = it },
                        modifier = Modifier.weight(1f),
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        LoadExternalSubtitleButton(
                            accentColor = accentColor,
                            onClick = onLoadExternalSubtitle,
                        )
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // 2-Column Compact Landscape Body fitting inside half-screen height
                Row(
                    modifier = if (hasBoundedHeight) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 172.dp)
                    },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (selectedTab) {
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .weight(0.43f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                AudioTrackList(
                                    audioTracks = audioTracks,
                                    accentColor = accentColor,
                                    onSelectAudioTrack = onSelectAudioTrack,
                                    onClose = onClose,
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(0.57f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AudioMixerPanel(
                                    engineState = engineState,
                                    accentColor = accentColor,
                                    onSelectMixMode = onSelectAudioMixMode,
                                    onToggleDialogueBoost = onToggleDialogueBoost,
                                    onToggleNightModeDrc = onToggleNightModeDrc,
                                )
                            }
                        }

                        1 -> {
                            Column(
                                modifier = Modifier
                                    .weight(0.36f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                SubtitleTrackList(
                                    subtitleTracks = subtitleTracks,
                                    subtitlesEnabled = subtitlesEnabled,
                                    accentColor = accentColor,
                                    onSelectSubtitleTrack = onSelectSubtitleTrack,
                                    onDisableSubtitles = onDisableSubtitles,
                                    onClose = onClose,
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(0.64f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                SubtitleStyleDesignerPanel(
                                    settings = settings,
                                    accentColor = accentColor,
                                    isCompactLandscape = true,
                                    onApplyPreset = onApplySubtitlePreset,
                                    onSelectColor = onSelectSubtitleColor,
                                    onSelectFont = onSelectSubtitleFont,
                                    onSelectBackgroundMode = onSelectSubtitleBackgroundMode,
                                    onSelectEdgeStyle = onSelectSubtitleEdgeStyle,
                                    onSelectVerticalPosition = onSelectSubtitleVerticalPosition,
                                    onSelectBottomMarginDp = onSelectSubtitleBottomMarginDp,
                                    onChangeScale = onChangeScale,
                                    onChangeBackdrop = onChangeBackdrop,
                                    onToggleDualLine = onToggleSubtitleDualLine,
                                )
                            }
                        }

                        2 -> {
                            Column(
                                modifier = Modifier
                                    .weight(0.45f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OfflineMasterToggleCard(
                                    state = offlineSubtitleState,
                                    accentColor = accentColor,
                                    onToggleEnabled = onToggleOfflineSubtitles,
                                )
                                DualLineModeBannerCard(
                                    enabled = settings.subtitleDualLineMode,
                                    accentColor = accentColor,
                                    onToggle = onToggleSubtitleDualLine,
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(0.55f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OfflineLanguageSelectorCard(
                                    state = offlineSubtitleState,
                                    accentColor = accentColor,
                                    onSelectLanguages = onSelectOfflineLanguages,
                                    onPreparePacks = onPrepareOfflinePacks,
                                )
                            }
                        }
                    }
                }
            } else {
                // Portrait Phone Layout: Full-width compact dock
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 3.dp, height = 13.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accentColor),
                        )
                        Text(
                            text = "Audio y subtítulos",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        LoadExternalSubtitleButton(
                            accentColor = accentColor,
                            onClick = onLoadExternalSubtitle,
                        )
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                AudioSubtitlesSegmentedTabs(
                    selectedTab = selectedTab,
                    audioCount = audioTracks.size,
                    subtitleCount = subtitleTracks.size,
                    offlineEnabled = offlineSubtitleState.isEnabled,
                    accentColor = accentColor,
                    onSelectTab = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 244.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when (selectedTab) {
                        0 -> {
                            AudioTrackList(
                                audioTracks = audioTracks,
                                accentColor = accentColor,
                                onSelectAudioTrack = onSelectAudioTrack,
                                onClose = onClose,
                            )
                            AudioMixerPanel(
                                engineState = engineState,
                                accentColor = accentColor,
                                onSelectMixMode = onSelectAudioMixMode,
                                onToggleDialogueBoost = onToggleDialogueBoost,
                                onToggleNightModeDrc = onToggleNightModeDrc,
                            )
                        }

                        1 -> {
                            // Horizontal compact track chips on portrait so style designer stays visible immediately
                            SubtitleCompactTrackStrip(
                                subtitleTracks = subtitleTracks,
                                subtitlesEnabled = subtitlesEnabled,
                                accentColor = accentColor,
                                onSelectSubtitleTrack = onSelectSubtitleTrack,
                                onDisableSubtitles = onDisableSubtitles,
                                onClose = onClose,
                            )
                            SubtitleStyleDesignerPanel(
                                settings = settings,
                                accentColor = accentColor,
                                isCompactLandscape = false,
                                onApplyPreset = onApplySubtitlePreset,
                                onSelectColor = onSelectSubtitleColor,
                                onSelectFont = onSelectSubtitleFont,
                                onSelectBackgroundMode = onSelectSubtitleBackgroundMode,
                                onSelectEdgeStyle = onSelectSubtitleEdgeStyle,
                                onSelectVerticalPosition = onSelectSubtitleVerticalPosition,
                                onSelectBottomMarginDp = onSelectSubtitleBottomMarginDp,
                                onChangeScale = onChangeScale,
                                onChangeBackdrop = onChangeBackdrop,
                                onToggleDualLine = onToggleSubtitleDualLine,
                            )
                        }

                        2 -> {
                            OfflineMasterToggleCard(
                                state = offlineSubtitleState,
                                accentColor = accentColor,
                                onToggleEnabled = onToggleOfflineSubtitles,
                            )
                            DualLineModeBannerCard(
                                enabled = settings.subtitleDualLineMode,
                                accentColor = accentColor,
                                onToggle = onToggleSubtitleDualLine,
                            )
                            OfflineLanguageSelectorCard(
                                state = offlineSubtitleState,
                                accentColor = accentColor,
                                onSelectLanguages = onSelectOfflineLanguages,
                                onPreparePacks = onPrepareOfflinePacks,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioSubtitlesSegmentedTabs(
    selectedTab: Int,
    audioCount: Int,
    subtitleCount: Int,
    offlineEnabled: Boolean,
    accentColor: Color,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SheetCardBgSubtle)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SheetSegmentTab(
            label = "Audio (${audioCount.coerceAtLeast(1)})",
            selected = selectedTab == 0,
            accentColor = accentColor,
            onClick = { onSelectTab(0) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_audio_tracks"),
        )
        SheetSegmentTab(
            label = "Subtítulos ($subtitleCount)",
            selected = selectedTab == 1,
            accentColor = accentColor,
            onClick = { onSelectTab(1) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_subtitle_tracks"),
        )
        SheetSegmentTab(
            label = if (offlineEnabled) "Subt. IA · ON" else "Subt. IA",
            selected = selectedTab == 2,
            accentColor = accentColor,
            onClick = { onSelectTab(2) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_offline_ai_subtitles"),
        )
    }
}

@Composable
private fun LoadExternalSubtitleButton(
    accentColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("load_external_subtitle_button"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = SheetCardBg,
            border = BorderStroke(1.dp, SheetSubtleBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Cargar subtítulo",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "SRT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun AudioMixerPanel(
    engineState: PlayerEngineState,
    accentColor: Color,
    onSelectMixMode: (AudioChannelMixMode) -> Unit,
    onToggleDialogueBoost: (Boolean) -> Unit,
    onToggleNightModeDrc: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = SheetCardBgSubtle,
        border = BorderStroke(1.dp, SheetSubtleBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "MEZCLADOR EN VIVO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                        ),
                        color = InkSecondary,
                    )
                }
                val layoutSummary = listOfNotNull(
                    engineState.audioChannelLayoutLabel.takeIf { it.isNotBlank() },
                    engineState.audioSampleRateHz.takeIf { it > 0 }?.let { "${it / 1000} kHz" },
                ).joinToString(" · ")
                if (layoutSummary.isNotBlank()) {
                    Text(
                        text = layoutSummary,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AudioChannelMixMode.entries.forEach { mode ->
                    NetflixDarkChip(
                        label = mode.shortLabel,
                        selected = engineState.audioMixMode == mode,
                        accentColor = accentColor,
                        onClick = { onSelectMixMode(mode) },
                        centerContent = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_mix_${mode.name.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NetflixDarkChip(
                    label = "Realce diálogos",
                    selected = engineState.dialogueBoostEnabled,
                    accentColor = accentColor,
                    onClick = { onToggleDialogueBoost(!engineState.dialogueBoostEnabled) },
                    centerContent = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("audio_dialogue_boost_toggle"),
                )
                NetflixDarkChip(
                    label = "Modo noche DRC",
                    selected = engineState.nightModeDrcEnabled,
                    accentColor = accentColor,
                    onClick = { onToggleNightModeDrc(!engineState.nightModeDrcEnabled) },
                    centerContent = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("audio_night_drc_toggle"),
                )
            }
        }
    }
}

@Composable
private fun OfflineMasterToggleCard(
    state: OfflineSubtitleState,
    accentColor: Color,
    onToggleEnabled: (Boolean) -> Unit,
) {
    val activeCardBg = remember(accentColor) { activeSheetSurfaceColor(accentColor) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggleEnabled(!state.isEnabled) }
            .testTag("offline_ai_subtitles_toggle"),
        shape = RoundedCornerShape(10.dp),
        color = if (state.isEnabled) activeCardBg else SheetCardBg,
        border = BorderStroke(1.dp, if (state.isEnabled) accentColor else SheetSubtleBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (state.isEnabled) accentColor else InkSecondary,
                modifier = Modifier.size(17.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (state.isEnabled) {
                        "Subtítulos IA activos (Sin red)"
                    } else {
                        "Subtítulos en tiempo real (Offline)"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
                val capabilityHint = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    "Voz a texto local (Android 13+) o traducción de .SRT/.VTT"
                } else {
                    "Traducción offline de .SRT/.VTT (voz local requiere Android 13+)"
                }
                Text(
                    text = state.statusMessage.ifBlank { capabilityHint },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = capabilityHint,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = accentColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = if (state.isEnabled) accentColor else Color(0xFF282828),
            ) {
                Text(
                    text = if (state.isEnabled) "ON" else "OFF",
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

@Composable
private fun OfflineLanguageSelectorCard(
    state: OfflineSubtitleState,
    accentColor: Color,
    onSelectLanguages: (OfflineSubtitleLanguage, OfflineSubtitleLanguage) -> Unit,
    onPreparePacks: () -> Unit,
) {
    val resolvedSrcTag = OfflineLiveSubtitleSandbox.toMlKitLang(state.resolvedSourceLanguage)
    val dstTag = OfflineLiveSubtitleSandbox.toMlKitLang(state.targetLanguage)
    val packsReady = state.resolvedSourceLanguage == state.targetLanguage ||
        (resolvedSrcTag in state.downloadedLanguageTags && dstTag in state.downloadedLanguageTags)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = SheetCardBgSubtle,
        border = BorderStroke(1.dp, SheetSubtleBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = "IDIOMA DEL VIDEO",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                ),
                color = InkSecondary,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                OfflineSubtitleLanguage.entries.forEach { lang ->
                    val chipText = if (lang == OfflineSubtitleLanguage.AUTO) {
                        "Auto (${state.resolvedSourceLanguage.shortCode})"
                    } else {
                        lang.label
                    }
                    NetflixDarkChip(
                        label = chipText,
                        selected = state.sourceLanguage == lang,
                        accentColor = accentColor,
                        onClick = { onSelectLanguages(lang, state.targetLanguage) },
                        modifier = Modifier.testTag("offline_src_${lang.shortCode.lowercase()}"),
                    )
                }
            }

            Text(
                text = "TRADUCIR A",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                ),
                color = InkSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                OfflineSubtitleLanguage.targetLanguages.forEach { lang ->
                    val isDownloaded = OfflineLiveSubtitleSandbox.toMlKitLang(lang) in state.downloadedLanguageTags
                    NetflixDarkChip(
                        label = if (isDownloaded) "${lang.shortCode} ✓" else lang.label,
                        selected = state.targetLanguage == lang,
                        accentColor = accentColor,
                        onClick = { onSelectLanguages(state.sourceLanguage, lang) },
                        centerContent = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("offline_dst_${lang.shortCode.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (packsReady) {
                        "Diccionario listo (${state.resolvedSourceLanguage.shortCode} → ${state.targetLanguage.shortCode})"
                    } else {
                        "Descarga única (~30 MB) sin red"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = InkSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !state.isDownloadingModels, onClick = onPreparePacks)
                        .testTag("prepare_offline_packs_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SheetCardBg,
                        border = BorderStroke(1.dp, if (packsReady) accentColor.copy(alpha = 0.6f) else SheetSubtleBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (state.isDownloadingModels) {
                                CircularProgressIndicator(
                                    color = accentColor,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(12.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = if (packsReady) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                                    contentDescription = "Preparar paquetes offline",
                                    tint = accentColor,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Text(
                                text = if (packsReady) "Listo" else "Preparar",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioTrackList(
    audioTracks: List<AudioTrackInfo>,
    accentColor: Color,
    onSelectAudioTrack: (Int, Int) -> Unit,
    onClose: () -> Unit,
) {
    if (audioTracks.isEmpty()) {
        CinemaTrackCard(
            label = "Audio predeterminado",
            selected = true,
            accentColor = accentColor,
            onClick = onClose,
        )
    } else {
        audioTracks.forEach { track ->
            CinemaTrackCard(
                label = track.label,
                selected = track.isSelected,
                accentColor = accentColor,
                onClick = {
                    onSelectAudioTrack(track.groupIndex, track.trackIndex)
                    onClose()
                },
            )
        }
    }
}

@Composable
private fun SubtitleTrackList(
    subtitleTracks: List<SubtitleTrackInfo>,
    subtitlesEnabled: Boolean,
    accentColor: Color,
    onSelectSubtitleTrack: (Int, Int) -> Unit,
    onDisableSubtitles: () -> Unit,
    onClose: () -> Unit,
) {
    CinemaTrackCard(
        label = "Desactivados",
        selected = !subtitlesEnabled,
        accentColor = accentColor,
        onClick = {
            onDisableSubtitles()
            onClose()
        },
        modifier = Modifier.testTag("disable_subtitles_option"),
    )
    subtitleTracks.forEach { track ->
        CinemaTrackCard(
            label = track.label,
            selected = subtitlesEnabled && track.isSelected,
            accentColor = accentColor,
            onClick = {
                onSelectSubtitleTrack(track.groupIndex, track.trackIndex)
                onClose()
            },
        )
    }
}

@Composable
private fun SubtitleCompactTrackStrip(
    subtitleTracks: List<SubtitleTrackInfo>,
    subtitlesEnabled: Boolean,
    accentColor: Color,
    onSelectSubtitleTrack: (Int, Int) -> Unit,
    onDisableSubtitles: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetflixDarkChip(
            label = "Desactivados",
            selected = !subtitlesEnabled,
            accentColor = accentColor,
            onClick = {
                onDisableSubtitles()
                onClose()
            },
            modifier = Modifier.testTag("disable_subtitles_option"),
        )
        subtitleTracks.forEach { track ->
            NetflixDarkChip(
                label = track.label,
                selected = subtitlesEnabled && track.isSelected,
                accentColor = accentColor,
                onClick = {
                    onSelectSubtitleTrack(track.groupIndex, track.trackIndex)
                    onClose()
                },
            )
        }
    }
}
