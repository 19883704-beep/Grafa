package com.example.sandbox.subtitles

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.util.LruCache
import com.example.core.model.OfflineSubtitleLanguage
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxSupervisor
import com.example.sandbox.player.LiveAudioTapProcessor
import com.example.sandbox.player.PcmAudioRingBuffer
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class OfflineSubtitlePipelineMode(val label: String) {
    IDLE("En espera"),
    ON_DEVICE_AUDIO_ASR("Audio en vivo (Offline)"),
    TRACK_OFFLINE_TRANSLATE("Traduciendo pista (Offline)"),
}

data class OfflineDualLineOutput(
    val primaryLines: List<String> = emptyList(),
    val secondaryOriginLines: List<String> = emptyList(),
)

data class OfflineSubtitleState(
    val isEnabled: Boolean = false,
    val sourceLanguage: OfflineSubtitleLanguage = OfflineSubtitleLanguage.AUTO,
    val targetLanguage: OfflineSubtitleLanguage = OfflineSubtitleLanguage.SPANISH,
    val resolvedSourceLanguage: OfflineSubtitleLanguage = OfflineSubtitleLanguage.ENGLISH,
    val pipelineMode: OfflineSubtitlePipelineMode = OfflineSubtitlePipelineMode.IDLE,
    val liveText: String = "",
    val partialText: String = "",
    val sourceLiveText: String = "",
    val translatedTrackText: String = "",
    val sourceTrackText: String = "",
    val downloadedLanguageTags: Set<String> = emptySet(),
    val isDownloadingModels: Boolean = false,
    val asrAvailable: Boolean = false,
    val statusMessage: String = "Listo para subtítulos 100% sin conexión (ES · EN · JA · KO)",
)

/**
 * Isolated sandbox powering 100% offline real-time subtitles across Japanese, English, Spanish, and Korean:
 * 1) Real-time on-device speech recognition fed directly from Media3's decoded PCM audio tap
 *    (Android 13+ EXTRA_AUDIO_SOURCE, zero microphone permission).
 * 2) Real-time offline ML Kit translation of both recognized audio segments and existing track cues.
 */
class OfflineLiveSubtitleSandbox(
    private val context: Context,
    private val supervisor: SandboxSupervisor,
    private val pcmRingBuffer: PcmAudioRingBuffer,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val translationCache = LruCache<String, String>(256)
    private val translators = mutableMapOf<Pair<String, String>, Translator>()

    private fun resolveRemoteModelManagerOrNull(): RemoteModelManager? = runCatching {
        MlKitContext.initializeIfNeeded(context.applicationContext)
        RemoteModelManager.getInstance()
    }.getOrNull()

    private val _state = MutableStateFlow(
        OfflineSubtitleState(
            asrAvailable = checkOnDeviceAsrAvailable(),
        ),
    )
    val state: StateFlow<OfflineSubtitleState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var pipeReadFd: ParcelFileDescriptor? = null
    private var pipeWriteFd: ParcelFileDescriptor? = null
    private var pipeFeederJob: Job? = null
    private var cueTranslateJob: Job? = null
    private var restartJob: Job? = null
    private var activePlaybackRunning: Boolean = false
    private var activeHasTextTrack: Boolean = false
    private var activeAudioTrackLanguage: String? = null
    private var lastTranslatedTrackSource: String = ""

    fun refreshDownloadedModels() {
        supervisor.isolatedScope.launch(Dispatchers.IO) {
            val models = runCatching {
                resolveRemoteModelManagerOrNull()
                    ?.getDownloadedModels(TranslateRemoteModel::class.java)
                    ?.awaitResult()
            }.getOrNull().orEmpty()
            val tags = models.mapNotNull { it.language }.toSet()
            val asrOk = checkOnDeviceAsrAvailable()
            _state.update { current ->
                current.copy(
                    downloadedLanguageTags = tags,
                    asrAvailable = asrOk,
                )
            }
        }
    }

    fun updatePlaybackContext(
        isPlaying: Boolean,
        hasActiveTextTrack: Boolean,
        selectedAudioLanguageLabel: String?,
    ) {
        val wasPlaying = activePlaybackRunning
        activePlaybackRunning = isPlaying
        activeHasTextTrack = hasActiveTextTrack
        activeAudioTrackLanguage = selectedAudioLanguageLabel

        val current = _state.value
        val resolvedSrc = resolveEffectiveSourceLanguage(current.sourceLanguage, selectedAudioLanguageLabel)
        if (resolvedSrc != current.resolvedSourceLanguage) {
            _state.update { it.copy(resolvedSourceLanguage = resolvedSrc) }
        }

        if (!current.isEnabled) return

        val shouldRunAsr = isPlaying && !hasActiveTextTrack && current.asrAvailable
        if (shouldRunAsr && (!wasPlaying || speechRecognizer == null)) {
            startAsrPipeline()
        } else if (!shouldRunAsr && speechRecognizer != null) {
            stopAsrPipeline()
            _state.update {
                it.copy(
                    pipelineMode = if (hasActiveTextTrack) {
                        OfflineSubtitlePipelineMode.TRACK_OFFLINE_TRANSLATE
                    } else {
                        OfflineSubtitlePipelineMode.IDLE
                    },
                )
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { current ->
            val resolvedSrc = resolveEffectiveSourceLanguage(current.sourceLanguage, activeAudioTrackLanguage)
            current.copy(
                isEnabled = enabled,
                resolvedSourceLanguage = resolvedSrc,
                liveText = if (enabled) current.liveText else "",
                partialText = if (enabled) current.partialText else "",
                sourceLiveText = if (enabled) current.sourceLiveText else "",
                translatedTrackText = if (enabled) current.translatedTrackText else "",
                sourceTrackText = if (enabled) current.sourceTrackText else "",
                pipelineMode = when {
                    !enabled -> OfflineSubtitlePipelineMode.IDLE
                    activeHasTextTrack -> OfflineSubtitlePipelineMode.TRACK_OFFLINE_TRANSLATE
                    current.asrAvailable -> OfflineSubtitlePipelineMode.ON_DEVICE_AUDIO_ASR
                    else -> OfflineSubtitlePipelineMode.IDLE
                },
                statusMessage = when {
                    !enabled -> "Subtítulos automáticos desactivados"
                    activeHasTextTrack -> "Traduciendo pista activa offline (${resolvedSrc.shortCode} → ${current.targetLanguage.shortCode})"
                    current.asrAvailable -> "Escuchando audio interno sin conexión (${resolvedSrc.shortCode} → ${current.targetLanguage.shortCode})"
                    else -> "Reconocimiento de voz offline requiere Android 13+; puedes traducir pistas .SRT/.VTT sin internet"
                },
            )
        }
        if (enabled) {
            refreshDownloadedModels()
            ensureRequiredModelsReady(_state.value.resolvedSourceLanguage, _state.value.targetLanguage)
            if (activePlaybackRunning && !activeHasTextTrack && _state.value.asrAvailable) {
                startAsrPipeline()
            }
        } else {
            lastTranslatedTrackSource = ""
            cueTranslateJob?.cancel()
            stopAsrPipeline()
        }
    }

    fun setLanguages(
        source: OfflineSubtitleLanguage,
        target: OfflineSubtitleLanguage,
    ) {
        val safeTarget = if (target.supportsTarget) target else OfflineSubtitleLanguage.SPANISH
        val resolvedSrc = resolveEffectiveSourceLanguage(source, activeAudioTrackLanguage)
        lastTranslatedTrackSource = ""
        _state.update {
            it.copy(
                sourceLanguage = source,
                targetLanguage = safeTarget,
                resolvedSourceLanguage = resolvedSrc,
                liveText = "",
                partialText = "",
                sourceLiveText = "",
                translatedTrackText = "",
                sourceTrackText = "",
            )
        }
        if (_state.value.isEnabled) {
            ensureRequiredModelsReady(resolvedSrc, safeTarget)
            if (activePlaybackRunning && !activeHasTextTrack && _state.value.asrAvailable) {
                stopAsrPipeline()
                startAsrPipeline()
            }
        }
    }

    fun prepareLanguagePacks(
        source: OfflineSubtitleLanguage,
        target: OfflineSubtitleLanguage,
    ) {
        val resolvedSrc = resolveEffectiveSourceLanguage(source, activeAudioTrackLanguage)
        val safeTarget = if (target.supportsTarget) target else OfflineSubtitleLanguage.SPANISH
        ensureRequiredModelsReady(resolvedSrc, safeTarget, userInitiated = true)
    }

    fun onTrackCuesChanged(rawCueTexts: List<String>) {
        val current = _state.value
        if (!current.isEnabled) {
            if (current.translatedTrackText.isNotEmpty() || current.sourceTrackText.isNotEmpty()) {
                _state.update { it.copy(translatedTrackText = "", sourceTrackText = "") }
            }
            return
        }

        val combined = rawCueTexts
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")

        if (combined.isEmpty()) {
            lastTranslatedTrackSource = ""
            _state.update { it.copy(translatedTrackText = "", sourceTrackText = "") }
            return
        }

        val resolvedSrc = resolveEffectiveSourceLanguage(current.sourceLanguage, activeAudioTrackLanguage)
        if (resolvedSrc == current.targetLanguage) {
            _state.update {
                it.copy(
                    translatedTrackText = combined,
                    sourceTrackText = combined,
                    pipelineMode = OfflineSubtitlePipelineMode.TRACK_OFFLINE_TRANSLATE,
                )
            }
            return
        }

        if (combined == lastTranslatedTrackSource && current.translatedTrackText.isNotEmpty()) {
            return
        }
        lastTranslatedTrackSource = combined

        cueTranslateJob?.cancel()
        cueTranslateJob = supervisor.isolatedScope.launch(Dispatchers.IO) {
            val translated = translateOffline(combined, resolvedSrc, current.targetLanguage)
            _state.update {
                it.copy(
                    translatedTrackText = translated ?: combined,
                    sourceTrackText = combined,
                    pipelineMode = OfflineSubtitlePipelineMode.TRACK_OFFLINE_TRANSLATE,
                )
            }
        }
    }

    fun shouldTapPlaybackAudio(): Boolean {
        val cur = _state.value
        return cur.isEnabled && !activeHasTextTrack && cur.asrAvailable
    }

    fun release() {
        activePlaybackRunning = false
        cueTranslateJob?.cancel()
        restartJob?.cancel()
        _state.update {
            it.copy(
                isEnabled = false,
                liveText = "",
                partialText = "",
                sourceLiveText = "",
                translatedTrackText = "",
                sourceTrackText = "",
                pipelineMode = OfflineSubtitlePipelineMode.IDLE,
            )
        }
        stopAsrPipeline()
        translators.values.forEach { runCatching { it.close() } }
        translators.clear()
    }

    private fun ensureRequiredModelsReady(
        source: OfflineSubtitleLanguage,
        target: OfflineSubtitleLanguage,
        userInitiated: Boolean = false,
    ) {
        if (source == target) {
            _state.update {
                it.copy(
                    isDownloadingModels = false,
                    statusMessage = "Idioma origen y destino iguales (${target.label}) • Sin traducción necesaria",
                )
            }
            return
        }
        supervisor.isolatedScope.launch(Dispatchers.IO) {
            _state.update {
                it.copy(
                    isDownloadingModels = true,
                    statusMessage = "Preparando diccionario offline ${source.shortCode} → ${target.shortCode}...",
                )
            }
            val result = supervisor.runIsolated(
                sandboxId = SandboxId.SUBTITLE,
                dispatcher = Dispatchers.IO,
                fallbackMessage = "No se pudo descargar el paquete de traducción offline",
            ) {
                val translator = getOrCreateTranslator(source, target)
                val conditions = DownloadConditions.Builder().build()
                translator.downloadModelIfNeeded(conditions).awaitResult()
            }
            val models = runCatching {
                resolveRemoteModelManagerOrNull()
                    ?.getDownloadedModels(TranslateRemoteModel::class.java)
                    ?.awaitResult()
            }.getOrNull().orEmpty().mapNotNull { it.language }.toSet()

            _state.update { cur ->
                val ok = result is com.example.core.sandbox.SandboxResult.Success
                cur.copy(
                    isDownloadingModels = false,
                    downloadedLanguageTags = if (models.isNotEmpty()) models else cur.downloadedLanguageTags,
                    statusMessage = when {
                        ok -> "Paquetes offline listos (${source.shortCode} → ${target.shortCode})"
                        userInitiated -> "Conecta una vez para bajar el diccionario ${source.shortCode}→${target.shortCode} (~30 MB)"
                        else -> "Traducción offline pendiente de paquete ${source.shortCode}→${target.shortCode}"
                    },
                )
            }
        }
    }

    private suspend fun translateOffline(
        text: String,
        source: OfflineSubtitleLanguage,
        target: OfflineSubtitleLanguage,
    ): String? {
        val clean = text.trim()
        if (clean.isEmpty() || source == target) return clean
        val cacheKey = "${source.bcp47Tag}->${target.bcp47Tag}:$clean"
        translationCache.get(cacheKey)?.let { return it }

        return runCatching {
            val translator = getOrCreateTranslator(source, target)
            val srcTag = toMlKitLang(source)
            val dstTag = toMlKitLang(target)
            val downloaded = _state.value.downloadedLanguageTags
            if (downloaded.isNotEmpty() && (srcTag !in downloaded || dstTag !in downloaded)) {
                return null
            }
            val translated = translator.translate(clean).awaitResult()
            translationCache.put(cacheKey, translated)
            translated
        }.getOrNull()
    }

    @Synchronized
    private fun getOrCreateTranslator(
        source: OfflineSubtitleLanguage,
        target: OfflineSubtitleLanguage,
    ): Translator {
        val srcTag = toMlKitLang(source)
        val dstTag = toMlKitLang(target)
        val key = srcTag to dstTag
        return translators.getOrPut(key) {
            MlKitContext.initializeIfNeeded(context.applicationContext)
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(srcTag)
                .setTargetLanguage(dstTag)
                .build()
            Translation.getClient(options)
        }
    }

    private fun startAsrPipeline() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !checkOnDeviceAsrAvailable()) {
            return
        }
        stopAsrPipeline()
        val current = _state.value
        val resolvedSrc = resolveEffectiveSourceLanguage(current.sourceLanguage, activeAudioTrackLanguage)
        val recognizerLocale = speechLocaleFor(resolvedSrc)

        mainHandler.post {
            if (!_state.value.isEnabled || !activePlaybackRunning || activeHasTextTrack) return@post
            runCatching {
                val pipe = ParcelFileDescriptor.createPipe()
                pipeReadFd = pipe[0]
                pipeWriteFd = pipe[1]

                val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(
                    object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _state.update {
                                it.copy(
                                    pipelineMode = OfflineSubtitlePipelineMode.ON_DEVICE_AUDIO_ASR,
                                    statusMessage = "Subtítulos en vivo offline (${resolvedSrc.shortCode} → ${it.targetLanguage.shortCode})",
                                )
                            }
                        }

                        override fun onBeginningOfSpeech() = Unit
                        override fun onRmsChanged(rmsdB: Float) = Unit
                        override fun onBufferReceived(buffer: ByteArray?) = Unit
                        override fun onEndOfSpeech() = Unit

                        override fun onError(error: Int) {
                            if (com.example.BuildConfig.DEBUG) {
                                Log.d("OfflineSubtitleSandbox", "OnDevice ASR cycle code=$error")
                            }
                            scheduleAsrCycleRestart(delayMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 450L else 180L)
                        }

                        override fun onResults(results: Bundle?) {
                            val text = results
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                ?.trim()
                                .orEmpty()
                            if (text.isNotEmpty()) {
                                handleRecognizedSpeech(text, isFinal = true)
                            }
                            scheduleAsrCycleRestart(delayMs = 80L)
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                ?.trim()
                                .orEmpty()
                            if (partial.isNotEmpty()) {
                                handleRecognizedSpeech(partial, isFinal = false)
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    },
                )

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, recognizerLocale)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipeReadFd)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, LiveAudioTapProcessor.TARGET_SAMPLE_RATE)
                }

                startPcmPipeFeeder(pipe[1])
                recognizer.startListening(intent)
            }.onFailure { err ->
                Log.w("OfflineSubtitleSandbox", "Failed to start on-device ASR", err)
                _state.update {
                    it.copy(
                        asrAvailable = false,
                        pipelineMode = OfflineSubtitlePipelineMode.IDLE,
                        statusMessage = "Reconocimiento de voz offline no disponible en este dispositivo",
                    )
                }
                stopAsrPipeline()
            }
        }
    }

    private fun startPcmPipeFeeder(writeFd: ParcelFileDescriptor) {
        pipeFeederJob?.cancel()
        pipeFeederJob = supervisor.isolatedScope.launch(Dispatchers.IO) {
            ParcelFileDescriptor.AutoCloseOutputStream(writeFd).use { out ->
                val chunk = ByteArray(3200) // 100 ms of 16kHz 16-bit mono PCM
                while (isActive && _state.value.isEnabled && activePlaybackRunning && !activeHasTextTrack) {
                    val read = pcmRingBuffer.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        try {
                            out.write(chunk, 0, read)
                            out.flush()
                        } catch (_: IOException) {
                            break
                        }
                    } else {
                        delay(40L)
                    }
                }
            }
        }
    }

    private fun handleRecognizedSpeech(rawText: String, isFinal: Boolean) {
        val current = _state.value
        val src = resolveEffectiveSourceLanguage(current.sourceLanguage, activeAudioTrackLanguage)
        val dst = current.targetLanguage

        if (src == dst) {
            _state.update {
                it.copy(
                    liveText = if (isFinal) rawText else it.liveText,
                    partialText = if (isFinal) "" else rawText,
                    sourceLiveText = rawText,
                )
            }
            return
        }

        if (!isFinal) {
            // Show instant original partial until final or quick offline translation arrives
            _state.update { it.copy(partialText = rawText, sourceLiveText = rawText) }
        }

        supervisor.isolatedScope.launch(Dispatchers.IO) {
            val translated = translateOffline(rawText, src, dst) ?: rawText
            _state.update { state ->
                if (isFinal) {
                    state.copy(liveText = translated, partialText = "", sourceLiveText = rawText)
                } else {
                    state.copy(partialText = translated, sourceLiveText = rawText)
                }
            }
        }
    }

    private fun scheduleAsrCycleRestart(delayMs: Long) {
        restartJob?.cancel()
        restartJob = supervisor.isolatedScope.launch {
            delay(delayMs)
            if (_state.value.isEnabled && activePlaybackRunning && !activeHasTextTrack && _state.value.asrAvailable) {
                startAsrPipeline()
            }
        }
    }

    private fun stopAsrPipeline() {
        pipeFeederJob?.cancel()
        pipeFeederJob = null
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            runCatching { speechRecognizer?.cancel() }
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
        runCatching { pipeWriteFd?.close() }
        runCatching { pipeReadFd?.close() }
        pipeWriteFd = null
        pipeReadFd = null
    }

    private fun checkOnDeviceAsrAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return runCatching {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        }.getOrDefault(false)
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { error ->
            if (cont.isActive) cont.resumeWithException(error)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel(CancellationException("Task cancelled"))
        }
    }

    companion object {
        fun resolveEffectiveSourceLanguage(
            selected: OfflineSubtitleLanguage,
            audioLanguageLabel: String?,
        ): OfflineSubtitleLanguage {
            if (selected != OfflineSubtitleLanguage.AUTO) return selected
            val norm = audioLanguageLabel?.trim()?.lowercase().orEmpty()
            return when {
                norm.contains("japon") || norm == "ja" || norm == "jpn" -> OfflineSubtitleLanguage.JAPANESE
                norm.contains("espa") || norm == "es" || norm == "spa" -> OfflineSubtitleLanguage.SPANISH
                norm.contains("corea") || norm == "ko" || norm == "kor" -> OfflineSubtitleLanguage.KOREAN
                norm.contains("ingl") || norm == "en" || norm == "eng" -> OfflineSubtitleLanguage.ENGLISH
                else -> OfflineSubtitleLanguage.ENGLISH
            }
        }

        fun toMlKitLang(lang: OfflineSubtitleLanguage): String = when (lang) {
            OfflineSubtitleLanguage.SPANISH -> TranslateLanguage.SPANISH
            OfflineSubtitleLanguage.ENGLISH -> TranslateLanguage.ENGLISH
            OfflineSubtitleLanguage.JAPANESE -> TranslateLanguage.JAPANESE
            OfflineSubtitleLanguage.KOREAN -> TranslateLanguage.KOREAN
            OfflineSubtitleLanguage.AUTO -> TranslateLanguage.ENGLISH
        }

        fun speechLocaleFor(lang: OfflineSubtitleLanguage): String = when (lang) {
            OfflineSubtitleLanguage.SPANISH -> "es-ES"
            OfflineSubtitleLanguage.ENGLISH -> "en-US"
            OfflineSubtitleLanguage.JAPANESE -> "ja-JP"
            OfflineSubtitleLanguage.KOREAN -> "ko-KR"
            OfflineSubtitleLanguage.AUTO -> "en-US"
        }

        fun buildDisplayLines(state: OfflineSubtitleState): List<String> {
            if (!state.isEnabled) return emptyList()
            return when {
                state.translatedTrackText.isNotBlank() -> listOf(state.translatedTrackText)
                state.partialText.isNotBlank() -> listOf(state.partialText)
                state.liveText.isNotBlank() -> listOf(state.liveText)
                else -> emptyList()
            }
        }

        fun buildDualDisplay(
            state: OfflineSubtitleState,
            dualLineEnabled: Boolean,
        ): OfflineDualLineOutput {
            val primary = buildDisplayLines(state)
            if (!dualLineEnabled || primary.isEmpty()) {
                return OfflineDualLineOutput(primaryLines = primary)
            }
            val originCandidate = when {
                state.translatedTrackText.isNotBlank() -> state.sourceTrackText
                else -> state.sourceLiveText
            }.trim()
            val primaryCombined = primary.joinToString("\n").trim()
            val secondary = if (originCandidate.isNotEmpty() && originCandidate != primaryCombined) {
                listOf(originCandidate)
            } else {
                emptyList()
            }
            return OfflineDualLineOutput(
                primaryLines = primary,
                secondaryOriginLines = secondary,
            )
        }
    }
}
