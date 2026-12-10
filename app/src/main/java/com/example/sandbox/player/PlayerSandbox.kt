package com.example.sandbox.player

import android.content.ContentResolver
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.Display
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.metadata.id3.ChapterFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import com.example.core.model.AudioChannelMixMode
import com.example.core.model.AudioTrackInfo
import com.example.core.model.BufferProfile
import com.example.core.model.DecoderPreference
import com.example.core.model.FrameRateMatchMode
import com.example.core.model.SeekPrecisionMode
import com.example.core.model.SubtitleTrackInfo
import com.example.core.model.VideoChapter
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxSupervisor
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class PlayerTimelineState(
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val bufferedPercentage: Int = 0,
    val durationMs: Long = 0L,
)

data class PlayerEngineState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoCodecLabel: String = "",
    val videoHdrLabel: String = "SDR 8-bit",
    val videoColorSpaceLabel: String = "BT.709",
    val videoFps: Float = 0f,
    val displayHdrSummary: String = "",
    val audioChannelLayoutLabel: String = "",
    val audioSampleRateHz: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val decoderPreference: DecoderPreference = DecoderPreference.AUTO_HARDWARE_FIRST,
    val decoderFallbackEnabled: Boolean = true,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val seekPrecisionMode: SeekPrecisionMode = SeekPrecisionMode.FAST_KEYFRAME,
    val frameRateMatchMode: FrameRateMatchMode = FrameRateMatchMode.SEAMLESS_ONLY,
    val tunnelingEnabled: Boolean = false,
    val audioOffloadEnabled: Boolean = false,
    val audioMixMode: AudioChannelMixMode = AudioChannelMixMode.ORIGINAL,
    val dialogueBoostEnabled: Boolean = false,
    val nightModeDrcEnabled: Boolean = false,
    val offlineAudioTapEnabled: Boolean = false,
    val spectrumTapEnabled: Boolean = false,
    val audioTracks: List<AudioTrackInfo> = emptyList(),
    val subtitleTracks: List<SubtitleTrackInfo> = emptyList(),
    val chapters: List<VideoChapter> = emptyList(),
    val subtitlesEnabled: Boolean = true,
    val activeCues: List<Cue> = emptyList(),
    val isolatedError: String? = null,
    val canRetryWithFfmpeg: Boolean = false,
    val isEnded: Boolean = false,
)

@OptIn(UnstableApi::class)
class PlayerSandbox(
    private val context: Context,
    private val supervisor: SandboxSupervisor,
) {
    private var exoPlayer: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val pcmRingBuffer = PcmAudioRingBuffer()
    private val channelMixProcessor = GrafenoChannelMixAudioProcessor()
    private val liveAudioTapProcessor = LiveAudioTapProcessor(pcmRingBuffer)

    private var currentTracks: Tracks = Tracks.EMPTY
    private var currentTitle: String = ""
    private var currentUri: String = ""
    private var currentExternalSubUri: String? = null
    private var currentExternalSubMime: String? = null
    private var currentExternalSubLabel: String? = null
    private var requestedAudioLanguage: String? = null
    private var desiredSubtitlesEnabled: Boolean = true
    private var requestedAudioOffloadSetting: Boolean = false
    private val autoHealedUris = mutableSetOf<String>()
    private val extractionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var chapterExtractionJob: Job? = null
    private var containerChapters: List<VideoChapter> = emptyList()
    private val id3Chapters = mutableListOf<VideoChapter>()

    private val displayHdrSummary: String by lazy { inspectDisplayHdrCapabilities() }

    private val _state = MutableStateFlow(PlayerEngineState(displayHdrSummary = displayHdrSummary))
    val state: StateFlow<PlayerEngineState> = _state.asStateFlow()

    private val _timelineState = MutableStateFlow(PlayerTimelineState())
    val timelineState: StateFlow<PlayerTimelineState> = _timelineState.asStateFlow()

    private val _playerInstance = MutableStateFlow<ExoPlayer?>(null)
    val playerInstance: StateFlow<ExoPlayer?> = _playerInstance.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            val pos = player.currentPosition.coerceAtLeast(0L)
            val dur = player.duration.coerceAtLeast(0L)
            val bufPos = player.bufferedPosition.coerceAtLeast(0L)
            val bufPct = player.bufferedPercentage.coerceIn(0, 100)
            _timelineState.value = PlayerTimelineState(
                positionMs = pos,
                bufferedPositionMs = bufPos,
                bufferedPercentage = bufPct,
                durationMs = dur,
            )
            _state.update {
                it.copy(
                    isReady = playbackState == Player.STATE_READY,
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isEnded = playbackState == Player.STATE_ENDED,
                    durationMs = dur,
                    positionMs = pos,
                )
            }
            if (playbackState == Player.STATE_READY) {
                supervisor.markHealthy(SandboxId.PLAYER)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            attachLoudnessEnhancer(audioSessionId)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize == VideoSize.UNKNOWN) return
            _state.update {
                it.copy(
                    videoWidth = videoSize.width,
                    videoHeight = videoSize.height,
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            currentTracks = tracks
            parseTracks(tracks)
        }

        override fun onCues(cueGroup: CueGroup) {
            _state.update { it.copy(activeCues = cueGroup.cues) }
        }

        override fun onMetadata(metadata: Metadata) {
            val parsed = mutableListOf<VideoChapter>()
            for (i in 0 until metadata.length()) {
                val entry = metadata.get(i)
                if (entry is ChapterFrame) {
                    var subTitle: String? = null
                    for (j in 0 until entry.subFrameCount) {
                        val sub = entry.getSubFrame(j)
                        if (sub is TextInformationFrame && sub.id == "TIT2") {
                            subTitle = sub.values.firstOrNull()?.takeIf { it.isNotBlank() }
                            if (subTitle != null) break
                        }
                    }
                    val startMs = entry.startTimeMs.toLong().coerceAtLeast(0L)
                    val endMs = entry.endTimeMs.toLong().takeIf { it > startMs }
                    parsed += VideoChapter(
                        index = parsed.size + 1,
                        title = subTitle ?: entry.chapterId.takeIf { it.isNotBlank() } ?: "Capítulo ${parsed.size + 1}",
                        startTimeMs = startMs,
                        endTimeMs = endMs,
                    )
                }
            }
            if (parsed.isNotEmpty()) {
                id3Chapters.clear()
                id3Chapters.addAll(parsed.sortedBy { it.startTimeMs })
                _state.update { it.copy(chapters = resolveEffectiveChapters()) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e("PlayerSandbox", "Isolated Media3 playback error", error)
            val msg = error.localizedMessage ?: "Error al decodificar este flujo de video"
            val currentPref = _state.value.decoderPreference
            val canAutoHeal = supervisor.isAutoSelfHealEnabled() &&
                currentPref != DecoderPreference.FFMPEG_PREFER &&
                currentUri.isNotBlank() &&
                autoHealedUris.add(currentUri)

            if (canAutoHeal) {
                supervisor.recordAutoRepaired(
                    sandboxId = SandboxId.PLAYER,
                    rootCause = "Fallo hardware/offload en reproducción ($msg)",
                    repairAction = "Conmutación automática a decodificador FFmpeg y desactivación de túnel",
                )
                retryWithFfmpegFallback()
                return
            }

            supervisor.markDegraded(
                sandboxId = SandboxId.PLAYER,
                message = msg,
                detail = "ErrorCode=${error.errorCodeName}: ${error.cause?.javaClass?.simpleName.orEmpty()}",
            )
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isolatedError = msg,
                    canRetryWithFfmpeg = currentPref != DecoderPreference.FFMPEG_PREFER,
                )
            }
        }
    }

    fun getAudioTapBuffer(): PcmAudioRingBuffer = pcmRingBuffer

    fun ensurePlayer(
        decoderPreference: DecoderPreference,
        enableDecoderFallback: Boolean = true,
        bufferProfile: BufferProfile = BufferProfile.BALANCED,
        seekPrecisionMode: SeekPrecisionMode = SeekPrecisionMode.FAST_KEYFRAME,
        frameRateMatchMode: FrameRateMatchMode = FrameRateMatchMode.SEAMLESS_ONLY,
        enableVideoTunneling: Boolean = false,
        enableAudioOffload: Boolean = false,
    ): ExoPlayer {
        requestedAudioOffloadSetting = enableAudioOffload
        val existing = exoPlayer
        val current = _state.value
        val effectiveOffload = shouldEnableAudioOffload(
            settingEnabled = enableAudioOffload,
            mixMode = current.audioMixMode,
            tapEnabled = current.offlineAudioTapEnabled,
            spectrumEnabled = current.spectrumTapEnabled,
        )
        if (
            existing != null &&
            current.decoderPreference == decoderPreference &&
            current.decoderFallbackEnabled == enableDecoderFallback &&
            current.bufferProfile == bufferProfile &&
            current.frameRateMatchMode == frameRateMatchMode &&
            current.tunnelingEnabled == enableVideoTunneling &&
            current.audioOffloadEnabled == effectiveOffload
        ) {
            if (current.seekPrecisionMode != seekPrecisionMode) {
                existing.setSeekParameters(seekParametersFor(seekPrecisionMode))
                _state.update { it.copy(seekPrecisionMode = seekPrecisionMode) }
            }
            return existing
        }

        releaseInternal()

        val extensionMode = when (decoderPreference) {
            DecoderPreference.AUTO_HARDWARE_FIRST -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderPreference.FFMPEG_PREFER -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            DecoderPreference.HARDWARE_ONLY -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
        }

        val renderersFactory = object : NextRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(channelMixProcessor, liveAudioTapProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
            .setExtensionRendererMode(extensionMode)
            .setEnableDecoderFallback(enableDecoderFallback)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                bufferProfile.minBufferMs,
                bufferProfile.maxBufferMs,
                bufferProfile.startPlayMs,
                bufferProfile.rebufferMs,
            )
            .setBackBuffer(10_000, true)
            .setPrioritizeTimeOverSizeThresholds(bufferProfile.prioritizeTimeOverSize)
            .build()

        val selector = DefaultTrackSelector(context).apply {
            val builder = buildUponParameters()
                .setTunnelingEnabled(enableVideoTunneling)
                .setAudioOffloadPreferences(
                    AudioOffloadPreferences.Builder()
                        .setAudioOffloadMode(
                            if (effectiveOffload) {
                                AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                            } else {
                                AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                            },
                        )
                        .build(),
                )
            setParameters(builder)
        }
        trackSelector = selector

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val frameRateStrategy = when (frameRateMatchMode) {
            FrameRateMatchMode.SEAMLESS_ONLY -> C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
            FrameRateMatchMode.OFF -> C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
        }

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context, extractorsFactory))
            .setLoadControl(loadControl)
            .setTrackSelector(selector)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setVideoChangeFrameRateStrategy(frameRateStrategy)
            .build()
            .apply {
                setSeekParameters(seekParametersFor(seekPrecisionMode))
                addListener(playerListener)
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    attachLoudnessEnhancer(audioSessionId)
                }
            }

        exoPlayer = player
        _playerInstance.value = player
        _state.update {
            it.copy(
                decoderPreference = decoderPreference,
                decoderFallbackEnabled = enableDecoderFallback,
                bufferProfile = bufferProfile,
                seekPrecisionMode = seekPrecisionMode,
                frameRateMatchMode = frameRateMatchMode,
                tunnelingEnabled = enableVideoTunneling,
                audioOffloadEnabled = effectiveOffload,
                displayHdrSummary = displayHdrSummary,
                isolatedError = null,
            )
        }

        return player
    }

    fun updateSeekPrecision(mode: SeekPrecisionMode) {
        exoPlayer?.setSeekParameters(seekParametersFor(mode))
        _state.update { it.copy(seekPrecisionMode = mode) }
    }

    private fun seekParametersFor(mode: SeekPrecisionMode): SeekParameters = when (mode) {
        SeekPrecisionMode.FAST_KEYFRAME -> SeekParameters.CLOSEST_SYNC
        SeekPrecisionMode.EXACT_FRAME -> SeekParameters.EXACT
    }

    fun loadMedia(
        uriString: String,
        title: String,
        startPositionMs: Long,
        speed: Float,
        decoderPreference: DecoderPreference,
        enableDecoderFallback: Boolean = true,
        bufferProfile: BufferProfile = BufferProfile.BALANCED,
        seekPrecisionMode: SeekPrecisionMode = SeekPrecisionMode.FAST_KEYFRAME,
        frameRateMatchMode: FrameRateMatchMode = FrameRateMatchMode.SEAMLESS_ONLY,
        enableVideoTunneling: Boolean = false,
        enableAudioOffload: Boolean = false,
        externalSubtitleUri: String? = null,
        externalSubtitleMime: String? = null,
        externalSubtitleLabel: String? = null,
        preferredAudioLanguage: String? = requestedAudioLanguage,
        keepSubtitlesEnabled: Boolean = true,
    ) {
        try {
            val isSameVideo = currentUri == uriString
            currentUri = uriString
            currentTitle = title
            currentExternalSubUri = externalSubtitleUri
            currentExternalSubMime = externalSubtitleMime
            currentExternalSubLabel = externalSubtitleLabel ?: if (!externalSubtitleUri.isNullOrBlank()) "Subtítulo externo" else null
            requestedAudioLanguage = preferredAudioLanguage?.takeIf { it.isNotBlank() }
            desiredSubtitlesEnabled = keepSubtitlesEnabled
            if (!isSameVideo) {
                pcmRingBuffer.clear()
                autoHealedUris.remove(uriString)
                chapterExtractionJob?.cancel()
                containerChapters = emptyList()
                id3Chapters.clear()
                _state.update { it.copy(chapters = emptyList()) }
            }

            val player = ensurePlayer(
                decoderPreference = decoderPreference,
                enableDecoderFallback = enableDecoderFallback,
                bufferProfile = bufferProfile,
                seekPrecisionMode = seekPrecisionMode,
                frameRateMatchMode = frameRateMatchMode,
                enableVideoTunneling = enableVideoTunneling,
                enableAudioOffload = enableAudioOffload,
            )
            applyTrackPreferences(player, desiredSubtitlesEnabled, requestedAudioLanguage)

            val mediaItem = buildMediaItem(
                uriString = uriString,
                title = title,
                externalSubtitleUri = externalSubtitleUri,
                externalSubtitleMime = externalSubtitleMime,
                externalSubtitleLabel = currentExternalSubLabel,
            )

            _timelineState.value = PlayerTimelineState(
                positionMs = startPositionMs.coerceAtLeast(0L),
                bufferedPositionMs = startPositionMs.coerceAtLeast(0L),
                bufferedPercentage = 0,
                durationMs = if (isSameVideo) _state.value.durationMs else 0L,
            )

            _state.update {
                it.copy(
                    isolatedError = null,
                    isEnded = false,
                    activeCues = emptyList(),
                    subtitlesEnabled = desiredSubtitlesEnabled,
                    playbackSpeed = speed,
                )
            }

            player.setMediaItem(mediaItem, startPositionMs.coerceAtLeast(0L))
            player.setPlaybackSpeed(speed)
            player.prepare()
            player.playWhenReady = true
            supervisor.markHealthy(SandboxId.PLAYER)
        } catch (t: Throwable) {
            val msg = t.localizedMessage ?: "No se pudo inicializar la reproducción"
            supervisor.markDegraded(SandboxId.PLAYER, msg)
            _state.update {
                it.copy(
                    isolatedError = msg,
                    canRetryWithFfmpeg = decoderPreference != DecoderPreference.FFMPEG_PREFER,
                )
            }
        }
    }

    fun reloadCurrentMediaWithConfig(
        decoderPreference: DecoderPreference = _state.value.decoderPreference,
        enableDecoderFallback: Boolean = _state.value.decoderFallbackEnabled,
        bufferProfile: BufferProfile = _state.value.bufferProfile,
        seekPrecisionMode: SeekPrecisionMode = _state.value.seekPrecisionMode,
        frameRateMatchMode: FrameRateMatchMode = _state.value.frameRateMatchMode,
        enableVideoTunneling: Boolean = _state.value.tunnelingEnabled,
        enableAudioOffload: Boolean = requestedAudioOffloadSetting,
    ) {
        val uri = currentUri.takeIf { it.isNotBlank() } ?: return
        val resumePos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _timelineState.value.positionMs
        val current = _state.value
        loadMedia(
            uriString = uri,
            title = currentTitle,
            startPositionMs = resumePos,
            speed = current.playbackSpeed,
            decoderPreference = decoderPreference,
            enableDecoderFallback = enableDecoderFallback,
            bufferProfile = bufferProfile,
            seekPrecisionMode = seekPrecisionMode,
            frameRateMatchMode = frameRateMatchMode,
            enableVideoTunneling = enableVideoTunneling,
            enableAudioOffload = enableAudioOffload,
            externalSubtitleUri = currentExternalSubUri,
            externalSubtitleMime = currentExternalSubMime,
            externalSubtitleLabel = currentExternalSubLabel,
            preferredAudioLanguage = requestedAudioLanguage,
            keepSubtitlesEnabled = current.subtitlesEnabled,
        )
    }

    fun retryWithFfmpegFallback() {
        val current = _state.value
        reloadCurrentMediaWithConfig(
            decoderPreference = DecoderPreference.FFMPEG_PREFER,
            enableDecoderFallback = true,
            bufferProfile = current.bufferProfile,
            seekPrecisionMode = current.seekPrecisionMode,
            frameRateMatchMode = current.frameRateMatchMode,
            enableVideoTunneling = false,
            enableAudioOffload = false,
        )
    }

    fun attachExternalSubtitleAndReload(subUri: String, subMime: String, label: String) {
        val uri = currentUri.takeIf { it.isNotBlank() } ?: return
        val resumePos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _timelineState.value.positionMs
        val wasPlaying = exoPlayer?.isPlaying ?: true
        currentExternalSubUri = subUri
        currentExternalSubMime = subMime
        currentExternalSubLabel = label
        desiredSubtitlesEnabled = true

        val player = exoPlayer ?: return
        val item = buildMediaItem(uri, currentTitle, subUri, subMime, label)
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        player.setMediaItem(item, resumePos)
        player.prepare()
        player.playWhenReady = wasPlaying
        _state.update { it.copy(subtitlesEnabled = true) }
    }

    fun setAudioChannelMixMode(mode: AudioChannelMixMode) {
        channelMixProcessor.mixMode = mode
        _state.update { it.copy(audioMixMode = mode) }
        applyDynamicAudioOffloadPolicy()
        // Flush audio buffers slightly so user hears the new mix mode immediately without waiting for buffer drain
        val player = exoPlayer ?: return
        if (player.playbackState == Player.STATE_READY && player.isPlaying) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            player.seekTo(pos)
        }
    }

    fun setDialogueBoost(enabled: Boolean) {
        _state.update { it.copy(dialogueBoostEnabled = enabled) }
        applyLoudnessParameters()
    }

    fun setNightModeDrc(enabled: Boolean) {
        _state.update { it.copy(nightModeDrcEnabled = enabled) }
        applyLoudnessParameters()
    }

    fun setOfflineAudioTapEnabled(enabled: Boolean) {
        liveAudioTapProcessor.tapEnabled = enabled
        if (!enabled) {
            pcmRingBuffer.clear()
        }
        _state.update { it.copy(offlineAudioTapEnabled = enabled) }
        applyDynamicAudioOffloadPolicy()
    }

    fun setSpectrumTapEnabled(enabled: Boolean) {
        liveAudioTapProcessor.spectrumEnabled = enabled
        _state.update { it.copy(spectrumTapEnabled = enabled) }
        applyDynamicAudioOffloadPolicy()
    }

    fun copySpectrumBands(dest: FloatArray) {
        liveAudioTapProcessor.copySpectrumBands(dest)
    }

    private fun applyDynamicAudioOffloadPolicy() {
        val current = _state.value
        val effectiveOffload = shouldEnableAudioOffload(
            settingEnabled = requestedAudioOffloadSetting,
            mixMode = current.audioMixMode,
            tapEnabled = current.offlineAudioTapEnabled,
            spectrumEnabled = current.spectrumTapEnabled,
        )
        if (effectiveOffload != current.audioOffloadEnabled) {
            trackSelector?.let { sel ->
                val params = sel.buildUponParameters()
                    .setAudioOffloadPreferences(
                        AudioOffloadPreferences.Builder()
                            .setAudioOffloadMode(
                                if (effectiveOffload) {
                                    AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                                } else {
                                    AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                                },
                            )
                            .build(),
                    )
                    .build()
                sel.setParameters(params)
            }
            _state.update { it.copy(audioOffloadEnabled = effectiveOffload) }
        }
    }

    private fun shouldEnableAudioOffload(
        settingEnabled: Boolean,
        mixMode: AudioChannelMixMode,
        tapEnabled: Boolean,
        spectrumEnabled: Boolean,
    ): Boolean = settingEnabled && mixMode == AudioChannelMixMode.ORIGINAL && !tapEnabled && !spectrumEnabled

    private fun attachLoudnessEnhancer(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = runCatching {
            LoudnessEnhancer(sessionId)
        }.getOrNull()
        applyLoudnessParameters()
    }

    private fun applyLoudnessParameters() {
        val enhancer = loudnessEnhancer ?: return
        val current = _state.value
        val gainMb = when {
            current.dialogueBoostEnabled && current.nightModeDrcEnabled -> 760
            current.dialogueBoostEnabled -> 600
            current.nightModeDrcEnabled -> 320
            else -> 0
        }
        runCatching {
            enhancer.setTargetGain(gainMb)
            enhancer.enabled = gainMb > 0
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun play() {
        exoPlayer?.play()
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val dur = player.duration.coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, dur)
        pcmRingBuffer.clear()
        player.seekTo(clamped)
        _timelineState.update { it.copy(positionMs = clamped, durationMs = dur) }
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        val dur = player.duration.coerceAtLeast(0L)
        val target = (player.currentPosition + deltaMs).coerceIn(0L, dur)
        pcmRingBuffer.clear()
        player.seekTo(target)
        _timelineState.update { it.copy(positionMs = target, durationMs = dur) }
        _state.update { it.copy(positionMs = target) }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        exoPlayer?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun refreshPositionSnapshot(): Pair<Long, Long> {
        val player = exoPlayer ?: return _timelineState.value.positionMs to _timelineState.value.durationMs
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.coerceAtLeast(0L)
        val bufPos = player.bufferedPosition.coerceAtLeast(0L)
        val bufPct = player.bufferedPercentage.coerceIn(0, 100)
        _timelineState.value = PlayerTimelineState(
            positionMs = pos,
            bufferedPositionMs = bufPos,
            bufferedPercentage = bufPct,
            durationMs = dur,
        )
        if (_state.value.durationMs != dur) {
            _state.update { it.copy(durationMs = dur, positionMs = pos) }
        }
        return pos to dur
    }

    fun selectAudioTrack(groupIndex: Int, trackIndex: Int) {
        val player = exoPlayer ?: return
        val groups = currentTracks.groups
        if (groupIndex !in groups.indices) return
        val group = groups[groupIndex]
        val mediaGroup = group.mediaTrackGroup
        requestedAudioLanguage = group.getTrackFormat(trackIndex).language
        val override = TrackSelectionOverride(mediaGroup, listOf(trackIndex))
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(override)
            .build()
    }

    fun selectSubtitleTrack(groupIndex: Int, trackIndex: Int) {
        val player = exoPlayer ?: return
        val groups = currentTracks.groups
        if (groupIndex !in groups.indices) return
        desiredSubtitlesEnabled = true
        val mediaGroup = groups[groupIndex].mediaTrackGroup
        val override = TrackSelectionOverride(mediaGroup, listOf(trackIndex))
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(override)
            .build()
        _state.update { it.copy(subtitlesEnabled = true) }
    }

    fun disableSubtitles() {
        val player = exoPlayer ?: return
        desiredSubtitlesEnabled = false
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        _state.update { it.copy(subtitlesEnabled = false, activeCues = emptyList()) }
    }

    fun extractAndApplyChapters(uriString: String) {
        chapterExtractionJob?.cancel()
        chapterExtractionJob = extractionScope.launch {
            val extracted = VideoChapterExtractor.extractFromUri(context, uriString)
            if (currentUri == uriString && extracted.isNotEmpty()) {
                containerChapters = extracted
                _state.update { it.copy(chapters = resolveEffectiveChapters()) }
            }
        }
    }

    private fun resolveEffectiveChapters(): List<VideoChapter> {
        return containerChapters.ifEmpty { id3Chapters.toList() }
    }

    fun release() {
        releaseInternal()
    }

    private fun releaseInternal() {
        chapterExtractionJob?.cancel()
        chapterExtractionJob = null
        containerChapters = emptyList()
        id3Chapters.clear()
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        pcmRingBuffer.clear()
        runCatching {
            exoPlayer?.removeListener(playerListener)
            exoPlayer?.release()
        }
        exoPlayer = null
        trackSelector = null
        _playerInstance.value = null
        _state.update {
            it.copy(
                isReady = false,
                isPlaying = false,
                isBuffering = false,
                activeCues = emptyList(),
                chapters = emptyList(),
            )
        }
    }

    private fun applyTrackPreferences(
        player: ExoPlayer,
        subtitlesEnabled: Boolean,
        preferredAudioLanguage: String?,
    ) {
        val builder = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
        if (!preferredAudioLanguage.isNullOrBlank()) {
            builder.setPreferredAudioLanguage(preferredAudioLanguage)
        }
        player.trackSelectionParameters = builder.build()
    }

    private fun buildMediaItem(
        uriString: String,
        title: String,
        externalSubtitleUri: String?,
        externalSubtitleMime: String?,
        externalSubtitleLabel: String?,
    ): MediaItem {
        val builder = MediaItem.Builder()
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .build(),
            )

        if (!externalSubtitleUri.isNullOrBlank() && !externalSubtitleMime.isNullOrBlank()) {
            val resolvedSubUri = resolveSubtitleUriForMedia3(externalSubtitleUri, externalSubtitleMime)
            val subConfig = MediaItem.SubtitleConfiguration.Builder(resolvedSubUri)
                .setMimeType(externalSubtitleMime)
                .setLabel(externalSubtitleLabel ?: "Subtítulo externo")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        return builder.build()
    }

    private fun resolveSubtitleUriForMedia3(uriString: String, mimeType: String): Uri {
        val parsed = Uri.parse(uriString)
        if (parsed.scheme == ContentResolver.SCHEME_ANDROID_RESOURCE) {
            val segments = parsed.pathSegments
            val authorityPkg = parsed.authority.orEmpty().ifBlank { context.packageName }
            val resId = when {
                segments.size == 1 -> segments[0].toIntOrNull() ?: 0
                segments.size == 2 -> context.resources.getIdentifier(segments[1], segments[0], authorityPkg)
                else -> 0
            }
            if (resId != 0) {
                val canOpenFd = runCatching {
                    context.resources.openRawResourceFd(resId)?.use { true } ?: false
                }.getOrDefault(false)
                if (canOpenFd) {
                    return Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://$authorityPkg/$resId")
                }
                val ext = when {
                    mimeType.contains("vtt") -> "vtt"
                    mimeType.contains("x-ssa") -> "ass"
                    else -> "srt"
                }
                val cached = File(context.cacheDir, "raw_sub_${resId}.$ext")
                val copied = runCatching {
                    context.resources.openRawResource(resId).use { input ->
                        cached.outputStream().use { output -> input.copyTo(output) }
                    }
                    true
                }.getOrDefault(false)
                if (copied && cached.exists() && cached.length() > 0L) {
                    return Uri.fromFile(cached)
                }
            }
        }
        return parsed
    }

    private fun parseTracks(tracks: Tracks) {
        val audioList = mutableListOf<AudioTrackInfo>()
        val subList = mutableListOf<SubtitleTrackInfo>()
        var detectedVideoCodec = ""
        var detectedHdrLabel = "SDR 8-bit"
        var detectedColorSpace = "BT.709"
        var detectedFps = 0f
        var detectedAudioLayout = ""
        var detectedSampleRate = 0

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        if (group.isTrackSelected(i)) {
                            val fmt = group.getTrackFormat(i)
                            detectedVideoCodec = humanCodec(fmt.sampleMimeType, fmt.codecs)
                            detectedHdrLabel = classifyHdrFormat(fmt)
                            detectedColorSpace = classifyColorSpace(fmt.colorInfo)
                            if (fmt.frameRate > 0f) {
                                detectedFps = fmt.frameRate
                            }
                        }
                    }
                }

                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = formatLanguage(fmt.language)
                        val codec = humanCodec(fmt.sampleMimeType, fmt.codecs)
                        val ch = fmt.channelCount.coerceAtLeast(0)
                        val chLabel = when (ch) {
                            1 -> "Mono"
                            2 -> "Estéreo"
                            6 -> "5.1"
                            8 -> "7.1"
                            else -> if (ch > 0) "${ch}ch" else ""
                        }
                        if (group.isTrackSelected(i)) {
                            detectedAudioLayout = listOf(codec, chLabel).filter { it.isNotBlank() }.joinToString(" · ")
                            detectedSampleRate = fmt.sampleRate.coerceAtLeast(0)
                        }
                        val label = fmt.label?.takeIf { it.isNotBlank() }
                            ?: listOf(lang, codec, chLabel).filter { it.isNotBlank() }.joinToString(" • ")
                        audioList.add(
                            AudioTrackInfo(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label.ifBlank { "Pista ${audioList.size + 1}" },
                                language = lang,
                                codec = codec,
                                channels = ch,
                                isSelected = group.isTrackSelected(i),
                            ),
                        )
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = formatLanguage(fmt.language)
                        val formatLabel = humanSubtitleFormat(fmt.sampleMimeType)
                        val label = fmt.label?.takeIf { it.isNotBlank() }
                            ?: listOf(lang, formatLabel).filter { it.isNotBlank() }.joinToString(" • ")
                        subList.add(
                            SubtitleTrackInfo(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label.ifBlank { "Subtítulo ${subList.size + 1}" },
                                language = lang,
                                format = formatLabel,
                                isSelected = group.isTrackSelected(i),
                                isExternal = fmt.id?.contains("external") == true ||
                                    fmt.label == currentExternalSubLabel,
                            ),
                        )
                    }
                }
            }
        }

        _state.update {
            it.copy(
                audioTracks = audioList,
                subtitleTracks = subList,
                videoCodecLabel = detectedVideoCodec,
                videoHdrLabel = detectedHdrLabel,
                videoColorSpaceLabel = detectedColorSpace,
                videoFps = detectedFps,
                audioChannelLayoutLabel = detectedAudioLayout,
                audioSampleRateHz = detectedSampleRate,
            )
        }
    }

    private fun classifyHdrFormat(fmt: Format): String {
        val mime = (fmt.sampleMimeType ?: "").lowercase()
        val codecs = (fmt.codecs ?: "").lowercase()
        val color = fmt.colorInfo
        if ("dolby-vision" in mime || codecs.startsWith("dvhe") || codecs.startsWith("dvh1") || codecs.startsWith("dav1")) {
            return "Dolby Vision"
        }
        if (color != null && ColorInfo.isTransferHdr(color)) {
            return when (color.colorTransfer) {
                C.COLOR_TRANSFER_HLG -> "HLG 10-bit"
                C.COLOR_TRANSFER_ST2084 -> if (color.hdrStaticInfo != null) "HDR10 / PQ" else "HDR PQ 10-bit"
                else -> "HDR 10-bit"
            }
        }
        return if ((color?.lumaBitdepth ?: 8) >= 10) "SDR 10-bit" else "SDR 8-bit"
    }

    private fun classifyColorSpace(color: ColorInfo?): String {
        if (color == null) return "BT.709"
        return when (color.colorSpace) {
            C.COLOR_SPACE_BT2020 -> "BT.2020"
            C.COLOR_SPACE_BT601 -> "BT.601"
            C.COLOR_SPACE_BT709 -> "BT.709"
            else -> "BT.709"
        }
    }

    @Suppress("DEPRECATION")
    private fun inspectDisplayHdrCapabilities(): String {
        return runCatching {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return@runCatching "Panel SDR"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val caps = display.hdrCapabilities
                val types = caps?.supportedHdrTypes?.toList().orEmpty()
                if (types.isEmpty()) return@runCatching "Panel SDR"
                val names = types.mapNotNull { t ->
                    when (t) {
                        Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                        Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                        Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                        Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                        else -> null
                    }
                }.distinct()
                if (names.isEmpty()) "Panel HDR" else names.joinToString(" · ")
            } else {
                "Panel SDR"
            }
        }.getOrDefault("Panel HDR/SDR")
    }

    private fun formatLanguage(code: String?): String {
        if (code.isNullOrBlank() || code == "und") return "Desconocido"
        val loc = Locale.forLanguageTag(code)
        val name = loc.getDisplayLanguage(Locale("es"))
        return name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es")) else it.toString() }
            .ifBlank { code.uppercase() }
    }

    private fun humanCodec(mime: String?, codecs: String?): String {
        val raw = (mime ?: codecs ?: "").lowercase()
        return when {
            "dolby-vision" in raw -> "Dolby Vision"
            "hevc" in raw || "hvc1" in raw || "hev1" in raw -> "HEVC"
            "av01" in raw || "av1" in raw -> "AV1"
            "vp9" in raw || "vp09" in raw -> "VP9"
            "avc" in raw || "h264" in raw -> "H.264"
            "eac3" in raw || "ec-3" in raw -> "Dolby DD+"
            "ac3" in raw || "ac-3" in raw -> "Dolby AC3"
            "dts" in raw -> "DTS"
            "truehd" in raw -> "TrueHD"
            "opus" in raw -> "Opus"
            "flac" in raw -> "FLAC"
            "mp4a" in raw || "aac" in raw -> "AAC"
            "vorbis" in raw -> "Vorbis"
            else -> mime?.substringAfter('/')?.uppercase() ?: ""
        }
    }

    private fun humanSubtitleFormat(mime: String?): String {
        val raw = (mime ?: "").lowercase()
        return when {
            "subrip" in raw || "srt" in raw -> "SRT"
            "vtt" in raw -> "VTT"
            "ssa" in raw || "ass" in raw -> "ASS/SSA"
            "ttml" in raw || "dfxp" in raw -> "TTML"
            "pgs" in raw -> "PGS"
            "tx3g" in raw -> "MP4 Text"
            else -> raw.substringAfter('/').uppercase().ifBlank { "TXT" }
        }
    }
}
